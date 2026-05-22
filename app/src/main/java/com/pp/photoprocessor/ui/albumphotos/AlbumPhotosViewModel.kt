package com.pp.photoprocessor.ui.albumphotos

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pp.photoprocessor.data.media.MediaStoreDataSource
import com.pp.photoprocessor.domain.model.PhotoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AlbumPhotosUiState(
    val isLoading: Boolean = false,
    val albumName: String = "",
    val photos: List<PhotoItem> = emptyList(),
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
            runCatching { dataSource.getPhotos(albumId) }
                .onSuccess { photos ->
                    _uiState.value = AlbumPhotosUiState(
                        albumName = photos.firstOrNull()?.albumName.orEmpty(),
                        photos = photos
                    )
                }
                .onFailure { throwable ->
                    _uiState.value = AlbumPhotosUiState(errorMessage = throwable.message ?: "照片读取失败")
                }
        }
    }
}
