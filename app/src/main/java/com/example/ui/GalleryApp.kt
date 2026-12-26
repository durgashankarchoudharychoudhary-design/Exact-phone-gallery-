package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.MediaItemEntity
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.MoveToAlbumSheet
import com.example.ui.components.SelectionBottomActionBar
import com.example.ui.components.TextInputDialog
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.PhotosScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.TrashScreen
import com.example.viewmodel.AlbumTarget
import com.example.viewmodel.GalleryTab
import com.example.viewmodel.GalleryViewModel
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun GalleryApp(
    viewModel: GalleryViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingImportAlbum by remember { mutableStateOf<String?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var showCreateAlbumDialog by remember { mutableStateOf(false) }
    var createAlbumMoveIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var showBatchMoveSheet by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    val undoLabel = stringResource(R.string.action_undo)
    val shareFailedMessage = stringResource(R.string.share_failed)
    val cameraUnavailableMessage = stringResource(R.string.camera_unavailable)
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    // Zero-permission Android Photo Picker launcher
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importMedia(uris, pendingImportAlbum)
        }
        pendingImportAlbum = null
    }

    // Zero-permission camera capture delegation via FileProvider
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            viewModel.onPhotoCaptured(file, pendingImportAlbum)
        } else {
            file?.delete()
        }
        pendingCameraFile = null
        pendingImportAlbum = null
    }

    val launchPhotoPicker: (String?) -> Unit = { album ->
        pendingImportAlbum = album
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
        )
    }

    val launchCamera: (String?) -> Unit = { album ->
        runCatching {
            val (file, uri) = viewModel.createCameraFile()
            pendingCameraFile = file
            pendingImportAlbum = album
            takePictureLauncher.launch(uri)
        }.onFailure {
            pendingCameraFile = null
            pendingImportAlbum = null
            coroutineScope.launch {
                snackbarHostState.showSnackbar(cameraUnavailableMessage)
            }
        }
    }

    val shareItems: (List<MediaItemEntity>) -> Unit = { items ->
        val intent = viewModel.buildShareIntent(items)
        if (intent != null) {
            runCatching {
                context.startActivity(
                    Intent.createChooser(intent, context.getString(R.string.action_share)),
                )
            }.onFailure {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(shareFailedMessage)
                }
            }
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(shareFailedMessage)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = if (event.undoIds.isNotEmpty()) undoLabel else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && event.undoIds.isNotEmpty()) {
                viewModel.restoreFromTrash(event.undoIds)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedWidth = maxWidth >= 600.dp
            val hideBottomNav = state.isSelectionMode || state.isTrashOpen || state.openAlbum != null

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (state.isSelectionMode) {
                        SelectionBottomActionBar(
                            isTrashMode = state.isTrashOpen,
                            onShare = {
                                val selected = state.activeMedia.filter { it.id in state.selectedIds }
                                shareItems(selected)
                                viewModel.clearSelection()
                            },
                            onFavorite = { viewModel.favoriteSelected() },
                            onMove = { showBatchMoveSheet = true },
                            onDelete = {
                                if (state.isTrashOpen) {
                                    showBatchDeleteConfirm = true
                                } else {
                                    viewModel.moveToTrash(state.selectedIds.toList())
                                }
                            },
                            onRestore = { viewModel.restoreFromTrash(state.selectedIds.toList()) },
                            shareIcon = Icons.Outlined.Share,
                            favoriteIcon = Icons.Outlined.FavoriteBorder,
                            moveIcon = Icons.Outlined.DriveFileMove,
                            deleteIcon = Icons.Outlined.DeleteOutline,
                            restoreIcon = Icons.Outlined.RestoreFromTrash,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        )
                    } else if (!hideBottomNav && !isExpandedWidth) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp,
                        ) {
                            GalleryTab.entries.forEach { tab ->
                                val selected = state.currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (!hideBottomNav && isExpandedWidth) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            GalleryTab.entries.forEach { tab ->
                                val selected = state.currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when {
                            state.isTrashOpen -> {
                                TrashScreen(
                                    items = state.trashedMedia,
                                    gridColumns = state.gridColumns,
                                    selectedIds = state.selectedIds,
                                    onBack = { viewModel.closeTrash() },
                                    onToggleSelection = { viewModel.toggleSelection(it) },
                                    onSelectAll = { viewModel.selectAll(it) },
                                    onClearSelection = { viewModel.clearSelection() },
                                    onMediaClick = { list, idx ->
                                        viewModel.openViewer(list, idx, "trash")
                                    },
                                    onEmptyTrash = { viewModel.emptyTrash() },
                                )
                            }

                            state.openAlbum != null -> {
                                val target = state.openAlbum!!
                                val albumItems = viewModel.itemsForAlbumTarget(target, state.activeMedia)
                                val isSystem = (target as? AlbumTarget.NamedAlbum)?.let { named ->
                                    state.albumSummaries.find { it.name == named.name }?.isSystem ?: false
                                } ?: true

                                AlbumDetailScreen(
                                    target = target,
                                    items = albumItems,
                                    gridColumns = state.gridColumns,
                                    selectedIds = state.selectedIds,
                                    isSystemAlbum = isSystem,
                                    onBack = { viewModel.closeAlbum() },
                                    onToggleSelection = { viewModel.toggleSelection(it) },
                                    onSelectAll = { viewModel.selectAll(it) },
                                    onClearSelection = { viewModel.clearSelection() },
                                    onMediaClick = { list, idx -> viewModel.openViewer(list, idx) },
                                    onAddPhotosToAlbum = { albumName -> launchPhotoPicker(albumName) },
                                    onRenameAlbum = { old, new -> viewModel.renameAlbum(old, new) },
                                    onDeleteAlbum = { name -> viewModel.deleteAlbum(name) },
                                )
                            }

                            else -> {
                                when (state.currentTab) {
                                    GalleryTab.PHOTOS -> {
                                        PhotosScreen(
                                            items = state.activeMedia,
                                            gridColumns = state.gridColumns,
                                            sortOrder = state.sortOrder,
                                            selectedIds = state.selectedIds,
                                            onToggleSelection = { viewModel.toggleSelection(it) },
                                            onSelectAll = { viewModel.selectAll(it) },
                                            onClearSelection = { viewModel.clearSelection() },
                                            onMediaClick = { list, idx -> viewModel.openViewer(list, idx) },
                                            onImportFromDevice = { launchPhotoPicker(null) },
                                            onTakePhoto = { launchCamera(null) },
                                            onToggleGridColumns = { viewModel.toggleGridColumns() },
                                            onSortChange = { viewModel.setSortOrder(it) },
                                            onOpenTrash = { viewModel.openTrash() },
                                        )
                                    }

                                    GalleryTab.ALBUMS -> {
                                        AlbumsScreen(
                                            albums = state.albumSummaries,
                                            totalActiveCount = state.activeMedia.size,
                                            favoriteCount = state.favoriteCount,
                                            videoCount = state.videoCount,
                                            editedCount = state.editedCount,
                                            trashCount = state.trashedMedia.size,
                                            onOpenAlbum = { viewModel.openAlbum(it) },
                                            onOpenTrash = { viewModel.openTrash() },
                                            onCreateAlbumClick = {
                                                createAlbumMoveIds = emptyList()
                                                showCreateAlbumDialog = true
                                            },
                                        )
                                    }

                                    GalleryTab.SEARCH -> {
                                        SearchScreen(
                                            query = state.searchQuery,
                                            activeFilter = state.searchFilter,
                                            results = state.searchResults,
                                            albums = state.albumSummaries,
                                            gridColumns = state.gridColumns,
                                            onQueryChange = { viewModel.updateSearchQuery(it) },
                                            onFilterChange = { viewModel.selectSearchFilter(it) },
                                            onMediaClick = { list, idx -> viewModel.openViewer(list, idx) },
                                            onCategoryClick = { albumName ->
                                                viewModel.openAlbum(AlbumTarget.NamedAlbum(albumName))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fullscreen Media Viewer overlay
        AnimatedVisibility(
            visible = state.viewerState != null && state.editingItem == null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            state.viewerState?.let { viewer ->
                MediaViewerScreen(
                    items = viewer.items,
                    initialIndex = viewer.initialIndex,
                    albums = state.albumSummaries,
                    isTrashMode = state.isTrashOpen,
                    onBack = { viewModel.closeViewer() },
                    onShare = { item -> shareItems(listOf(item)) },
                    onToggleFavorite = { item -> viewModel.toggleFavorite(item) },
                    onEdit = { item -> viewModel.openEditor(item) },
                    onMoveToAlbum = { id, album -> viewModel.moveMediaToAlbum(listOf(id), album) },
                    onCreateAlbumAndMove = { name, id -> viewModel.createAlbum(name, listOf(id)) },
                    onTrash = { id -> viewModel.moveToTrash(listOf(id)) },
                    onRestore = { id -> viewModel.restoreFromTrash(listOf(id)) },
                    onDeletePermanently = { id -> viewModel.deletePermanently(listOf(id)) },
                    onRename = { id, newName -> viewModel.renameMedia(id, newName) },
                )
            }
        }

        // Fullscreen Photo Editor overlay
        AnimatedVisibility(
            visible = state.editingItem != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            state.editingItem?.let { editing ->
                PhotoEditorScreen(
                    item = editing,
                    onCancel = { viewModel.closeEditor() },
                    onSave = { preset, brightness, contrast, saturation, rotation, flip, crop, saveAsCopy ->
                        viewModel.saveEditedPhoto(
                            source = editing,
                            preset = preset,
                            brightness = brightness,
                            contrast = contrast,
                            saturation = saturation,
                            rotationDegrees = rotation,
                            flipHorizontal = flip,
                            cropRatio = crop,
                            saveAsCopy = saveAsCopy,
                        )
                    },
                )
            }
        }
    }

    if (showCreateAlbumDialog) {
        TextInputDialog(
            title = stringResource(R.string.new_album_title),
            label = stringResource(R.string.album_name_hint),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = { name -> viewModel.createAlbum(name, createAlbumMoveIds) },
            onDismiss = {
                showCreateAlbumDialog = false
                createAlbumMoveIds = emptyList()
            },
        )
    }

    if (showBatchMoveSheet) {
        MoveToAlbumSheet(
            albums = state.albumSummaries,
            onSelectAlbum = { album ->
                viewModel.moveMediaToAlbum(state.selectedIds.toList(), album)
            },
            onCreateNewAlbum = {
                createAlbumMoveIds = state.selectedIds.toList()
                showCreateAlbumDialog = true
            },
            onDismiss = { showBatchMoveSheet = false },
        )
    }

    if (showBatchDeleteConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_delete_permanent_title),
            message = stringResource(R.string.confirm_delete_permanent_message),
            confirmLabel = stringResource(R.string.action_delete_permanently),
            onConfirm = { viewModel.deletePermanently(state.selectedIds.toList()) },
            onDismiss = { showBatchDeleteConfirm = false },
        )
    }
}

private fun tabIcon(tab: GalleryTab, selected: Boolean) = when (tab) {
    GalleryTab.PHOTOS -> if (selected) Icons.Rounded.PhotoLibrary else Icons.Outlined.PhotoLibrary
    GalleryTab.ALBUMS -> if (selected) Icons.Rounded.Collections else Icons.Outlined.Collections
    GalleryTab.SEARCH -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
}
