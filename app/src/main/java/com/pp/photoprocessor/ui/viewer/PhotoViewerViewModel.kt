package com.pp.photoprocessor.ui.viewer

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pp.photoprocessor.data.media.MediaStoreDataSource
import com.pp.photoprocessor.domain.model.PhotoItem
import com.pp.photoprocessor.util.ColorUtils
import com.pp.photoprocessor.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PhotoViewerUiState(
    val isLoading: Boolean = false,
    val photos: List<PhotoItem> = emptyList(),
    val currentIndex: Int = 0,
    val currentBitmap: Bitmap? = null,
    val histogramData: ImageUtils.HistogramData? = null,
    val isHistogramVisible: Boolean = false,
    val isSamplingEnabled: Boolean = false,
    val sampledLab: ColorUtils.LABColor? = null,
    val sampledRgb: ColorUtils.RGBColor? = null,
    val magnifierBitmap: Bitmap? = null,
    val sampleTouchPoint: Offset? = null,
    val errorMessage: String? = null
)

class PhotoViewerViewModel(application: Application) : AndroidViewModel(application) {
    private val dataSource = MediaStoreDataSource(application)
    private var loadedAlbumId: String? = null
    private var loadedBitmapPhotoId: Long? = null

    private val _uiState = MutableStateFlow(PhotoViewerUiState())
    val uiState: StateFlow<PhotoViewerUiState> = _uiState.asStateFlow()

    fun loadAlbum(albumId: String, startIndex: Int) {
        if (loadedAlbumId == albumId && _uiState.value.photos.isNotEmpty()) return
        loadedAlbumId = albumId

        viewModelScope.launch {
            _uiState.value = PhotoViewerUiState(isLoading = true)
            runCatching { dataSource.getPhotos(albumId) }
                .onSuccess { photos ->
                    val index = startIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0))
                    _uiState.value = PhotoViewerUiState(
                        photos = photos,
                        currentIndex = index
                    )
                    loadBitmapForIndex(index)
                }
                .onFailure { throwable ->
                    _uiState.value = PhotoViewerUiState(errorMessage = throwable.message ?: "照片读取失败")
                }
        }
    }

    fun onPageChanged(index: Int) {
        val photos = _uiState.value.photos
        if (index !in photos.indices || _uiState.value.currentIndex == index) return
        _uiState.value = _uiState.value.copy(
            currentIndex = index,
            currentBitmap = null,
            histogramData = null,
            sampledLab = null,
            sampledRgb = null,
            magnifierBitmap = null,
            sampleTouchPoint = null
        )
        loadBitmapForIndex(index)
    }

    fun toggleHistogram() {
        val newValue = !_uiState.value.isHistogramVisible
        _uiState.value = _uiState.value.copy(
            isHistogramVisible = newValue,
            isSamplingEnabled = if (newValue) false else _uiState.value.isSamplingEnabled,
            sampledLab = if (newValue) null else _uiState.value.sampledLab,
            sampledRgb = if (newValue) null else _uiState.value.sampledRgb
        )
        if (newValue && _uiState.value.histogramData == null) {
            calculateHistogram()
        }
    }

    fun toggleSampling() {
        val newValue = !_uiState.value.isSamplingEnabled
        _uiState.value = _uiState.value.copy(
            isSamplingEnabled = newValue,
            isHistogramVisible = if (newValue) false else _uiState.value.isHistogramVisible,
            sampledLab = if (newValue) _uiState.value.sampledLab else null,
            sampledRgb = if (newValue) _uiState.value.sampledRgb else null,
            magnifierBitmap = if (newValue) _uiState.value.magnifierBitmap else null,
            sampleTouchPoint = if (newValue) _uiState.value.sampleTouchPoint else null
        )
    }

    fun sampleAt(containerSize: IntSize, point: Offset) {
        val bitmap = _uiState.value.currentBitmap ?: return
        val bitmapPoint = ImageViewport(
            containerSize = containerSize,
            bitmapSize = IntSize(bitmap.width, bitmap.height)
        ).screenToBitmap(point)

        if (bitmapPoint == null) {
            _uiState.value = _uiState.value.copy(
                sampledLab = null,
                sampledRgb = null,
                magnifierBitmap = null,
                sampleTouchPoint = point
            )
            return
        }

        val bitmapX = bitmapPoint.x.toInt()
        val bitmapY = bitmapPoint.y.toInt()
        val pixel = ColorUtils.getColorAtPixel(bitmap, bitmapX, bitmapY)
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        _uiState.value = _uiState.value.copy(
            sampledRgb = ColorUtils.RGBColor(r, g, b),
            sampledLab = ColorUtils.rgbToLab(r, g, b),
            magnifierBitmap = createMagnifierBitmap(bitmap, bitmapX, bitmapY),
            sampleTouchPoint = point
        )
    }

    private fun createMagnifierBitmap(
        bitmap: Bitmap,
        centerX: Int,
        centerY: Int,
        previewSize: Int = 132,
        zoom: Float = 1.2f
    ): Bitmap {
        val sampleSize = (previewSize / zoom).toInt().coerceAtLeast(1)
        val halfSample = sampleSize / 2
        val sample = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)

        for (dy in 0 until sampleSize) {
            for (dx in 0 until sampleSize) {
                val sx = (centerX - halfSample + dx).coerceIn(0, bitmap.width - 1)
                val sy = (centerY - halfSample + dy).coerceIn(0, bitmap.height - 1)
                sample.setPixel(dx, dy, ColorUtils.getColorAtPixel(bitmap, sx, sy))
            }
        }

        return Bitmap.createScaledBitmap(sample, previewSize, previewSize, false)
    }

    private fun loadBitmapForIndex(index: Int) {
        val photo = _uiState.value.photos.getOrNull(index) ?: return
        if (loadedBitmapPhotoId == photo.id && _uiState.value.currentBitmap != null) return
        loadedBitmapPhotoId = photo.id

        viewModelScope.launch {
            val bitmap = ImageUtils.loadBitmap(getApplication(), photo.uri)
            _uiState.value = _uiState.value.copy(
                currentBitmap = bitmap,
                histogramData = null
            )
            if (_uiState.value.isHistogramVisible) {
                calculateHistogram()
            }
        }
    }

    private fun calculateHistogram() {
        val bitmap = _uiState.value.currentBitmap ?: return
        viewModelScope.launch {
            val histogram = withContext(Dispatchers.Default) {
                ImageUtils.calculateHistogram(bitmap)
            }
            _uiState.value = _uiState.value.copy(histogramData = histogram)
        }
    }
}
