package com.shubhan.convia.network

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class QuickShareTest {

    @Before
    @After
    fun tearDown() {
        TransferService.clearTextItems()
    }

    @Test
    fun testAddAndRetrieveTextItem() {
        val textSnippet = "Hello from Android! 🚀 https://example.com #code"
        val item = TransferService.addTextItem(textSnippet, "android")

        assertNotNull(item.id)
        assertEquals(textSnippet, item.text)
        assertEquals("android", item.sender)

        val list = TransferService.sharedTextList
        assertEquals(1, list.size)
        assertEquals(item.id, list[0].id)
    }

    @Test
    fun testMultipleTextItemsAndClearing() {
        TransferService.addTextItem("Message 1", "android")
        TransferService.addTextItem("Message 2", "browser")

        assertEquals(2, TransferService.sharedTextList.size)
        // New items are added at index 0 (LIFO order)
        assertEquals("Message 2", TransferService.sharedTextList[0].text)
        assertEquals("Message 1", TransferService.sharedTextList[1].text)

        TransferService.clearTextItems()
        assertTrue(TransferService.sharedTextList.isEmpty())
    }

    @Test
    fun testSpecialCharactersAndEmojis() {
        val specialText = "Special chars: 你好, สวัสดี, 🚀🔥, <script>alert(1)</script>"
        val item = TransferService.addTextItem(specialText, "android")

        assertEquals(specialText, TransferService.sharedTextList[0].text)
    }
}
