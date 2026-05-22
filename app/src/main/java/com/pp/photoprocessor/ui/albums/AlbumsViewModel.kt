package com.pp.photoprocessor.ui.albums

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pp.photoprocessor.data.media.MediaStoreDataSource
import com.pp.photoprocessor.domain.model.AlbumItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AlbumsUiState(
    val isLoading: Boolean = false,
    val albums: List<AlbumItem> = emptyList(),
    val errorMessage: String? = null
)

class AlbumsViewModel(application: Application) : AndroidViewModel(application) {
    private val dataSource = MediaStoreDataSource(application)

    private val _uiState = MutableStateFlow(AlbumsUiState())
    val uiState: StateFlow<AlbumsUiState> = _uiState.asStateFlow()

    fun loadAlbums() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            runCatching { dataSource.getAlbums() }
                .onSuccess { albums ->
                    _uiState.value = AlbumsUiState(albums = albums)
                }
                .onFailure { throwable ->
                    _uiState.value = AlbumsUiState(errorMessage = throwable.message ?: "相册读取失败")
                }
        }
    }
}
