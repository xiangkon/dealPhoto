package com.pp.photoprocessor.ui.viewer

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pp.photoprocessor.data.ai.AiImagePreprocessor
import com.pp.photoprocessor.data.ai.AiSettingsStore
import com.pp.photoprocessor.data.ai.ZhipuAiClient
import com.pp.photoprocessor.data.media.MediaStoreDataSource
import com.pp.photoprocessor.domain.model.PhotoItem
import com.pp.photoprocessor.domain.model.PhotoSortOption
import com.pp.photoprocessor.util.ColorUtils
import com.pp.photoprocessor.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AiTab {
    Analysis,
    Suggestions
}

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
    val isAiPanelVisible: Boolean = false,
    val isAiConfigured: Boolean = false,
    val aiModel: String = AiSettingsStore.DEFAULT_MODEL,
    val selectedAiTab: AiTab = AiTab.Analysis,
    val aiAnalysisText: String = "",
    val aiSuggestionText: String = "",
    val aiIsLoading: Boolean = false,
    val aiErrorMessage: String? = null,
    val errorMessage: String? = null
)

class PhotoViewerViewModel(application: Application) : AndroidViewModel(application) {
    private val dataSource = MediaStoreDataSource(application)
    private val aiSettingsStore = AiSettingsStore(application)
    private val aiClient = ZhipuAiClient()
    private var loadedAlbumId: String? = null
    private var loadedSortOption: PhotoSortOption? = null
    private var loadedBitmapPhotoId: Long? = null
    private var bitmapLoadJob: Job? = null
    private var aiSettings = aiSettingsStore.getSettings()

    private val _uiState = MutableStateFlow(PhotoViewerUiState())
    val uiState: StateFlow<PhotoViewerUiState> = _uiState.asStateFlow()

    init {
        _uiState.value = _uiState.value.copy(
            isAiConfigured = aiSettings.isConfigured,
            aiModel = aiSettings.model
        )
    }

    fun loadAlbum(albumId: String, startIndex: Int, sortOption: PhotoSortOption = PhotoSortOption()) {
        if (loadedAlbumId == albumId &&
            loadedSortOption == sortOption &&
            _uiState.value.photos.isNotEmpty()
        ) {
            return
        }
        loadedAlbumId = albumId
        loadedSortOption = sortOption
        loadedBitmapPhotoId = null

        viewModelScope.launch {
            _uiState.value = PhotoViewerUiState(
                isLoading = true,
                isAiConfigured = aiSettings.isConfigured,
                aiModel = aiSettings.model
            )
            runCatching { dataSource.getPhotos(albumId, sortOption) }
                .onSuccess { photos ->
                    val index = startIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0))
                    _uiState.value = PhotoViewerUiState(
                        photos = photos,
                        currentIndex = index,
                        isAiConfigured = aiSettings.isConfigured,
                        aiModel = aiSettings.model
                    )
                    loadBitmapForIndex(index)
                }
                .onFailure { throwable ->
                    _uiState.value = PhotoViewerUiState(
                        errorMessage = throwable.message ?: "照片读取失败",
                        isAiConfigured = aiSettings.isConfigured,
                        aiModel = aiSettings.model
                    )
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
            sampleTouchPoint = null,
            aiAnalysisText = "",
            aiSuggestionText = "",
            aiIsLoading = false,
            aiErrorMessage = null,
            selectedAiTab = AiTab.Analysis
        )
        loadBitmapForIndex(index)
    }

    fun toggleHistogram() {
        val newValue = !_uiState.value.isHistogramVisible
        _uiState.value = _uiState.value.copy(
            isHistogramVisible = newValue,
            isSamplingEnabled = if (newValue) false else _uiState.value.isSamplingEnabled,
            isAiPanelVisible = if (newValue) false else _uiState.value.isAiPanelVisible,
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
            isAiPanelVisible = if (newValue) false else _uiState.value.isAiPanelVisible,
            sampledLab = if (newValue) _uiState.value.sampledLab else null,
            sampledRgb = if (newValue) _uiState.value.sampledRgb else null,
            magnifierBitmap = if (newValue) _uiState.value.magnifierBitmap else null,
            sampleTouchPoint = if (newValue) _uiState.value.sampleTouchPoint else null
        )
    }

    fun toggleAiPanel() {
        val newValue = !_uiState.value.isAiPanelVisible
        if (!newValue) {
            _uiState.value = _uiState.value.copy(isAiPanelVisible = false)
            return
        }

        aiSettings = aiSettingsStore.getSettings()
        if (!aiSettings.isConfigured) {
            _uiState.value = _uiState.value.copy(
                isAiPanelVisible = true,
                isHistogramVisible = false,
                isSamplingEnabled = false,
                isAiConfigured = false,
                aiModel = aiSettings.model,
                aiErrorMessage = "请先返回首页，在 AI 设置中填写 API Key、选择模型并允许图片上传。"
            )
            return
        }

        _uiState.value = _uiState.value.copy(
            isAiPanelVisible = true,
            isHistogramVisible = false,
            isSamplingEnabled = false,
            sampledLab = null,
            sampledRgb = null,
            magnifierBitmap = null,
            sampleTouchPoint = null,
            selectedAiTab = AiTab.Analysis,
            isAiConfigured = true,
            aiModel = aiSettings.model,
            aiErrorMessage = null
        )
        if (_uiState.value.aiAnalysisText.isBlank()) {
            requestAiAnalysis()
        }
    }

    fun selectAiTab(tab: AiTab) {
        _uiState.value = _uiState.value.copy(selectedAiTab = tab, aiErrorMessage = null)
        if (tab == AiTab.Suggestions && _uiState.value.aiSuggestionText.isBlank()) {
            if (_uiState.value.aiAnalysisText.isBlank()) {
                _uiState.value = _uiState.value.copy(
                    selectedAiTab = AiTab.Analysis,
                    aiErrorMessage = "请先完成智能分析"
                )
            } else {
                requestAiSuggestions()
            }
        }
    }

    fun requestAiAnalysis() {
        val bitmap = _uiState.value.currentBitmap
        val photoId = currentPhotoId()
        if (bitmap == null) {
            _uiState.value = _uiState.value.copy(aiErrorMessage = "图片还在加载，请稍后重试")
            return
        }
        aiSettings = aiSettingsStore.getSettings()
        if (!aiSettings.isConfigured) {
            _uiState.value = _uiState.value.copy(
                isAiPanelVisible = true,
                isAiConfigured = false,
                aiErrorMessage = "请先返回首页完成 AI 设置。"
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                selectedAiTab = AiTab.Analysis,
                aiIsLoading = true,
                aiErrorMessage = null,
                aiAnalysisText = "",
                aiSuggestionText = ""
            )
            runCatching {
                val preparedImage = AiImagePreprocessor.prepare(bitmap)
                aiClient.analyzeImage(
                    apiKey = aiSettings.apiKey,
                    model = aiSettings.model,
                    image = preparedImage,
                    analysisPrompt = aiSettingsStore.getAnalysisPrompt()
                )
            }.onSuccess { analysis ->
                if (currentPhotoId() != photoId) return@onSuccess
                _uiState.value = _uiState.value.copy(
                    aiAnalysisText = analysis,
                    aiIsLoading = false
                )
            }.onFailure { throwable ->
                if (currentPhotoId() != photoId) return@onFailure
                _uiState.value = _uiState.value.copy(
                    aiIsLoading = false,
                    aiErrorMessage = throwable.message ?: "AI 分析失败，请稍后重试"
                )
            }
        }
    }

    fun requestAiSuggestions() {
        val analysis = _uiState.value.aiAnalysisText
        val photoId = currentPhotoId()
        if (analysis.isBlank()) {
            _uiState.value = _uiState.value.copy(
                selectedAiTab = AiTab.Analysis,
                aiErrorMessage = "请先完成智能分析"
            )
            return
        }
        aiSettings = aiSettingsStore.getSettings()
        if (!aiSettings.isConfigured) {
            _uiState.value = _uiState.value.copy(
                isAiPanelVisible = true,
                isAiConfigured = false,
                aiErrorMessage = "请先返回首页完成 AI 设置。"
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                selectedAiTab = AiTab.Suggestions,
                aiIsLoading = true,
                aiErrorMessage = null
            )
            runCatching {
                aiClient.generateSuggestions(
                    apiKey = aiSettings.apiKey,
                    model = aiSettings.model,
                    analysis = analysis,
                    improvementPrompt = aiSettingsStore.getImprovementPrompt()
                )
            }.onSuccess { suggestions ->
                if (currentPhotoId() != photoId) return@onSuccess
                _uiState.value = _uiState.value.copy(
                    aiSuggestionText = suggestions,
                    aiIsLoading = false
                )
            }.onFailure { throwable ->
                if (currentPhotoId() != photoId) return@onFailure
                _uiState.value = _uiState.value.copy(
                    aiIsLoading = false,
                    aiErrorMessage = throwable.message ?: "改进建议生成失败，请稍后重试"
                )
            }
        }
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
            magnifierBitmap = ImageUtils.createMagnifierBitmap(bitmap, bitmapX, bitmapY),
            sampleTouchPoint = point
        )
    }

    private fun loadBitmapForIndex(index: Int) {
        val photo = _uiState.value.photos.getOrNull(index) ?: return
        if (loadedBitmapPhotoId == photo.id && _uiState.value.currentBitmap != null) return
        loadedBitmapPhotoId = photo.id

        bitmapLoadJob?.cancel()
        bitmapLoadJob = viewModelScope.launch {
            // A screen/analysis-sized bitmap avoids decoding multi-dozen-megabyte originals
            // on every swipe. The original URI remains the source for exports.
            val bitmap = ImageUtils.loadBitmap(getApplication(), photo.uri, maxLongEdge = 2048)
            if (currentPhotoId() != photo.id) return@launch
            _uiState.value = _uiState.value.copy(
                currentBitmap = bitmap,
                histogramData = null
            )
            if (_uiState.value.isHistogramVisible) {
                calculateHistogram()
            }
            if (_uiState.value.isAiPanelVisible &&
                _uiState.value.isAiConfigured &&
                _uiState.value.aiAnalysisText.isBlank()
            ) {
                requestAiAnalysis()
            }
        }
    }

    private fun currentPhotoId(): Long? =
        _uiState.value.photos.getOrNull(_uiState.value.currentIndex)?.id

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
