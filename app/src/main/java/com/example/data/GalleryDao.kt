package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GalleryDao {
    @Query("SELECT * FROM media_items WHERE isInTrash = 0 ORDER BY dateAddedMillis DESC")
    fun observeActiveMedia(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isInTrash = 1 ORDER BY trashedAtMillis DESC")
    fun observeTrashedMedia(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isInTrash = 1 AND trashedAtMillis < :cutoffMillis")
    suspend fun getExpiredTrashedMedia(cutoffMillis: Long): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE id IN (:ids)")
    suspend fun getMediaByIds(ids: List<Long>): List<MediaItemEntity>

    @Query("SELECT COUNT(*) FROM media_items")
    suspend fun countAllMedia(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(item: MediaItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaList(items: List<MediaItemEntity>)

    @Update
    suspend fun updateMedia(item: MediaItemEntity)

    @Query("UPDATE media_items SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE media_items SET isFavorite = :isFavorite WHERE id IN (:ids)")
    suspend fun setFavoriteBatch(ids: List<Long>, isFavorite: Boolean)

    @Query("UPDATE media_items SET albumName = :albumName WHERE id IN (:ids)")
    suspend fun moveMediaToAlbum(ids: List<Long>, albumName: String)

    @Query("UPDATE media_items SET albumName = :targetAlbum WHERE albumName = :sourceAlbum")
    suspend fun reassignAlbum(sourceAlbum: String, targetAlbum: String)

    @Query("UPDATE media_items SET displayName = :newName WHERE id = :id")
    suspend fun renameMedia(id: Long, newName: String)

    @Query("UPDATE media_items SET isInTrash = 1, trashedAtMillis = :timestamp WHERE id IN (:ids)")
    suspend fun moveToTrash(ids: List<Long>, timestamp: Long)

    @Query("UPDATE media_items SET isInTrash = 0, trashedAtMillis = NULL WHERE id IN (:ids)")
    suspend fun restoreFromTrash(ids: List<Long>)

    @Query("DELETE FROM media_items WHERE id IN (:ids)")
    suspend fun deletePermanently(ids: List<Long>)

    @Query("DELETE FROM media_items WHERE isInTrash = 1")
    suspend fun emptyTrash()

    @Query("SELECT * FROM albums ORDER BY isSystem DESC, createdAtMillis ASC")
    fun observeAlbums(): Flow<List<AlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbum(album: AlbumEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbums(albums: List<AlbumEntity>)

    @Query("DELETE FROM albums WHERE name = :name")
    suspend fun deleteAlbumByName(name: String)

    @Query("SELECT * FROM albums WHERE name = :name LIMIT 1")
    suspend fun getAlbumByName(name: String): AlbumEntity?
}
