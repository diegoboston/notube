package com.ytdlp.downloader.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Preset accent colors for library folder cards and their video indent strip. */
object FolderAccentColors {
    val palette: List<Int> = listOf(
        0xFFE57373.toInt(),
        0xFFFFB74D.toInt(),
        0xFFFFF176.toInt(),
        0xFFAED581.toInt(),
        0xFF4DD0E1.toInt(),
        0xFF64B5F6.toInt(),
        0xFF9575CD.toInt(),
        0xFFF06292.toInt(),
        0xFF90A4AE.toInt(),
        0xFF8D6E63.toInt(),
    )

    fun toCompose(argb: Int): Color = Color(argb)

    /** Text/icon tint that stays readable on [accentArgb]. */
    fun contentOn(accentArgb: Int): Color =
        if (toCompose(accentArgb).luminance() > 0.55f) Color(0xFF1A1A1A) else Color.White
}
