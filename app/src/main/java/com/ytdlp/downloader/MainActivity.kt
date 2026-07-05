package com.ytdlp.downloader

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LocalMediaImport
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.ui.AppUpdateInProgressBanner
import com.ytdlp.downloader.ui.AppUpdateUiState
import com.ytdlp.downloader.ui.DownloadQualityDialog
import com.ytdlp.downloader.ui.SharedMediaImportDialog
import com.ytdlp.downloader.ui.VideoViewModel
import com.ytdlp.downloader.util.AppUpdate
import com.ytdlp.downloader.util.StartupCleanup
import com.ytdlp.downloader.util.StartupCleanupResult
import com.ytdlp.downloader.ui.screens.HistoryScreen
import com.ytdlp.downloader.ui.screens.LogsScreen
import com.ytdlp.downloader.ui.screens.PlayerScreen
import com.ytdlp.downloader.ui.screens.SettingsScreen
import com.ytdlp.downloader.ui.theme.NoTubeTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {

    private val viewModel: VideoViewModel by viewModels()
    private val initFlow = MutableStateFlow(true)

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* result intentionally ignored — non-fatal */ }

    private var pendingApkInstall: File? = null

    private val installPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        pendingApkInstall?.let { apk ->
            if (packageManager.canRequestPackageInstalls()) {
                AppUpdate.launchInstaller(this, apk)
            } else {
                Toast.makeText(this, R.string.update_app_needs_permission, Toast.LENGTH_LONG).show()
            }
            pendingApkInstall = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureNotificationPermission()
        ensureStoragePermission()
        // Pick up any state manifest that was unreadable when App.onCreate
        // ran (most often: the user only just granted storage permission).
        (application as App).retryRestore()
        // Warm up the long-lived MediaController so the history "now playing"
        // border + the top-bar play/stop button reflect playback state from
        // the very first frame, not just after the player screen has built
        // its own controller.
        (application as App).playback.bind()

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

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.onAppBackgrounded()
        }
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
        // Configuration changes (rotation, dark mode, ...), backgrounding the
        // app and re-resuming, even just navigating between Compose screens
        // can all cause `getIntent()` to be re-read. Without this guard the
        // same SEND intent would re-fire `DownloadService.start` and queue
        // duplicate downloads of the same URL. We mark the intent
        // "consumed" the first time we look at it so repeat reads no-op.
        if (intent.getBooleanExtra(EXTRA_SHARE_HANDLED, false)) return

        when (intent.action) {
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (streamUri != null) {
                    intent.putExtra(EXTRA_SHARE_HANDLED, true)
                    val name = LocalMediaImport.resolveDisplayName(this, streamUri)
                    val mime = intent.type
                    val ext = LocalMediaImport.extensionForName(name, mime)
                    if (ext == null || !LocalMediaImport.isSupportedExtension(ext)) {
                        Toast.makeText(this, R.string.toast_unrecognized_share, Toast.LENGTH_SHORT).show()
                        return
                    }
                    viewModel.queueSharedMediaImport(streamUri, name, mime)
                    return
                }
                val url = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
                intent.putExtra(EXTRA_SHARE_HANDLED, true)
                val cleaned = url.lines().firstOrNull { it.startsWith("http") }?.trim()
                    ?: url.trim()
                if (!cleaned.startsWith("http")) {
                    Toast.makeText(this, R.string.toast_unrecognized_share, Toast.LENGTH_SHORT).show()
                    return
                }
                viewModel.queueShareDownload(cleaned)
            }
            Intent.ACTION_VIEW -> {
                val url = intent.dataString ?: return
                intent.putExtra(EXTRA_SHARE_HANDLED, true)
                val cleaned = url.lines().firstOrNull { it.startsWith("http") }?.trim()
                    ?: url.trim()
                if (!cleaned.startsWith("http")) {
                    Toast.makeText(this, R.string.toast_unrecognized_share, Toast.LENGTH_SHORT).show()
                    return
                }
                viewModel.queueShareDownload(cleaned)
            }
            else -> Unit
        }
    }

    companion object {
        private const val EXTRA_SHARE_HANDLED = "com.ytdlp.downloader.share_handled"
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

    private fun installAppUpdate(apk: File) {
        when (AppUpdate.launchInstaller(this, apk)) {
            AppUpdate.InstallResult.Launched -> Unit
            AppUpdate.InstallResult.NeedsPermission -> {
                pendingApkInstall = apk
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName"),
                )
                installPermissionLauncher.launch(intent)
            }
        }
    }

    @Composable
    private fun AppNavigation(vm: VideoViewModel) {
        val nav = rememberNavController()
        val videos by vm.videos.collectAsStateWithLifecycle()
        val displayVideos by vm.displayVideos.collectAsStateWithLifecycle()
        val folders by vm.folders.collectAsStateWithLifecycle()
        val displayFolders by vm.displayFolders.collectAsStateWithLifecycle()
        val showPrivateOnly by vm.showPrivateOnly.collectAsStateWithLifecycle()
        val unlistedEnabled by vm.unlistedEnabled.collectAsStateWithLifecycle()
        val activeDownloads by vm.activeDownloads.collectAsStateWithLifecycle()
        val ytDlpVersion by vm.ytDlpVersion.collectAsStateWithLifecycle()
        val storage by vm.storage.collectAsStateWithLifecycle()
        val cacheSize by vm.cacheSizeBytes.collectAsStateWithLifecycle()
        val maxVideoHeightPx by vm.maxVideoHeightPx.collectAsStateWithLifecycle()
        val showBulkSongCollapse by vm.showBulkSongCollapse.collectAsStateWithLifecycle()
        val showShuffle by vm.showShuffle.collectAsStateWithLifecycle()
        val skipDurationSecAt1x by vm.skipDurationSecAt1x.collectAsStateWithLifecycle()
        val oversizedVideos by vm.oversizedVideos.collectAsStateWithLifecycle()
        val pendingDownload by vm.pendingDownload.collectAsStateWithLifecycle()
        val pendingSharedImport by vm.pendingSharedImport.collectAsStateWithLifecycle()
        val nowPlayingId by vm.nowPlayingId.collectAsStateWithLifecycle()
        val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
        val hasNext by vm.hasNext.collectAsStateWithLifecycle()
        val hasPrevious by vm.hasPrevious.collectAsStateWithLifecycle()
        val lastOpenedVideoId by vm.lastOpenedVideoId.collectAsStateWithLifecycle()
        val restoredCount by (application as App).restoredCount.collectAsStateWithLifecycle()
        val startupCleanup by (application as App).startupCleanup.collectAsStateWithLifecycle()
        val initialising by initFlow.collectAsState()
        val appUpdateState by vm.appUpdateState.collectAsStateWithLifecycle()
        val updateSnackbarHostState = remember { SnackbarHostState() }
        var playerFullscreen by remember { mutableStateOf(false) }
        var playerVideoAspectRatio by remember { mutableStateOf(16f / 9f) }
        val playbackHub = remember { (application as App).playback }
        fun leavePlayerRoute() {
            playerFullscreen = false
            playerVideoAspectRatio = 16f / 9f
            playbackHub.suppressAutoplayNavigation()
            nav.popBackStack(route = "history", inclusive = false, saveState = false)
        }
        val activityView = LocalView.current
        val darkTheme = isSystemInDarkTheme()
        LaunchedEffect(playerFullscreen, playerVideoAspectRatio, darkTheme) {
            requestedOrientation = if (playerFullscreen) {
                if (playerVideoAspectRatio < 1f) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            val insetsController = WindowCompat.getInsetsController(window, activityView)
            if (playerFullscreen) {
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }

        LaunchedEffect(Unit) {
            vm.runResolutionBackfillIfNeeded { message ->
                updateSnackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Long,
                )
            }
        }

        LaunchedEffect(Unit) {
            vm.leavePrivateOnBackground.collect {
                leavePlayerRoute()
            }
        }

        LaunchedEffect(Unit) {
            val versionName = suspendCancellableCoroutine<String?> { cont ->
                vm.checkLaunchUpdateAvailable { cont.resume(it) }
            } ?: return@LaunchedEffect
            val result = updateSnackbarHostState.showSnackbar(
                message = getString(R.string.update_app_snackbar_prompt, versionName),
                actionLabel = getString(R.string.update_app_snackbar_action),
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                vm.startAppUpdateDownload()
            }
        }

        val terminalAppUpdate = when (val state = appUpdateState) {
            is AppUpdateUiState.UpToDate,
            is AppUpdateUiState.ReadyToInstall,
            is AppUpdateUiState.Failed -> state
            else -> null
        }
        LaunchedEffect(terminalAppUpdate) {
            when (val state = terminalAppUpdate ?: return@LaunchedEffect) {
                is AppUpdateUiState.UpToDate -> updateSnackbarHostState.showSnackbar(
                    getString(R.string.update_app_up_to_date, state.versionName),
                )
                is AppUpdateUiState.ReadyToInstall -> {
                    updateSnackbarHostState.showSnackbar(
                        getString(R.string.update_app_ready, state.versionName),
                    )
                    installAppUpdate(state.apk)
                }
                is AppUpdateUiState.Failed -> updateSnackbarHostState.showSnackbar(
                    getString(R.string.update_app_failed, state.message),
                )
                else -> Unit
            }
            vm.clearAppUpdateState()
        }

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

        var lastCleanupToast by remember { mutableStateOf<StartupCleanupResult?>(null) }
        LaunchedEffect(startupCleanup) {
            val result = startupCleanup ?: return@LaunchedEffect
            if (result == lastCleanupToast) return@LaunchedEffect
            lastCleanupToast = result
            Toast.makeText(
                this@MainActivity,
                StartupCleanup.formatToast(this@MainActivity, result),
                Toast.LENGTH_LONG,
            ).show()
        }

        pendingDownload?.let { pending ->
            val rootPath = remember { MoviesDir.root(this@MainActivity).absolutePath }
            val initialSaveTarget = remember(pending.retryRowId, videos) {
                pending.retryRowId?.let { id ->
                    videos.firstOrNull { it.id == id }?.let { DownloadSaveTarget.fromVideo(this@MainActivity, it) }
                } ?: DownloadSaveTarget.Main
            }
            DownloadQualityDialog(
                url = pending.url,
                folders = folders,
                initialSaveTarget = initialSaveTarget,
                showUnlisted = unlistedEnabled,
                onConfirm = { quality, saveTarget -> vm.confirmPendingDownload(quality, saveTarget) },
                onDismiss = { vm.dismissPendingDownload() },
            )
        }

        var sharedImporting by remember { mutableStateOf(false) }
        pendingSharedImport?.let { pending ->
            SharedMediaImportDialog(
                displayName = pending.displayName,
                folders = folders,
                showUnlisted = unlistedEnabled,
                importing = sharedImporting,
                onDismiss = { vm.dismissSharedImport() },
                onConfirm = { saveTarget ->
                    if (sharedImporting) return@SharedMediaImportDialog
                    sharedImporting = true
                    vm.confirmSharedImport(saveTarget) { result ->
                        sharedImporting = false
                        result.fold(
                            onSuccess = {
                                Toast.makeText(
                                    this@MainActivity,
                                    getString(R.string.settings_import_shared_done, it.displayTitle),
                                    Toast.LENGTH_LONG,
                                ).show()
                            },
                            onFailure = { err ->
                                Toast.makeText(
                                    this@MainActivity,
                                    getString(
                                        R.string.settings_import_recent_failed,
                                        err.message ?: "import failed",
                                    ),
                                    Toast.LENGTH_LONG,
                                ).show()
                            },
                        )
                    }
                },
            )
        }

        var selectedVideoId by remember { mutableStateOf<Long?>(null) }
        val selectedVideo = remember(selectedVideoId, videos) {
            selectedVideoId?.let { id -> videos.firstOrNull { it.id == id } }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                AppUpdateInProgressBanner(
                    state = appUpdateState,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                NavHost(
                    navController = nav,
                    startDestination = "history",
                    modifier = Modifier.fillMaxSize(),
                ) {
            composable("history") {
                // Pick the video the top-bar play/stop button operates on:
                // priority is "currently loaded" → "last opened this session"
                // → "first item in the history list". The button is hidden
                // when none of those exist.
                val resumeTarget = remember(nowPlayingId, lastOpenedVideoId, displayVideos) {
                    val targetId = nowPlayingId ?: lastOpenedVideoId ?: displayVideos
                        .firstOrNull { it.downloadStatus == com.ytdlp.downloader.data.DownloadStatus.COMPLETE }
                        ?.id
                    targetId?.let { id -> displayVideos.firstOrNull { it.id == id } }
                }
                HistoryScreen(
                    videos = displayVideos,
                    folders = displayFolders,
                    libraryFolders = folders,
                    showPrivateOnly = showPrivateOnly,
                    unlistedEnabled = unlistedEnabled,
                    showBulkSongCollapse = showBulkSongCollapse,
                    showShuffle = showShuffle,
                    isInitialising = initialising,
                    activeDownloads = activeDownloads,
                    storage = storage,
                    nowPlayingId = nowPlayingId,
                    isPlaying = isPlaying,
                    hasNext = hasNext,
                    hasPrevious = hasPrevious,
                    resumeTarget = resumeTarget,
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
                    onEdit = { v, title, base, target -> vm.editVideo(v, title, base, target) },
                    onSetCollapsed = { v, collapsed -> vm.setCollapsed(v, collapsed) },
                    onApplyHistoryLayout = { keys -> vm.applyHistoryLayout(keys, showPrivateOnly) },
                    onApplyOrdering = { ids -> vm.applyOrdering(ids) },
                    onApplyFolderOrder = { keys -> vm.applyHistoryFolderOrder(keys, showPrivateOnly) },
                    onCreateFolder = { name -> vm.createFolder(name, underPrivate = showPrivateOnly) },
                    onRenameFolder = { f, name -> vm.renameFolder(f, name) },
                    onDeleteFolder = { vm.deleteFolder(it) },
                    onSetFolderCollapsed = { f, collapsed -> vm.setFolderCollapsed(f, collapsed) },
                    onSetCollapsedInFolder = { path, collapsed ->
                        vm.setCollapsedInFolder(path, collapsed, showPrivateOnly)
                    },
                    onSetFolderAccentColor = { f, color -> vm.setFolderAccentColor(f, color) },
                    onTogglePrivateViewMode = {
                        leavePlayerRoute()
                        vm.togglePrivateViewMode()
                    },
                    onUnlockUnlisted = { vm.unlockUnlisted() },
                    onTogglePlayback = {
                        // If the service has a loaded item, just toggle it
                        // in-place; otherwise navigate into the player so it
                        // can build the MediaItem and start playback.
                        if (nowPlayingId != null) {
                            vm.togglePlayPause()
                        } else {
                            resumeTarget?.let { v ->
                                selectedVideoId = v.id
                                nav.navigate("player/${v.id}")
                            }
                        }
                    },
                    onSkipPrevious = { vm.skipToPrevious() },
                    onSkipNext = { vm.skipToNext() },
                    onOpenSettings = { nav.navigate("settings") },
                )
            }
            composable("player/{id}") { entry ->
                val id = entry.arguments?.getString("id")?.toLongOrNull()
                LaunchedEffect(id) { selectedVideoId = id }
                // Keep the player route aligned with the session controller when
                // prev/next or notification skip lands on a new track before
                // autoplayEvents navigation updates the back-stack entry args.
                LaunchedEffect(nowPlayingId, id) {
                    val playing = nowPlayingId ?: return@LaunchedEffect
                    if (id == null || playing == id) return@LaunchedEffect
                    selectedVideoId = playing
                    nav.navigate("player/$playing") {
                        popUpTo("history") { inclusive = false }
                    }
                }
                // Route id is authoritative — selectedVideoId can lag one frame
                // behind navigation and briefly resolve to the previous track.
                val v = remember(id, videos) {
                    id?.let { vid -> videos.firstOrNull { it.id == vid } }
                }
                // Follow autoplay: when the playback hub silently advances
                // to the next video in manual order, swap the player route
                // so the title, seek bar, and resume-position machinery
                // track the new track instead of ghosting the previous one.
                // We pop back to "history" first so each autoplay step
                // doesn't pile a new entry onto the back stack — pressing
                // back from the 5th autoplayed video should land on the
                // history list, not on video #4.
                LaunchedEffect(id) {
                    val routeId = id ?: return@LaunchedEffect
                    val hub = (application as App).playback
                    hub.enableAutoplayNavigation()
                    try {
                        hub.autoplayEvents.collect { newId ->
                            if (newId == routeId) return@collect
                            // Android Auto can jump to any browsable title in the
                            // chosen folder (manual order), not just in-app neighbors.
                            if (hub.isAndroidAutoConnected()) {
                                selectedVideoId = newId
                                nav.navigate("player/$newId") {
                                    popUpTo("history") { inclusive = false }
                                    launchSingleTop = true
                                }
                                return@collect
                            }
                            // Ignore buffered skip/autoplay events that are not the
                            // sequential next or previous track for this screen.
                            val expectedNext = hub.nextOf(routeId)?.id
                            val expectedPrev = hub.previousOf(routeId)?.id
                            if (newId != expectedNext && newId != expectedPrev) return@collect
                            selectedVideoId = newId
                            nav.navigate("player/$newId") {
                                popUpTo("history") { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    } finally {
                        hub.suppressAutoplayNavigation()
                    }
                }
                if (v != null) {
                    LaunchedEffect(id, playerFullscreen) {
                        if (!playerFullscreen || id == null) return@LaunchedEffect
                        val insetsController =
                            WindowCompat.getInsetsController(window, activityView)
                        insetsController.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        insetsController.hide(WindowInsetsCompat.Type.systemBars())
                    }
                    val userPlaybackMode by vm.playbackViewMode.collectAsStateWithLifecycle()
                    val playbackMode = userPlaybackMode ?: vm.effectivePlaybackMode(v)
                    val bookmarks by vm.observeBookmarks(v.id).collectAsStateWithLifecycle(emptyList())
                    PlayerScreen(
                        video = v,
                        skipDurationSecAt1x = skipDurationSecAt1x,
                        hasPrevious = hasPrevious,
                        hasNext = hasNext,
                        isFullscreen = playerFullscreen,
                        onFullscreenChange = { playerFullscreen = it },
                        onVideoAspectRatioChange = { playerVideoAspectRatio = it },
                        playbackMode = playbackMode,
                        onPlaybackModeChange = { vm.setPlaybackViewMode(it) },
                        onBack = { leavePlayerRoute() },
                        onSkipPrevious = { vm.skipToPrevious() },
                        onSkipNext = { vm.skipToNext() },
                        onEdit = { video, title, base, target ->
                            vm.editVideo(video, title, base, target)
                        },
                        libraryFolders = folders,
                        unlistedEnabled = unlistedEnabled,
                        onDelete = { deleted ->
                            // Pop first so the player composable leaves
                            // the back stack before its row vanishes from
                            // under it; otherwise the `selectedVideo`
                            // lookup goes null mid-recomposition and the
                            // screen briefly renders a blank state before
                            // the navigation transition runs.
                            leavePlayerRoute()
                            vm.delete(deleted)
                        },
                        onPositionChanged = { vid, pos -> vm.saveLastPosition(vid, pos) },
                        onMarkOpened = { vm.markVideoOpened(it) },
                        onDurationDiscovered = { id, durationMs ->
                            vm.persistDiscoveredDuration(id, durationMs)
                        },
                        // Hand the player a resolver that prefers the
                        // hub's in-memory cache (which the previous
                        // PlayerScreen instance updated on every poll
                        // and on dispose). That's what makes "back out
                        // of a half-watched video, immediately tap it
                        // again from the history list" reliably resume
                        // — the throttled Room write hasn't necessarily
                        // committed by the time the new screen reads
                        // the row.
                        resolveResumePositionMs = { video ->
                            vm.resolveResumePosition(video)
                        },
                        onRememberPosition = { id, pos ->
                            vm.rememberPlaybackPosition(id, pos)
                        },
                        transposeSemitones = v.transposeSemitones,
                        onTransposeChange = { semitones ->
                            vm.setTransposeSemitones(v.id, semitones)
                        },
                        onUpdateThumbnail = { video, frame ->
                            vm.updateThumbnail(video, frame)
                        },
                        bookmarks = bookmarks,
                        onAddBookmark = { positionMs ->
                            vm.addBookmark(v.id, positionMs)
                        },
                        onUpdateBookmarkLabel = { bookmark, label ->
                            vm.updateBookmarkLabel(bookmark, label)
                        },
                        onDeleteBookmark = { bookmark ->
                            vm.deleteBookmark(bookmark)
                        },
                    )
                } else {
                    LaunchedEffect(id) {
                        leavePlayerRoute()
                    }
                }
            }
            composable("logs/{id}") { entry ->
                val id = entry.arguments?.getString("id")?.toLongOrNull()
                LaunchedEffect(id) { selectedVideoId = id }
                val v = remember(id, videos) {
                    id?.let { vid -> videos.firstOrNull { it.id == vid } }
                }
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
                    maxVideoHeightPx = maxVideoHeightPx,
                    skipDurationSecAt1x = skipDurationSecAt1x,
                    showBulkSongCollapse = showBulkSongCollapse,
                    showShuffle = showShuffle,
                    unlistedEnabled = unlistedEnabled,
                    oversizedVideos = oversizedVideos,
                    ytDlpVersion = ytDlpVersion,
                    appUpdateState = appUpdateState,
                    onCacheSizeChanged = { vm.setCacheSize(it) },
                    onMaxVideoHeightChanged = { vm.setMaxVideoHeightPx(it) },
                    onSkipDurationSecAt1xChanged = { vm.setSkipDurationSecAt1x(it) },
                    onShowBulkSongCollapseChanged = { vm.setShowBulkSongCollapse(it) },
                    onShowShuffleChanged = { vm.setShowShuffle(it) },
                    onUnlistedEnabledChanged = { vm.setUnlistedEnabled(it) },
                    onUpdateYoutubeDL = { cb -> vm.forceUpdateYoutubeDL(cb) },
                    onStartAppUpdate = { vm.startAppUpdateDownload() },
                    onLoadTitleCleanupPreview = { cb -> vm.loadTitleCleanupPreview(cb) },
                    onApplyTitleCleanup = { changes, cb -> vm.applyTitleCleanup(changes, cb) },
                    folders = folders,
                    onLoadRecentDownloads = { cb -> vm.loadRecentDownloads(cb) },
                    onImportRecentDownloads = { candidates, target, cb ->
                        vm.importRecentDownloads(candidates, target, cb)
                    },
                    onBack = { nav.popBackStack() },
                )
            }
            }
            }
            SnackbarHost(
                hostState = updateSnackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
