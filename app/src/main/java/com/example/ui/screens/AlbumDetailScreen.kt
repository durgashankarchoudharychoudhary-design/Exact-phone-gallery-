package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaItemEntity
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.GalleryEmptyState
import com.example.ui.components.MediaGridTile
import com.example.ui.components.TextInputDialog
import com.example.viewmodel.AlbumTarget

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    target: AlbumTarget,
    items: List<MediaItemEntity>,
    gridColumns: Int,
    selectedIds: Set<Long>,
    isSystemAlbum: Boolean,
    onBack: () -> Unit,
    onToggleSelection: (Long) -> Unit,
    onSelectAll: (List<Long>) -> Unit,
    onClearSelection: () -> Unit,
    onMediaClick: (List<MediaItemEntity>, Int) -> Unit,
    onAddPhotosToAlbum: ((String?) -> Unit)?,
    onRenameAlbum: (String, String) -> Unit,
    onDeleteAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSelectionMode = selectedIds.isNotEmpty()
    val namedAlbum = (target as? AlbumTarget.NamedAlbum)?.name
    val title = when (target) {
        is AlbumTarget.NamedAlbum -> target.name
        AlbumTarget.Favorites -> stringResource(R.string.title_favorites)
        AlbumTarget.Videos -> stringResource(R.string.title_videos)
        AlbumTarget.Recents -> stringResource(R.string.title_recents)
        AlbumTarget.Edited -> stringResource(R.string.title_edited)
    }

    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (isSelectionMode) onClearSelection() else onBack()
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
            navigationIcon = {
                IconButton(
                    onClick = { if (isSelectionMode) onClearSelection() else onBack() },
                    modifier = Modifier.testTag("album_detail_back"),
                ) {
                    Icon(
                        imageVector = if (isSelectionMode) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
            title = {
                Column {
                    Text(
                        text = if (isSelectionMode) {
                            stringResource(R.string.selected_count, selectedIds.size)
                        } else {
                            title
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (!isSelectionMode) {
                        Text(
                            text = stringResource(R.string.item_count, items.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            actions = {
                if (isSelectionMode) {
                    val allSelected = items.isNotEmpty() && selectedIds.size == items.size
                    IconButton(
                        onClick = {
                            if (allSelected) onClearSelection() else onSelectAll(items.map { it.id })
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = stringResource(R.string.action_select_all),
                        )
                    }
                } else {
                    if (namedAlbum != null && onAddPhotosToAlbum != null) {
                        IconButton(
                            onClick = { onAddPhotosToAlbum(namedAlbum) },
                            modifier = Modifier.testTag("album_detail_add_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.action_add_media),
                            )
                        }
                    }
                    if (namedAlbum != null && !isSystemAlbum) {
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.action_more),
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_rename)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        showRenameDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.action_delete_album),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        showDeleteDialog = true
                                    },
                                )
                            }
                        }
                    }
                }
            },
        )

        if (items.isEmpty()) {
            GalleryEmptyState(
                icon = Icons.Outlined.FolderOpen,
                title = stringResource(R.string.empty_album_title),
                subtitle = stringResource(R.string.empty_album_subtitle),
                actionLabel = if (namedAlbum != null && onAddPhotosToAlbum != null) {
                    stringResource(R.string.action_import_device)
                } else null,
                onActionClick = if (namedAlbum != null && onAddPhotosToAlbum != null) {
                    { onAddPhotosToAlbum(namedAlbum) }
                } else null,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                verticalArrangement = Arrangement.spacedBy(1.5.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(
                    items = items,
                    key = { _, item -> item.id },
                ) { index, media ->
                    MediaGridTile(
                        item = media,
                        isSelectionMode = isSelectionMode,
                        isSelected = media.id in selectedIds,
                        onClick = {
                            if (isSelectionMode) onToggleSelection(media.id)
                            else onMediaClick(items, index)
                        },
                        onLongClick = { onToggleSelection(media.id) },
                    )
                }
            }
        }
    }

    if (showRenameDialog && namedAlbum != null) {
        TextInputDialog(
            title = stringResource(R.string.rename_album_title),
            label = stringResource(R.string.album_name_hint),
            initialValue = namedAlbum,
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = { newName -> onRenameAlbum(namedAlbum, newName) },
            onDismiss = { showRenameDialog = false },
        )
    }

    if (showDeleteDialog && namedAlbum != null) {
        ConfirmDialog(
            title = stringResource(R.string.action_delete_album),
            message = stringResource(R.string.delete_album_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = { onDeleteAlbum(namedAlbum) },
            onDismiss = { showDeleteDialog = false },
        )
    }
}
