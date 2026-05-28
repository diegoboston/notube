package com.ytdlp.downloader.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.SettingsRepository
import com.ytdlp.downloader.data.StorageStats
import com.ytdlp.downloader.data.VideoQuality
import com.ytdlp.downloader.ui.StorageState
import com.ytdlp.downloader.ui.TopAppBarBackNavigation
import com.ytdlp.downloader.ui.AppUpdateUiState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    storage: StorageState,
    cacheSizeBytes: Long,
    videoQuality: VideoQuality,
    ytDlpVersion: String?,
    onCacheSizeChanged: (Long) -> Unit,
    onVideoQualityChanged: (VideoQuality) -> Unit,
    onUpdateYoutubeDL: ((Result<String?>) -> Unit) -> Unit,
    onCheckAppUpdate: (((AppUpdateUiState) -> Unit) -> Unit),
    onInstallAppUpdate: (java.io.File) -> Unit,
    onBack: () -> Unit,
) {
    // Map cache size to a 0..1 slider position on a logarithmic curve so
    // the user can pick anything from MIN_CACHE_BYTES up to MAX_CACHE_BYTES
    // without a mile-long slider for the bottom of the range.
    var sliderPos by remember(cacheSizeBytes) {
        mutableFloatStateOf(bytesToSlider(cacheSizeBytes))
    }
    val previewBytes = sliderToBytes(sliderPos)

    val snackbarState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { TopAppBarBackNavigation(onBack = onBack) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Make the settings sheet scrollable so the storage card at
                // the bottom is reachable on small phones / landscape, where
                // the cache slider + radios alone fill the viewport.
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Video quality",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Audio is always taken from the highest-quality stream available — " +
                    "the picker below only affects the video track. yt-dlp downloads " +
                    "video and audio separately and ffmpeg merges them on-device. " +
                    "Pick \"Audio only\" to skip the video entirely and just keep the " +
                    "soundtrack plus the thumbnail.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            QualityPicker(
                current = videoQuality,
                onSelected = onVideoQualityChanged,
            )

            HorizontalDivider()

            Text(
                "Cache size limit",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Soft warning threshold. Downloaded videos are never deleted automatically; the app will warn you on the home screen when the running total exceeds this number.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Slider(
                value = sliderPos,
                onValueChange = { sliderPos = it },
                onValueChangeFinished = { onCacheSizeChanged(previewBytes) },
                colors = SliderDefaults.colors()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(StorageStats.formatBytes(SettingsRepository.MIN_CACHE_BYTES),
                    style = MaterialTheme.typography.labelSmall)
                Text(StorageStats.formatBytes(previewBytes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary)
                Text(StorageStats.formatBytes(SettingsRepository.MAX_CACHE_BYTES),
                    style = MaterialTheme.typography.labelSmall)
            }

            Spacer(Modifier.height(8.dp))

            Card {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Storage usage",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    LabelledStat(
                        label = "Downloaded videos",
                        value = StorageStats.formatBytes(storage.totalUsedBytes)
                    )
                    LabelledStat(
                        label = "Configured limit",
                        value = StorageStats.formatBytes(storage.cacheLimitBytes)
                    )
                    LabelledStat(
                        label = "Free on this volume",
                        value = StorageStats.formatBytes(storage.freeDiskBytes)
                    )

                    Spacer(Modifier.height(12.dp))
                    val pctUsed = if (storage.cacheLimitBytes > 0)
                        (storage.totalUsedBytes.toFloat() /
                            storage.cacheLimitBytes.toFloat()).coerceIn(0f, 1f)
                    else 0f
                    LinearProgressIndicator(
                        progress = { pctUsed },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (storage.overLimit) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "%.0f%% of cache limit".format(pctUsed * 100f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            AboutSection(
                ytDlpVersion = ytDlpVersion,
                onUpdateYoutubeDL = onUpdateYoutubeDL,
                onCheckAppUpdate = onCheckAppUpdate,
                onInstallAppUpdate = onInstallAppUpdate,
                onMessage = { msg -> scope.launch { snackbarState.showSnackbar(msg) } },
            )
        }
    }
}

@Composable
private fun AboutSection(
    ytDlpVersion: String?,
    onUpdateYoutubeDL: ((Result<String?>) -> Unit) -> Unit,
    onCheckAppUpdate: (((AppUpdateUiState) -> Unit) -> Unit),
    onInstallAppUpdate: (java.io.File) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    // Read app version once via PackageManager so we don't need to enable
    // BuildConfig generation. The values come straight from the APK we're
    // running, so they always match what's actually installed.
    val (versionName, versionCode) = remember {
        runCatching {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                pi.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pi.versionCode.toLong()
            }
            (pi.versionName ?: "?") to code
        }.getOrDefault("?" to 0L)
    }

    var updating by remember { mutableStateOf(false) }
    var appUpdating by remember { mutableStateOf(false) }
    var appDownloadProgress by remember { mutableStateOf<Float?>(null) }
    // If yt-dlp is still being unpacked when the screen first opens, fall
    // back to "loading" until the App publishes a non-null version.
    val ytDlpDisplay = ytDlpVersion ?: "loading…"

    Text(
        "About",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )

    Card {
        Column(modifier = Modifier.padding(16.dp)) {
            LabelledStat(label = "App", value = "NoTube $versionName")
            LabelledStat(label = "Build", value = "#$versionCode")
            LabelledStat(label = "yt-dlp", value = ytDlpDisplay)

            Spacer(Modifier.height(12.dp))
            Text(
                "yt-dlp self-updates on every app launch. Use the button below " +
                    "to force-pull the freshest nightly if a download is failing " +
                    "with HTTP 403 or signature errors.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (updating) return@Button
                    updating = true
                    onUpdateYoutubeDL { result ->
                        updating = false
                        val msg = result.fold(
                            onSuccess = { v -> "yt-dlp: ${v ?: "updated"}" },
                            onFailure = { e -> "Update failed: ${e.message}" }
                        )
                        onMessage(msg)
                    }
                },
                enabled = !updating,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (updating) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(18.dp).width(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Updating…")
                } else {
                    Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.menu_update_ytdlp))
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.update_app_blurb),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (appUpdating && appDownloadProgress != null) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { appDownloadProgress!!.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (appUpdating) return@Button
                    appUpdating = true
                    appDownloadProgress = null
                    onCheckAppUpdate { state ->
                        when (state) {
                            AppUpdateUiState.Checking -> Unit
                            is AppUpdateUiState.Downloading -> {
                                appDownloadProgress = state.progress
                            }
                            is AppUpdateUiState.UpToDate -> {
                                appUpdating = false
                                appDownloadProgress = null
                                onMessage(
                                    context.getString(
                                        R.string.update_app_up_to_date,
                                        state.versionName,
                                    )
                                )
                            }
                            is AppUpdateUiState.ReadyToInstall -> {
                                appUpdating = false
                                appDownloadProgress = null
                                onMessage(
                                    context.getString(
                                        R.string.update_app_ready,
                                        state.versionName,
                                    )
                                )
                                onInstallAppUpdate(state.apk)
                            }
                            is AppUpdateUiState.Failed -> {
                                appUpdating = false
                                appDownloadProgress = null
                                onMessage(
                                    context.getString(
                                        R.string.update_app_failed,
                                        state.message,
                                    )
                                )
                            }
                        }
                    }
                },
                enabled = !appUpdating && !updating,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (appUpdating) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(18.dp).width(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (appDownloadProgress != null) {
                            stringResource(R.string.update_app_downloading)
                        } else {
                            stringResource(R.string.update_app_checking)
                        }
                    )
                } else {
                    Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.menu_update_app))
                }
            }
        }
    }
}

@Composable
private fun QualityPicker(
    current: VideoQuality,
    onSelected: (VideoQuality) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        QualityOption(
            quality = VideoQuality.BEST,
            current = current,
            title = "Best video quality",
            subtitle = "Largest stream available — typically 1080p on YouTube. " +
                "Best for watching on a phone or casting.",
            onSelected = onSelected,
        )
        QualityOption(
            quality = VideoQuality.LOWEST,
            current = current,
            title = "Lowest (space saver)",
            subtitle = "Smallest stream available — typically 144p on YouTube, " +
                "roughly 10× smaller files. Audio stays full quality, so " +
                "background-listening sounds the same.",
            onSelected = onSelected,
        )
        QualityOption(
            quality = VideoQuality.AUDIO_ONLY,
            current = current,
            title = "Audio only",
            subtitle = "Skip the video stream entirely. Downloads the best " +
                "available audio (typically m4a) plus the thumbnail; the " +
                "player shows the artwork in place of the video pane and " +
                "playback continues with the screen off.",
            onSelected = onSelected,
        )
    }
}

@Composable
private fun QualityOption(
    quality: VideoQuality,
    current: VideoQuality,
    title: String,
    subtitle: String,
    onSelected: (VideoQuality) -> Unit,
) {
    val selected = quality == current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = { onSelected(quality) },
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LabelledStat(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold)
    }
}

// --- Slider <-> bytes helpers (log scale) ---

private fun bytesToSlider(bytes: Long): Float {
    val min = SettingsRepository.MIN_CACHE_BYTES.toDouble()
    val max = SettingsRepository.MAX_CACHE_BYTES.toDouble()
    val v = bytes.coerceIn(SettingsRepository.MIN_CACHE_BYTES, SettingsRepository.MAX_CACHE_BYTES)
        .toDouble()
    val ratio = (Math.log(v) - Math.log(min)) / (Math.log(max) - Math.log(min))
    return ratio.toFloat().coerceIn(0f, 1f)
}

private fun sliderToBytes(pos: Float): Long {
    val min = SettingsRepository.MIN_CACHE_BYTES.toDouble()
    val max = SettingsRepository.MAX_CACHE_BYTES.toDouble()
    val raw = Math.exp(Math.log(min) + pos.toDouble() * (Math.log(max) - Math.log(min)))
    // Snap to "nice" round numbers so the displayed value isn't 4.733 GB.
    return roundToNice(raw.toLong())
}

private fun roundToNice(bytes: Long): Long {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1) {
        // 1.0, 1.5, 2.0, …, 20.0 GB
        ((gb * 2).roundToInt() / 2.0 * 1024.0 * 1024.0 * 1024.0).toLong()
    } else {
        // 100, 200, 300, … MB
        val mb = bytes / (1024.0 * 1024.0)
        val step = 100.0
        ((mb / step).roundToInt().coerceAtLeast(1) * step * 1024 * 1024).toLong()
    }
}
