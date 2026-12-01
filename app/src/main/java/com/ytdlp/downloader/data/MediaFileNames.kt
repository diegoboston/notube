package com.ytdlp.downloader.data

private const val MAX_FILENAME_BYTES = 255
// yt-dlp and ffmpeg append temporary suffixes before producing the final file.
private const val MAX_DOWNLOAD_BASE_BYTES = 200
private val DOWNLOAD_SEPARATORS = Regex("""[^\p{L}\p{M}\p{N}_-]+""")

internal fun fitMediaFileBaseName(base: String, vararg extensions: String): String {
    val extensionBytes = extensions.maxOf { extension ->
        if (extension.isEmpty()) 0 else 1 + extension.toByteArray().size
    }
    return base.fitUtf8(MAX_FILENAME_BYTES - extensionBytes)
}

internal fun downloadFileBaseName(title: String, isOccupied: (String) -> Boolean): String {
    val base = title.replace(DOWNLOAD_SEPARATORS, "_").trim('_').ifEmpty { "video" }
    var index = 1
    while (true) {
        val suffix = if (index == 1) "" else "_$index"
        val candidate = base.fitUtf8(MAX_DOWNLOAD_BASE_BYTES - suffix.length) + suffix
        if (!isOccupied(candidate.lowercase())) return candidate
        index++
    }
}

private fun String.fitUtf8(maxBytes: Int): String {
    var end = 0
    var bytes = 0
    while (end < length) {
        val codePoint = codePointAt(end)
        bytes += when {
            codePoint <= 0x7F -> 1
            codePoint <= 0x7FF -> 2
            codePoint <= 0xFFFF -> 3
            else -> 4
        }
        if (bytes > maxBytes) break
        end += Character.charCount(codePoint)
    }
    return substring(0, end)
}
