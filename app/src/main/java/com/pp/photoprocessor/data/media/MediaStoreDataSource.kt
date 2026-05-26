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
        val photos = queryPhotos(albumId = null)
        photos
            .groupBy { it.albumId }
            .mapNotNull { (_, albumPhotos) ->
                val sorted = albumPhotos.sortedByDescending { it.dateTaken }
                val cover = sorted.firstOrNull() ?: return@mapNotNull null
                AlbumItem(
                    id = cover.albumId,
                    name = cover.albumName.ifBlank { "未知相册" },
                    coverUri = cover.uri,
                    photoCount = albumPhotos.size,
                    latestDateTaken = cover.dateTaken
                )
            }
            .sortedByDescending { it.latestDateTaken }
    }

    suspend fun getPhotos(
        albumId: String,
        sortOption: PhotoSortOption = PhotoSortOption()
    ): List<PhotoItem> = withContext(Dispatchers.IO) {
        queryPhotos(albumId = albumId).sortedWith(photoComparator(sortOption))
    }

    private fun photoComparator(sortOption: PhotoSortOption): Comparator<PhotoItem> {
        val comparator = when (sortOption.field) {
            PhotoSortField.Time -> compareBy<PhotoItem> { it.dateTaken }
                .thenBy { it.displayName.lowercase() }

            PhotoSortField.Name -> compareBy<PhotoItem> { it.displayName.lowercase() }
                .thenBy { it.dateTaken }
        }
        return if (sortOption.isAscending) comparator else comparator.reversed()
    }

    private fun queryPhotos(albumId: String?): List<PhotoItem> {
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
        val sortOrder = "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"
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
}
