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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.VideoQuality

@Composable
fun DownloadQualityDialog(
    url: String,
    onConfirm: (VideoQuality, unlisted: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember { mutableStateOf(VideoQuality.BEST) }
    var unlisted by remember { mutableStateOf(false) }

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
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = unlisted,
                            role = Role.Checkbox,
                            onClick = { unlisted = !unlisted },
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = unlisted,
                        onCheckedChange = { unlisted = it },
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.download_quality_unlisted),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            stringResource(R.string.download_quality_unlisted_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected, unlisted) }) {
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
