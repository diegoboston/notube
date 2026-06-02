package com.ytdlp.downloader.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerMediaLoadTest {

    @Test
    fun shouldApplyControllerCallback_rejectsDisposedSession() {
        assertFalse(
            PlayerMediaLoad.shouldApplyControllerCallback(
                targetVideoId = 3L,
                latestVideoId = 3L,
                disposed = true,
            ),
        )
    }

    @Test
    fun shouldApplyControllerCallback_rejectsStaleTargetAfterNavigation() {
        assertFalse(
            PlayerMediaLoad.shouldApplyControllerCallback(
                targetVideoId = 7L,
                latestVideoId = 3L,
                disposed = false,
            ),
        )
    }

    @Test
    fun shouldApplyControllerCallback_acceptsCurrentTarget() {
        assertTrue(
            PlayerMediaLoad.shouldApplyControllerCallback(
                targetVideoId = 3L,
                latestVideoId = 3L,
                disposed = false,
            ),
        )
    }
}
