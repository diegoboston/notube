package com.ytdlp.downloader.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.ytdlp.downloader.data.AppIcon

/** Switches the home-screen launcher alias to match the chosen app icon. */
object GrandparentLauncher {

    private const val ALIAS_NOTUBE = "com.ytdlp.downloader.LauncherNotube"
    private const val ALIAS_NIPOTINE = "com.ytdlp.downloader.LauncherNipotine"
    private const val ALIAS_BEACH = "com.ytdlp.downloader.LauncherBeach"

    fun apply(context: Context, appIcon: AppIcon) {
        val pm = context.packageManager
        setAliasEnabled(
            pm,
            ComponentName(context, ALIAS_NOTUBE),
            appIcon == AppIcon.NOTUBE,
        )
        setAliasEnabled(
            pm,
            ComponentName(context, ALIAS_NIPOTINE),
            appIcon == AppIcon.NIPOTINE,
        )
        setAliasEnabled(
            pm,
            ComponentName(context, ALIAS_BEACH),
            appIcon == AppIcon.BEACH,
        )
    }

    private fun setAliasEnabled(
        pm: PackageManager,
        component: ComponentName,
        enabled: Boolean,
    ) {
        pm.setComponentEnabledSetting(
            component,
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }
}
