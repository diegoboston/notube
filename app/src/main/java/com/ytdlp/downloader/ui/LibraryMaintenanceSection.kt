package com.ytdlp.downloader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ytdlp.downloader.R

@Composable
fun LibraryMaintenanceSection(
    cleanupScanning: Boolean,
    cleanupApplying: Boolean,
    importScanning: Boolean,
    importApplying: Boolean,
    onPreviewCleanup: () -> Unit,
    onImportRecentDownloads: () -> Unit,
) {
    Text(
        stringResource(R.string.settings_library_maintenance_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MaintenanceButton(
            label = stringResource(R.string.settings_cleanup_titles_scan),
            loadingLabel = stringResource(R.string.settings_cleanup_titles_scanning),
            loading = cleanupScanning,
            enabled = !cleanupScanning && !cleanupApplying && !importScanning && !importApplying,
            onClick = onPreviewCleanup,
            modifier = Modifier.weight(1f),
        )
        MaintenanceButton(
            label = stringResource(R.string.settings_import_recent_scan),
            loadingLabel = stringResource(R.string.settings_import_recent_scanning),
            loading = importScanning,
            enabled = !cleanupScanning && !cleanupApplying && !importScanning && !importApplying,
            onClick = onImportRecentDownloads,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.settings_cleanup_titles_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.settings_import_recent_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MaintenanceButton(
    label: String,
    loadingLabel: String,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.height(18.dp).width(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(8.dp))
            Text(loadingLabel)
        } else {
            Text(label)
        }
    }
}
