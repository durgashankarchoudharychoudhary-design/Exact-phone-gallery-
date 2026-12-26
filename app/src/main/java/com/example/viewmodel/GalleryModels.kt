package com.example.viewmodel

import androidx.annotation.StringRes
import com.example.R
import com.example.data.MediaItemEntity

enum class GalleryTab(@StringRes val labelRes: Int) {
    PHOTOS(R.string.nav_photos),
    ALBUMS(R.string.nav_albums),
    SEARCH(R.string.nav_search),
}

enum class SortOrder(@StringRes val labelRes: Int) {
    NEWEST(R.string.sort_newest),
    OLDEST(R.string.sort_oldest),
    NAME(R.string.sort_name),
}

enum class SearchFilter(@StringRes val labelRes: Int) {
    ALL(R.string.filter_all),
    PHOTOS(R.string.filter_photos),
    VIDEOS(R.string.filter_videos),
    FAVORITES(R.string.filter_favorites),
    EDITED(R.string.filter_edited),
}

sealed interface AlbumTarget {
    data class NamedAlbum(val name: String) : AlbumTarget
    data object Favorites : AlbumTarget
    data object Videos : AlbumTarget
    data object Recents : AlbumTarget
    data object Edited : AlbumTarget
}

data class AlbumSummary(
    val name: String,
    val count: Int,
    val coverUri: String?,
    val isSystem: Boolean,
)

data class MediaSection(
    val title: String,
    val items: List<MediaItemEntity>,
)

data class ViewerState(
    val items: List<MediaItemEntity>,
    val initialIndex: Int,
    val sourceLabel: String = "",
)

data class SnackbarEvent(
    val message: String,
    val undoIds: List<Long> = emptyList(),
)

data class GalleryUiState(
    val currentTab: GalleryTab = GalleryTab.PHOTOS,
    val activeMedia: List<MediaItemEntity> = emptyList(),
    val trashedMedia: List<MediaItemEntity> = emptyList(),
    val albumSummaries: List<AlbumSummary> = emptyList(),
    val favoriteCount: Int = 0,
    val videoCount: Int = 0,
    val editedCount: Int = 0,
    val gridColumns: Int = 3,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val searchResults: List<MediaItemEntity> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val openAlbum: AlbumTarget? = null,
    val isTrashOpen: Boolean = false,
    val viewerState: ViewerState? = null,
    val editingItem: MediaItemEntity? = null,
    val isLoading: Boolean = true,
) {
    val isSelectionMode: Boolean
        get() = selectedIds.isNotEmpty()
}
