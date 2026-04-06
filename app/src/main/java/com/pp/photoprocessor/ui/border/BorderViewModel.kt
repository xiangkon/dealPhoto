package com.pp.photoprocessor.ui.border

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pp.photoprocessor.data.local.BorderDataStore
import com.pp.photoprocessor.data.local.LogoDataStore
import com.pp.photoprocessor.domain.model.ExifData
import com.pp.photoprocessor.domain.model.ImageItem
import com.pp.photoprocessor.domain.model.LogoItem
import com.pp.photoprocessor.util.ImageUtils
import com.pp.photoprocessor.util.ImageUtils.BorderParams
import com.pp.photoprocessor.util.ImageUtils.ExifPosition
import com.pp.photoprocessor.util.ImageUtils.LogoPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BorderViewModel(application: Application) : AndroidViewModel(application) {

    private val logoDataStore = LogoDataStore(application)
    private val borderDataStore = BorderDataStore(application)

    init {
        viewModelScope.launch {
            val settings = borderDataStore.settings.first()
            _leftRightTopRatio.value = settings.leftRightTopRatio
            _bottomRatio.value = settings.bottomRatio
            _logoScale.value = settings.logoScale
            _logoPosition.value = settings.logoPosition
            _showExif.value = settings.showExif
            _showLogo.value = settings.showLogo
            _fontSize.value = settings.fontSize
            _exifPosition.value = settings.exifPosition
            _borderColor.value = settings.borderColor
        }
    }

    // Image state
    private val _images = MutableStateFlow<List<ImageItem>>(emptyList())
    val images: StateFlow<List<ImageItem>> = _images.asStateFlow()

    private val _currentBitmap = MutableStateFlow<Bitmap?>(null)
    val currentBitmap: StateFlow<Bitmap?> = _currentBitmap.asStateFlow()

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    // EXIF state
    private val _exifData = MutableStateFlow(ExifData())
    val exifData: StateFlow<ExifData> = _exifData.asStateFlow()

    // Logo state
    val logos: StateFlow<List<LogoItem>> = logoDataStore.logos
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedLogo = MutableStateFlow<LogoItem?>(null)
    val selectedLogo: StateFlow<LogoItem?> = _selectedLogo.asStateFlow()

    private val _selectedLogoBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedLogoBitmap: StateFlow<Bitmap?> = _selectedLogoBitmap.asStateFlow()

    // Border params
    private val _leftRightTopRatio = MutableStateFlow(0.05f)
    val leftRightTopRatio: StateFlow<Float> = _leftRightTopRatio.asStateFlow()

    private val _bottomRatio = MutableStateFlow(0.15f)
    val bottomRatio: StateFlow<Float> = _bottomRatio.asStateFlow()

    private val _logoScale = MutableStateFlow(0.1f)
    val logoScale: StateFlow<Float> = _logoScale.asStateFlow()

    private val _logoPosition = MutableStateFlow(LogoPosition.CENTER)
    val logoPosition: StateFlow<LogoPosition> = _logoPosition.asStateFlow()

    private val _showExif = MutableStateFlow(true)
    val showExif: StateFlow<Boolean> = _showExif.asStateFlow()

    private val _showLogo = MutableStateFlow(true)
    val showLogo: StateFlow<Boolean> = _showLogo.asStateFlow()

    private val _fontSize = MutableStateFlow(14f)
    val fontSize: StateFlow<Float> = _fontSize.asStateFlow()

    private val _exifPosition = MutableStateFlow(ExifPosition.RIGHT)
    val exifPosition: StateFlow<ExifPosition> = _exifPosition.asStateFlow()

    private val _borderColor = MutableStateFlow(Color.WHITE)
    val borderColor: StateFlow<Int> = _borderColor.asStateFlow()

    // UI state
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _saveSuccess = MutableStateFlow(false)
    val saveSuccess: StateFlow<Boolean> = _saveSuccess.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _saveQuality = MutableStateFlow(95)
    val saveQuality: StateFlow<Int> = _saveQuality.asStateFlow()

    fun loadImages(uris: List<Uri>) {
        viewModelScope.launch {
            _isLoading.value = true
            val items = uris.mapNotNull { uri ->
                val context = getApplication<Application>()
                val name = getFileName(context, uri)
                val path = uri.toString()
                if (name.isNotEmpty()) ImageItem(uri, name, path) else null
            }.take(20)
            _images.value = items

            if (items.isNotEmpty()) {
                loadBitmapAndExif(items[0].uri)
            }
            _isLoading.value = false
        }
    }

    private suspend fun loadBitmapAndExif(uri: Uri) {
        withContext(Dispatchers.IO) {
            val (bitmap, exif) = ImageUtils.loadBitmapWithExif(getApplication(), uri)
            _currentBitmap.value = bitmap
            _exifData.value = exif
            updatePreview()
        }
    }

    fun updateBorderRatios(leftRightTop: Float, bottom: Float) {
        _leftRightTopRatio.value = leftRightTop.coerceIn(0.01f, 0.3f)
        _bottomRatio.value = bottom.coerceIn(0.01f, 0.3f)
        viewModelScope.launch {
            borderDataStore.updateLeftRightTopRatio(_leftRightTopRatio.value)
            borderDataStore.updateBottomRatio(_bottomRatio.value)
        }
        updatePreview()
    }

    fun updateLogoScale(scale: Float) {
        _logoScale.value = scale.coerceIn(0.01f, 0.3f)
        viewModelScope.launch {
            borderDataStore.updateLogoScale(_logoScale.value)
        }
        updatePreview()
    }

    fun updateLogoPosition(position: LogoPosition) {
        _logoPosition.value = position
        viewModelScope.launch {
            borderDataStore.updateLogoPosition(position)
        }
        updatePreview()
    }

    fun updateShowExif(show: Boolean) {
        _showExif.value = show
        viewModelScope.launch {
            borderDataStore.updateShowExif(show)
        }
        updatePreview()
    }

    fun updateShowLogo(show: Boolean) {
        _showLogo.value = show
        viewModelScope.launch {
            borderDataStore.updateShowLogo(show)
        }
        updatePreview()
    }

    fun updateExifData(exif: ExifData) {
        _exifData.value = exif
        updatePreview()
    }

    fun updateFontSize(size: Float) {
        _fontSize.value = size.coerceIn(8f, 100f)
        viewModelScope.launch {
            borderDataStore.updateFontSize(_fontSize.value)
        }
        updatePreview()
    }

    fun updateExifPosition(position: ExifPosition) {
        _exifPosition.value = position
        viewModelScope.launch {
            borderDataStore.updateExifPosition(position)
        }
        updatePreview()
    }

    fun updateBorderColor(color: Int) {
        _borderColor.value = color
        viewModelScope.launch {
            borderDataStore.updateBorderColor(color)
        }
        updatePreview()
    }

    fun updateSaveQuality(quality: Int) {
        _saveQuality.value = quality.coerceIn(50, 100)
    }

    fun selectLogo(logo: LogoItem?) {
        _selectedLogo.value = logo
        viewModelScope.launch {
            logo?.let {
                _selectedLogoBitmap.value = ImageUtils.loadBitmap(getApplication(), it.uri)
                updatePreview()
            }
        }
    }

    fun addLogo(name: String, uri: Uri) {
        viewModelScope.launch {
            logoDataStore.addLogo(name, uri)
        }
    }

    fun removeLogo(id: String) {
        viewModelScope.launch {
            logoDataStore.removeLogo(id)
            if (_selectedLogo.value?.id == id) {
                _selectedLogo.value = null
                _selectedLogoBitmap.value = null
                updatePreview()
            }
        }
    }

    fun updateExifField(field: String, value: String) {
        _exifData.value = when (field) {
            "focalLength" -> _exifData.value.copy(focalLength = value)
            "shutterSpeed" -> _exifData.value.copy(shutterSpeed = value)
            "aperture" -> _exifData.value.copy(aperture = value)
            "iso" -> _exifData.value.copy(iso = value)
            else -> _exifData.value
        }
        updatePreview()
    }

    private fun updatePreview() {
        viewModelScope.launch(Dispatchers.Default) {
            val bitmap = _currentBitmap.value ?: return@launch
            val logo = _selectedLogoBitmap.value

            val params = BorderParams(
                leftRightTopRatio = _leftRightTopRatio.value,
                bottomRatio = _bottomRatio.value,
                logoScale = _logoScale.value,
                logoPosition = _logoPosition.value,
                showExif = _showExif.value,
                showLogo = _showLogo.value,
                exifData = _exifData.value,
                fontSize = _fontSize.value,
                exifPosition = _exifPosition.value,
                borderColor = _borderColor.value
            )

            val preview = ImageUtils.applyBorder(bitmap, logo, params)
            _previewBitmap.value = preview
        }
    }

    fun saveImage(overwrite: Boolean) {
        viewModelScope.launch {
            _isLoading.value = true
            val images = _images.value
            if (images.isEmpty()) {
                _errorMessage.value = "No images to save"
                _isLoading.value = false
                return@launch
            }

            val logo = _selectedLogoBitmap.value
            val params = BorderParams(
                leftRightTopRatio = _leftRightTopRatio.value,
                bottomRatio = _bottomRatio.value,
                logoScale = _logoScale.value,
                logoPosition = _logoPosition.value,
                showExif = _showExif.value,
                showLogo = _showLogo.value,
                exifData = _exifData.value,
                fontSize = _fontSize.value,
                exifPosition = _exifPosition.value,
                borderColor = _borderColor.value
            )

            var successCount = 0
            var failCount = 0

            for (imageItem in images) {
                val (bitmap, _) = withContext(Dispatchers.IO) {
                    ImageUtils.loadBitmapWithExif(getApplication(), imageItem.uri)
                }

                if (bitmap != null) {
                    val borderedBitmap = ImageUtils.applyBorder(bitmap, logo, params)
                    val result = withContext(Dispatchers.IO) {
                        ImageUtils.saveImage(
                            getApplication(),
                            borderedBitmap,
                            imageItem.uri,
                            overwrite,
                            _saveQuality.value
                        )
                    }
                    if (result != null) {
                        successCount++
                    } else {
                        failCount++
                    }
                } else {
                    failCount++
                }
            }

            if (successCount > 0) {
                _saveSuccess.value = true
            }
            if (failCount > 0) {
                _errorMessage.value = "Failed to save $failCount image(s)"
            }
            _isLoading.value = false
        }
    }

    fun clearSaveSuccess() {
        _saveSuccess.value = false
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun getFileName(context: android.content.Context, uri: Uri): String {
        var name = ""
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.MediaStore.Images.Media.DISPLAY_NAME)
            if (nameIndex >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(nameIndex) ?: ""
            }
        }
        return name
    }
}
