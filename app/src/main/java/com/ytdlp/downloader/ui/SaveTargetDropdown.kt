package com.ytdlp.downloader.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir

/** Whether save-target pickers may offer Unlisted / private-library destinations. */
fun showUnlistedSaveTarget(unlistedLibraryEnabled: Boolean, grandparentMode: Boolean): Boolean =
    unlistedLibraryEnabled && !grandparentMode

/** Reset unlisted/private targets when [showUnlisted] is false. */
fun coercePublicSaveTarget(
    saveTarget: DownloadSaveTarget,
    rootPath: String,
    showUnlisted: Boolean,
): DownloadSaveTarget {
    if (showUnlisted) return saveTarget
    return when {
        saveTarget == DownloadSaveTarget.Unlisted -> DownloadSaveTarget.Main
        saveTarget is DownloadSaveTarget.Folder &&
            MoviesDir.isPrivatePath(rootPath, saveTarget.path) -> DownloadSaveTarget.Main
        else -> saveTarget
    }
}

/** Public folders for save/move targets — the private root is offered as Unlisted instead. */
fun publicSaveTargetFolders(folders: List<LibraryFolder>, rootPath: String): List<LibraryFolder> =
    folders.filter {
        it.path != rootPath &&
            MoviesDir.isDirectChildOf(rootPath, it.path) &&
            it.path != MoviesDir.privateDirPath(rootPath)
    }.sortedBy { it.displayName.lowercase() }

/** Private subfolders for save/move targets when browsing the unlisted library. */
fun privateSaveTargetFolders(folders: List<LibraryFolder>, rootPath: String): List<LibraryFolder> {
    val privatePath = MoviesDir.privateDirPath(rootPath)
    return folders.filter {
        it.path != privatePath && MoviesDir.isDirectChildOf(privatePath, it.path)
    }.sortedBy { it.displayName.lowercase() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveTargetDropdown(
    saveTarget: DownloadSaveTarget,
    userFolders: List<LibraryFolder>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSaveTargetSelected: (DownloadSaveTarget) -> Unit,
    showUnlisted: Boolean = true,
    @StringRes labelRes: Int = R.string.download_save_to_label,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val label = saveTargetLabel(saveTarget, userFolders)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = label,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(labelRes)) },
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
            if (showUnlisted) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.download_quality_unlisted)) },
                    onClick = { onSaveTargetSelected(DownloadSaveTarget.Unlisted) },
                )
            }
        }
    }
}

@Composable
fun saveTargetLabel(
    saveTarget: DownloadSaveTarget,
    userFolders: List<LibraryFolder>,
): String {
    val context = LocalContext.current
    val privatePath = MoviesDir.privateDirPath(MoviesDir.root(context).absolutePath)
    return when (saveTarget) {
        DownloadSaveTarget.Main -> stringResource(R.string.folder_root_name)
        DownloadSaveTarget.Unlisted -> stringResource(R.string.download_quality_unlisted)
        is DownloadSaveTarget.Folder -> when {
            saveTarget.path == privatePath ->
                stringResource(R.string.download_quality_unlisted)
            else -> userFolders
                .firstOrNull { it.path == saveTarget.path }
                ?.displayName
                ?: saveTarget.path.substringAfterLast('/')
        }
    }
}
