package com.ytdlp.downloader.service

import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession

/** Detects Android Auto / Android for Cars media-browser controllers. */
internal object AndroidAuto {

    private val CONTROLLER_PACKAGES = setOf(
        "com.google.android.projection.gearhead",
        "com.google.android.gms",
        "com.google.android.mediasimulator",
        "androidx.car.app",
    )

    fun isController(controller: MediaSession.ControllerInfo): Boolean =
        controller.packageName in CONTROLLER_PACKAGES

    fun isCompanionOrAuto(
        session: MediaLibrarySession,
        controller: MediaSession.ControllerInfo,
    ): Boolean =
        session.isAutoCompanionController(controller) ||
            session.isAutomotiveController(controller) ||
            isController(controller)
}
