package com.ytdlp.downloader.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Switches the home-screen launcher alias between NoTube and Nipotine branding. */
object GrandparentLauncher {

    private const val ALIAS_NOTUBE = "com.ytdlp.downloader.LauncherNotube"
    private const val ALIAS_NIPOTINE = "com.ytdlp.downloader.LauncherNipotine"

    fun apply(context: Context, grandparentMode: Boolean) {
        val pm = context.packageManager
        val nipotine = ComponentName(context, ALIAS_NIPOTINE)
        val notube = ComponentName(context, ALIAS_NOTUBE)
        pm.setComponentEnabledSetting(
            nipotine,
            if (grandparentMode) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
        pm.setComponentEnabledSetting(
            notube,
            if (grandparentMode) {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }
}
