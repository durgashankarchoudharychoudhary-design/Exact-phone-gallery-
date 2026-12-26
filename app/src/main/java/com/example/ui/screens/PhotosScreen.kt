package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ViewComfy
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import com.example.ui.components.DateSectionHeader
import com.example.ui.components.GalleryEmptyState
import com.example.ui.components.MediaGridTile
import com.example.util.MediaFormatters
import com.example.viewmodel.MediaSection
import com.example.viewmodel.SortOrder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosScreen(
    items: List<MediaItemEntity>,
    gridColumns: Int,
    sortOrder: SortOrder,
    selectedIds: Set<Long>,
    onToggleSelection: (Long) -> Unit,
    onSelectAll: (List<Long>) -> Unit,
    onClearSelection: () -> Unit,
    onMediaClick: (List<MediaItemEntity>, Int) -> Unit,
    onImportFromDevice: () -> Unit,
    onTakePhoto: () -> Unit,
    onToggleGridColumns: () -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSelectionMode = selectedIds.isNotEmpty()
    val todayLabel = stringResource(R.string.date_today)
    val yesterdayLabel = stringResource(R.string.date_yesterday)
    val thisWeekLabel = stringResource(R.string.date_this_week)

    val sections = remember(items, sortOrder, todayLabel, yesterdayLabel, thisWeekLabel) {
        if (sortOrder == SortOrder.NAME) {
            if (items.isEmpty()) emptyList()
            else listOf(MediaSection(title = "", items = items))
        } else {
            val grouped = linkedMapOf<String, MutableList<MediaItemEntity>>()
            items.forEach { item ->
                val key = MediaFormatters.dateSectionKey(
                    timestampMillis = item.dateAddedMillis,
                    todayLabel = todayLabel,
                    yesterdayLabel = yesterdayLabel,
                    thisWeekLabel = thisWeekLabel,
                )
                grouped.getOrPut(key) { mutableListOf() }.add(item)
            }
            grouped.map { (title, list) -> MediaSection(title = title, items = list) }
        }
    }

    var showAddMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            navigationIcon = {
                if (isSelectionMode) {
                    IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier.testTag("photos_clear_selection"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                }
            },
            title = {
                Text(
                    text = if (isSelectionMode) {
                        stringResource(R.string.selected_count, selectedIds.size)
                    } else {
                        stringResource(R.string.title_gallery)
                    },
                    style = if (isSelectionMode) MaterialTheme.typography.titleLarge
                    else MaterialTheme.typography.headlineMedium,
                )
            },
            actions = {
                if (isSelectionMode) {
                    val allSelected = items.isNotEmpty() && selectedIds.size == items.size
                    IconButton(
                        onClick = {
                            if (allSelected) onClearSelection()
                            else onSelectAll(items.map { it.id })
                        },
                        modifier = Modifier.testTag("photos_select_all"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = stringResource(
                                if (allSelected) R.string.action_deselect_all else R.string.action_select_all,
                            ),
                        )
                    }
                } else {
                    Box {
                        IconButton(
                            onClick = { showAddMenu = true },
                            modifier = Modifier.testTag("photos_add_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.action_add_media),
                            )
                        }
                        DropdownMenu(
                            expanded = showAddMenu,
                            onDismissRequest = { showAddMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_import_device)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                                },
                                onClick = {
                                    showAddMenu = false
                                    onImportFromDevice()
                                },
                                modifier = Modifier.testTag("menu_import_device"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_take_photo)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                                },
                                onClick = {
                                    showAddMenu = false
                                    onTakePhoto()
                                },
                                modifier = Modifier.testTag("menu_take_photo"),
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleGridColumns,
                        modifier = Modifier.testTag("photos_grid_toggle"),
                    ) {
                        Icon(
                            imageVector = if (gridColumns == 3) Icons.Outlined.ViewComfy
                            else Icons.Outlined.GridView,
                            contentDescription = stringResource(R.string.action_grid_size),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("photos_more_menu"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_more),
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            if (items.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_select)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.CheckBox, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onToggleSelection(items.first().id)
                                    },
                                )
                                HorizontalDivider()
                            }
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(order.labelRes)) },
                                    trailingIcon = if (sortOrder == order) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onSortChange(order)
                                    },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_open_trash)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenTrash()
                                },
                                modifier = Modifier.testTag("menu_open_trash"),
                            )
                        }
                    }
                }
            },
        )

        if (items.isEmpty()) {
            GalleryEmptyState(
                icon = Icons.Outlined.PhotoLibrary,
                title = stringResource(R.string.empty_photos_title),
                subtitle = stringResource(R.string.empty_photos_subtitle),
                actionLabel = stringResource(R.string.action_import_device),
                onActionClick = onImportFromDevice,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val flatIndexMap = remember(items) {
                items.mapIndexed { index, item -> item.id to index }.toMap()
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                verticalArrangement = Arrangement.spacedBy(1.5.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("photos_timeline_grid"),
            ) {
                sections.forEach { section ->
                    if (section.title.isNotEmpty()) {
                        item(
                            key = "header_${section.title}",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            DateSectionHeader(
                                title = section.title,
                                count = section.items.size,
                            )
                        }
                    }
                    itemsIndexed(
                        items = section.items,
                        key = { _, media -> media.id },
                    ) { _, media ->
                        val isSelected = media.id in selectedIds
                        MediaGridTile(
                            item = media,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSelected,
                            onClick = {
                                if (isSelectionMode) {
                                    onToggleSelection(media.id)
                                } else {
                                    onMediaClick(items, flatIndexMap[media.id] ?: 0)
                                }
                            },
                            onLongClick = { onToggleSelection(media.id) },
                        )
                    }
                }
            }
        }
    }
}
