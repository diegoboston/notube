package com.ytdlp.downloader.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ytdlp.downloader.R

/** Standard [TopAppBar] back chevron used across secondary screens. */
@Composable
fun TopAppBarBackNavigation(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(
            Icons.Filled.ArrowBack,
            contentDescription = stringResource(R.string.back),
        )
    }
}
