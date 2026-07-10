package com.ytdlp.downloader.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.AppIcon
import com.ytdlp.downloader.data.MaxVideoHeight
import com.ytdlp.downloader.data.SettingsRepository
import com.ytdlp.downloader.data.StorageBreakdown
import com.ytdlp.downloader.data.StorageSlice
import com.ytdlp.downloader.data.StorageStats
import com.ytdlp.downloader.data.TitleCleanup
import com.ytdlp.downloader.ui.FolderAccentColors
import com.ytdlp.downloader.ui.StorageState
import com.ytdlp.downloader.ui.TopAppBarBackNavigation
import com.ytdlp.downloader.ui.AppUpdateUiState
import com.ytdlp.downloader.ui.OversizedVideoEntry
import com.ytdlp.downloader.ui.LibraryMaintenanceSection
import com.ytdlp.downloader.ui.ImportMediaDialog
import com.ytdlp.downloader.ui.showUnlistedSaveTarget
import com.ytdlp.downloader.data.LocalMediaImport
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LibraryFolder
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    storage: StorageState,
    cacheSizeBytes: Long,
    maxVideoHeightPx: Int,
    grandparentMode: Boolean,
    appIcon: AppIcon,
    skipDurationSecAt1x: Int,
    showBulkSongCollapse: Boolean,
    showShuffle: Boolean,
    unlistedEnabled: Boolean,
    oversizedVideos: List<OversizedVideoEntry>,
    ytDlpVersion: String?,
    appUpdateState: AppUpdateUiState?,
    onCacheSizeChanged: (Long) -> Unit,
    onMaxVideoHeightChanged: (Int) -> Unit,
    onAppIconChanged: (AppIcon) -> Unit,
    onSkipDurationSecAt1xChanged: (Int) -> Unit,
    onShowBulkSongCollapseChanged: (Boolean) -> Unit,
    onShowShuffleChanged: (Boolean) -> Unit,
    onUnlistedEnabledChanged: (Boolean) -> Unit,
    onUpdateYoutubeDL: ((Result<String?>) -> Unit) -> Unit,
    onStartAppUpdate: () -> Unit,
    onLoadTitleCleanupPreview: (onResult: (List<TitleCleanup.Change>) -> Unit) -> Unit,
    onApplyTitleCleanup: (
        changes: List<TitleCleanup.Change>,
        onResult: (Result<TitleCleanup.ApplyResult>) -> Unit,
    ) -> Unit,
    folders: List<LibraryFolder>,
    onLoadRecentDownloads: (onResult: (List<LocalMediaImport.Candidate>) -> Unit) -> Unit,
    onImportRecentDownloads: (
        candidates: List<LocalMediaImport.Candidate>,
        saveTarget: DownloadSaveTarget,
        onResult: (Result<LocalMediaImport.ImportResult>) -> Unit,
    ) -> Unit,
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
    val context = LocalContext.current
    var titleCleanupPreview by remember { mutableStateOf<List<TitleCleanup.Change>?>(null) }
    var titleCleanupScanning by remember { mutableStateOf(false) }
    var titleCleanupApplying by remember { mutableStateOf(false) }
    var recentDownloads by remember { mutableStateOf<List<LocalMediaImport.Candidate>?>(null) }
    var recentDownloadsScanning by remember { mutableStateOf(false) }
    var recentDownloadsImporting by remember { mutableStateOf(false) }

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
            UiSettingsSection(
                appIcon = appIcon,
                skipDurationSecAt1x = skipDurationSecAt1x,
                showBulkSongCollapse = showBulkSongCollapse,
                showShuffle = showShuffle,
                unlistedEnabled = unlistedEnabled,
                onAppIconChanged = onAppIconChanged,
                onSkipDurationSecAt1xChanged = onSkipDurationSecAt1xChanged,
                onShowBulkSongCollapseChanged = onShowBulkSongCollapseChanged,
                onShowShuffleChanged = onShowShuffleChanged,
                onUnlistedEnabledChanged = onUnlistedEnabledChanged,
            )

            SettingsSectionHeader(
                title = stringResource(R.string.settings_max_video_height_title),
                infoText = stringResource(R.string.settings_max_video_height_body),
            )
            MaxVideoHeightSection(
                current = maxVideoHeightPx,
                onSelected = onMaxVideoHeightChanged,
            )

            LibraryMaintenanceSection(
                cleanupScanning = titleCleanupScanning,
                cleanupApplying = titleCleanupApplying,
                importScanning = recentDownloadsScanning,
                importApplying = recentDownloadsImporting,
                onPreviewCleanup = {
                    if (titleCleanupScanning || titleCleanupApplying) return@LibraryMaintenanceSection
                    titleCleanupScanning = true
                    onLoadTitleCleanupPreview { changes ->
                        titleCleanupScanning = false
                        titleCleanupPreview = changes
                    }
                },
                onImportRecentDownloads = {
                    if (recentDownloadsScanning || recentDownloadsImporting) return@LibraryMaintenanceSection
                    recentDownloadsScanning = true
                    onLoadRecentDownloads { candidates ->
                        recentDownloadsScanning = false
                        recentDownloads = candidates
                    }
                },
            )

            Text(
                stringResource(R.string.settings_storage_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SettingsSectionHeader(
                title = stringResource(R.string.settings_cache_size_limit_title),
                infoText = stringResource(R.string.settings_cache_size_limit_body),
                titleStyle = MaterialTheme.typography.bodyLarge,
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

            Card {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        stringResource(R.string.settings_storage_usage_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    LabelledStat(
                        label = stringResource(R.string.settings_storage_downloaded_videos),
                        value = StorageStats.formatBytes(storage.totalUsedBytes)
                    )
                    LabelledStat(
                        label = stringResource(R.string.settings_storage_configured_limit),
                        value = StorageStats.formatBytes(storage.cacheLimitBytes)
                    )
                    LabelledStat(
                        label = stringResource(R.string.settings_storage_free_on_volume),
                        value = StorageStats.formatBytes(storage.freeDiskBytes)
                    )

                    Spacer(Modifier.height(12.dp))
                    val pctUsed = if (storage.cacheLimitBytes > 0)
                        (storage.totalUsedBytes.toFloat() /
                            storage.cacheLimitBytes.toFloat()).coerceIn(0f, 1f)
                    else 0f
                    var breakdownExpanded by remember { mutableStateOf(false) }
                    val hasBreakdown = storage.folderSlices.isNotEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LinearProgressIndicator(
                            progress = { pctUsed },
                            modifier = Modifier.weight(1f),
                            color = if (storage.overLimit) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                        )
                        if (hasBreakdown) {
                            IconButton(onClick = { breakdownExpanded = !breakdownExpanded }) {
                                Icon(
                                    imageVector = if (breakdownExpanded) {
                                        Icons.Filled.ExpandLess
                                    } else {
                                        Icons.Filled.ExpandMore
                                    },
                                    contentDescription = if (breakdownExpanded) {
                                        "Hide storage breakdown"
                                    } else {
                                        "Show storage breakdown"
                                    },
                                )
                            }
                        }
                    }
                    if (!hasBreakdown) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(
                                R.string.settings_cache_limit_pct,
                                pctUsed * 100f,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AnimatedVisibility(visible = breakdownExpanded && hasBreakdown) {
                        Column {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(
                                    R.string.settings_cache_limit_pct,
                                    pctUsed * 100f,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            StorageBreakdownChart(
                                slices = storage.folderSlices,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                            )
                            if (oversizedVideos.isNotEmpty()) {
                                OversizedVideosSection(
                                    videos = oversizedVideos,
                                    modifier = Modifier.padding(top = 16.dp),
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            AboutSection(
                ytDlpVersion = ytDlpVersion,
                appUpdateState = appUpdateState,
                onUpdateYoutubeDL = onUpdateYoutubeDL,
                onStartAppUpdate = onStartAppUpdate,
                onMessage = { msg -> scope.launch { snackbarState.showSnackbar(msg) } },
            )
        }
    }

    titleCleanupPreview?.let { changes ->
        TitleCleanupPreviewDialog(
            changes = changes,
            applying = titleCleanupApplying,
            onDismiss = { titleCleanupPreview = null },
            onConfirm = {
                if (titleCleanupApplying) return@TitleCleanupPreviewDialog
                titleCleanupApplying = true
                onApplyTitleCleanup(changes) { result ->
                    titleCleanupApplying = false
                    titleCleanupPreview = null
                    result.fold(
                        onSuccess = { applyResult ->
                            val msg = when {
                                applyResult.failures.isNotEmpty() ->
                                    context.getString(
                                        R.string.settings_cleanup_titles_failed,
                                        applyResult.failures.first(),
                                    )
                                applyResult.skipped > 0 ->
                                    context.getString(
                                        R.string.settings_cleanup_titles_done_partial,
                                        applyResult.applied,
                                        applyResult.skipped,
                                    )
                                else ->
                                    context.getString(
                                        R.string.settings_cleanup_titles_done,
                                        applyResult.applied,
                                    )
                            }
                            scope.launch { snackbarState.showSnackbar(msg) }
                        },
                        onFailure = { err ->
                            scope.launch {
                                snackbarState.showSnackbar(
                                    context.getString(
                                        R.string.settings_cleanup_titles_failed,
                                        err.message ?: "unknown error",
                                    ),
                                )
                            }
                        },
                    )
                }
            },
        )
    }

    recentDownloads?.let { candidates ->
        ImportMediaDialog(
            title = stringResource(R.string.settings_import_recent_title),
            candidates = candidates,
            folders = folders,
            showUnlisted = showUnlistedSaveTarget(unlistedEnabled, grandparentMode),
            importing = recentDownloadsImporting,
            onDismiss = { recentDownloads = null },
            onConfirm = { picked, saveTarget ->
                if (recentDownloadsImporting) return@ImportMediaDialog
                recentDownloadsImporting = true
                onImportRecentDownloads(picked, saveTarget) { result ->
                    recentDownloadsImporting = false
                    recentDownloads = null
                    result.fold(
                        onSuccess = { importResult ->
                            val msg = when {
                                importResult.failures.isNotEmpty() ->
                                    context.getString(
                                        R.string.settings_import_recent_failed,
                                        importResult.failures.first(),
                                    )
                                importResult.imported == 0 ->
                                    context.getString(R.string.settings_import_recent_empty)
                                importResult.skipped > 0 ->
                                    context.getString(
                                        R.string.settings_import_recent_done_partial,
                                        importResult.imported,
                                        importResult.skipped,
                                    )
                                else ->
                                    context.getString(
                                        R.string.settings_import_recent_done,
                                        importResult.imported,
                                    )
                            }
                            scope.launch { snackbarState.showSnackbar(msg) }
                        },
                        onFailure = { err ->
                            scope.launch {
                                snackbarState.showSnackbar(
                                    context.getString(
                                        R.string.settings_import_recent_failed,
                                        err.message ?: "import failed",
                                    ),
                                )
                            }
                        },
                    )
                }
            },
        )
    }
}

@Composable
fun SettingsSectionHeader(
    title: String,
    infoText: String?,
    titleStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium,
) {
    var showInfo by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = titleStyle,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (infoText != null) {
            IconButton(
                onClick = { showInfo = true },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = stringResource(R.string.settings_info_content_description),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (showInfo && infoText != null) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(title) },
            text = { Text(infoText) },
            confirmButton = {
                TextButton(onClick = { showInfo = false }) {
                    Text(stringResource(R.string.settings_info_ok))
                }
            },
        )
    }
}

@Composable
private fun AppIconPickerRow(
    selected: AppIcon,
    onSelected: (AppIcon) -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val choices = listOf(
        AppIcon.NOTUBE to Pair(
            stringResource(R.string.settings_app_icon_notube),
            null as Int?,
        ),
        AppIcon.NIPOTINE to Pair(
            stringResource(R.string.settings_app_icon_nipotine),
            R.drawable.nipotine_photo,
        ),
        AppIcon.BEACH to Pair(
            stringResource(R.string.settings_app_icon_beach),
            R.drawable.beach_photo,
        ),
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.settings_app_icon),
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            choices.forEach { (icon, labelAndPhoto) ->
                val (label, photoRes) = labelAndPhoto
                val isSelected = icon == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(shape)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = shape,
                        )
                        .clickable { onSelected(icon) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (photoRes != null) {
                        Image(
                            painter = painterResource(photoRes),
                            contentDescription = label,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = label,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UiSettingsSection(
    appIcon: AppIcon,
    skipDurationSecAt1x: Int,
    showBulkSongCollapse: Boolean,
    showShuffle: Boolean,
    unlistedEnabled: Boolean,
    onAppIconChanged: (AppIcon) -> Unit,
    onSkipDurationSecAt1xChanged: (Int) -> Unit,
    onShowBulkSongCollapseChanged: (Boolean) -> Unit,
    onShowShuffleChanged: (Boolean) -> Unit,
    onUnlistedEnabledChanged: (Boolean) -> Unit,
) {
    Text(
        stringResource(R.string.settings_ui_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
    AppIconPickerRow(
        selected = appIcon,
        onSelected = onAppIconChanged,
    )
    SettingsStepperRow(
        label = stringResource(R.string.settings_skip_duration),
        value = skipDurationSecAt1x,
        unit = stringResource(R.string.settings_skip_duration_unit),
        onIncrement = {
            onSkipDurationSecAt1xChanged(
                (skipDurationSecAt1x + 1).coerceAtMost(
                    SettingsRepository.MAX_SKIP_DURATION_SEC_AT_1X,
                ),
            )
        },
        onDecrement = {
            onSkipDurationSecAt1xChanged(
                (skipDurationSecAt1x - 1).coerceAtLeast(
                    SettingsRepository.MIN_SKIP_DURATION_SEC_AT_1X,
                ),
            )
        },
        incrementEnabled = skipDurationSecAt1x < SettingsRepository.MAX_SKIP_DURATION_SEC_AT_1X,
        decrementEnabled = skipDurationSecAt1x > SettingsRepository.MIN_SKIP_DURATION_SEC_AT_1X,
        incrementContentDescription = stringResource(R.string.settings_skip_duration_increase),
        decrementContentDescription = stringResource(R.string.settings_skip_duration_decrease),
        compact = true,
    )
    SettingsSwitchRow(
        title = stringResource(R.string.settings_show_bulk_song_collapse),
        checked = showBulkSongCollapse,
        onCheckedChange = onShowBulkSongCollapseChanged,
        compact = true,
    )
    SettingsSwitchRow(
        title = stringResource(R.string.settings_show_shuffle),
        checked = showShuffle,
        onCheckedChange = onShowShuffleChanged,
        compact = true,
    )
    if (unlistedEnabled) {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_show_unlisted),
            checked = true,
            onCheckedChange = { enabled ->
                if (!enabled) onUnlistedEnabledChanged(false)
            },
            compact = true,
        )
    }
}

private val SettingsStepperPillWidth = 36.dp
private val SettingsStepperPillHeight = 28.dp
private val SettingsStepperIconSize = 18.dp

@Composable
private fun SettingsStepperPillButton(
    onClick: () -> Unit,
    enabled: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(percent = 50),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(
            alpha = if (enabled) 1f else 0.45f,
        ),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(
            alpha = if (enabled) 1f else 0.38f,
        ),
        modifier = Modifier.size(SettingsStepperPillWidth, SettingsStepperPillHeight),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(SettingsStepperIconSize),
            )
        }
    }
}

@Composable
private fun SettingsStepperRow(
    label: String,
    value: Int,
    unit: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    incrementEnabled: Boolean,
    decrementEnabled: Boolean,
    incrementContentDescription: String,
    decrementContentDescription: String,
    compact: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (compact) 0.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Text(
            value.toString(),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            unit,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SettingsStepperPillButton(
            onClick = onDecrement,
            enabled = decrementEnabled,
            icon = Icons.Filled.Remove,
            contentDescription = decrementContentDescription,
        )
        SettingsStepperPillButton(
            onClick = onIncrement,
            enabled = incrementEnabled,
            icon = Icons.Filled.Add,
            contentDescription = incrementContentDescription,
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    compact: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (compact) 0.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TitleCleanupSection(
    scanning: Boolean,
    applying: Boolean,
    onPreview: () -> Unit,
) {
    Text(
        stringResource(R.string.settings_cleanup_titles_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        stringResource(R.string.settings_cleanup_titles_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(4.dp))
    Button(
        onClick = onPreview,
        enabled = !scanning && !applying,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (scanning) {
            CircularProgressIndicator(
                modifier = Modifier.height(18.dp).width(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.settings_cleanup_titles_scanning))
        } else {
            Text(stringResource(R.string.settings_cleanup_titles_scan))
        }
    }
}

@Composable
private fun TitleCleanupPreviewDialog(
    changes: List<TitleCleanup.Change>,
    applying: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val applicable = changes.count { !it.hasConflict }
    val conflicts = changes.count { it.hasConflict }

    AlertDialog(
        onDismissRequest = { if (!applying) onDismiss() },
        title = { Text(stringResource(R.string.settings_cleanup_titles_preview_title)) },
        text = {
            Column {
                if (changes.isEmpty()) {
                    Text(stringResource(R.string.settings_cleanup_titles_preview_empty))
                } else {
                    if (conflicts > 0) {
                        Text(
                            stringResource(
                                R.string.settings_cleanup_titles_preview_summary,
                                applicable,
                                conflicts,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(changes, key = { it.videoId }) { change ->
                            TitleCleanupPreviewRow(change = change)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (changes.isNotEmpty() && applicable > 0) {
                TextButton(
                    onClick = onConfirm,
                    enabled = !applying,
                ) {
                    if (applying) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(16.dp).width(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(stringResource(R.string.settings_cleanup_titles_confirm, applicable))
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !applying) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun TitleCleanupPreviewRow(change: TitleCleanup.Change) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = change.folderName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = change.oldTitle,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
        )
        Text(
            text = "\u2192 ${change.newTitle}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
        )
        if (change.hasConflict) {
            Text(
                text = stringResource(R.string.settings_cleanup_titles_conflict),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaxVideoHeightSection(
    current: Int,
    onSelected: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = maxVideoHeightLabel(current),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.settings_max_video_height_dropdown_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            MaxVideoHeight.CHOICES.forEach { heightPx ->
                DropdownMenuItem(
                    text = { Text(maxVideoHeightLabel(heightPx)) },
                    onClick = {
                        onSelected(heightPx)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun maxVideoHeightLabel(heightPx: Int): String = when (heightPx) {
    720 -> stringResource(R.string.settings_max_video_height_720)
    1080 -> stringResource(R.string.settings_max_video_height_1080)
    1440 -> stringResource(R.string.settings_max_video_height_1440)
    2160 -> stringResource(R.string.settings_max_video_height_2160)
    else -> stringResource(R.string.settings_max_video_height_unlimited)
}

@Composable
private fun OversizedVideosSection(
    videos: List<OversizedVideoEntry>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.settings_oversized_videos_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.settings_oversized_videos_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            videos.forEach { video ->
                OversizedVideoRow(video = video)
            }
        }
    }
}

@Composable
private fun OversizedVideoRow(video: OversizedVideoEntry) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = video.title,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
            maxLines = 2,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(
                R.string.settings_oversized_videos_resolution,
                video.widthPx,
                video.heightPx,
            ),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun StorageBreakdownChart(
    slices: List<StorageSlice>,
    modifier: Modifier = Modifier,
) {
    val total = slices.sumOf { it.bytes }
    if (total <= 0L) return

    val themeColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primaryContainer,
    )

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val composeColors = slices.mapIndexed { index, slice ->
            when {
                slice.colorArgb == StorageBreakdown.UNLISTED_COLOR_ARGB ->
                    FolderAccentColors.toCompose(slice.colorArgb)
                slice.colorArgb != null ->
                    FolderAccentColors.toCompose(slice.colorArgb)
                else -> themeColors[index % themeColors.size]
            }
        }
        Canvas(modifier = Modifier.size(160.dp)) {
            var startAngle = -90f
            slices.forEachIndexed { index, slice ->
                val sweep = (slice.bytes.toFloat() / total.toFloat()) * 360f
                if (sweep <= 0f) return@forEachIndexed
                drawArc(
                    color = composeColors[index],
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = true,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                )
                startAngle += sweep
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            slices.forEachIndexed { index, slice ->
                val pct = slice.bytes.toFloat() / total.toFloat() * 100f
                StorageSliceLegendRow(
                    label = slice.label,
                    bytes = slice.bytes,
                    pct = pct,
                    color = composeColors[index],
                )
            }
        }
    }
}

@Composable
private fun StorageSliceLegendRow(
    label: String,
    bytes: Long,
    pct: Float,
    color: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${StorageStats.formatBytes(bytes)} (%.0f%%)".format(pct),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AboutSection(
    ytDlpVersion: String?,
    appUpdateState: AppUpdateUiState?,
    onUpdateYoutubeDL: ((Result<String?>) -> Unit) -> Unit,
    onStartAppUpdate: () -> Unit,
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
    val appUpdating = appUpdateState is AppUpdateUiState.Checking ||
        appUpdateState is AppUpdateUiState.Downloading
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
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onStartAppUpdate,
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
                        if (appUpdateState is AppUpdateUiState.Downloading) {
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
