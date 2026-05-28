package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadStatusTest {

    @Test
    fun fromName_parsesKnownValues() {
        assertEquals(DownloadStatus.DOWNLOADING, DownloadStatus.fromName("DOWNLOADING"))
        assertEquals(DownloadStatus.COMPLETE, DownloadStatus.fromName("COMPLETE"))
        assertEquals(DownloadStatus.FAILED, DownloadStatus.fromName("FAILED"))
    }

    @Test
    fun fromName_nullOrUnknown_defaultsToComplete() {
        assertEquals(DownloadStatus.COMPLETE, DownloadStatus.fromName(null))
        assertEquals(DownloadStatus.COMPLETE, DownloadStatus.fromName("not-a-status"))
    }
}
