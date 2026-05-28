package com.ytdlp.downloader

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PackageSmokeTest {

    @Test
    fun appContext_hasExpectedPackage() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ytdlp.downloader", ctx.packageName)
    }
}
