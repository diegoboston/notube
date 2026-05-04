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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.Video

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    videos: List<Video>,
    isInitialising: Boolean,
    onPlay: (Video) -> Unit,
    onDelete: (Video) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringTitle()) })
        }
    ) { padding ->
        when {
            videos.isEmpty() -> EmptyState(padding, isInitialising)
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(videos, key = { it.id }) { v ->
                    VideoRow(video = v, onPlay = onPlay, onDelete = onDelete)
                }
            }
        }
    }
}

@Composable
private fun stringTitle(): String =
    androidx.compose.ui.res.stringResource(R.string.app_name)

@Composable
private fun EmptyState(padding: PaddingValues, isInitialising: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize().padding(padding).padding(32.dp),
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
                text = androidx.compose.ui.res.stringResource(R.string.empty_title),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(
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
private fun VideoRow(video: Video, onPlay: (Video) -> Unit, onDelete: (Video) -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onPlay(video) },
        colors = CardDefaults.elevatedCardColors(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 120.dp, height = 68.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!video.thumbnailPath.isNullOrBlank()) {
                    AsyncImage(
                        model = video.thumbnailPath,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Filled.MovieCreation, contentDescription = null)
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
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
                    text = formatMeta(video),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = { onPlay(video) }) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete")
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(androidx.compose.ui.res.stringResource(R.string.delete_confirm_title)) },
            text = { Text(video.title) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(video)
                }) { Text(androidx.compose.ui.res.stringResource(R.string.delete_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(androidx.compose.ui.res.stringResource(R.string.cancel))
                }
            }
        )
    }
}

private fun formatMeta(video: Video): String {
    val mins = video.durationSec / 60
    val secs = video.durationSec % 60
    val mb = video.sizeBytes / (1024.0 * 1024.0)
    val duration = if (video.durationSec > 0) "%d:%02d".format(mins, secs) else "--:--"
    return "$duration  ·  %.1f MB".format(mb)
}
