package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.R
import com.example.util.CropAspectRatio
import com.example.util.PhotoColorMatrixBuilder
import com.example.util.PhotoFilterPreset
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class GalleryRepository(
    private val context: Context,
    private val dao: GalleryDao,
) {
    private val prefs = context.getSharedPreferences("gallery_prefs", Context.MODE_PRIVATE)
    private val mediaDir: File
        get() = File(context.filesDir, "gallery_media").apply { mkdirs() }
    private val editedDir: File
        get() = File(context.filesDir, "edited_media").apply { mkdirs() }
    private val cameraDir: File
        get() = File(context.cacheDir, "camera").apply { mkdirs() }

    val activeMedia: Flow<List<MediaItemEntity>> = dao.observeActiveMedia()
    val trashedMedia: Flow<List<MediaItemEntity>> = dao.observeTrashedMedia()
    val albums: Flow<List<AlbumEntity>> = dao.observeAlbums()

    val cameraAlbumName: String = context.getString(R.string.album_camera)

    suspend fun initializeIfNeeded() = withContext(Dispatchers.IO) {
        purgeExpiredTrash()

        val seeded = prefs.getBoolean(KEY_INITIAL_SEED_DONE, false)
        if (!seeded && dao.countAllMedia() == 0) {
            seedStarterGallery()
            prefs.edit().putBoolean(KEY_INITIAL_SEED_DONE, true).apply()
        } else {
            // Ensure default Camera album exists
            dao.insertAlbum(AlbumEntity(name = cameraAlbumName, isSystem = true))
        }
    }

    private suspend fun purgeExpiredTrash() {
        val thirtyDaysMillis = 30L * 24L * 60L * 60L * 1000L
        val cutoff = System.currentTimeMillis() - thirtyDaysMillis
        val expired = dao.getExpiredTrashedMedia(cutoff)
        if (expired.isNotEmpty()) {
            expired.forEach { deleteLocalFileIfOwned(it.uri) }
            dao.deletePermanently(expired.map { it.id })
        }
    }

    private suspend fun seedStarterGallery() {
        val now = System.currentTimeMillis()
        val hour = 60L * 60L * 1000L
        val day = 24L * hour

        val travelAlbum = context.getString(R.string.album_travel)
        val cityAlbum = context.getString(R.string.album_city)
        val lifestyleAlbum = context.getString(R.string.album_lifestyle)
        val downloadsAlbum = context.getString(R.string.album_downloads)

        dao.insertAlbums(
            listOf(
                AlbumEntity(name = cameraAlbumName, createdAtMillis = now - 5 * day, isSystem = true),
                AlbumEntity(name = travelAlbum, createdAtMillis = now - 4 * day, isSystem = false),
                AlbumEntity(name = cityAlbum, createdAtMillis = now - 3 * day, isSystem = false),
                AlbumEntity(name = lifestyleAlbum, createdAtMillis = now - 2 * day, isSystem = false),
                AlbumEntity(name = downloadsAlbum, createdAtMillis = now - 1 * day, isSystem = false),
            ),
        )

        val starterSpecs = listOf(
            StarterSpec(
                resId = R.drawable.img_photo_mountains,
                fileName = "IMG_20261226_091520.jpg",
                album = travelAlbum,
                timestamp = now - 2 * hour,
                isFavorite = true,
            ),
            StarterSpec(
                resId = R.drawable.img_photo_coffee_desk,
                fileName = "IMG_20261226_074012.jpg",
                album = lifestyleAlbum,
                timestamp = now - 4 * hour,
                isFavorite = false,
            ),
            StarterSpec(
                resId = R.drawable.img_photo_sunset_beach,
                fileName = "IMG_20261225_181205.jpg",
                album = travelAlbum,
                timestamp = now - 1 * day,
                isFavorite = true,
            ),
            StarterSpec(
                resId = R.drawable.img_photo_city_night,
                fileName = "IMG_20261223_204538.jpg",
                album = cityAlbum,
                timestamp = now - 3 * day,
                isFavorite = false,
            ),
        )

        val entities = starterSpecs.mapNotNull { spec ->
            copyDrawableToMedia(spec)
        }
        if (entities.isNotEmpty()) {
            dao.insertMediaList(entities)
        }
    }

    private fun copyDrawableToMedia(spec: StarterSpec): MediaItemEntity? {
        return runCatching {
            val dest = File(mediaDir, "seed_${spec.fileName}")
            if (!dest.exists()) {
                context.resources.openRawResource(spec.resId).use { input ->
                    FileOutputStream(dest).use { output ->
                        input.copyTo(output)
                    }
                }
            }
            val bounds = readImageBounds(dest)
            MediaItemEntity(
                uri = Uri.fromFile(dest).toString(),
                displayName = spec.fileName,
                albumName = spec.album,
                mediaType = MediaTypes.PHOTO,
                mimeType = "image/jpeg",
                dateAddedMillis = spec.timestamp,
                width = bounds.first,
                height = bounds.second,
                sizeBytes = dest.length(),
                isFavorite = spec.isFavorite,
            )
        }.getOrNull()
    }

    suspend fun importFromPicker(
        uris: List<Uri>,
        targetAlbum: String?,
    ): Int = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext 0
        val destinationAlbum = targetAlbum?.takeIf { it.isNotBlank() } ?: cameraAlbumName
        dao.insertAlbum(AlbumEntity(name = destinationAlbum))

        var addedCount = 0
        val now = System.currentTimeMillis()
        uris.forEachIndexed { index, uri ->
            val entity = copyContentUriToLocal(
                sourceUri = uri,
                albumName = destinationAlbum,
                timestamp = now - index * 100L,
            )
            if (entity != null) {
                dao.insertMedia(entity)
                addedCount++
            }
        }
        addedCount
    }

    private fun copyContentUriToLocal(
        sourceUri: Uri,
        albumName: String,
        timestamp: Long,
    ): MediaItemEntity? {
        return runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(sourceUri) ?: "image/jpeg"
            val isVideo = mimeType.startsWith("video/")
            val originalName = queryDisplayName(sourceUri)
                ?: (if (isVideo) "VID_$timestamp.mp4" else "IMG_$timestamp.jpg")
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                ?: originalName.substringAfterLast('.', if (isVideo) "mp4" else "jpg")
            val destFile = File(mediaDir, "media_${UUID.randomUUID()}.$ext")

            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            var width = 0
            var height = 0
            var durationMillis = 0L

            if (isVideo) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(destFile.absolutePath)
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                    durationMillis = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                } catch (_: Exception) {
                    // Metadata extraction optional for unusual containers
                } finally {
                    retriever.release()
                }
            } else {
                val bounds = readImageBounds(destFile)
                width = bounds.first
                height = bounds.second
            }

            MediaItemEntity(
                uri = Uri.fromFile(destFile).toString(),
                displayName = originalName,
                albumName = albumName,
                mediaType = if (isVideo) MediaTypes.VIDEO else MediaTypes.PHOTO,
                mimeType = mimeType,
                dateAddedMillis = timestamp,
                width = width,
                height = height,
                sizeBytes = destFile.length(),
                durationMillis = durationMillis,
            )
        }.getOrNull()
    }

    fun createCameraOutputFile(): Pair<File, Uri> {
        val file = File(cameraDir, "IMG_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return file to uri
    }

    suspend fun importCapturedPhoto(tempFile: File, targetAlbum: String?): Boolean =
        withContext(Dispatchers.IO) {
            if (!tempFile.exists() || tempFile.length() == 0L) return@withContext false
            runCatching {
                val destinationAlbum = targetAlbum?.takeIf { it.isNotBlank() } ?: cameraAlbumName
                dao.insertAlbum(AlbumEntity(name = destinationAlbum))
                val fileName = tempFile.name
                val dest = File(mediaDir, "cam_${UUID.randomUUID()}.jpg")
                tempFile.copyTo(dest, overwrite = true)
                tempFile.delete()
                val bounds = readImageBounds(dest)
                dao.insertMedia(
                    MediaItemEntity(
                        uri = Uri.fromFile(dest).toString(),
                        displayName = fileName,
                        albumName = destinationAlbum,
                        mediaType = MediaTypes.PHOTO,
                        mimeType = "image/jpeg",
                        dateAddedMillis = System.currentTimeMillis(),
                        width = bounds.first,
                        height = bounds.second,
                        sizeBytes = dest.length(),
                    ),
                )
                true
            }.getOrDefault(false)
        }

    suspend fun setFavorite(id: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        dao.setFavorite(id, isFavorite)
    }

    suspend fun setFavoriteBatch(ids: List<Long>, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        if (ids.isNotEmpty()) dao.setFavoriteBatch(ids, isFavorite)
    }

    suspend fun moveToTrash(ids: List<Long>) = withContext(Dispatchers.IO) {
        if (ids.isNotEmpty()) dao.moveToTrash(ids, System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(ids: List<Long>) = withContext(Dispatchers.IO) {
        if (ids.isNotEmpty()) dao.restoreFromTrash(ids)
    }

    suspend fun deletePermanently(ids: List<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val items = dao.getMediaByIds(ids)
        items.forEach { deleteLocalFileIfOwned(it.uri) }
        dao.deletePermanently(ids)
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        val expired = dao.getExpiredTrashedMedia(Long.MAX_VALUE)
        expired.forEach { deleteLocalFileIfOwned(it.uri) }
        dao.emptyTrash()
    }

    suspend fun renameMedia(id: Long, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            dao.renameMedia(id, clean)
        }
    }

    suspend fun createAlbum(name: String): Boolean = withContext(Dispatchers.IO) {
        val clean = name.trim()
        if (clean.isEmpty()) return@withContext false
        if (dao.getAlbumByName(clean) != null) return@withContext false
        dao.insertAlbum(AlbumEntity(name = clean, createdAtMillis = System.currentTimeMillis()))
        true
    }

    suspend fun renameAlbum(oldName: String, newName: String): Boolean = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isEmpty() || oldName == clean) return@withContext false
        if (dao.getAlbumByName(clean) != null) return@withContext false
        dao.insertAlbum(AlbumEntity(name = clean, createdAtMillis = System.currentTimeMillis()))
        dao.reassignAlbum(oldName, clean)
        dao.deleteAlbumByName(oldName)
        true
    }

    suspend fun deleteAlbum(name: String) = withContext(Dispatchers.IO) {
        if (name == cameraAlbumName) return@withContext
        dao.insertAlbum(AlbumEntity(name = cameraAlbumName, isSystem = true))
        dao.reassignAlbum(name, cameraAlbumName)
        dao.deleteAlbumByName(name)
    }

    suspend fun moveMediaToAlbum(ids: List<Long>, albumName: String) = withContext(Dispatchers.IO) {
        val clean = albumName.trim()
        if (ids.isEmpty() || clean.isEmpty()) return@withContext
        dao.insertAlbum(AlbumEntity(name = clean))
        dao.moveMediaToAlbum(ids, clean)
    }

    suspend fun saveEditedPhoto(
        source: MediaItemEntity,
        preset: PhotoFilterPreset,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        cropRatio: CropAspectRatio,
        saveAsCopy: Boolean,
    ): MediaItemEntity? = withContext(Dispatchers.IO) {
        runCatching {
            val sourceUri = Uri.parse(source.uri)
            val decoded = decodeSampledBitmap(sourceUri, maxDimension = 2048) ?: return@withContext null

            // Apply EXIF orientation if local file
            val oriented = applyExifOrientation(sourceUri, decoded)

            // Rotate & Flip
            val matrix = Matrix().apply {
                if (flipHorizontal) postScale(-1f, 1f)
                if (rotationDegrees != 0) postRotate(rotationDegrees.toFloat())
            }
            val transformed = Bitmap.createBitmap(
                oriented,
                0,
                0,
                oriented.width,
                oriented.height,
                matrix,
                true,
            )
            if (transformed != oriented) oriented.recycle()

            // Aspect ratio crop
            val cropped = applyAspectCrop(transformed, cropRatio.ratio)
            if (cropped != transformed) transformed.recycle()

            // Apply ColorMatrix filter + adjustments
            val output = Bitmap.createBitmap(
                cropped.width,
                cropped.height,
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(
                    PhotoColorMatrixBuilder.buildAndroidColorMatrix(
                        preset = preset,
                        brightness = brightness,
                        contrast = contrast,
                        saturation = saturation,
                    ),
                )
            }
            canvas.drawBitmap(cropped, 0f, 0f, paint)
            cropped.recycle()

            val destFile = File(editedDir, "EDIT_${System.currentTimeMillis()}.jpg")
            FileOutputStream(destFile).use { fos ->
                output.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            val outWidth = output.width
            val outHeight = output.height
            output.recycle()

            val newUri = Uri.fromFile(destFile).toString()
            if (saveAsCopy) {
                val baseName = source.displayName.substringBeforeLast('.')
                val newItem = source.copy(
                    id = 0L,
                    uri = newUri,
                    displayName = "${baseName}_edited.jpg",
                    mimeType = "image/jpeg",
                    dateAddedMillis = System.currentTimeMillis(),
                    width = outWidth,
                    height = outHeight,
                    sizeBytes = destFile.length(),
                    isEdited = true,
                    isInTrash = false,
                    trashedAtMillis = null,
                )
                val insertedId = dao.insertMedia(newItem)
                newItem.copy(id = insertedId)
            } else {
                val updated = source.copy(
                    uri = newUri,
                    mimeType = "image/jpeg",
                    width = outWidth,
                    height = outHeight,
                    sizeBytes = destFile.length(),
                    isEdited = true,
                )
                dao.updateMedia(updated)
                updated
            }
        }.getOrNull()
    }

    fun buildShareIntent(items: List<MediaItemEntity>): Intent? {
        if (items.isEmpty()) return null
        val shareUris = ArrayList<Uri>()
        items.forEach { item ->
            val shareable = toFileProviderUri(item.uri)
            if (shareable != null) {
                shareUris.add(shareable)
            }
        }
        if (shareUris.isEmpty()) return null

        val allImages = items.all { it.mediaType == MediaTypes.PHOTO }
        val allVideos = items.all { it.mediaType == MediaTypes.VIDEO }
        val mime = when {
            allImages -> "image/*"
            allVideos -> "video/*"
            else -> "*/*"
        }

        return if (shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType.ifBlank { mime }
                putExtra(Intent.EXTRA_STREAM, shareUris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, shareUris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private fun toFileProviderUri(uriString: String): Uri? {
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val file = File(uri.path ?: return null)
                if (!file.exists()) return null
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
            } else {
                uri
            }
        }.getOrNull()
    }

    private fun deleteLocalFileIfOwned(uriString: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val path = uri.path ?: return
                val file = File(path)
                val filesPath = context.filesDir.canonicalPath
                if (file.exists() && file.canonicalPath.startsWith(filesPath)) {
                    file.delete()
                }
            }
        }
    }

    private fun readImageBounds(file: File): Pair<Int, Int> {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        return opts.outWidth.coerceAtLeast(0) to opts.outHeight.coerceAtLeast(0)
    }

    private fun decodeSampledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxSide / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }

    private fun applyExifOrientation(uri: Uri, bitmap: Bitmap): Bitmap {
        if (uri.scheme != "file") return bitmap
        return runCatching {
            val exif = ExifInterface(uri.path ?: return bitmap)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
            val angle = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (angle == 0f) return bitmap
            val m = Matrix().apply { postRotate(angle) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
            if (rotated != bitmap) bitmap.recycle()
            rotated
        }.getOrDefault(bitmap)
    }

    private fun applyAspectCrop(bitmap: Bitmap, targetRatio: Float?): Bitmap {
        if (targetRatio == null) return bitmap
        val currentRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
        if (kotlin.math.abs(currentRatio - targetRatio) < 0.01f) return bitmap
        return if (currentRatio > targetRatio) {
            val newWidth = (bitmap.height * targetRatio).toInt().coerceIn(1, bitmap.width)
            val x = (bitmap.width - newWidth) / 2
            Bitmap.createBitmap(bitmap, x, 0, newWidth, bitmap.height)
        } else {
            val newHeight = (bitmap.width / targetRatio).toInt().coerceIn(1, bitmap.height)
            val y = (bitmap.height - newHeight) / 2
            Bitmap.createBitmap(bitmap, 0, y, bitmap.width, newHeight)
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    fun getGridColumns(): Int = prefs.getInt(KEY_GRID_COLUMNS, 3).coerceIn(3, 4)

    fun setGridColumns(columns: Int) {
        prefs.edit().putInt(KEY_GRID_COLUMNS, columns.coerceIn(3, 4)).apply()
    }

    fun getSortOrderName(): String = prefs.getString(KEY_SORT_ORDER, "NEWEST") ?: "NEWEST"

    fun setSortOrderName(name: String) {
        prefs.edit().putString(KEY_SORT_ORDER, name).apply()
    }

    private data class StarterSpec(
        val resId: Int,
        val fileName: String,
        val album: String,
        val timestamp: Long,
        val isFavorite: Boolean,
    )

    companion object {
        private const val KEY_INITIAL_SEED_DONE = "initial_seed_done_v1"
        private const val KEY_GRID_COLUMNS = "grid_columns"
        private const val KEY_SORT_ORDER = "sort_order"
    }
}
