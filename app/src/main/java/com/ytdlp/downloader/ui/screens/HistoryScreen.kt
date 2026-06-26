package com.ytdlp.downloader.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.ytdlp.downloader.DownloadProgress
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.DownloadStatus
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.StorageStats
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.ui.FolderAccentColors
import com.ytdlp.downloader.ui.SaveTargetDropdown
import com.ytdlp.downloader.ui.buildHistoryRowKeys
import com.ytdlp.downloader.ui.isRootFolder
import com.ytdlp.downloader.ui.folderRowKey
import com.ytdlp.downloader.ui.shuffleFolderBlock
import com.ytdlp.downloader.ui.parseRowKey
import com.ytdlp.downloader.ui.folderBlockRange
import com.ytdlp.downloader.ui.historyRowContinuesFolderBlock
import com.ytdlp.downloader.ui.moveFolderBlock
import com.ytdlp.downloader.ui.topLevelIndices
import com.ytdlp.downloader.ui.videoRowKey
import com.ytdlp.downloader.ui.StorageState
import com.ytdlp.downloader.ui.TopAppBarBackNavigation
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

private val HistoryIndentWidth = 3.dp
private val HistoryRowSpacing = 4.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    videos: List<Video>,
    folders: List<LibraryFolder>,
    libraryFolders: List<LibraryFolder>,
    showPrivateOnly: Boolean,
    unlistedEnabled: Boolean,
    isInitialising: Boolean,
    activeDownloads: Map<Long, DownloadProgress>,
    storage: StorageState,
    nowPlayingId: Long?,
    isPlaying: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    resumeTarget: Video?,
    onPlay: (Video) -> Unit,
    onDelete: (Video) -> Unit,
    onCancel: (Video) -> Unit,
    onShowLogs: (Video) -> Unit,
    onRetry: (Video) -> Unit,
    onEdit: (Video, String, String, DownloadSaveTarget) -> Unit,
    onSetCollapsed: (Video, Boolean) -> Unit,
    onApplyHistoryLayout: (List<String>) -> Unit,
    onApplyOrdering: (List<Long>) -> Unit,
    onApplyFolderOrder: (List<String>) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (LibraryFolder, String) -> Unit,
    onDeleteEmptyFolder: (LibraryFolder) -> Unit,
    onSetFolderCollapsed: (LibraryFolder, Boolean) -> Unit,
    onSetFolderCompact: (LibraryFolder, Boolean) -> Unit,
    onSetFolderAccentColor: (LibraryFolder, Int?) -> Unit,
    onTogglePlayback: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenSettings: () -> Unit,
    onUnlockUnlisted: () -> Unit,
    onTogglePrivateViewMode: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var createFolderOpen by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var lastPrivateMode by remember { mutableStateOf(showPrivateOnly) }
    LaunchedEffect(showPrivateOnly) {
        if (showPrivateOnly != lastPrivateMode) {
            val msg = context.getString(
                if (showPrivateOnly) R.string.snackbar_switching_private
                else R.string.snackbar_switching_main
            )
            snackbarHostState.showSnackbar(msg)
            lastPrivateMode = showPrivateOnly
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (showPrivateOnly) {
                        TopAppBarBackNavigation(onBack = onTogglePrivateViewMode)
                    }
                },
                title = {
                    if (showPrivateOnly) {
                        Text(stringResource(R.string.private_view_title))
                    } else {
                        UnlistedTitleTap(
                            text = stringResource(R.string.app_name),
                            unlistedEnabled = unlistedEnabled,
                            onUnlockUnlisted = onUnlockUnlisted,
                            onTripleTap = onTogglePrivateViewMode,
                        )
                    }
                },
                actions = {
                    if (!showPrivateOnly) {
                        IconButton(onClick = { createFolderOpen = true }) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = stringResource(R.string.folder_new_content_description),
                            )
                        }
                    }
                    if (resumeTarget != null) {
                        // Prev / play-stop / next sit together so the user
                        // can scrub the queue from the history list without
                        // bouncing into the player. Prev + next stay
                        // mounted but disable themselves at the boundaries
                        // of the library to mirror the notification &
                        // Bluetooth surfaces.
                        IconButton(
                            onClick = onSkipPrevious,
                            enabled = hasPrevious,
                        ) {
                            Icon(
                                Icons.Filled.SkipPrevious,
                                contentDescription = "Previous video",
                            )
                        }
                        IconButton(onClick = onTogglePlayback) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Stop
                                else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Stop"
                                else "Resume last video",
                            )
                        }
                        IconButton(
                            onClick = onSkipNext,
                            enabled = hasNext,
                        ) {
                            Icon(
                                Icons.Filled.SkipNext,
                                contentDescription = "Next video",
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            StorageWarnings(storage)

            when {
                videos.isEmpty() && (showPrivateOnly || folders.isEmpty()) -> EmptyState(
                    isInitialising = isInitialising,
                    showPrivateOnly = showPrivateOnly,
                )
                else -> ReorderableHistoryList(
                    videos = videos,
                    folders = folders,
                    showPrivateOnly = showPrivateOnly,
                    unlistedEnabled = unlistedEnabled,
                    activeDownloads = activeDownloads,
                    nowPlayingId = nowPlayingId,
                    isPlaying = isPlaying,
                    onPlay = onPlay,
                    onTogglePlayback = onTogglePlayback,
                    onDelete = onDelete,
                    onCancel = onCancel,
                    onShowLogs = onShowLogs,
                    onRetry = onRetry,
                    onEdit = onEdit,
                    libraryFolders = libraryFolders,
                    onSetCollapsed = onSetCollapsed,
                    onApplyHistoryLayout = onApplyHistoryLayout,
                    onApplyOrdering = onApplyOrdering,
                    onApplyFolderOrder = onApplyFolderOrder,
                    onRenameFolder = onRenameFolder,
                    onDeleteEmptyFolder = onDeleteEmptyFolder,
                    onSetFolderCollapsed = onSetFolderCollapsed,
                    onSetFolderCompact = onSetFolderCompact,
                    onSetFolderAccentColor = onSetFolderAccentColor,
                )
            }
        }
    }

    if (createFolderOpen) {
        AlertDialog(
            onDismissRequest = { createFolderOpen = false },
            title = { Text(stringResource(R.string.folder_create_title)) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text(stringResource(R.string.folder_create_label)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = newFolderName.trim()
                        if (name.isNotEmpty()) onCreateFolder(name)
                        newFolderName = ""
                        createFolderOpen = false
                    },
                ) { Text(stringResource(R.string.folder_create_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { createFolderOpen = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/**
 * LazyColumn of folder headers + video cards with long-press drag. On drop,
 * [onApplyHistoryLayout] persists order and on-disk moves.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReorderableHistoryList(
    videos: List<Video>,
    folders: List<LibraryFolder>,
    showPrivateOnly: Boolean,
    unlistedEnabled: Boolean,
    activeDownloads: Map<Long, DownloadProgress>,
    nowPlayingId: Long?,
    isPlaying: Boolean,
    onPlay: (Video) -> Unit,
    onTogglePlayback: () -> Unit,
    onDelete: (Video) -> Unit,
    onCancel: (Video) -> Unit,
    onShowLogs: (Video) -> Unit,
    onRetry: (Video) -> Unit,
    onEdit: (Video, String, String, DownloadSaveTarget) -> Unit,
    libraryFolders: List<LibraryFolder>,
    onSetCollapsed: (Video, Boolean) -> Unit,
    onApplyHistoryLayout: (List<String>) -> Unit,
    onApplyOrdering: (List<Long>) -> Unit,
    onApplyFolderOrder: (List<String>) -> Unit,
    onRenameFolder: (LibraryFolder, String) -> Unit,
    onDeleteEmptyFolder: (LibraryFolder) -> Unit,
    onSetFolderCollapsed: (LibraryFolder, Boolean) -> Unit,
    onSetFolderCompact: (LibraryFolder, Boolean) -> Unit,
    onSetFolderAccentColor: (LibraryFolder, Int?) -> Unit,
) {
    val context = LocalContext.current
    val rootPath = remember(context) { MoviesDir.root(context).absolutePath }
    val listState: LazyListState = rememberLazyListState()
    val upstreamKeys = remember(videos, folders, showPrivateOnly) {
        buildHistoryRowKeys(videos, folders, rootPath, flatList = showPrivateOnly)
    }
    val displayedKeys = remember { mutableStateListOf<String>() }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    // Resync when rows are added/removed (e.g. folder collapse) but preserve
    // in-flight drag order — upstreamKeys and displayedKeys often differ only
    // by order right after a drop, before manualOrder flows back from the DB.
    LaunchedEffect(upstreamKeys, draggingKey) {
        if (draggingKey != null) return@LaunchedEffect
        val upstreamSet = upstreamKeys.toSet()
        if (displayedKeys.isEmpty() || displayedKeys.toSet() != upstreamSet) {
            displayedKeys.clear()
            displayedKeys.addAll(upstreamKeys)
        }
    }
    var dragVisualTop by remember { mutableFloatStateOf(0f) }
    var orderDirty by remember { mutableStateOf(false) }
    val folderByPath = remember(folders) { folders.associateBy { it.path } }
    val videosById = remember(videos) { videos.associateBy { it.id } }
    val mediaCountsInFolder = remember(videos, rootPath) {
        videos.groupBy { MoviesDir.folderScopePath(rootPath, it.filePath) }
            .mapValues { (_, list) ->
                FolderMediaCounts(
                    videos = list.count { !it.isAudioOnly },
                    audioOnly = list.count { it.isAudioOnly },
                )
            }
    }
    val videoScopeForSpacing = remember(videosById, rootPath) {
        { id: Long -> videosById[id]?.let { MoviesDir.folderScopePath(rootPath, it.filePath) } }
    }
    fun historyTopSpacingFor(index: Int): Dp {
        if (index == 0) return 0.dp
        val prevKey = displayedKeys[index - 1]
        val key = displayedKeys[index]
        return if (historyRowContinuesFolderBlock(prevKey, key, rootPath, videoScopeForSpacing)) {
            0.dp
        } else {
            HistoryRowSpacing
        }
    }

    val draggingFolderBlockRange = draggingKey?.let { dragKey ->
        val dragIdx = displayedKeys.indexOf(dragKey)
        if (dragIdx >= 0 && parseRowKey(dragKey).first == "folder") {
            folderBlockRange(displayedKeys.toList(), dragIdx)
        } else {
            null
        }
    }
    val snapPeerItems = draggingKey != null
    val headerLayoutOffset = draggingKey?.let { dragKey ->
        listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == dragKey }
            ?.offset
            ?.toFloat()
    } ?: 0f
    val currentDragOffset = if (draggingKey != null) dragVisualTop - headerLayoutOffset else 0f

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        userScrollEnabled = draggingKey == null,
    ) {
        items(
            count = displayedKeys.size,
            key = { displayedKeys[it] },
        ) { index ->
            val key = displayedKeys[index]
            val topSpacing = historyTopSpacingFor(index)
            val (kind, payload) = parseRowKey(key)
            val isDragging = draggingKey == key
            val followFolderDrag =
                draggingFolderBlockRange?.contains(index) == true && !isDragging

            when (kind) {
                "folder" -> {
                    val path = payload ?: return@items
                    val isRoot = isRootFolder(path, rootPath)
                    val folder = folderByPath[path] ?: LibraryFolder(
                        path = path,
                        manualOrder = 0L,
                        isCollapsed = false,
                    )
                    val counts = if (isRoot) {
                        val rootVideos = videos.filter { MoviesDir.isInRoot(rootPath, it.filePath) }
                        FolderMediaCounts(
                            videos = rootVideos.count { !it.isAudioOnly },
                            audioOnly = rootVideos.count { it.isAudioOnly },
                        )
                    } else {
                        mediaCountsInFolder[path] ?: FolderMediaCounts(0, 0)
                    }
                    DraggableItem(
                        isDragging = isDragging,
                        dragOffset = currentDragOffset,
                        followDragOffset = if (followFolderDrag) currentDragOffset else null,
                        topSpacing = topSpacing,
                        snapPeerItems = snapPeerItems,
                        dragEnabled = !isRoot,
                        onTap = {},
                        onDragStart = {
                            draggingKey = key
                            dragVisualTop = listState.layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == key }
                                ?.offset
                                ?.toFloat() ?: 0f
                            orderDirty = false
                        },
                        onDrag = { delta ->
                            dragVisualTop += delta
                            val swapped = handleHistoryDrag(
                                listState = listState,
                                draggingKey = key,
                                dragVisualTop = dragVisualTop,
                                displayedKeys = displayedKeys,
                                rootPath = rootPath,
                            )
                            if (swapped) orderDirty = true
                        },
                        onDragEnd = {
                            draggingKey = null
                            dragVisualTop = 0f
                            if (orderDirty) {
                                onApplyFolderOrder(displayedKeys.toList())
                                orderDirty = false
                            }
                        },
                        onDragCancel = {
                            draggingKey = null
                            dragVisualTop = 0f
                            orderDirty = false
                        },
                    ) {
                        val expandedWithVideos = !folder.isCollapsed && counts.total > 0
                        FolderRow(
                            folder = folder,
                            mediaCounts = counts,
                            isDragging = isDragging,
                            isRoot = isRoot,
                            expandedWithVideos = expandedWithVideos,
                            onRename = onRenameFolder,
                            onDeleteEmpty = onDeleteEmptyFolder,
                            onSetAccentColor = onSetFolderAccentColor,
                            onToggleCollapsed = {
                                onSetFolderCollapsed(folder, !folder.isCollapsed)
                            },
                            onToggleCompact = {
                                if (!folder.isCollapsed && counts.total > 0) {
                                    onSetFolderCompact(folder, !folder.isCompact)
                                }
                            },
                            onShuffle = {
                                val shuffled = shuffleFolderBlock(displayedKeys.toList(), index)
                                    ?: return@FolderRow
                                displayedKeys.clear()
                                displayedKeys.addAll(shuffled)
                                onApplyHistoryLayout(shuffled)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                "video" -> {
                    val id = payload?.toLongOrNull() ?: return@items
                    val video = videosById[id] ?: return@items
                    val scopePath = MoviesDir.folderScopePath(rootPath, video.filePath)
                    val folderMeta = folderByPath[scopePath]
                    val folderForcesCompact =
                        folderMeta != null && !folderMeta.isCollapsed && folderMeta.isCompact
                    val indentColor = folderMeta?.accentColorArgb
                        ?.let { FolderAccentColors.toCompose(it) }
                    // DraggableItem wraps the full row (indent stripe + card) so
                    // animateItem() applies to the entire lazy-list item height.
                    // When it lived only on the inner card, sibling rows snapped
                    // while folder headers slid smoothly.
                    DraggableItem(
                        isDragging = isDragging,
                        dragOffset = currentDragOffset,
                        followDragOffset = if (followFolderDrag) currentDragOffset else null,
                        topSpacing = topSpacing,
                        snapPeerItems = snapPeerItems,
                        onTap = {
                            when (video.downloadStatus) {
                                DownloadStatus.COMPLETE -> onPlay(video)
                                DownloadStatus.FAILED -> onShowLogs(video)
                                else -> Unit
                            }
                        },
                        onDragStart = {
                            draggingKey = key
                            dragVisualTop = listState.layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == key }
                                ?.offset
                                ?.toFloat() ?: 0f
                            orderDirty = false
                        },
                        onDrag = { delta ->
                            dragVisualTop += delta
                            val swapped = handleHistoryDrag(
                                listState = listState,
                                draggingKey = key,
                                dragVisualTop = dragVisualTop,
                                displayedKeys = displayedKeys,
                                rootPath = rootPath,
                            )
                            if (swapped) orderDirty = true
                        },
                        onDragEnd = {
                            draggingKey = null
                            dragVisualTop = 0f
                            if (orderDirty) {
                                if (showPrivateOnly) {
                                    onApplyOrdering(
                                        displayedKeys.mapNotNull { parseRowKey(it).second?.toLongOrNull() },
                                    )
                                } else {
                                    onApplyHistoryLayout(displayedKeys.toList())
                                }
                                orderDirty = false
                            }
                        },
                        onDragCancel = {
                            draggingKey = null
                            dragVisualTop = 0f
                            orderDirty = false
                        },
                        overlay = {
                            val cardCollapsed = folderForcesCompact || video.isCollapsed
                            Icon(
                                imageVector = if (cardCollapsed) Icons.Filled.ExpandMore
                                else Icons.Filled.ExpandLess,
                                contentDescription = if (cardCollapsed) "Expand" else "Collapse",
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 4.dp, end = 4.dp)
                                    .size(24.dp)
                                    .clickable(onClick = {
                                        if (folderForcesCompact) {
                                            folderMeta?.let { meta ->
                                                onSetFolderCompact(meta, false)
                                                onSetCollapsed(video, false)
                                            }
                                        } else {
                                            onSetCollapsed(video, !video.isCollapsed)
                                        }
                                    }),
                            )
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        ) {
                            HistoryIndentStripe(indentColor)
                            VideoRow(
                                video = video,
                                progress = activeDownloads[video.id],
                                isNowPlaying = video.id == nowPlayingId,
                                isPlaying = isPlaying,
                                isDragging = isDragging || followFolderDrag,
                                isCollapsed = folderForcesCompact || video.isCollapsed,
                                showCollapseChevron = false,
                                unlistedEnabled = unlistedEnabled,
                                onToggleCollapsed = {
                                    if (folderForcesCompact) {
                                        folderMeta?.let { meta ->
                                            onSetFolderCompact(meta, false)
                                            onSetCollapsed(video, false)
                                        }
                                    } else {
                                        onSetCollapsed(video, !video.isCollapsed)
                                    }
                                },
                                onPlay = onPlay,
                                onTogglePlayback = onTogglePlayback,
                                onDelete = onDelete,
                                onCancel = onCancel,
                                onShowLogs = onShowLogs,
                                onRetry = onRetry,
                                onEdit = onEdit,
                                libraryFolders = libraryFolders,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryIndentStripe(color: Color?) {
    Box(
        Modifier
            .width(HistoryIndentWidth)
            .fillMaxHeight()
            .background(color ?: Color.Transparent),
    )
}

private data class FolderMediaCounts(val videos: Int, val audioOnly: Int) {
    val total: Int get() = videos + audioOnly
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    folder: LibraryFolder,
    mediaCounts: FolderMediaCounts,
    isDragging: Boolean,
    isRoot: Boolean = false,
    expandedWithVideos: Boolean = false,
    onRename: (LibraryFolder, String) -> Unit,
    onDeleteEmpty: (LibraryFolder) -> Unit,
    onSetAccentColor: (LibraryFolder, Int?) -> Unit,
    onToggleCollapsed: () -> Unit,
    onToggleCompact: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var renameOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var colorOpen by remember { mutableStateOf(false) }
    var nameDraft by remember(folder.path) { mutableStateOf(folder.displayName) }
    val cardShape = if (expandedWithVideos) {
        RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 0.dp)
    } else {
        RoundedCornerShape(12.dp)
    }
    val cardElevation = CardDefaults.elevatedCardElevation(
        defaultElevation = if (isDragging) 8.dp else 1.dp,
    )
    val countLabel = when {
        mediaCounts.total == 0 -> stringResource(R.string.folder_empty_count)
        mediaCounts.videos > 0 && mediaCounts.audioOnly > 0 -> stringResource(
            R.string.folder_video_count,
            mediaCounts.videos,
            mediaCounts.audioOnly,
        )
        mediaCounts.videos > 0 -> stringResource(R.string.folder_videos_only, mediaCounts.videos)
        else -> stringResource(R.string.folder_audio_only_count, mediaCounts.audioOnly)
    }
    val accentArgb = folder.accentColorArgb
    val accentColor = accentArgb?.let { FolderAccentColors.toCompose(it) }
    val onCard = accentArgb?.let { FolderAccentColors.contentOn(it) }
        ?: MaterialTheme.colorScheme.onSurface
    val onCardVariant = accentArgb?.let { FolderAccentColors.contentOn(it).copy(alpha = 0.75f) }
        ?: MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = modifier,
        elevation = cardElevation,
        shape = cardShape,
        colors = CardDefaults.elevatedCardColors(
            containerColor = accentColor ?: MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Folder,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = accentColor?.let { onCard } ?: MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isRoot) {
                        stringResource(R.string.folder_root_name)
                    } else {
                        folder.displayName
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = onCard,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = onCardVariant,
                )
            }
            FolderColorBubble(
                accentColorArgb = accentArgb,
                onClick = { colorOpen = true },
            )
            if (mediaCounts.total >= 2) {
                IconButton(
                    onClick = onShuffle,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Filled.Shuffle,
                        contentDescription = stringResource(R.string.folder_shuffle_content_description),
                        tint = onCard,
                    )
                }
            }
            if (!isRoot) {
                IconButton(
                    onClick = { renameOpen = true },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Rename folder",
                        tint = onCard,
                    )
                }
                if (mediaCounts.total == 0) {
                    IconButton(
                        onClick = { deleteOpen = true },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete folder",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            val chevronIcon = when {
                folder.isCollapsed -> Icons.Filled.ExpandMore
                folder.isCompact -> Icons.Filled.UnfoldLess
                else -> Icons.Filled.ExpandLess
            }
            val chevronCd = when {
                folder.isCollapsed -> stringResource(R.string.folder_chevron_expand)
                folder.isCompact -> stringResource(R.string.folder_chevron_compact)
                else -> stringResource(R.string.folder_chevron_collapse)
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .combinedClickable(
                        onClick = onToggleCollapsed,
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleCompact()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = chevronIcon,
                    contentDescription = chevronCd,
                    modifier = Modifier.size(24.dp),
                    tint = onCard,
                )
            }
        }
    }

    if (colorOpen) {
        FolderColorPickerDialog(
            current = accentArgb,
            onDismiss = { colorOpen = false },
            onPick = { picked ->
                onSetAccentColor(folder, picked)
                colorOpen = false
            },
        )
    }
    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text(stringResource(R.string.folder_rename_title)) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text(stringResource(R.string.folder_create_label)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(folder, nameDraft.trim())
                    renameOpen = false
                }) { Text(stringResource(R.string.rename_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    if (deleteOpen) {
        AlertDialog(
            onDismissRequest = { deleteOpen = false },
            title = { Text(stringResource(R.string.folder_delete_title)) },
            text = {
                Text(stringResource(R.string.folder_delete_body, folder.displayName))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteEmpty(folder)
                        deleteOpen = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text(stringResource(R.string.delete_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteOpen = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun FolderColorBubble(
    accentColorArgb: Int?,
    onClick: () -> Unit,
) {
    val bubbleColor = accentColorArgb?.let { FolderAccentColors.toCompose(it) }
    val borderColor = accentColorArgb?.let { FolderAccentColors.contentOn(it).copy(alpha = 0.55f) }
        ?: MaterialTheme.colorScheme.outline
    val colorCd = stringResource(R.string.folder_color_content_description)
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(32.dp)
            .semantics {
                contentDescription = colorCd
            },
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(bubbleColor ?: Color.Transparent)
                .border(2.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {}
    }
}

@Composable
private fun FolderColorPickerDialog(
    current: Int?,
    onDismiss: () -> Unit,
    onPick: (Int?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_color_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FolderAccentColors.palette.chunked(5).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { argb ->
                            val selected = current == argb
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(FolderAccentColors.toCompose(argb))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        },
                                        shape = CircleShape,
                                    )
                                    .clickable { onPick(argb) },
                            )
                        }
                    }
                }
                ClearColorSwatch(
                    selected = current == null,
                    onClick = { onPick(null) },
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun ClearColorSwatch(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val contentDesc = stringResource(R.string.folder_color_clear)
    val barColor = MaterialTheme.colorScheme.onSurface
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .semantics { contentDescription = contentDesc }
            .clip(CircleShape)
            .background(Color.Transparent)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = borderColor,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val inset = size.minDimension * 0.15f
            drawLine(
                color = barColor,
                start = Offset(inset, inset),
                end = Offset(size.width - inset, size.height - inset),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Hosts the visual + gesture machinery for a single drag-reorderable row.
 * Kept separate from [VideoRow] so the row content stays a pure
 * function of its [Video] — the gesture state lives entirely up here.
 *
 * Why a hand-rolled gesture loop instead of `Modifier.clickable` +
 * `detectDragGesturesAfterLongPress`?
 *
 *   `Modifier.clickable` consumes the *down* change to drive its press
 *   indication (it calls `awaitFirstDown().also { it.consume() }`).
 *   Both of Compose's stock long-press detectors —
 *   `awaitLongPressOrCancellation` and `waitForUpOrCancellation` — bail
 *   out the moment they observe `consumed.downChange`, treating the
 *   gesture as cancelled. So with an inner clickable, the outer 500 ms
 *   timer fired into a void: the user saw the ripple flash and then
 *   nothing. Owning *both* taps and the long-press here, with no inner
 *   clickable to fight us for the down event, is the only reliable
 *   wiring.
 *
 *   The Box itself stays the *same* composition slot whether or not the
 *   row is being dragged — only the modifier chain swaps. Branching on
 *   `isDragging` with separate `Box(...) {}` calls would otherwise tear
 *   down the `pointerInput` node mid-gesture, since the gesture loop is
 *   a long-running coroutine attached to that node.
 *
 *   Callback parameters are kept fresh across recompositions via
 *   [rememberUpdatedState] so the captured suspend lambda inside
 *   `pointerInput(Unit)` always sees the latest closures.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LazyItemScope.DraggableItem(
    isDragging: Boolean,
    dragOffset: Float,
    followDragOffset: Float? = null,
    topSpacing: Dp = 0.dp,
    snapPeerItems: Boolean = false,
    dragEnabled: Boolean = true,
    onTap: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val tapState = rememberUpdatedState(onTap)
    val startState = rememberUpdatedState(onDragStart)
    val dragState = rememberUpdatedState(onDrag)
    val endState = rememberUpdatedState(onDragEnd)
    val cancelState = rememberUpdatedState(onDragCancel)
    val dragEnabledState = rememberUpdatedState(dragEnabled)
    val liftOffset = when {
        isDragging -> dragOffset
        followDragOffset != null -> followDragOffset
        else -> 0f
    }
    val lifted = isDragging || followDragOffset != null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topSpacing)
            .then(
                if (lifted) {
                    Modifier
                        .zIndex(1f)
                        .graphicsLayer { translationY = liftOffset }
                } else if (!snapPeerItems) {
                    Modifier.animateItem()
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // IconButtons and the folder chevron's combinedClickable consume
                    // the down on the Main pass. Yield one Main frame so children
                    // can claim the gesture before we start the long-press/drag timer.
                    awaitPointerEvent(PointerEventPass.Main)
                    if (down.isConsumed) return@awaitEachGesture

                    val touchSlop = viewConfiguration.touchSlop
                    var totalDelta = Offset.Zero
                    var releasedUp: PointerInputChange? = null
                    var swiped = false

                    // Race three outcomes inside the long-press window:
                    //   - timeout fires  => long-press => drag mode
                    //   - up before slop => tap
                    //   - move past slop => let LazyColumn scroll the
                    //                       list (we silently bow out)
                    // Stock detectors collapse these into a single null
                    // result, which is what made the previous attempt
                    // mis-classify outward swipes as long-presses.
                    val timedOut = withTimeoutOrNull(
                        viewConfiguration.longPressTimeoutMillis
                    ) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes
                                .firstOrNull { it.id == down.id }
                                ?: return@withTimeoutOrNull
                            if (change.changedToUpIgnoreConsumed()) {
                                releasedUp = change
                                return@withTimeoutOrNull
                            }
                            if (change.isConsumed) return@withTimeoutOrNull
                            totalDelta += change.positionChange()
                            if (totalDelta.getDistance() > touchSlop) {
                                swiped = true
                                return@withTimeoutOrNull
                            }
                        }
                        @Suppress("UNREACHABLE_CODE") Unit
                    } == null

                    val up = releasedUp
                    when {
                        timedOut && dragEnabledState.value -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            startState.value()
                            try {
                                val ended = drag(down.id) { change ->
                                    dragState.value(change.positionChange().y)
                                    change.consume()
                                }
                                if (ended) endState.value() else cancelState.value()
                            } catch (e: CancellationException) {
                                cancelState.value()
                                throw e
                            }
                        }
                        up != null && !swiped && !up.isConsumed -> {
                            up.consume()
                            tapState.value()
                        }
                        // else: swipe (LazyColumn scrolls) or already-handled tap.
                    }
                }
            }
        ) {
            content()
        }
        overlay()
    }
}

/**
 * Look up the current dragged item's screen position and, if it's
 * crossed past a neighbour's center, swap it in [displayedKeys].
 *
 * [dragVisualTop] is the dragged row's top edge in list coordinates,
 * kept under the finger across swaps. Translation each frame is
 * `dragVisualTop - layoutOffset`, so no manual offset correction is
 * needed when the list reorders.
 *
 * Returns `true` when an actual swap happened so the caller can mark
 * the order dirty for persistence.
 *
 * Why center-vs-center instead of "is the dragged center anywhere
 * inside the neighbour's bounding box"? The offset correction we apply
 * after a swap deliberately keeps the card visually pinned under the
 * finger, which means the adjusted [dragOffset] lands the dragged
 * center exactly on the *boundary* of whatever rule fired the swap.
 * With a half-overlap (range) rule that boundary is the new neighbour's
 * far edge, so the very next pointer event with even a sub-pixel
 * opposing delta re-triggered the rule and swapped the rows back —
 * producing both the visible "shake" near a swap line and, when that
 * oscillation collided with `animateItem`'s in-flight placement
 * animation on the displaced row, the appearance of the displaced row
 * vanishing off the top of the list. Comparing dragged-center to
 * neighbour-center gives a full half-item of dead-zone on each side of
 * every swap, so the post-correction offset can never sit on its own
 * trigger. We walk neighbours in the drag direction and commit to the
 * furthest one whose center has been crossed, so a single fast drag
 * past several rows still settles in one step.
 */
private fun handleHistoryDrag(
    listState: LazyListState,
    draggingKey: String,
    dragVisualTop: Float,
    displayedKeys: SnapshotStateList<String>,
    rootPath: String,
): Boolean {
    val visibleItems = listState.layoutInfo.visibleItemsInfo
    val draggedItem = visibleItems.firstOrNull { it.key == draggingKey } ?: return false
    val draggedCenter = dragVisualTop + draggedItem.size / 2f

    val fromIdx = displayedKeys.indexOf(draggingKey).takeIf { it >= 0 } ?: return false
    val isFolderDrag = parseRowKey(draggingKey).first == "folder"
    val topLevel = if (isFolderDrag) topLevelIndices(displayedKeys.toList(), rootPath).toSet() else null

    val step = if (draggedCenter > draggedItem.offset + draggedItem.size / 2f) 1 else -1
    var target: LazyListItemInfo? = null
    var probeIdx = fromIdx + step
    while (probeIdx in displayedKeys.indices) {
        if (topLevel != null && probeIdx !in topLevel) {
            probeIdx += step
            continue
        }
        val info = visibleItems.firstOrNull { it.key == displayedKeys[probeIdx] } ?: break
        val infoCenter = info.offset + info.size / 2f
        val crossed = if (step > 0) draggedCenter > infoCenter else draggedCenter < infoCenter
        if (!crossed) break
        target = info
        probeIdx += step
    }
    val targetItem = target ?: return false

    val targetKey = targetItem.key.toString()
    val toIdx = displayedKeys.indexOf(targetKey)
    if (toIdx < 0 || toIdx == fromIdx) return false

    val keysBeforeSwap = displayedKeys.toList()
    if (isFolderDrag) {
        val reordered = moveFolderBlock(keysBeforeSwap, fromIdx, toIdx) ?: return false
        displayedKeys.clear()
        displayedKeys.addAll(reordered)
    } else {
        displayedKeys.removeAt(fromIdx)
        displayedKeys.add(toIdx, draggingKey)
    }
    return true
}

@Composable
private fun StorageWarnings(storage: StorageState) {
    val warnings = buildList {
        if (storage.overLimit) {
            add(
                "Storage in use (${StorageStats.formatBytes(storage.totalUsedBytes)}) " +
                    "is over your configured limit (${StorageStats.formatBytes(storage.cacheLimitBytes)}). " +
                    "Delete some videos to free space."
            )
        }
        if (storage.notEnoughDisk) {
            add(
                "Only ${StorageStats.formatBytes(storage.freeDiskBytes)} free on this volume — " +
                    "less than your configured cache size of " +
                    "${StorageStats.formatBytes(storage.cacheLimitBytes)}. New downloads may fail."
            )
        }
    }
    if (warnings.isEmpty()) return

    Column(modifier = Modifier.fillMaxWidth().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        warnings.forEach { msg ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                )
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun EmptyState(isInitialising: Boolean, showPrivateOnly: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (showPrivateOnly) Icons.Filled.VisibilityOff else Icons.Filled.MovieCreation,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(
                    if (showPrivateOnly) R.string.empty_private_title
                    else R.string.empty_title
                ),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    when {
                        isInitialising -> R.string.empty_initialising
                        showPrivateOnly -> R.string.empty_private_subtitle
                        else -> R.string.empty_subtitle
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VideoRow(
    video: Video,
    progress: DownloadProgress?,
    isNowPlaying: Boolean,
    isPlaying: Boolean,
    isDragging: Boolean,
    isCollapsed: Boolean,
    showCollapseChevron: Boolean = true,
    unlistedEnabled: Boolean,
    onToggleCollapsed: () -> Unit,
    onPlay: (Video) -> Unit,
    onTogglePlayback: () -> Unit,
    onDelete: (Video) -> Unit,
    onCancel: (Video) -> Unit,
    onShowLogs: (Video) -> Unit,
    onRetry: (Video) -> Unit,
    onEdit: (Video, String, String, DownloadSaveTarget) -> Unit,
    libraryFolders: List<LibraryFolder>,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf(false) }
    var editOpen by remember { mutableStateOf(false) }
    val fileBaseName = remember(video.id, video.filePath) {
        File(video.filePath).nameWithoutExtension
    }
    val context = LocalContext.current

    val status = video.downloadStatus
    val isDownloading = status == DownloadStatus.DOWNLOADING || progress != null
    val isFailed = status == DownloadStatus.FAILED
    val isComplete = status == DownloadStatus.COMPLETE

    val cardColors = when {
        isFailed -> CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
        else -> CardDefaults.elevatedCardColors()
    }
    // Bump the elevation while dragging so the lifted card visibly floats
    // above its neighbours.
    val cardElevation = CardDefaults.elevatedCardElevation(
        defaultElevation = if (isDragging) 8.dp else 1.dp
    )

    val cardShape = RoundedCornerShape(12.dp)
    // Tap + long-press-drag are owned by the parent DraggableItem's
    // pointerInput, so no Modifier.clickable here on purpose: clickable
    // would consume the down event and starve the parent's long-press
    // detector. The "now playing" border sits on the *outside* of the
    // card so it never crops the artwork inside, and uses the rounded
    // card shape so the highlight matches the card silhouette
    // pixel-for-pixel.
    val cardModifier = modifier
        .fillMaxWidth()
        .let { mod ->
            if (isNowPlaying) mod.border(
                width = 2.dp,
                color = MaterialTheme.colorScheme.primary,
                shape = cardShape,
            ) else mod
        }

    Card(
        modifier = cardModifier,
        colors = cardColors,
        elevation = cardElevation,
        shape = cardShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                // Animate title clamp and body show/hide as one height change
                // so cards below slide in sync instead of snapping.
                .animateContentSize(),
        ) {
            // Title + collapse toggle share a row so the chevron lines
            // up with the title regardless of whether the body below is
            // visible. When the row is collapsed the title clamps to a
            // single line; when expanded it wraps up to 3 lines so long
            // YouTube titles aren't cropped against the thumbnail or
            // the action buttons.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = video.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (isCollapsed) 1 else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = if (showCollapseChevron) 0.dp else 28.dp),
                )
                if (showCollapseChevron) {
                    Icon(
                        imageVector = if (isCollapsed) Icons.Filled.ExpandMore
                        else Icons.Filled.ExpandLess,
                        contentDescription = if (isCollapsed) "Expand" else "Collapse",
                        modifier = Modifier
                            .size(24.dp)
                            .clickable(onClick = onToggleCollapsed),
                    )
                }
            }
            if (isCollapsed) return@Column

            Spacer(Modifier.height(4.dp))

            // Body row: thumbnail on the left, then a column stacking the
            // duration/size meta on top of the action icons. This keeps the
            // card compact (one thumbnail-sized row) while still leaving
            // every action visible.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .size(width = 120.dp, height = 68.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isFailed -> Icon(
                                Icons.Filled.Error,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(40.dp)
                            )
                            !video.thumbnailPath.isNullOrBlank() -> AsyncImage(
                                model = video.thumbnailPath,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> Icon(Icons.Filled.MovieCreation, contentDescription = null)
                        }
                    }

                    // YouTube-style watched-progress strip: a slim grey track
                    // immediately under the thumbnail that fills with red as
                    // the user makes their way through the video. Drawn only
                    // for completed downloads where the duration is known.
                    if (isComplete && video.durationSec > 0L) {
                        val durationMs = video.durationSec * 1000.0
                        val watched = (video.lastPositionMs / durationMs)
                            .toFloat().coerceIn(0f, 1f)
                        Spacer(Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .width(120.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            if (watched > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(watched)
                                        .background(WATCHED_PROGRESS_COLOR)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.size(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatMeta(video, progress),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isFailed) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when {
                            isDownloading -> IconButton(onClick = { confirmCancel = true }) {
                                Icon(
                                    Icons.Filled.Stop,
                                    contentDescription = "Cancel",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            // For the row that's currently loaded in the
                            // playback hub we mirror the player's transport
                            // button: Pause when playing, PlayArrow when
                            // paused, and tapping toggles in-place rather
                            // than navigating into the player. Other rows
                            // keep the original "open the player" behaviour.
                            isComplete && isNowPlaying -> IconButton(onClick = onTogglePlayback) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause
                                    else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                )
                            }
                            isComplete -> IconButton(onClick = { onPlay(video) }) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                            }
                            isFailed -> {
                                IconButton(onClick = { onRetry(video) }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Retry")
                                }
                                IconButton(onClick = { onShowLogs(video) }) {
                                    Icon(Icons.Filled.BugReport, contentDescription = "Logs")
                                }
                            }
                        }
                        if (!isDownloading) {
                            // Failed rows only need delete here — retry/logs
                            // already sit in the branch above.
                            if (!isFailed) {
                                IconButton(onClick = { editOpen = true }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit")
                                }
                            }
                            IconButton(onClick = { confirmDelete = true }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }
            }

            // Failure detail and progress bar sit below the thumbnail row so
            // they get the full card width — the right-hand stack would clip
            // a long error message or status line.
            if (isFailed) {
                Spacer(Modifier.height(4.dp))
                if (video.sourceUrl.isNotBlank()) {
                    Text(
                        text = video.sourceUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            openSourceUrl(context, video.sourceUrl)
                        },
                    )
                }
                if (!video.errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = video.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isDownloading) {
                Spacer(Modifier.height(4.dp))
                val pct = (progress?.percent ?: 0).coerceIn(0, 100)
                LinearProgressIndicator(
                    progress = { pct / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$pct%  ·  ${progress?.statusLine?.take(120) ?: "Working…"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = {
                Text(stringResource(R.string.delete_confirm_body, video.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(video)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.delete_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            icon = { Icon(Icons.Filled.Stop, contentDescription = null) },
            title = { Text(stringResource(R.string.cancel_download_title)) },
            text = {
                Text(stringResource(R.string.cancel_download_body, video.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCancel = false
                        onCancel(video)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.cancel_download_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancel = false }) {
                    Text(stringResource(R.string.cancel_download_keep))
                }
            }
        )
    }

    if (editOpen) {
        val context = LocalContext.current
        val rootPath = remember(context) { MoviesDir.root(context).absolutePath }
        val userFolders = remember(libraryFolders, rootPath) {
            libraryFolders.filter { !isRootFolder(it.path, rootPath) }
                .sortedBy { it.displayName.lowercase() }
        }
        var titleDraft by remember(video.id, video.title) { mutableStateOf(video.title) }
        var filenameDraft by remember(video.id, video.filePath) {
            mutableStateOf(File(video.filePath).nameWithoutExtension)
        }
        val initialSaveTarget = remember(video.id, video.filePath) {
            DownloadSaveTarget.fromVideo(context, video)
        }
        var saveTarget by remember(video.id, video.filePath) { mutableStateOf(initialSaveTarget) }
        var folderMenuExpanded by remember { mutableStateOf(false) }
        val fileExt = remember(video.filePath) { File(video.filePath).extension }
        val titleChanged = titleDraft.trim() != video.title
        val filenameChanged = filenameDraft.trim() != fileBaseName
        val locationChanged = saveTarget != initialSaveTarget
        val canSave = titleDraft.isNotBlank() && filenameDraft.isNotBlank() &&
            (titleChanged || filenameChanged || locationChanged)
        AlertDialog(
            onDismissRequest = { editOpen = false },
            title = { Text(stringResource(R.string.rename_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.rename_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = filenameDraft,
                        onValueChange = { filenameDraft = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.rename_filename_label)) },
                        supportingText = if (fileExt.isNotBlank()) {
                            { Text(".$fileExt") }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SaveTargetDropdown(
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
                        editOpen = false
                        onEdit(video, titleDraft, filenameDraft, saveTarget)
                    }
                ) { Text(stringResource(R.string.rename_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editOpen = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/** Title tap gesture for the unlisted library: 7 taps to unlock, then 3 to toggle view. */
@Composable
private fun UnlistedTitleTap(
    text: String,
    unlistedEnabled: Boolean,
    onUnlockUnlisted: () -> Unit,
    onTripleTap: () -> Unit,
) {
    var tapCount by remember { mutableStateOf(0) }
    var lastTapMs by remember { mutableStateOf(0L) }
    val requiredTaps = if (unlistedEnabled) 3 else 7
    Text(
        text = text,
        modifier = Modifier.pointerInput(unlistedEnabled) {
            detectTapGestures {
                val now = System.currentTimeMillis()
                if (now - lastTapMs > 500L) tapCount = 0
                lastTapMs = now
                tapCount++
                if (tapCount >= requiredTaps) {
                    tapCount = 0
                    if (unlistedEnabled) onTripleTap() else onUnlockUnlisted()
                }
            }
        },
    )
}

// YouTube-style red used for the watched-progress strip. Defined as a
// constant so we don't fight Material's themed colour palette: the bar is
// meant to read the same in light and dark mode.
private val WATCHED_PROGRESS_COLOR = Color(0xFFCC0000)

private fun openSourceUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(
            context,
            context.getString(R.string.toast_unrecognized_share),
            Toast.LENGTH_SHORT,
        ).show()
    }
}

private fun formatMeta(video: Video, progress: DownloadProgress?): String {
    return when (video.downloadStatus) {
        DownloadStatus.DOWNLOADING -> {
            val pct = progress?.percent ?: 0
            "Downloading · $pct%"
        }
        DownloadStatus.FAILED -> "Failed · tap for logs"
        DownloadStatus.COMPLETE -> {
            val mins = video.durationSec / 60
            val secs = video.durationSec % 60
            val mb = video.sizeBytes / (1024.0 * 1024.0)
            val duration = if (video.durationSec > 0) "%d:%02d".format(mins, secs) else "--:--"
            "$duration  ·  %.1f MB".format(mb)
        }
    }
}
