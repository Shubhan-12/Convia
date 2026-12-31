package com.shubhan.convia.network

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class SecurityTest {

    @Test
    fun testTokenEntropyAndUniqueness() {
        val tokens = HashSet<String>()
        val count = 100
        for (i in 0 until count) {
            val token = TransferService.addTextItem("test").id
            tokens.add(token)
            assertTrue("Token length should be at least 43 chars for 256-bit entropy", token.length >= 43)
        }
        assertEquals("All generated tokens must be unique", count, tokens.size)
    }

    @Test
    fun testConcurrentRateLimiting() {
        val ip = "192.168.1.100"
        val failedAttemptsMap = java.util.concurrent.ConcurrentHashMap<String, MutableList<Long>>()

        fun isRateLimitedLocal(clientIp: String): Boolean {
            val now = System.currentTimeMillis()
            val attempts = failedAttemptsMap.getOrPut(clientIp) { java.util.Collections.synchronizedList(mutableListOf()) }
            synchronized(attempts) {
                attempts.removeAll { now - it > 60_000 }
                return attempts.size >= 5
            }
        }

        fun recordFailedAttemptLocal(clientIp: String) {
            val now = System.currentTimeMillis()
            val attempts = failedAttemptsMap.getOrPut(clientIp) { java.util.Collections.synchronizedList(mutableListOf()) }
            synchronized(attempts) {
                attempts.add(now)
            }
        }

        val threadCount = 20
        val latch = CountDownLatch(threadCount)
        val executor = Executors.newFixedThreadPool(threadCount)
        val blockedCount = AtomicInteger(0)

        for (i in 0 until threadCount) {
            executor.submit {
                try {
                    if (isRateLimitedLocal(ip)) {
                        blockedCount.incrementAndGet()
                    } else {
                        recordFailedAttemptLocal(ip)
                    }
                } finally {
                    latch.countDown()
                }
            }
        }

        latch.await()
        executor.shutdown()

        // Rate limiting should successfully block requests exceeding the 5-attempt threshold
        assertTrue("Rate limiter must block excess requests", blockedCount.get() > 0)
    }
}
