package com.ytdlp.downloader.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ytdlp.downloader.data.SettingsRepository
import com.ytdlp.downloader.data.StorageStats
import com.ytdlp.downloader.ui.StorageState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    storage: StorageState,
    cacheSizeBytes: Long,
    onCacheSizeChanged: (Long) -> Unit,
    onBack: () -> Unit,
) {
    // Map cache size to a 0..1 slider position on a logarithmic curve so the
    // user can easily pick anything from 256 MB up to ~200 GB without a
    // mile-long slider for the bottom of the range.
    var sliderPos by remember(cacheSizeBytes) {
        mutableFloatStateOf(bytesToSlider(cacheSizeBytes))
    }
    val previewBytes = sliderToBytes(sliderPos)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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
    return when {
        gb >= 10 -> ((gb / 5).roundToInt() * 5L) * 1024L * 1024L * 1024L
        gb >= 1 -> ((gb * 2).roundToInt() / 2.0 * 1024.0 * 1024.0 * 1024.0).toLong()
        else -> {
            val mb = bytes / (1024.0 * 1024.0)
            val step = 256.0
            ((mb / step).roundToInt().coerceAtLeast(1) * step * 1024 * 1024).toLong()
        }
    }
}
