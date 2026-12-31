package com.shubhan.convia.core

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class FileRegistryTest {

    @Before
    @After
    fun tearDown() {
        FileRegistry.clear()
    }

    @Test
    fun testAddAndRetrieveFile() {
        val name = "test_document.pdf"
        val size = 1024L
        val mime = "application/pdf"
        val lastModified = 1710000000000L

        val id = FileRegistry.addFile(null, name, size, mime, lastModified)

        assertNotNull(id)
        assertTrue(id.isNotEmpty())

        val metadata = FileRegistry.getMetadata(id)
        assertNotNull(metadata)
        assertEquals(id, metadata?.id)
        assertEquals(name, metadata?.name)
        assertEquals(size, metadata?.size)
        assertEquals(mime, metadata?.mimeType)
        assertEquals(lastModified, metadata?.lastModified)
    }

    @Test
    fun testInvalidIdRetrieval() {
        val metadata = FileRegistry.getMetadata("non-existent-id")
        assertNull(metadata)

        val uri = FileRegistry.getUri("non-existent-id")
        assertNull(uri)
    }

    @Test
    fun testRemoveFile() {
        val id = FileRegistry.addFile(null, "video.mp4", 5000L, "video/mp4", System.currentTimeMillis())

        assertNotNull(FileRegistry.getMetadata(id))
        FileRegistry.removeFile(id)
        assertNull(FileRegistry.getMetadata(id))
        assertNull(FileRegistry.getUri(id))
    }

    @Test
    fun testMultipleFiles() {
        val id1 = FileRegistry.addFile(null, "file1.txt", 100L, "text/plain", 1000L)
        val id2 = FileRegistry.addFile(null, "file2.jpg", 200L, "image/jpeg", 2000L)

        val all = FileRegistry.getAllMetadata()
        assertEquals(2, all.size)
        assertEquals(id1, all[0].id)
        assertEquals(id2, all[1].id)

        FileRegistry.clear()
        assertTrue(FileRegistry.getAllMetadata().isEmpty())
    }
}
