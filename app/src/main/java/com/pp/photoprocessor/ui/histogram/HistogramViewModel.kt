package com.pp.photoprocessor.ui.histogram

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pp.photoprocessor.domain.model.ImageItem
import com.pp.photoprocessor.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HistogramMode {
    LUMINANCE,
    RED,
    GREEN,
    BLUE
}

class HistogramViewModel(application: Application) : AndroidViewModel(application) {

    private val _image = MutableStateFlow<ImageItem?>(null)
    val image: StateFlow<ImageItem?> = _image.asStateFlow()

    private val _bitmap = MutableStateFlow<Bitmap?>(null)
    val bitmap: StateFlow<Bitmap?> = _bitmap.asStateFlow()

    private val _histogramData = MutableStateFlow<ImageUtils.HistogramData?>(null)
    val histogramData: StateFlow<ImageUtils.HistogramData?> = _histogramData.asStateFlow()

    private val _histogramMode = MutableStateFlow(HistogramMode.LUMINANCE)
    val histogramMode: StateFlow<HistogramMode> = _histogramMode.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun loadImage(uri: Uri, name: String, path: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _image.value = ImageItem(uri, name, path)

            withContext(Dispatchers.IO) {
                val bitmap = ImageUtils.loadBitmap(getApplication(), uri)
                _bitmap.value = bitmap

                bitmap?.let {
                    val histogram = ImageUtils.calculateHistogram(it)
                    _histogramData.value = histogram
                }
            }
            _isLoading.value = false
        }
    }

    fun setHistogramMode(mode: HistogramMode) {
        _histogramMode.value = mode
    }
}
