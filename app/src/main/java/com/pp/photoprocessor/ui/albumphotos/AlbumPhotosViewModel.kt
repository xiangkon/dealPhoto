package com.pp.photoprocessor.ui.albumphotos

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pp.photoprocessor.data.media.MediaStoreDataSource
import com.pp.photoprocessor.domain.model.PhotoItem
import com.pp.photoprocessor.domain.model.PhotoSortDirection
import com.pp.photoprocessor.domain.model.PhotoSortField
import com.pp.photoprocessor.domain.model.PhotoSortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AlbumPhotosUiState(
    val isLoading: Boolean = false,
    val albumName: String = "",
    val photos: List<PhotoItem> = emptyList(),
    val sortOption: PhotoSortOption = PhotoSortOption(),
    val errorMessage: String? = null
)

class AlbumPhotosViewModel(application: Application) : AndroidViewModel(application) {
    private val dataSource = MediaStoreDataSource(application)
    private var loadedAlbumId: String? = null

    private val _uiState = MutableStateFlow(AlbumPhotosUiState())
    val uiState: StateFlow<AlbumPhotosUiState> = _uiState.asStateFlow()

    fun loadPhotos(albumId: String) {
        if (loadedAlbumId == albumId && _uiState.value.photos.isNotEmpty()) return
        loadedAlbumId = albumId

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            runCatching { dataSource.getPhotos(albumId, _uiState.value.sortOption) }
                .onSuccess { photos ->
                    _uiState.value = AlbumPhotosUiState(
                        albumName = photos.firstOrNull()?.albumName.orEmpty(),
                        photos = photos,
                        sortOption = _uiState.value.sortOption
                    )
                }
                .onFailure { throwable ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "照片读取失败"
                    )
                }
        }
    }

    fun setSortField(field: PhotoSortField) {
        val current = _uiState.value.sortOption
        updateSort(current.copy(field = field))
    }

    fun toggleSortDirection() {
        val current = _uiState.value.sortOption
        val nextDirection = if (current.direction == PhotoSortDirection.Ascending) {
            PhotoSortDirection.Descending
        } else {
            PhotoSortDirection.Ascending
        }
        updateSort(current.copy(direction = nextDirection))
    }

    private fun updateSort(sortOption: PhotoSortOption) {
        val albumId = loadedAlbumId ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                sortOption = sortOption,
                isLoading = true,
                errorMessage = null
            )
            runCatching { dataSource.getPhotos(albumId, sortOption) }
                .onSuccess { photos ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        albumName = photos.firstOrNull()?.albumName ?: _uiState.value.albumName,
                        photos = photos,
                        sortOption = sortOption
                    )
                }
                .onFailure { throwable ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "照片读取失败"
                    )
                }
        }
    }
}
