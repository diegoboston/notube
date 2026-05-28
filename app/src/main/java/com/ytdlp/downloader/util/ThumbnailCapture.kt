package com.ytdlp.downloader.util

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.media3.ui.PlayerView
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Grabs a still from the current playback position — either from the
 * visible [PlayerView] surface (what the user sees) or, as a fallback,
 * directly from the media file at [positionMs].
 */
object ThumbnailCapture {

    suspend fun fromPlayerView(playerView: PlayerView): Bitmap? {
        val surfaceView = playerView.videoSurfaceView as? SurfaceView ?: return null
        val w = surfaceView.width
        val h = surfaceView.height
        if (w <= 0 || h <= 0) return null
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { if (!bitmap.isRecycled) bitmap.recycle() }
            PixelCopy.request(
                surfaceView,
                bitmap,
                { result ->
                    if (cont.isActive) {
                        if (result == PixelCopy.SUCCESS) cont.resume(bitmap)
                        else {
                            bitmap.recycle()
                            cont.resume(null)
                        }
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        }
    }

    fun fromMediaFile(filePath: String, positionMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            retriever.getFrameAtTime(
                positionMs.coerceAtLeast(0L) * 1_000L,
                MediaMetadataRetriever.OPTION_CLOSEST,
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
