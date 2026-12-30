package com.ytdlp.downloader.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class StreamQuality(val label: String, val height: Int) {
    AUTO("Auto", 0), AUDIO("Audio only", 0),
    P360("360p", 360), P720("720p", 720), P1080("1080p", 1080);

    fun needsVideo(screenOn: Boolean, playerVisible: Boolean) =
        screenOn && playerVisible && this != AUDIO

    companion object {
        fun from(value: String?) = entries.firstOrNull { it.name == value } ?: AUTO
    }
}

@Serializable
data class StreamFormat(
    val url: String? = null,
    val protocol: String? = null,
    val acodec: String? = null,
    val vcodec: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val tbr: Double = 0.0,
    @SerialName("http_headers") val headers: Map<String, String> = emptyMap(),
    @SerialName("has_drm") val drm: Boolean = false,
    @SerialName("language_preference") val languagePreference: Int = -1,
) {
    val side get() = minOf(width, height)
    val direct get() = !drm && protocol == "https" && url?.startsWith("https://") == true
}

@Serializable
data class StreamCatalog(
    val formats: List<StreamFormat> = emptyList(),
    val thumbnail: String? = null,
) {
    fun audio() = formats.filter {
        it.direct && it.vcodec == "none" && it.acodec != null && it.acodec != "none"
    }.maxWithOrNull(compareBy<StreamFormat> { it.languagePreference }
        .thenBy { it.acodec?.startsWith("mp4a") == true }.thenBy { it.tbr })

    fun video(quality: StreamQuality, cap: Int, bandwidth: Long): StreamFormat? {
        if (quality == StreamQuality.AUDIO) return null
        val limit = minOf(cap.takeIf { it > 0 } ?: Int.MAX_VALUE,
            quality.height.takeIf { it > 0 } ?: Int.MAX_VALUE)
        val options = formats.filter {
            it.direct && it.acodec == "none" && it.side in 1..limit &&
                (it.vcodec?.startsWith("avc1") == true || it.vcodec?.startsWith("vp9") == true)
        }
        val affordable = if (quality == StreamQuality.AUTO) {
            // Reserve headroom for audio, variable throughput and bitrate spikes.
            options.filter { it.tbr > 0 && (it.tbr + 160) * 1000 < bandwidth * 0.7 }
        } else options
        return affordable.maxWithOrNull(compareBy<StreamFormat> { it.side }
            .thenBy { it.vcodec?.startsWith("avc1") == true }) ?: options.minByOrNull { it.side }
    }
}
