package com.ytdlp.downloader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ytdlp.downloader.service.DownloadService
import com.ytdlp.downloader.ui.VideoViewModel
import com.ytdlp.downloader.ui.screens.HistoryScreen
import com.ytdlp.downloader.ui.screens.LogsScreen
import com.ytdlp.downloader.ui.screens.PlayerScreen
import com.ytdlp.downloader.ui.screens.SettingsScreen
import com.ytdlp.downloader.ui.theme.NoTubeTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val viewModel: VideoViewModel by viewModels()
    private val initFlow = MutableStateFlow(true)

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* result intentionally ignored — non-fatal */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureNotificationPermission()
        ensureStoragePermission()
        // Pick up any state manifest that was unreadable when App.onCreate
        // ran (most often: the user only just granted storage permission).
        (application as App).retryRestore()

        setContent {
            NoTubeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(viewModel)
                }
            }
        }

        // Track init readiness so we can show a hint while binaries unpack.
        lifecycleAwareReadinessFlow()

        handleShareIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        // Storage permission may have just been granted in another window.
        (application as App).retryRestore()
    }

    private fun lifecycleAwareReadinessFlow() {
        // Poll the App's volatile flag every 250 ms while in the foreground.
        // Cheap and avoids us needing a callback API on the App class.
        val app = application as App
        val handler = android.os.Handler(mainLooper)
        val r = object : Runnable {
            override fun run() {
                initFlow.value = !app.ytDlpReady
                if (app.ytDlpReady) return
                handler.postDelayed(this, 250)
            }
        }
        handler.post(r)
    }

    private fun handleShareIntent(intent: Intent?) {
        intent ?: return
        val url = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        } ?: return

        val cleaned = url.lines().firstOrNull { it.startsWith("http") }?.trim()
            ?: url.trim()

        if (!cleaned.startsWith("http")) {
            Toast.makeText(this, R.string.toast_unrecognized_share, Toast.LENGTH_SHORT).show()
            return
        }

        Toast.makeText(this, getString(R.string.toast_queued_for_download, cleaned), Toast.LENGTH_SHORT).show()
        DownloadService.start(this, cleaned)
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun ensureStoragePermission() {
        // Movies/ on API 30+ requires MANAGE_EXTERNAL_STORAGE. On older APIs the
        // legacy WRITE_EXTERNAL_STORAGE in the manifest is sufficient.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            !Environment.isExternalStorageManager()
        ) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + packageName)
                )
                startActivity(intent)
            } catch (_: Throwable) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    @Composable
    private fun AppNavigation(vm: VideoViewModel) {
        val nav = rememberNavController()
        val videos by vm.videos.collectAsStateWithLifecycle()
        val activeDownloads by vm.activeDownloads.collectAsStateWithLifecycle()
        val ytDlpVersion by vm.ytDlpVersion.collectAsStateWithLifecycle()
        val storage by vm.storage.collectAsStateWithLifecycle()
        val cacheSize by vm.cacheSizeBytes.collectAsStateWithLifecycle()
        val videoQuality by vm.videoQuality.collectAsStateWithLifecycle()
        val nowPlayingId by vm.nowPlayingId.collectAsStateWithLifecycle()
        val restoredCount by (application as App).restoredCount.collectAsStateWithLifecycle()
        val initialising by initFlow.collectAsState()

        // Show a one-shot toast the first time we successfully restore.
        var lastShown by remember { mutableStateOf(0) }
        LaunchedEffect(restoredCount) {
            if (restoredCount > 0 && restoredCount != lastShown) {
                lastShown = restoredCount
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.toast_restored, restoredCount),
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        var selectedVideoId by remember { mutableStateOf<Long?>(null) }
        val selectedVideo = remember(selectedVideoId, videos) {
            selectedVideoId?.let { id -> videos.firstOrNull { it.id == id } }
        }

        NavHost(navController = nav, startDestination = "history") {
            composable("history") {
                HistoryScreen(
                    videos = videos,
                    isInitialising = initialising,
                    activeDownloads = activeDownloads,
                    storage = storage,
                    nowPlayingId = nowPlayingId,
                    onPlay = { v ->
                        selectedVideoId = v.id
                        nav.navigate("player/${v.id}")
                    },
                    onDelete = { vm.delete(it) },
                    onCancel = { vm.cancel(it) },
                    onShowLogs = { v ->
                        selectedVideoId = v.id
                        nav.navigate("logs/${v.id}")
                    },
                    onRetry = { v -> vm.retry(v) },
                    onRename = { v, name -> vm.rename(v, name) },
                    onMoveUp = { v -> vm.moveUp(v) },
                    onMoveDown = { v -> vm.moveDown(v) },
                    onOpenSettings = { nav.navigate("settings") },
                )
            }
            composable("player/{id}") { entry ->
                val id = entry.arguments?.getString("id")?.toLongOrNull()
                LaunchedEffect(id) { selectedVideoId = id }
                val v = selectedVideo
                if (v != null) {
                    PlayerScreen(
                        video = v,
                        onBack = { nav.popBackStack() },
                        onPlaybackStarted = { vm.setNowPlaying(it) },
                        onPlaybackEnded = { vm.setNowPlaying(null) },
                        onPositionChanged = { vid, pos -> vm.saveLastPosition(vid, pos) },
                    )
                }
            }
            composable("logs/{id}") { entry ->
                val id = entry.arguments?.getString("id")?.toLongOrNull()
                LaunchedEffect(id) { selectedVideoId = id }
                val v = selectedVideo
                if (v != null) {
                    LogsScreen(
                        video = v,
                        onBack = { nav.popBackStack() },
                        onRetry = { retried ->
                            vm.retry(retried)
                            nav.popBackStack()
                        }
                    )
                }
            }
            composable("settings") {
                SettingsScreen(
                    storage = storage,
                    cacheSizeBytes = cacheSize,
                    videoQuality = videoQuality,
                    ytDlpVersion = ytDlpVersion,
                    onCacheSizeChanged = { vm.setCacheSize(it) },
                    onVideoQualityChanged = { vm.setVideoQuality(it) },
                    onUpdateYoutubeDL = { cb -> vm.forceUpdateYoutubeDL(cb) },
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}
