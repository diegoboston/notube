package com.ytdlp.downloader.util

import android.media.MediaMetadataRetriever

/** Lightweight probes of on-disk media files (no ExoPlayer required). */
object MediaProbe {

  fun videoResolution(filePath: String): Pair<Int, Int>? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(filePath)
      val width =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
          ?.toIntOrNull() ?: 0
      val height =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
          ?.toIntOrNull() ?: 0
      if (width > 0 && height > 0) width to height else null
    } catch (_: Exception) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }
}
