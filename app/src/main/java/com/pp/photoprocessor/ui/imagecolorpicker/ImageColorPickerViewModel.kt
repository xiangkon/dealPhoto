package com.pp.photoprocessor.ui.imagecolorpicker

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pp.photoprocessor.domain.model.ImageItem
import com.pp.photoprocessor.util.ColorUtils
import com.pp.photoprocessor.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ImageColorPickerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("image_color_picker", Application.MODE_PRIVATE)

    private val _image = MutableStateFlow<ImageItem?>(null)
    val image: StateFlow<ImageItem?> = _image.asStateFlow()

    private val _bitmap = MutableStateFlow<Bitmap?>(null)
    val bitmap: StateFlow<Bitmap?> = _bitmap.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentLabColor = MutableStateFlow<ColorUtils.LABColor?>(null)
    val currentLabColor: StateFlow<ColorUtils.LABColor?> = _currentLabColor.asStateFlow()

    // Sampled pixel color (for crosshair complementary color)
    private val _sampledPixelColor = MutableStateFlow<Int?>(null)
    val sampledPixelColor: StateFlow<Int?> = _sampledPixelColor.asStateFlow()

    private val _isTouching = MutableStateFlow(false)
    val isTouching: StateFlow<Boolean> = _isTouching.asStateFlow()

    private val _touchX = MutableStateFlow(0f)
    val touchX: StateFlow<Float> = _touchX.asStateFlow()

    private val _touchY = MutableStateFlow(0f)
    val touchY: StateFlow<Float> = _touchY.asStateFlow()

    // Image display info for coordinate mapping
    private val _imageDisplayOffsetX = MutableStateFlow(0f)
    val imageDisplayOffsetX: StateFlow<Float> = _imageDisplayOffsetX.asStateFlow()

    private val _imageDisplayOffsetY = MutableStateFlow(0f)
    val imageDisplayOffsetY: StateFlow<Float> = _imageDisplayOffsetY.asStateFlow()

    private val _imageDisplayScale = MutableStateFlow(1f)
    val imageDisplayScale: StateFlow<Float> = _imageDisplayScale.asStateFlow()

    private val _histogramData = MutableStateFlow<ImageUtils.HistogramData?>(null)
    val histogramData: StateFlow<ImageUtils.HistogramData?> = _histogramData.asStateFlow()

    fun loadImage(uri: Uri, name: String, path: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _image.value = ImageItem(uri, name, path)

            withContext(Dispatchers.IO) {
                val bitmap = ImageUtils.loadBitmap(getApplication(), uri)
                _bitmap.value = bitmap
                bitmap?.let { _histogramData.value = ImageUtils.calculateHistogram(it) }
            }
            _isLoading.value = false
        }
    }

    fun setImageDisplayInfo(offsetX: Float, offsetY: Float, scale: Float) {
        _imageDisplayOffsetX.value = offsetX
        _imageDisplayOffsetY.value = offsetY
        _imageDisplayScale.value = scale
    }

    fun updateTouchPosition(x: Float, y: Float) {
        _touchX.value = x
        _touchY.value = y
    }

    fun setTouching(isTouching: Boolean) {
        _isTouching.value = isTouching
        // Keep colors displayed after sampling ends
    }

    fun sampleColorAtPoint(screenX: Float, screenY: Float) {
        val bmp = _bitmap.value ?: return
        val scale = _imageDisplayScale.value
        val offsetX = _imageDisplayOffsetX.value
        val offsetY = _imageDisplayOffsetY.value

        // Convert screen coordinates to bitmap coordinates
        val bitmapXFloat = (screenX - offsetX) / scale
        val bitmapYFloat = (screenY - offsetY) / scale

        if (bitmapXFloat < 0f || bitmapYFloat < 0f ||
            bitmapXFloat >= bmp.width || bitmapYFloat >= bmp.height
        ) {
            _sampledPixelColor.value = null
            _currentLabColor.value = null
            return
        }

        val bitmapX = bitmapXFloat.toInt().coerceIn(0, bmp.width - 1)
        val bitmapY = bitmapYFloat.toInt().coerceIn(0, bmp.height - 1)

        val pixel = ColorUtils.getColorAtPixel(bmp, bitmapX, bitmapY)
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF

        val rgbColor = android.graphics.Color.rgb(r, g, b)
        _sampledPixelColor.value = rgbColor
        _currentLabColor.value = ColorUtils.rgbToLab(r, g, b)

    }

    fun getMagnifierBitmap(centerX: Float, centerY: Float, size: Int, zoom: Int): Bitmap? {
        val bmp = _bitmap.value ?: return null
        val scale = _imageDisplayScale.value
        val offsetX = _imageDisplayOffsetX.value
        val offsetY = _imageDisplayOffsetY.value

        // Convert screen coordinates to bitmap coordinates
        val bitmapXFloat = (centerX - offsetX) / scale
        val bitmapYFloat = (centerY - offsetY) / scale

        if (bitmapXFloat < 0f || bitmapYFloat < 0f ||
            bitmapXFloat >= bmp.width || bitmapYFloat >= bmp.height
        ) {
            return null
        }

        val bitmapX = bitmapXFloat.toInt()
        val bitmapY = bitmapYFloat.toInt()

        val sampleSize = (size / zoom).toInt()
        val halfSample = sampleSize / 2

        // Create magnified bitmap
        val result = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)

        for (dy in 0 until sampleSize) {
            for (dx in 0 until sampleSize) {
                val sx = (bitmapX - halfSample + dx).coerceIn(0, bmp.width - 1)
                val sy = (bitmapY - halfSample + dy).coerceIn(0, bmp.height - 1)
                result.setPixel(dx, dy, ColorUtils.getColorAtPixel(bmp, sx, sy))
            }
        }

        return result
    }

    fun clearImage() {
        _bitmap.value = null
        _image.value = null
        _currentLabColor.value = null
        _sampledPixelColor.value = null
        _isTouching.value = false
        _histogramData.value = null
    }
}
