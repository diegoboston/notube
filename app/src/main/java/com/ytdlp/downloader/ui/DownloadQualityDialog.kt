package com.ytdlp.downloader.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.VideoQuality
import com.ytdlp.downloader.ui.isRootFolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadQualityDialog(
    url: String,
    folders: List<LibraryFolder>,
    initialSaveTarget: DownloadSaveTarget = DownloadSaveTarget.Main,
    onConfirm: (VideoQuality, DownloadSaveTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember { mutableStateOf(VideoQuality.BEST) }
    var saveTarget by remember(initialSaveTarget) { mutableStateOf(initialSaveTarget) }
    var folderMenuExpanded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val rootPath = remember(context) { MoviesDir.root(context).absolutePath }
    val userFolders = remember(folders, rootPath) {
        folders.filter { !isRootFolder(it.path, rootPath) }
            .sortedBy { it.displayName.lowercase() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.download_quality_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.download_quality_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                QualityPicker(
                    current = selected,
                    onSelected = { selected = it },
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
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected, saveTarget) }) {
                Text(stringResource(R.string.download_quality_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaveTargetDropdown(
    saveTarget: DownloadSaveTarget,
    userFolders: List<LibraryFolder>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSaveTargetSelected: (DownloadSaveTarget) -> Unit,
) {
    val label = saveTargetLabel(saveTarget, userFolders)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = label,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.download_save_to_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.folder_root_name)) },
                onClick = { onSaveTargetSelected(DownloadSaveTarget.Main) },
            )
            userFolders.forEach { folder ->
                DropdownMenuItem(
                    text = { Text(folder.displayName) },
                    onClick = { onSaveTargetSelected(DownloadSaveTarget.Folder(folder.path)) },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.download_quality_unlisted)) },
                onClick = { onSaveTargetSelected(DownloadSaveTarget.Unlisted) },
            )
        }
    }
}

@Composable
private fun saveTargetLabel(
    saveTarget: DownloadSaveTarget,
    userFolders: List<LibraryFolder>,
): String = when (saveTarget) {
    DownloadSaveTarget.Main -> stringResource(R.string.folder_root_name)
    DownloadSaveTarget.Unlisted -> stringResource(R.string.download_quality_unlisted)
    is DownloadSaveTarget.Folder -> userFolders
        .firstOrNull { it.path == saveTarget.path }
        ?.displayName
        ?: saveTarget.path.substringAfterLast('/')
}

@Composable
private fun QualityPicker(
    current: VideoQuality,
    onSelected: (VideoQuality) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
    ) {
        QualityOption(
            quality = VideoQuality.BEST,
            current = current,
            title = stringResource(R.string.download_quality_best),
            subtitle = stringResource(R.string.download_quality_best_hint),
            onSelected = onSelected,
        )
        QualityOption(
            quality = VideoQuality.LOWEST,
            current = current,
            title = stringResource(R.string.download_quality_space_saver),
            subtitle = stringResource(R.string.download_quality_space_saver_hint),
            onSelected = onSelected,
        )
        QualityOption(
            quality = VideoQuality.AUDIO_ONLY,
            current = current,
            title = stringResource(R.string.download_quality_audio_only),
            subtitle = stringResource(R.string.download_quality_audio_only_hint),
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
    val isSelected = quality == current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = { onSelected(quality) },
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null)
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
