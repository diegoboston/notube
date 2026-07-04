package com.ytdlp.downloader.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Preset accent colors for library folder cards and their video indent strip. */
object FolderAccentColors {
    /** Soft pastels for the main library. */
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

    /** Same hues as [palette], one Material step bolder (400 vs 300). */
    val privatePalette: List<Int> = listOf(
        0xFFEF5350.toInt(),
        0xFFFFA726.toInt(),
        0xFFFFEE58.toInt(),
        0xFF9CCC65.toInt(),
        0xFF26C6DA.toInt(),
        0xFF42A5F5.toInt(),
        0xFF7E57C2.toInt(),
        0xFFEC407A.toInt(),
        0xFF78909C.toInt(),
        0xFF795548.toInt(),
    )

    fun palette(isPrivateLibrary: Boolean): List<Int> =
        if (isPrivateLibrary) privatePalette else palette

    /** Shared swatch index when [argb] matches either palette, else null. */
    fun paletteIndex(argb: Int?): Int? {
        if (argb == null) return null
        palette.forEachIndexed { index, color ->
            if (color == argb) return index
        }
        privatePalette.forEachIndexed { index, color ->
            if (color == argb) return index
        }
        return null
    }

    fun toCompose(argb: Int): Color = Color(argb)

    /** Text/icon tint that stays readable on [accentArgb]. */
    fun contentOn(accentArgb: Int): Color =
        if (toCompose(accentArgb).luminance() > 0.55f) Color(0xFF1A1A1A) else Color.White
}
