package com.ytdlp.downloader.service

import androidx.media3.session.MediaSession

/** Detects Android Auto / Android for Cars media-browser controllers. */
internal object AndroidAuto {

    private val CONTROLLER_PACKAGES = setOf(
        "com.google.android.projection.gearhead",
        "com.google.android.gms",
        "androidx.car.app",
    )

    fun isController(controller: MediaSession.ControllerInfo): Boolean =
        controller.packageName in CONTROLLER_PACKAGES
}
