package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.GalleryDatabase
import com.example.data.GalleryRepository
import com.example.data.MediaItemEntity
import com.example.data.MediaTypes
import com.example.util.CropAspectRatio
import com.example.util.PhotoFilterPreset
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val database = GalleryDatabase.getInstance(appContext)
    val repository = GalleryRepository(appContext, database.galleryDao())

    private val currentTab = MutableStateFlow(GalleryTab.PHOTOS)
    private val gridColumns = MutableStateFlow(repository.getGridColumns())
    private val sortOrder = MutableStateFlow(
        runCatching { SortOrder.valueOf(repository.getSortOrderName()) }
            .getOrDefault(SortOrder.NEWEST),
    )
    private val searchQuery = MutableStateFlow("")
    private val searchFilter = MutableStateFlow(SearchFilter.ALL)
    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val openAlbum = MutableStateFlow<AlbumTarget?>(null)
    private val isTrashOpen = MutableStateFlow(false)
    private val viewerState = MutableStateFlow<ViewerState?>(null)
    private val editingItem = MutableStateFlow<MediaItemEntity?>(null)
    private val isLoading = MutableStateFlow(true)

    private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>()
    val snackbarEvents: SharedFlow<SnackbarEvent> = _snackbarEvents.asSharedFlow()

    val uiState: StateFlow<GalleryUiState> = combine(
        repository.activeMedia,
        repository.trashedMedia,
        repository.albums,
        currentTab,
        gridColumns,
        sortOrder,
        searchQuery,
        searchFilter,
        selectedIds,
        openAlbum,
        isTrashOpen,
        viewerState,
        editingItem,
        isLoading,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val rawActive = values[0] as List<MediaItemEntity>
        @Suppress("UNCHECKED_CAST")
        val trashed = values[1] as List<MediaItemEntity>
        @Suppress("UNCHECKED_CAST")
        val albums = values[2] as List<com.example.data.AlbumEntity>
        val tab = values[3] as GalleryTab
        val cols = values[4] as Int
        val order = values[5] as SortOrder
        val query = values[6] as String
        val filter = values[7] as SearchFilter
        @Suppress("UNCHECKED_CAST")
        val selection = values[8] as Set<Long>
        val albumTarget = values[9] as AlbumTarget?
        val trashOpen = values[10] as Boolean
        val viewer = values[11] as ViewerState?
        val editing = values[12] as MediaItemEntity?
        val loading = values[13] as Boolean

        val sortedActive = sortMedia(rawActive, order)

        // Keep viewer item list fresh if favorite/rename/edit/trash changes
        val syncedViewer = viewer?.let { v ->
            val sourceIds = v.items.map { it.id }.toSet()
            val refreshed = if (trashOpen) {
                trashed.filter { it.id in sourceIds }
            } else {
                val activeMap = sortedActive.associateBy { it.id }
                v.items.mapNotNull { activeMap[it.id] }
            }
            if (refreshed.isEmpty()) {
                null
            } else {
                v.copy(
                    items = refreshed,
                    initialIndex = v.initialIndex.coerceIn(0, refreshed.lastIndex),
                )
            }
        }

        val albumSummaries = albums.map { album ->
            val albumItems = sortedActive.filter { it.albumName == album.name }
            AlbumSummary(
                name = album.name,
                count = albumItems.size,
                coverUri = albumItems.firstOrNull()?.uri,
                isSystem = album.isSystem,
            )
        }

        val searchResults = filterMediaForSearch(sortedActive, query, filter)

        GalleryUiState(
            currentTab = tab,
            activeMedia = sortedActive,
            trashedMedia = trashed,
            albumSummaries = albumSummaries,
            favoriteCount = sortedActive.count { it.isFavorite },
            videoCount = sortedActive.count { it.mediaType == MediaTypes.VIDEO },
            editedCount = sortedActive.count { it.isEdited },
            gridColumns = cols,
            sortOrder = order,
            searchQuery = query,
            searchFilter = filter,
            searchResults = searchResults,
            selectedIds = selection,
            openAlbum = albumTarget,
            isTrashOpen = trashOpen,
            viewerState = syncedViewer,
            editingItem = editing,
            isLoading = loading,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GalleryUiState(),
    )

    init {
        viewModelScope.launch {
            repository.initializeIfNeeded()
            isLoading.value = false
        }
    }

    fun selectTab(tab: GalleryTab) {
        currentTab.value = tab
        clearSelection()
    }

    fun toggleGridColumns() {
        val next = if (gridColumns.value == 3) 4 else 3
        gridColumns.value = next
        repository.setGridColumns(next)
    }

    fun setSortOrder(order: SortOrder) {
        sortOrder.value = order
        repository.setSortOrderName(order.name)
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectSearchFilter(filter: SearchFilter) {
        searchFilter.value = filter
    }

    fun toggleSelection(id: Long) {
        selectedIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAll(ids: List<Long>) {
        selectedIds.value = ids.toSet()
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
    }

    fun openAlbum(target: AlbumTarget) {
        clearSelection()
        openAlbum.value = target
    }

    fun closeAlbum() {
        clearSelection()
        openAlbum.value = null
    }

    fun openTrash() {
        clearSelection()
        isTrashOpen.value = true
    }

    fun closeTrash() {
        clearSelection()
        isTrashOpen.value = false
    }

    fun openViewer(items: List<MediaItemEntity>, clickedIndex: Int, sourceLabel: String = "") {
        if (items.isEmpty()) return
        viewerState.value = ViewerState(
            items = items,
            initialIndex = clickedIndex.coerceIn(0, items.lastIndex),
            sourceLabel = sourceLabel,
        )
    }

    fun closeViewer() {
        viewerState.value = null
    }

    fun openEditor(item: MediaItemEntity) {
        if (item.mediaType == MediaTypes.PHOTO) {
            editingItem.value = item
        }
    }

    fun closeEditor() {
        editingItem.value = null
    }

    fun importMedia(uris: List<Uri>, targetAlbum: String? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val count = repository.importFromPicker(uris, targetAlbum)
            if (count > 0) {
                emitMessage(appContext.getString(R.string.added_to_gallery, count))
            }
        }
    }

    fun createCameraFile(): Pair<File, Uri> = repository.createCameraOutputFile()

    fun onPhotoCaptured(tempFile: File, targetAlbum: String? = null) {
        viewModelScope.launch {
            val ok = repository.importCapturedPhoto(tempFile, targetAlbum)
            if (ok) {
                emitMessage(appContext.getString(R.string.added_to_gallery, 1))
            }
        }
    }

    fun toggleFavorite(item: MediaItemEntity) {
        viewModelScope.launch {
            val newState = !item.isFavorite
            repository.setFavorite(item.id, newState)
            emitMessage(
                appContext.getString(
                    if (newState) R.string.added_to_favorites else R.string.removed_from_favorites,
                ),
            )
        }
    }

    fun favoriteSelected() {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val selectedItems = uiState.value.activeMedia.filter { it.id in selectedIds.value }
            val allFav = selectedItems.isNotEmpty() && selectedItems.all { it.isFavorite }
            repository.setFavoriteBatch(ids, !allFav)
            clearSelection()
            emitMessage(
                appContext.getString(
                    if (!allFav) R.string.added_to_favorites else R.string.removed_from_favorites,
                ),
            )
        }
    }

    fun moveToTrash(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.moveToTrash(ids)
            clearSelection()
            val message = if (ids.size == 1) {
                appContext.getString(R.string.moved_to_trash)
            } else {
                appContext.getString(R.string.moved_items_to_trash, ids.size)
            }
            _snackbarEvents.emit(SnackbarEvent(message = message, undoIds = ids))
        }
    }

    fun restoreFromTrash(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.restoreFromTrash(ids)
            clearSelection()
            emitMessage(appContext.getString(R.string.restored_from_trash))
        }
    }

    fun deletePermanently(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deletePermanently(ids)
            clearSelection()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            clearSelection()
        }
    }

    fun renameMedia(id: Long, newName: String) {
        viewModelScope.launch {
            repository.renameMedia(id, newName)
        }
    }

    fun createAlbum(name: String, moveIds: List<Long> = emptyList()) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val created = repository.createAlbum(clean)
            if (moveIds.isNotEmpty()) {
                repository.moveMediaToAlbum(moveIds, clean)
                clearSelection()
                emitMessage(appContext.getString(R.string.moved_to_album, clean))
            } else if (created) {
                emitMessage(appContext.getString(R.string.album_created, clean))
            }
        }
    }

    fun renameAlbum(oldName: String, newName: String) {
        viewModelScope.launch {
            val renamed = repository.renameAlbum(oldName, newName)
            if (renamed && openAlbum.value == AlbumTarget.NamedAlbum(oldName)) {
                openAlbum.value = AlbumTarget.NamedAlbum(newName.trim())
            }
        }
    }

    fun deleteAlbum(name: String) {
        viewModelScope.launch {
            repository.deleteAlbum(name)
            if (openAlbum.value == AlbumTarget.NamedAlbum(name)) {
                openAlbum.value = null
            }
        }
    }

    fun moveMediaToAlbum(ids: List<Long>, albumName: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.moveMediaToAlbum(ids, albumName)
            clearSelection()
            emitMessage(appContext.getString(R.string.moved_to_album, albumName))
        }
    }

    fun saveEditedPhoto(
        source: MediaItemEntity,
        preset: PhotoFilterPreset,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        cropRatio: CropAspectRatio,
        saveAsCopy: Boolean,
    ) {
        viewModelScope.launch {
            val saved = repository.saveEditedPhoto(
                source = source,
                preset = preset,
                brightness = brightness,
                contrast = contrast,
                saturation = saturation,
                rotationDegrees = rotationDegrees,
                flipHorizontal = flipHorizontal,
                cropRatio = cropRatio,
                saveAsCopy = saveAsCopy,
            )
            if (saved != null) {
                editingItem.value = null
                viewerState.update { current ->
                    if (current == null) {
                        null
                    } else if (saveAsCopy) {
                        val updatedList = listOf(saved) + current.items
                        current.copy(items = updatedList, initialIndex = 0)
                    } else {
                        val updatedList = current.items.map { if (it.id == saved.id) saved else it }
                        current.copy(items = updatedList)
                    }
                }
                emitMessage(appContext.getString(R.string.photo_saved))
            } else {
                emitMessage(appContext.getString(R.string.save_failed))
            }
        }
    }

    fun buildShareIntent(items: List<MediaItemEntity>): Intent? {
        return repository.buildShareIntent(items)
    }

    fun itemsForAlbumTarget(target: AlbumTarget, activeMedia: List<MediaItemEntity>): List<MediaItemEntity> {
        return when (target) {
            is AlbumTarget.NamedAlbum -> activeMedia.filter { it.albumName == target.name }
            AlbumTarget.Favorites -> activeMedia.filter { it.isFavorite }
            AlbumTarget.Videos -> activeMedia.filter { it.mediaType == MediaTypes.VIDEO }
            AlbumTarget.Recents -> activeMedia.sortedByDescending { it.dateAddedMillis }
            AlbumTarget.Edited -> activeMedia.filter { it.isEdited }
        }
    }

    private fun sortMedia(items: List<MediaItemEntity>, order: SortOrder): List<MediaItemEntity> {
        return when (order) {
            SortOrder.NEWEST -> items.sortedByDescending { it.dateAddedMillis }
            SortOrder.OLDEST -> items.sortedBy { it.dateAddedMillis }
            SortOrder.NAME -> items.sortedBy { it.displayName.lowercase() }
        }
    }

    private fun filterMediaForSearch(
        items: List<MediaItemEntity>,
        query: String,
        filter: SearchFilter,
    ): List<MediaItemEntity> {
        val byFilter = when (filter) {
            SearchFilter.ALL -> items
            SearchFilter.PHOTOS -> items.filter { it.mediaType == MediaTypes.PHOTO }
            SearchFilter.VIDEOS -> items.filter { it.mediaType == MediaTypes.VIDEO }
            SearchFilter.FAVORITES -> items.filter { it.isFavorite }
            SearchFilter.EDITED -> items.filter { it.isEdited }
        }
        val cleanQuery = query.trim().lowercase()
        if (cleanQuery.isEmpty()) return byFilter
        return byFilter.filter { item ->
            item.displayName.lowercase().contains(cleanQuery) ||
                item.albumName.lowercase().contains(cleanQuery) ||
                (cleanQuery.contains("video") && item.mediaType == MediaTypes.VIDEO) ||
                (cleanQuery.contains("वीडियो") && item.mediaType == MediaTypes.VIDEO) ||
                (cleanQuery.contains("fav") && item.isFavorite) ||
                (cleanQuery.contains("पसंद") && item.isFavorite)
        }
    }

    private suspend fun emitMessage(message: String) {
        _snackbarEvents.emit(SnackbarEvent(message = message))
    }
}
