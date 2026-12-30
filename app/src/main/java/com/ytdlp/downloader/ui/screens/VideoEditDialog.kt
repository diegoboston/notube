package com.ytdlp.downloader.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.ui.SaveTargetDropdown
import com.ytdlp.downloader.ui.privateSaveTargetFolders
import com.ytdlp.downloader.ui.publicSaveTargetFolders
import java.io.File

@Composable
fun VideoEditDialog(
    video: Video,
    libraryFolders: List<LibraryFolder>,
    unlistedEnabled: Boolean,
    privateScope: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (Video, String, String, DownloadSaveTarget) -> Unit,
) {
    val context = LocalContext.current
    val rootPath = remember(context) { MoviesDir.root(context).absolutePath }
    val userFolders = remember(libraryFolders, rootPath, privateScope) {
        if (privateScope) {
            privateSaveTargetFolders(libraryFolders, rootPath)
        } else {
            publicSaveTargetFolders(libraryFolders, rootPath)
        }
    }
    val fileBaseName = remember(video.id, video.filePath) {
        File(video.filePath).nameWithoutExtension
    }
    var titleDraft by remember(video.id, video.title) { mutableStateOf(video.title) }
    var filenameDraft by remember(video.id, video.filePath) {
        mutableStateOf(fileBaseName)
    }
    val initialSaveTarget = remember(video.id, video.filePath) {
        DownloadSaveTarget.fromVideo(context, video)
    }
    var saveTarget by remember(video.id, video.filePath) { mutableStateOf(initialSaveTarget) }
    var folderMenuExpanded by remember { mutableStateOf(false) }
    val fileExt = remember(video.filePath) { File(video.filePath).extension }
    val titleChanged = titleDraft != video.title && titleDraft.trim() != video.title
    val filenameChanged = filenameDraft != fileBaseName && filenameDraft.trim() != fileBaseName
    val locationChanged = saveTarget != initialSaveTarget
    val canSave = (!titleChanged || titleDraft.isNotBlank()) &&
        (!filenameChanged || filenameDraft.isNotBlank()) &&
        (titleChanged || filenameChanged || locationChanged)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    maxLines = 4,
                    label = { Text(stringResource(R.string.rename_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!video.playOnly) OutlinedTextField(
                    value = filenameDraft,
                    onValueChange = { filenameDraft = it },
                    maxLines = 4,
                    label = { Text(stringResource(R.string.rename_filename_label)) },
                    supportingText = if (fileExt.isNotBlank()) {
                        { Text(".$fileExt") }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!video.playOnly) SaveTargetDropdown(
                    saveTarget = saveTarget,
                    userFolders = userFolders,
                    expanded = folderMenuExpanded,
                    onExpandedChange = { folderMenuExpanded = it },
                    onSaveTargetSelected = {
                        saveTarget = it
                        folderMenuExpanded = false
                    },
                    showUnlisted = unlistedEnabled,
                    labelRes = R.string.edit_move_to_label,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    onSave(video, titleDraft, filenameDraft, saveTarget)
                },
            ) { Text(stringResource(R.string.rename_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
