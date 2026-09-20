package com.pp.photoprocessor.data.media

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.pp.photoprocessor.domain.model.AlbumItem
import com.pp.photoprocessor.domain.model.PhotoItem
import com.pp.photoprocessor.domain.model.PhotoSortField
import com.pp.photoprocessor.domain.model.PhotoSortOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreDataSource(private val context: Context) {

    suspend fun getAlbums(): List<AlbumItem> = withContext(Dispatchers.IO) {
        queryAlbums()
    }

    suspend fun getPhotos(
        albumId: String,
        sortOption: PhotoSortOption = PhotoSortOption()
    ): List<PhotoItem> = withContext(Dispatchers.IO) {
        queryPhotos(albumId = albumId, sortOption = sortOption)
    }

    private fun queryPhotos(albumId: String?, sortOption: PhotoSortOption = PhotoSortOption()): List<PhotoItem> {
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED
        )
        val selection = albumId?.let { "${MediaStore.Images.Media.BUCKET_ID}=?" }
        val selectionArgs = albumId?.let { arrayOf(it) }
        val direction = if (sortOption.isAscending) "ASC" else "DESC"
        val sortOrder = when (sortOption.field) {
            PhotoSortField.Time ->
                "${MediaStore.Images.Media.DATE_TAKEN} $direction, ${MediaStore.Images.Media.DATE_ADDED} $direction, ${MediaStore.Images.Media._ID} $direction"
            PhotoSortField.Name ->
                "${MediaStore.Images.Media.DISPLAY_NAME} COLLATE NOCASE $direction, ${MediaStore.Images.Media.DATE_TAKEN} $direction"
        }
        val photos = mutableListOf<PhotoItem>()

        context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val bucketIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            val bucketNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val dateTakenColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val dateTaken = cursor.getLong(dateTakenColumn).takeIf { it > 0 }
                    ?: cursor.getLong(dateAddedColumn) * 1000L

                photos += PhotoItem(
                    id = id,
                    albumId = cursor.getString(bucketIdColumn).orEmpty(),
                    albumName = cursor.getString(bucketNameColumn).orEmpty(),
                    uri = ContentUris.withAppendedId(collection, id),
                    displayName = cursor.getString(nameColumn).orEmpty(),
                    width = cursor.getInt(widthColumn),
                    height = cursor.getInt(heightColumn),
                    dateTaken = dateTaken
                )
            }
        }

        return photos
    }

    private fun queryAlbums(): List<AlbumItem> {
        data class AlbumAccumulator(
            val id: String,
            var name: String,
            var coverId: Long,
            var photoCount: Int,
            var latestDateTaken: Long
        )

        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED
        )
        val albums = LinkedHashMap<String, AlbumAccumulator>()
        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val bucketIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            val bucketNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val dateTakenColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val bucketId = cursor.getString(bucketIdColumn).orEmpty()
                val imageId = cursor.getLong(idColumn)
                val dateTaken = cursor.getLong(dateTakenColumn).takeIf { it > 0 }
                    ?: cursor.getLong(dateAddedColumn) * 1000L
                val album = albums[bucketId]
                if (album == null) {
                    albums[bucketId] = AlbumAccumulator(
                        id = bucketId,
                        name = cursor.getString(bucketNameColumn).orEmpty(),
                        coverId = imageId,
                        photoCount = 1,
                        latestDateTaken = dateTaken
                    )
                } else {
                    album.photoCount++
                    if (dateTaken > album.latestDateTaken) {
                        album.latestDateTaken = dateTaken
                        album.coverId = imageId
                    }
                }
            }
        }
        return albums.values.map { album ->
            AlbumItem(
                id = album.id,
                name = album.name.ifBlank { "未知相册" },
                coverUri = ContentUris.withAppendedId(collection, album.coverId),
                photoCount = album.photoCount,
                latestDateTaken = album.latestDateTaken
            )
        }.sortedByDescending { it.latestDateTaken }
    }
}
