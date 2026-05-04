package com.ytdlp.downloader.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ytdlp.downloader.DownloadProgress
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.DownloadStatus
import com.ytdlp.downloader.data.StorageStats
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.ui.StorageState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    videos: List<Video>,
    isInitialising: Boolean,
    activeDownloads: Map<Long, DownloadProgress>,
    ytDlpVersion: String?,
    storage: StorageState,
    onPlay: (Video) -> Unit,
    onDelete: (Video) -> Unit,
    onCancel: (Video) -> Unit,
    onShowLogs: (Video) -> Unit,
    onRetry: (Video) -> Unit,
    onRename: (Video, String) -> Unit,
    onUpdateYoutubeDL: ((Result<String?>) -> Unit) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val snackbarState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_update_ytdlp)) },
                            leadingIcon = { Icon(Icons.Filled.SystemUpdate, null) },
                            enabled = !updating,
                            onClick = {
                                menuOpen = false
                                updating = true
                                onUpdateYoutubeDL { result ->
                                    updating = false
                                    val msg = result.fold(
                                        onSuccess = { v -> "yt-dlp: ${v ?: "updated"}" },
                                        onFailure = { e -> "Update failed: ${e.message}" }
                                    )
                                    scope.launch { snackbarState.showSnackbar(msg) }
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("yt-dlp ${ytDlpVersion ?: "…"}") },
                            enabled = false,
                            onClick = {}
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarState) }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            StorageWarnings(storage)

            when {
                videos.isEmpty() -> EmptyState(isInitialising)
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(videos, key = { it.id }) { v ->
                        VideoRow(
                            video = v,
                            progress = activeDownloads[v.id],
                            onPlay = onPlay,
                            onDelete = onDelete,
                            onCancel = onCancel,
                            onShowLogs = onShowLogs,
                            onRetry = onRetry,
                            onRename = onRename,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageWarnings(storage: StorageState) {
    val warnings = buildList {
        if (storage.overLimit) {
            add(
                "Storage in use (${StorageStats.formatBytes(storage.totalUsedBytes)}) " +
                    "is over your configured limit (${StorageStats.formatBytes(storage.cacheLimitBytes)}). " +
                    "Delete some videos to free space."
            )
        }
        if (storage.notEnoughDisk) {
            add(
                "Only ${StorageStats.formatBytes(storage.freeDiskBytes)} free on this volume — " +
                    "less than your configured cache size of " +
                    "${StorageStats.formatBytes(storage.cacheLimitBytes)}. New downloads may fail."
            )
        }
    }
    if (warnings.isEmpty()) return

    Column(modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        warnings.forEach { msg ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null)
                    Spacer(Modifier.size(12.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun EmptyState(isInitialising: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.MovieCreation,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.empty_title),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    if (isInitialising) R.string.empty_initialising
                    else R.string.empty_subtitle
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VideoRow(
    video: Video,
    progress: DownloadProgress?,
    onPlay: (Video) -> Unit,
    onDelete: (Video) -> Unit,
    onCancel: (Video) -> Unit,
    onShowLogs: (Video) -> Unit,
    onRetry: (Video) -> Unit,
    onRename: (Video, String) -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }

    val status = video.downloadStatus
    val isDownloading = status == DownloadStatus.DOWNLOADING || progress != null
    val isFailed = status == DownloadStatus.FAILED
    val isComplete = status == DownloadStatus.COMPLETE

    val cardColors = when {
        isFailed -> CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
        else -> CardDefaults.elevatedCardColors()
    }

    val rowClickable = Modifier.fillMaxWidth().let { mod ->
        when {
            isComplete -> mod.clickable { onPlay(video) }
            isFailed -> mod.clickable { onShowLogs(video) }
            else -> mod
        }
    }

    Card(modifier = rowClickable, colors = cardColors) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            // Full-width title — gets the entire card so long YouTube titles
            // aren't cropped against the thumbnail or the action buttons.
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 120.dp, height = 68.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isFailed -> Icon(
                            Icons.Filled.Error,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(40.dp)
                        )
                        !video.thumbnailPath.isNullOrBlank() -> AsyncImage(
                            model = video.thumbnailPath,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> Icon(Icons.Filled.MovieCreation, contentDescription = null)
                    }
                }

                Spacer(Modifier.size(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    if (!video.uploader.isNullOrBlank()) {
                        Text(
                            text = video.uploader,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatMeta(video, progress),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFailed) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isFailed && !video.errorMessage.isNullOrBlank()) {
                        Text(
                            text = video.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Actions row — sits on its own line with end alignment so we can
            // pack play/retry/logs/edit/delete without squeezing the title.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    isDownloading -> IconButton(onClick = { confirmCancel = true }) {
                        Icon(
                            Icons.Filled.Stop,
                            contentDescription = "Cancel",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    isComplete -> IconButton(onClick = { onPlay(video) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                    }
                    isFailed -> {
                        IconButton(onClick = { onRetry(video) }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Retry")
                        }
                        IconButton(onClick = { onShowLogs(video) }) {
                            Icon(Icons.Filled.BugReport, contentDescription = "Logs")
                        }
                    }
                }
                if (!isDownloading) {
                    IconButton(onClick = { renameOpen = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Rename")
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete")
                    }
                }
            }

            if (isDownloading) {
                val pct = (progress?.percent ?: 0).coerceIn(0, 100)
                LinearProgressIndicator(
                    progress = { pct / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$pct%  ·  ${progress?.statusLine?.take(120) ?: "Working…"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = {
                Text(stringResource(R.string.delete_confirm_body, video.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(video)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.delete_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            icon = { Icon(Icons.Filled.Stop, contentDescription = null) },
            title = { Text(stringResource(R.string.cancel_download_title)) },
            text = {
                Text(stringResource(R.string.cancel_download_body, video.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCancel = false
                        onCancel(video)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.cancel_download_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancel = false }) {
                    Text(stringResource(R.string.cancel_download_keep))
                }
            }
        )
    }

    if (renameOpen) {
        // Re-key the field state on `video.id` so reopening the dialog for a
        // different row (or after the title was already saved once) starts
        // from the *current* title rather than a stale draft.
        var draft by remember(video.id, video.title) { mutableStateOf(video.title) }
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text(stringResource(R.string.rename_title)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.rename_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.isNotBlank() && draft.trim() != video.title,
                    onClick = {
                        renameOpen = false
                        onRename(video, draft)
                    }
                ) { Text(stringResource(R.string.rename_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

private fun formatMeta(video: Video, progress: DownloadProgress?): String {
    return when (video.downloadStatus) {
        DownloadStatus.DOWNLOADING -> {
            val pct = progress?.percent ?: 0
            "Downloading · $pct%"
        }
        DownloadStatus.FAILED -> "Failed · tap for logs"
        DownloadStatus.COMPLETE -> {
            val mins = video.durationSec / 60
            val secs = video.durationSec % 60
            val mb = video.sizeBytes / (1024.0 * 1024.0)
            val duration = if (video.durationSec > 0) "%d:%02d".format(mins, secs) else "--:--"
            "$duration  ·  %.1f MB".format(mb)
        }
    }
}
