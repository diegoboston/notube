package com.ytdlp.downloader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.LocalMediaImport
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.ui.isRootFolder
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportMediaDialog(
    title: String,
    candidates: List<LocalMediaImport.Candidate>,
    folders: List<LibraryFolder>,
    showUnlisted: Boolean,
    importing: Boolean,
    initialSaveTarget: DownloadSaveTarget = DownloadSaveTarget.Main,
    onDismiss: () -> Unit,
    onConfirm: (List<LocalMediaImport.Candidate>, DownloadSaveTarget) -> Unit,
) {
    val context = LocalContext.current
    val rootPath = remember(context) { MoviesDir.root(context).absolutePath }
    val userFolders = remember(folders, rootPath) {
        folders.filter {
            it.path != rootPath && MoviesDir.isDirectChildOf(rootPath, it.path)
        }.sortedBy { it.displayName.lowercase() }
    }
    var saveTarget by remember(initialSaveTarget) { mutableStateOf(initialSaveTarget) }
    var folderMenuExpanded by remember { mutableStateOf(false) }
    val selected = remember(candidates) {
        mutableStateMapOf<String, Boolean>().apply {
            candidates.forEach { put(it.file.absolutePath, true) }
        }
    }

    LaunchedEffect(showUnlisted) {
        if (!showUnlisted && saveTarget == DownloadSaveTarget.Unlisted) {
            saveTarget = DownloadSaveTarget.Main
        }
    }

    val selectedCount = candidates.count { selected[it.file.absolutePath] == true }

    AlertDialog(
        onDismissRequest = { if (!importing) onDismiss() },
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (candidates.isEmpty()) {
                    Text(
                        stringResource(R.string.settings_import_recent_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(candidates, key = { it.file.absolutePath }) { candidate ->
                            val path = candidate.file.absolutePath
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = selected[path] == true,
                                    onCheckedChange = { checked ->
                                        selected[path] = checked
                                    },
                                    enabled = !importing,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        candidate.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        formatImportFileMeta(candidate.sizeBytes, candidate.isAudio),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SaveTargetDropdown(
                        saveTarget = saveTarget,
                        userFolders = userFolders,
                        expanded = folderMenuExpanded,
                        onExpandedChange = { folderMenuExpanded = it },
                        onSaveTargetSelected = {
                            saveTarget = it
                            folderMenuExpanded = false
                        },
                        showUnlisted = showUnlisted,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = candidates.filter { selected[it.file.absolutePath] == true }
                    onConfirm(picked, saveTarget)
                },
                enabled = !importing && selectedCount > 0,
            ) {
                if (importing) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(18.dp).width(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (candidates.size == 1) {
                        stringResource(R.string.settings_import_shared_confirm)
                    } else {
                        stringResource(R.string.settings_import_recent_confirm, selectedCount)
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !importing) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun formatImportFileMeta(sizeBytes: Long, isAudio: Boolean): String {
    val kind = if (isAudio) {
        stringResource(R.string.settings_import_kind_audio)
    } else {
        stringResource(R.string.settings_import_kind_video)
    }
    val mb = sizeBytes / (1024f * 1024f)
    val sizeLabel = if (mb >= 0.1f) {
        "${mb.roundToInt()} MB"
    } else {
        "${(sizeBytes / 1024f).roundToInt()} KB"
    }
    return "$kind · $sizeLabel"
}
