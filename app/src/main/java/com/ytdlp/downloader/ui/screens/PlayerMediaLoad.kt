package com.ytdlp.downloader.ui.screens

/**
 * Guards async [androidx.media3.session.MediaController] bind callbacks so a
 * late completion from a disposed player session cannot load the previous
 * track after the user opens a different row (e.g. private vs music folder).
 */
internal object PlayerMediaLoad {

    fun shouldApplyControllerCallback(
        targetVideoId: Long,
        latestVideoId: Long,
        disposed: Boolean,
    ): Boolean = !disposed && latestVideoId == targetVideoId
}
