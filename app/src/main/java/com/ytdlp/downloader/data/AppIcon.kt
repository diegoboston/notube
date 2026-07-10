package com.ytdlp.downloader.data

/** Home-screen launcher icon and derived UI mode (NoTube vs Nipotine branding). */
enum class AppIcon(val storedValue: String) {
    NOTUBE("notube"),
    NIPOTINE("nipotine"),
    BEACH("beach"),
    ;

    val isGrandparentMode: Boolean
        get() = this != NOTUBE

    companion object {
        fun fromStored(value: String): AppIcon? =
            entries.firstOrNull { it.storedValue == value }

        fun fromGrandparentMode(grandparentMode: Boolean): AppIcon =
            if (grandparentMode) NIPOTINE else NOTUBE
    }
}
