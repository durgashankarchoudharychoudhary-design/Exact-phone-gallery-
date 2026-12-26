package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

object MediaTypes {
    const val PHOTO = "PHOTO"
    const val VIDEO = "VIDEO"
}

@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uri: String,
    val displayName: String,
    val albumName: String,
    val mediaType: String = MediaTypes.PHOTO,
    val mimeType: String = "image/jpeg",
    val dateAddedMillis: Long,
    val width: Int = 0,
    val height: Int = 0,
    val sizeBytes: Long = 0L,
    val durationMillis: Long = 0L,
    val isFavorite: Boolean = false,
    val isEdited: Boolean = false,
    val isInTrash: Boolean = false,
    val trashedAtMillis: Long? = null,
)

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey val name: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val isSystem: Boolean = false,
)
