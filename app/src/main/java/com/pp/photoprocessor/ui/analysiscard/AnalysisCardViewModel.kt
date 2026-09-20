package com.pp.photoprocessor.ui.analysiscard

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pp.photoprocessor.data.ai.AiImagePreprocessor
import com.pp.photoprocessor.data.ai.AiSettingsStore
import com.pp.photoprocessor.data.ai.ZhipuAiClient
import com.pp.photoprocessor.data.analysis.AnalysisCardRepository
import com.pp.photoprocessor.domain.model.AnalysisCardProject
import com.pp.photoprocessor.domain.model.AnalysisSource
import com.pp.photoprocessor.domain.model.AnalysisLimits
import com.pp.photoprocessor.domain.model.ColorSamplePoint
import com.pp.photoprocessor.domain.model.TonalSamplePoint
import com.pp.photoprocessor.util.AnalysisCardRenderer
import com.pp.photoprocessor.util.ColorScienceUtils
import com.pp.photoprocessor.util.GrayscaleUtils
import com.pp.photoprocessor.util.ImageUtils
import com.pp.photoprocessor.util.ZoneSystemUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AnalysisCardStep { PREPARING, COLOR, TONAL, ANALYSIS, PREVIEW }

data class AnalysisCardUiState(
    val step: AnalysisCardStep = AnalysisCardStep.PREPARING,
    val sourceBitmap: Bitmap? = null,
    val grayscaleBitmap: Bitmap? = null,
    val histogram: ImageUtils.HistogramData? = null,
    val colorPoints: List<ColorSamplePoint> = emptyList(),
    val tonalPoints: List<TonalSamplePoint> = emptyList(),
    val selectedTonalZones: Set<Int> = emptySet(),
    val tonalOverlayAlpha: Float = 0.45f,
    val tonalOverlayBitmap: Bitmap? = null,
    val isZoneOverlayLoading: Boolean = false,
    val selectedColorPointId: String? = null,
    val selectedTonalPointId: String? = null,
    val analysisText: String = "",
    val analysisSource: AnalysisSource = AnalysisSource.MANUAL,
    val isAiAnalyzing: Boolean = false,
    val showRegenerateConfirmation: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val isSaving: Boolean = false,
    val savedUri: Uri? = null,
    val isEditing: Boolean = false,
    val error: String? = null
)

class AnalysisCardViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AnalysisCardRepository(application)
    private val aiSettingsStore = AiSettingsStore(application)
    private val aiClient = ZhipuAiClient()
    private val _uiState = MutableStateFlow(AnalysisCardUiState())
    val uiState: StateFlow<AnalysisCardUiState> = _uiState.asStateFlow()

    private var sourceUri = ""
    private var sourceDisplayName = "Photo"
    private var projectId = ""
    private var createdAt = 0L
    private var renderedUri: String? = null
    private var loadedSourceUri: String? = null
    private var lastAiText: String? = null
    private var zoneOverlayJob: Job? = null

    fun prepare(uri: String, displayName: String) {
        if (loadedSourceUri == uri) return
        loadedSourceUri = uri
        sourceUri = uri
        sourceDisplayName = displayName.ifBlank { "Photo" }
        viewModelScope.launch {
            _uiState.value = AnalysisCardUiState(step = AnalysisCardStep.PREPARING)
            runCatching {
                val bitmap = ImageUtils.loadBitmap(getApplication(), Uri.parse(uri), maxLongEdge = 2048)
                    ?: error("原始照片已不存在，无法继续编辑此分析卡。")
                val existing = repository.findBySource(uri)
                val grayscale = withContext(Dispatchers.Default) { GrayscaleUtils.create(bitmap) }
                val histogram = withContext(Dispatchers.Default) { ImageUtils.calculateHistogram(bitmap) }
                Triple(bitmap, grayscale, histogram) to existing
            }.onSuccess { (prepared, existing) ->
                val (bitmap, grayscale, histogram) = prepared
                val now = System.currentTimeMillis()
                projectId = existing?.id ?: UUID.randomUUID().toString()
                createdAt = existing?.createdAt ?: now
                renderedUri = existing?.renderedImageUri
                lastAiText = existing?.analysisText?.takeIf { existing.analysisSource == AnalysisSource.AI_ASSISTED }
                val automaticZones = ZoneSystemUtils.dominantZones(histogram.tonalZones).toSet()
                val selectedZones = existing?.visibleTonalZones
                    ?.takeIf { it.isNotEmpty() }
                    ?.toSet()
                    ?: automaticZones
                _uiState.value = AnalysisCardUiState(
                    step = AnalysisCardStep.COLOR,
                    sourceBitmap = bitmap,
                    grayscaleBitmap = grayscale,
                    histogram = histogram,
                    colorPoints = existing?.colorPoints.orEmpty(),
                    tonalPoints = existing?.tonalPoints.orEmpty(),
                    selectedTonalZones = selectedZones,
                    tonalOverlayAlpha = existing?.tonalOverlayAlpha ?: 0.45f,
                    analysisText = existing?.analysisText.orEmpty(),
                    analysisSource = existing?.analysisSource ?: AnalysisSource.MANUAL,
                    isEditing = existing != null
                )
                if (selectedZones.isNotEmpty()) refreshZoneOverlay()
            }.onFailure { error -> _uiState.value = _uiState.value.copy(error = error.message ?: "分析卡准备失败") }
        }
    }

    fun addOrSelectColor(x: Float, y: Float) {
        val state = _uiState.value
        val bitmap = state.sourceBitmap ?: return
        val nearest = state.colorPoints.minByOrNull { distanceSquared(it.xNormalized, it.yNormalized, x, y) }
            ?.takeIf { distanceSquared(it.xNormalized, it.yNormalized, x, y) < 0.0025f }
        if (nearest != null) {
            _uiState.value = state.copy(selectedColorPointId = nearest.id)
        } else if (state.colorPoints.size < AnalysisLimits.MAX_COLOR_POINTS) {
            val point = ColorScienceUtils.sampleColor(bitmap, x, y)
            _uiState.value = state.copy(colorPoints = state.colorPoints + point, selectedColorPointId = point.id, previewBitmap = null)
        }
    }

    fun moveColor(id: String, x: Float, y: Float) {
        val bitmap = _uiState.value.sourceBitmap ?: return
        val current = _uiState.value.colorPoints.firstOrNull { it.id == id } ?: return
        val oldX = (current.xNormalized * (bitmap.width - 1)).toInt()
        val oldY = (current.yNormalized * (bitmap.height - 1)).toInt()
        val newX = (x.coerceIn(0f, 1f) * (bitmap.width - 1)).toInt()
        val newY = (y.coerceIn(0f, 1f) * (bitmap.height - 1)).toInt()
        if (oldX == newX && oldY == newY) {
            if (_uiState.value.selectedColorPointId != id) {
                _uiState.value = _uiState.value.copy(selectedColorPointId = id)
            }
            return
        }
        _uiState.value = _uiState.value.copy(
            colorPoints = _uiState.value.colorPoints.map { if (it.id == id) ColorScienceUtils.sampleColor(bitmap, x, y, id) else it },
            selectedColorPointId = id,
            previewBitmap = null
        )
    }

    fun removeSelectedColor() {
        val id = _uiState.value.selectedColorPointId ?: return
        _uiState.value = _uiState.value.copy(colorPoints = _uiState.value.colorPoints.filterNot { it.id == id }, selectedColorPointId = null, previewBitmap = null)
    }

    fun addOrSelectTonal(x: Float, y: Float) {
        val state = _uiState.value
        val bitmap = state.sourceBitmap ?: return
        val nearest = state.tonalPoints.minByOrNull { distanceSquared(it.xNormalized, it.yNormalized, x, y) }
            ?.takeIf { distanceSquared(it.xNormalized, it.yNormalized, x, y) < 0.0025f }
        if (nearest != null) {
            _uiState.value = state.copy(selectedTonalPointId = nearest.id)
        } else if (state.tonalPoints.size < AnalysisLimits.MAX_TONAL_POINTS) {
            val point = ZoneSystemUtils.sample(bitmap, x, y)
            _uiState.value = state.copy(tonalPoints = state.tonalPoints + point, selectedTonalPointId = point.id, previewBitmap = null)
        }
    }

    fun moveTonal(id: String, x: Float, y: Float) {
        val bitmap = _uiState.value.sourceBitmap ?: return
        val current = _uiState.value.tonalPoints.firstOrNull { it.id == id } ?: return
        val oldX = (current.xNormalized * (bitmap.width - 1)).toInt()
        val oldY = (current.yNormalized * (bitmap.height - 1)).toInt()
        val newX = (x.coerceIn(0f, 1f) * (bitmap.width - 1)).toInt()
        val newY = (y.coerceIn(0f, 1f) * (bitmap.height - 1)).toInt()
        if (oldX == newX && oldY == newY) {
            if (_uiState.value.selectedTonalPointId != id) {
                _uiState.value = _uiState.value.copy(selectedTonalPointId = id)
            }
            return
        }
        _uiState.value = _uiState.value.copy(
            tonalPoints = _uiState.value.tonalPoints.map { if (it.id == id) ZoneSystemUtils.sample(bitmap, x, y, id) else it },
            selectedTonalPointId = id,
            previewBitmap = null
        )
    }

    fun removeSelectedTonal() {
        val id = _uiState.value.selectedTonalPointId ?: return
        _uiState.value = _uiState.value.copy(tonalPoints = _uiState.value.tonalPoints.filterNot { it.id == id }, selectedTonalPointId = null, previewBitmap = null)
    }

    fun toggleTonalZone(zone: Int) {
        if (zone !in 0..10) return
        val selected = _uiState.value.selectedTonalZones.toMutableSet().apply {
            if (!add(zone)) remove(zone)
        }
        _uiState.value = _uiState.value.copy(selectedTonalZones = selected, previewBitmap = null)
        refreshZoneOverlay()
    }

    fun clearTonalZones() {
        zoneOverlayJob?.cancel()
        _uiState.value = _uiState.value.copy(
            selectedTonalZones = emptySet(),
            tonalOverlayBitmap = null,
            isZoneOverlayLoading = false,
            previewBitmap = null
        )
    }

    fun updateTonalOverlayAlpha(alpha: Float) {
        _uiState.value = _uiState.value.copy(
            tonalOverlayAlpha = alpha.coerceIn(0.15f, 0.85f),
            previewBitmap = null
        )
    }

    private fun refreshZoneOverlay() {
        val bitmap = _uiState.value.sourceBitmap ?: return
        val zones = _uiState.value.selectedTonalZones
        zoneOverlayJob?.cancel()
        if (zones.isEmpty()) {
            _uiState.value = _uiState.value.copy(tonalOverlayBitmap = null, isZoneOverlayLoading = false)
            return
        }
        zoneOverlayJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isZoneOverlayLoading = true)
            val overlay = withContext(Dispatchers.Default) { ZoneSystemUtils.createZoneOverlay(bitmap, zones) }
            if (_uiState.value.selectedTonalZones == zones) {
                _uiState.value = _uiState.value.copy(tonalOverlayBitmap = overlay, isZoneOverlayLoading = false)
            }
        }
    }

    fun updateAnalysisText(text: String) {
        if (text.length > 800) return
        val source = if (_uiState.value.analysisSource == AnalysisSource.AI_ASSISTED) AnalysisSource.AI_ASSISTED else AnalysisSource.MANUAL
        _uiState.value = _uiState.value.copy(analysisText = text, analysisSource = source, previewBitmap = null)
    }

    fun requestAiAnalysis() {
        val text = _uiState.value.analysisText
        if (text.isNotBlank() && (lastAiText == null || text != lastAiText)) {
            _uiState.value = _uiState.value.copy(showRegenerateConfirmation = true)
        } else {
            performAiAnalysis()
        }
    }

    fun confirmAiRegeneration(confirm: Boolean) {
        _uiState.value = _uiState.value.copy(showRegenerateConfirmation = false)
        if (confirm) performAiAnalysis()
    }

    private fun performAiAnalysis() {
        val bitmap = _uiState.value.sourceBitmap ?: return
        val settings = aiSettingsStore.getSettings()
        if (!settings.isConfigured) {
            _uiState.value = _uiState.value.copy(error = "请先返回首页，在 AI 设置中填写 API Key、选择模型并允许图片上传。")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAiAnalyzing = true, error = null)
            runCatching {
                val prepared = AiImagePreprocessor.prepare(bitmap)
                aiClient.analyzeImage(settings.apiKey, settings.model, prepared, aiSettingsStore.getAnalysisPrompt())
            }.onSuccess { result ->
                if (result.length > 800) {
                    _uiState.value = _uiState.value.copy(isAiAnalyzing = false, error = "AI 返回内容超过 800 字符，请调整提示词后重试；当前文字已保留。")
                } else {
                    lastAiText = result
                    _uiState.value = _uiState.value.copy(analysisText = result, analysisSource = AnalysisSource.AI_ASSISTED, isAiAnalyzing = false, previewBitmap = null)
                }
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(isAiAnalyzing = false, error = error.message ?: "AI 分析失败，当前文字已保留。")
            }
        }
    }

    fun goTo(step: AnalysisCardStep) {
        if (step == AnalysisCardStep.PREVIEW) renderPreview() else _uiState.value = _uiState.value.copy(step = step, error = null)
    }

    fun next() = when (_uiState.value.step) {
        AnalysisCardStep.COLOR -> goTo(AnalysisCardStep.TONAL)
        AnalysisCardStep.TONAL -> goTo(AnalysisCardStep.ANALYSIS)
        AnalysisCardStep.ANALYSIS -> goTo(AnalysisCardStep.PREVIEW)
        else -> Unit
    }

    fun previous() = when (_uiState.value.step) {
        AnalysisCardStep.TONAL -> goTo(AnalysisCardStep.COLOR)
        AnalysisCardStep.ANALYSIS -> goTo(AnalysisCardStep.TONAL)
        AnalysisCardStep.PREVIEW -> goTo(AnalysisCardStep.ANALYSIS)
        else -> Unit
    }

    private fun renderPreview() {
        val state = _uiState.value
        val source = state.sourceBitmap ?: return
        val grayscale = state.grayscaleBitmap ?: return
        val histogram = state.histogram ?: return
        viewModelScope.launch {
            _uiState.value = state.copy(step = AnalysisCardStep.PREVIEW, previewBitmap = null, error = null)
            runCatching { withContext(Dispatchers.Default) { AnalysisCardRenderer.render(buildProject(), source, grayscale, histogram) } }
                .onSuccess { _uiState.value = _uiState.value.copy(previewBitmap = it) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message ?: "预览生成失败") }
        }
    }

    fun save() {
        val state = _uiState.value
        val source = state.sourceBitmap ?: return
        val grayscale = state.grayscaleBitmap ?: return
        val histogram = state.histogram ?: return
        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true, error = null)
            runCatching {
                val projectBeforeSave = buildProject()
                val rendered = state.previewBitmap ?: withContext(Dispatchers.Default) { AnalysisCardRenderer.render(projectBeforeSave, source, grayscale, histogram) }
                val uri = repository.saveRenderedJpeg(rendered, sourceDisplayName, renderedUri)
                renderedUri = uri.toString()
                val saved = buildProject().copy(renderedImageUri = renderedUri, updatedAt = System.currentTimeMillis())
                repository.saveProject(saved)
                uri
            }.onSuccess { uri -> _uiState.value = _uiState.value.copy(isSaving = false, savedUri = uri, isEditing = true) }
                .onFailure { error -> _uiState.value = _uiState.value.copy(isSaving = false, error = error.message ?: "保存分析卡失败") }
        }
    }

    fun clearMessage() { _uiState.value = _uiState.value.copy(error = null, savedUri = null) }

    private fun buildProject(): AnalysisCardProject {
        val state = _uiState.value
        val bitmap = requireNotNull(state.sourceBitmap)
        return AnalysisCardProject(
            id = projectId, sourceImageUri = sourceUri, renderedImageUri = renderedUri,
            sourceWidth = bitmap.width, sourceHeight = bitmap.height, sourceDisplayName = sourceDisplayName,
            colorPoints = state.colorPoints, tonalPoints = state.tonalPoints,
            visibleTonalZones = state.selectedTonalZones.sorted(), tonalOverlayAlpha = state.tonalOverlayAlpha,
            analysisText = state.analysisText, analysisSource = state.analysisSource,
            createdAt = createdAt, updatedAt = System.currentTimeMillis()
        )
    }

    private fun distanceSquared(x1: Float, y1: Float, x2: Float, y2: Float): Float = (x1 - x2) * (x1 - x2) + (y1 - y2) * (y1 - y2)
}
