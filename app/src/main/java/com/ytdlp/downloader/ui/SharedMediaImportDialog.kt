package com.ytdlp.downloader.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedMediaImportDialog(
    displayName: String,
    folders: List<LibraryFolder>,
    showUnlisted: Boolean,
    importing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (DownloadSaveTarget) -> Unit,
) {
    val context = LocalContext.current
    val rootPath = remember(context) { MoviesDir.root(context).absolutePath }
    val userFolders = remember(folders, rootPath) {
        folders.filter {
            it.path != rootPath && MoviesDir.isDirectChildOf(rootPath, it.path)
        }.sortedBy { it.displayName.lowercase() }
    }
    var saveTarget by remember { mutableStateOf<DownloadSaveTarget>(DownloadSaveTarget.Main) }
    var folderMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(showUnlisted) {
        if (!showUnlisted && saveTarget == DownloadSaveTarget.Unlisted) {
            saveTarget = DownloadSaveTarget.Main
        }
    }

    AlertDialog(
        onDismissRequest = { if (!importing) onDismiss() },
        title = { Text(stringResource(R.string.settings_import_shared_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.settings_import_shared_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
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
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(saveTarget) },
                enabled = !importing,
            ) {
                if (importing) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(18.dp).width(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(stringResource(R.string.settings_import_shared_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !importing) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
