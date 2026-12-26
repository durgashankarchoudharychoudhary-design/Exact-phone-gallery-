package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.MediaItemEntity
import com.example.data.MediaTypes
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.MediaDetailsSheet
import com.example.ui.components.MoveToAlbumSheet
import com.example.ui.components.TextInputDialog
import com.example.ui.theme.FavoriteRed
import com.example.ui.theme.ViewerBlack
import com.example.util.MediaFormatters
import com.example.viewmodel.AlbumSummary

@Composable
fun MediaViewerScreen(
    items: List<MediaItemEntity>,
    initialIndex: Int,
    albums: List<AlbumSummary>,
    isTrashMode: Boolean,
    onBack: () -> Unit,
    onShare: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onEdit: (MediaItemEntity) -> Unit,
    onMoveToAlbum: (Long, String) -> Unit,
    onCreateAlbumAndMove: (String, Long) -> Unit,
    onTrash: (Long) -> Unit,
    onRestore: (Long) -> Unit,
    onDeletePermanently: (Long) -> Unit,
    onRename: (Long, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        onBack()
        return
    }

    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { items.size })
    val currentItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]

    var showChrome by remember { mutableStateOf(true) }
    var isCurrentPageZoomed by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showMoveSheet by remember { mutableStateOf(false) }
    var showNewAlbumDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var activeVideoId by remember { mutableStateOf<Long?>(null) }

    BackHandler { onBack() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ViewerBlack)
            .testTag("media_viewer_root"),
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isCurrentPageZoomed,
            key = { index -> items[index].id },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items[page]
            if (item.mediaType == MediaTypes.VIDEO && activeVideoId == item.id) {
                VideoPlayerSurface(
                    uri = Uri.parse(item.uri),
                    onStop = { activeVideoId = null },
                )
            } else {
                ZoomableMediaPage(
                    item = item,
                    isActivePage = page == pagerState.currentPage,
                    onSingleTap = { showChrome = !showChrome },
                    onZoomChanged = { zoomed ->
                        if (page == pagerState.currentPage) {
                            isCurrentPageZoomed = zoomed
                        }
                    },
                    onPlayVideo = { activeVideoId = item.id },
                )
            }
        }

        // Top translucent bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                        ),
                    )
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("viewer_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = MediaFormatters.formatViewerTimestamp(currentItem.dateAddedMillis),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                        )
                        Text(
                            text = currentItem.albumName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                    if (!isTrashMode) {
                        IconButton(
                            onClick = { showDetailsSheet = true },
                            modifier = Modifier.testTag("viewer_info_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.action_info),
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Bottom translucent action bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                        ),
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isTrashMode) {
                        ViewerActionButton(
                            icon = Icons.Outlined.RestoreFromTrash,
                            label = stringResource(R.string.action_restore),
                            onClick = { onRestore(currentItem.id) },
                            testTag = "viewer_restore_button",
                        )
                        ViewerActionButton(
                            icon = Icons.Outlined.DeleteOutline,
                            label = stringResource(R.string.action_delete_permanently),
                            onClick = { showDeleteConfirm = true },
                            tint = Color(0xFFFF8A80),
                            testTag = "viewer_delete_permanent_button",
                        )
                    } else {
                        ViewerActionButton(
                            icon = Icons.Outlined.Share,
                            label = stringResource(R.string.action_share),
                            onClick = { onShare(currentItem) },
                            testTag = "viewer_share_button",
                        )
                        ViewerActionButton(
                            icon = if (currentItem.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            label = stringResource(R.string.action_favorite),
                            tint = if (currentItem.isFavorite) FavoriteRed else Color.White,
                            onClick = { onToggleFavorite(currentItem) },
                            testTag = "viewer_favorite_button",
                        )
                        if (currentItem.mediaType == MediaTypes.PHOTO) {
                            ViewerActionButton(
                                icon = Icons.Outlined.Edit,
                                label = stringResource(R.string.action_edit),
                                onClick = { onEdit(currentItem) },
                                testTag = "viewer_edit_button",
                            )
                        }
                        ViewerActionButton(
                            icon = Icons.Outlined.DriveFileMove,
                            label = stringResource(R.string.action_move),
                            onClick = { showMoveSheet = true },
                            testTag = "viewer_move_button",
                        )
                        ViewerActionButton(
                            icon = Icons.Outlined.DeleteOutline,
                            label = stringResource(R.string.action_delete),
                            onClick = { onTrash(currentItem.id) },
                            testTag = "viewer_delete_button",
                        )
                    }
                }
            }
        }
    }

    if (showDetailsSheet) {
        MediaDetailsSheet(
            item = currentItem,
            onDismiss = { showDetailsSheet = false },
            onRenameClick = { showRenameDialog = true },
        )
    }

    if (showMoveSheet) {
        MoveToAlbumSheet(
            albums = albums,
            onSelectAlbum = { albumName -> onMoveToAlbum(currentItem.id, albumName) },
            onCreateNewAlbum = { showNewAlbumDialog = true },
            onDismiss = { showMoveSheet = false },
        )
    }

    if (showNewAlbumDialog) {
        TextInputDialog(
            title = stringResource(R.string.new_album_title),
            label = stringResource(R.string.album_name_hint),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = { name -> onCreateAlbumAndMove(name, currentItem.id) },
            onDismiss = { showNewAlbumDialog = false },
        )
    }

    if (showRenameDialog) {
        TextInputDialog(
            title = stringResource(R.string.rename_media_title),
            label = stringResource(R.string.media_name_hint),
            initialValue = currentItem.displayName,
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = { newName -> onRename(currentItem.id, newName) },
            onDismiss = { showRenameDialog = false },
        )
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_delete_permanent_title),
            message = stringResource(R.string.confirm_delete_permanent_message),
            confirmLabel = stringResource(R.string.action_delete_permanently),
            onConfirm = { onDeletePermanently(currentItem.id) },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun ZoomableMediaPage(
    item: MediaItemEntity,
    isActivePage: Boolean,
    onSingleTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onPlayVideo: () -> Unit,
) {
    val context = LocalContext.current
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    if (!isActivePage && (scale != 1f || offset != Offset.Zero)) {
        scale = 1f
        offset = Offset.Zero
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        if (item.mediaType == MediaTypes.PHOTO) {
                            val next = if (scale > 1.2f) 1f else 2.5f
                            scale = next
                            if (next == 1f) offset = Offset.Zero
                            onZoomChanged(next > 1.05f)
                        }
                    },
                )
            }
            .pointerInput(item.id, item.mediaType) {
                if (item.mediaType != MediaTypes.PHOTO) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                            scale = nextScale
                            offset = if (nextScale > 1.01f) offset + panChange else Offset.Zero
                            onZoomChanged(nextScale > 1.05f)
                            event.changes.forEach { it.consume() }
                        } else if (pointerCount == 1 && scale > 1.05f) {
                            val panChange = event.calculatePan()
                            if (panChange != Offset.Zero) {
                                offset += panChange
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(Uri.parse(item.uri))
                .crossfade(true)
                .build(),
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )

        if (item.mediaType == MediaTypes.VIDEO) {
            Surface(
                onClick = onPlayVideo,
                color = Color.Black.copy(alpha = 0.55f),
                shape = CircleShape,
                modifier = Modifier
                    .size(72.dp)
                    .testTag("viewer_play_video_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.action_play_video),
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoPlayerSurface(
    uri: Uri,
    onStop: () -> Unit,
) {
    val context = LocalContext.current
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    DisposableEffect(uri) {
        onDispose {
            videoViewRef?.stopPlayback()
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(ViewerBlack),
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoURI(uri)
                    setOnCompletionListener { onStop() }
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        start()
                    }
                    videoViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ViewerActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = Color.White,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag(testTag),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(23.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }
    }
}
