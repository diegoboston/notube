package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageStatsTest {

    @Test
    fun formatBytes_zeroAndNegative() {
        assertEquals("0 B", StorageStats.formatBytes(0))
        assertEquals("0 B", StorageStats.formatBytes(-1))
    }

    @Test
    fun formatBytes_scalesWithBinaryUnits() {
        assertEquals("512.0 B", StorageStats.formatBytes(512))
        assertEquals("1.0 KB", StorageStats.formatBytes(1024))
        assertEquals("1.5 MB", StorageStats.formatBytes((1.5 * 1024 * 1024).toLong()))
    }
}
