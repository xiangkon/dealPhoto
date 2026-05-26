package com.pp.photoprocessor.ui.viewer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.pp.photoprocessor.data.ai.AiSettingsStore
import com.pp.photoprocessor.domain.model.PhotoSortOption
import com.pp.photoprocessor.ui.colorpicker.ColorWheel
import com.pp.photoprocessor.ui.components.RgbHistogramCanvas
import kotlin.math.sqrt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoViewerScreen(
    albumId: String,
    startIndex: Int,
    sortOption: PhotoSortOption,
    onNavigateBack: () -> Unit,
    viewModel: PhotoViewerViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val pagerState = rememberPagerState(pageCount = { uiState.photos.size.coerceAtLeast(1) })
    var viewerSize by remember { mutableStateOf(IntSize.Zero) }
    var isImageZoomed by remember { mutableStateOf(false) }
    var didInitialScroll by remember(albumId, startIndex, sortOption) { mutableStateOf(false) }

    LaunchedEffect(albumId, startIndex, sortOption) {
        viewModel.loadAlbum(albumId, startIndex, sortOption)
    }

    LaunchedEffect(uiState.photos.size) {
        if (!didInitialScroll && uiState.photos.isNotEmpty()) {
            pagerState.scrollToPage(startIndex.coerceIn(uiState.photos.indices))
            didInitialScroll = true
        }
    }

    LaunchedEffect(pagerState.currentPage, uiState.photos.size) {
        if (uiState.photos.isNotEmpty()) {
            viewModel.onPageChanged(pagerState.currentPage.coerceIn(uiState.photos.indices))
            isImageZoomed = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onGloballyPositioned { viewerSize = it.size }
    ) {
        when {
            uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

            uiState.errorMessage != null -> Text(
                text = uiState.errorMessage.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.Center)
            )

            uiState.photos.isEmpty() -> Text(
                text = "没有照片",
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.Center)
            )

            else -> HorizontalPager(
                state = pagerState,
                modifier = if (uiState.isAiPanelVisible) {
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f)
                        .statusBarsPadding()
                        .padding(top = AiModeTopBarClearance)
                } else {
                    Modifier.fillMaxSize()
                },
                userScrollEnabled = !uiState.isSamplingEnabled && !isImageZoomed
            ) { page ->
                val photo = uiState.photos.getOrNull(page)
                if (page == uiState.currentIndex && uiState.currentBitmap != null) {
                    ZoomablePhoto(
                        pageKey = photo?.id,
                        enabled = !uiState.isSamplingEnabled,
                        onZoomChanged = { isImageZoomed = it }
                    ) { imageModifier ->
                        Image(
                            bitmap = uiState.currentBitmap!!.asImageBitmap(),
                            contentDescription = photo?.displayName,
                            modifier = imageModifier,
                            contentScale = ContentScale.Fit
                        )
                    }
                } else {
                    ZoomablePhoto(
                        pageKey = photo?.id,
                        enabled = !uiState.isSamplingEnabled,
                        onZoomChanged = { isImageZoomed = it }
                    ) { imageModifier ->
                        AsyncImage(
                            model = photo?.uri,
                            contentDescription = photo?.displayName,
                            modifier = imageModifier,
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        }

        if (uiState.isSamplingEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(uiState.currentBitmap, viewerSize) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                viewModel.sampleAt(viewerSize, offset)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                viewModel.sampleAt(viewerSize, change.position)
                            }
                        )
                    }
            )
        }

        ViewerTopBar(
            current = (pagerState.currentPage + 1).coerceAtMost(uiState.photos.size.coerceAtLeast(1)),
            total = uiState.photos.size,
            histogramSelected = uiState.isHistogramVisible,
            samplingSelected = uiState.isSamplingEnabled,
            aiSelected = uiState.isAiPanelVisible,
            onNavigateBack = onNavigateBack,
            onToggleHistogram = viewModel::toggleHistogram,
            onToggleSampling = viewModel::toggleSampling,
            onToggleAi = viewModel::toggleAiPanel,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (uiState.isHistogramVisible) {
            val histogramShape = RoundedCornerShape(8.dp)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                    .fillMaxWidth()
                    .height(156.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.32f), histogramShape),
                color = Color.Black.copy(alpha = 0.72f),
                shape = histogramShape
            ) {
                Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                    uiState.histogramData?.let {
                        RgbHistogramCanvas(histogramData = it, modifier = Modifier.fillMaxSize())
                    } ?: CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }
        }

        if (uiState.isSamplingEnabled) {
            val showPanelAtBottom = uiState.sampleTouchPoint?.let { point ->
                viewerSize.height > 0 && point.y < viewerSize.height / 2f
            } ?: false
            val panelModifier = if (showPanelAtBottom) {
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            } else {
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 16.dp, end = 16.dp)
            }

            SamplingToolPanel(
                sampledLab = uiState.sampledLab,
                sampledRgb = uiState.sampledRgb,
                magnifierBitmap = uiState.magnifierBitmap,
                modifier = panelModifier
            )
        }

        if (uiState.isAiPanelVisible) {
            AiAnalysisPanel(
                selectedTab = uiState.selectedAiTab,
                analysisText = uiState.aiAnalysisText,
                suggestionText = uiState.aiSuggestionText,
                isLoading = uiState.aiIsLoading,
                errorMessage = uiState.aiErrorMessage,
                onSelectTab = viewModel::selectAiTab,
                onAnalyze = viewModel::requestAiAnalysis,
                onSuggest = viewModel::requestAiSuggestions,
                onOpenSettings = viewModel::openAiSetup,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.5f)
            )
        }

        if (uiState.showAiSetupDialog) {
            AiSetupDialog(
                initialModel = uiState.aiModel,
                isConfigured = uiState.isAiConfigured,
                onDismiss = viewModel::dismissAiSetup,
                onConfirm = viewModel::saveAiSettings
            )
        }
    }
}

private val AiModeTopBarClearance = 76.dp

@Composable
private fun ZoomablePhoto(
    pageKey: Any?,
    enabled: Boolean,
    onZoomChanged: (Boolean) -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(pageKey) { mutableStateOf(1f) }
    var offset by remember(pageKey) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(pageKey, enabled) {
        if (!enabled) {
            scale = 1f
            offset = Offset.Zero
            onZoomChanged(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .then(
                if (enabled) {
                    Modifier.pointerInput(pageKey) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.01f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                    onZoomChanged(false)
                                } else {
                                    scale = DoubleTapZoomScale
                                    offset = Offset.Zero
                                    onZoomChanged(true)
                                }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            .then(
                if (enabled) {
                    Modifier.pointerInput(pageKey, containerSize) {
                        awaitEachGesture {
                            var previousCentroid: Offset? = null
                            var previousDistance: Float? = null
                            var isDragging = false
                            do {
                                val event = awaitPointerEvent()
                                val pressedChanges = event.changes.filter { it.pressed }
                                if (pressedChanges.size >= 2) {
                                    event.changes.forEach { it.consume() }
                                    isDragging = true
                                    val centroid = pressedChanges.centroid()
                                    val distance = pressedChanges.averageDistanceTo(centroid)
                                    val lastDistance = previousDistance
                                    if (lastDistance != null && lastDistance > 0f) {
                                        val nextScale = (scale * (distance / lastDistance)).coerceIn(1f, 5f)
                                        val pan = previousCentroid?.let { centroid - it } ?: Offset.Zero
                                        scale = nextScale
                                        offset = if (nextScale <= 1.01f) {
                                            Offset.Zero
                                        } else {
                                            clampZoomOffset(offset + pan, nextScale, containerSize)
                                        }
                                        onZoomChanged(nextScale > 1.01f)
                                    }
                                    previousCentroid = centroid
                                    previousDistance = distance
                                } else if (pressedChanges.size == 1 && scale > 1.01f) {
                                    val change = pressedChanges.first()
                                    val pan = change.position - change.previousPosition
                                    val panDist = sqrt(pan.x * pan.x + pan.y * pan.y)
                                    if (isDragging || panDist > DragThresholdPx) {
                                        isDragging = true
                                        change.consume()
                                        offset = clampZoomOffset(offset + pan, scale, containerSize)
                                    }
                                    previousCentroid = null
                                    previousDistance = null
                                } else {
                                    previousCentroid = null
                                    previousDistance = null
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        content(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
    }
}

private fun List<PointerInputChange>.centroid(): Offset {
    val x = sumOf { it.position.x.toDouble() }.toFloat() / size
    val y = sumOf { it.position.y.toDouble() }.toFloat() / size
    return Offset(x, y)
}

private fun List<PointerInputChange>.averageDistanceTo(centroid: Offset): Float {
    val distanceSum = sumOf { change ->
        val dx = change.position.x - centroid.x
        val dy = change.position.y - centroid.y
        sqrt((dx * dx + dy * dy).toDouble())
    }
    return (distanceSum / size).toFloat()
}

private fun clampZoomOffset(offset: Offset, scale: Float, containerSize: IntSize): Offset {
    if (containerSize.width <= 0 || containerSize.height <= 0) return Offset.Zero
    val maxX = containerSize.width * (scale - 1f) / 2f
    val maxY = containerSize.height * (scale - 1f) / 2f
    return Offset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY)
    )
}

private const val DoubleTapZoomScale = 2.5f
private const val DragThresholdPx = 12f

@Composable
private fun ViewerTopBar(
    current: Int,
    total: Int,
    histogramSelected: Boolean,
    samplingSelected: Boolean,
    aiSelected: Boolean,
    onNavigateBack: () -> Unit,
    onToggleHistogram: () -> Unit,
    onToggleSampling: () -> Unit,
    onToggleAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onNavigateBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
        }
        Text(
            text = if (total > 0) "$current / $total" else "",
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onToggleHistogram,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (histogramSelected) Color.White.copy(alpha = 0.18f) else Color.Transparent
            )
        ) {
            Icon(Icons.Default.Analytics, contentDescription = "直方图", tint = Color.White)
        }
        IconButton(
            onClick = onToggleSampling,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (samplingSelected) Color.White.copy(alpha = 0.18f) else Color.Transparent
            )
        ) {
            Icon(Icons.Default.Colorize, contentDescription = "色彩采样", tint = Color.White)
        }
        IconButton(
            onClick = onToggleAi,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (aiSelected) Color.White.copy(alpha = 0.18f) else Color.Transparent
            )
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = "AI 分析", tint = Color.White)
        }
    }
}

@Composable
private fun AiAnalysisPanel(
    selectedTab: AiTab,
    analysisText: String,
    suggestionText: String,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectTab: (AiTab) -> Unit,
    onAnalyze: () -> Unit,
    onSuggest: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val displayedText = when (selectedTab) {
        AiTab.Analysis -> analysisText
        AiTab.Suggestions -> suggestionText
    }

    Surface(
        modifier = modifier,
        color = Color.Black.copy(alpha = 0.9f),
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedTab == AiTab.Analysis) "智能分析" else "改进建议",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = if (selectedTab == AiTab.Analysis) onAnalyze else onSuggest,
                    enabled = !isLoading
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "重新生成", tint = Color.White)
                }
                IconButton(onClick = onOpenSettings, enabled = !isLoading) {
                    Icon(Icons.Default.Settings, contentDescription = "AI 设置", tint = Color.White)
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                when {
                    isLoading -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (selectedTab == AiTab.Analysis) {
                                "正在分析图片..."
                            } else {
                                "正在生成建议..."
                            },
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    errorMessage != null -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = if (selectedTab == AiTab.Analysis) onAnalyze else onSuggest) {
                            Text("重试")
                        }
                    }

                    displayedText.isBlank() -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (selectedTab == AiTab.Analysis) {
                                "点击开始，让 AI 从摄影师视角分析当前照片"
                            } else {
                                "基于智能分析生成可执行的改进建议"
                            },
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = if (selectedTab == AiTab.Analysis) onAnalyze else onSuggest) {
                            Text(if (selectedTab == AiTab.Analysis) "开始分析" else "生成建议")
                        }
                    }

                    else -> Text(
                        text = displayedText,
                        color = Color.White.copy(alpha = 0.88f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                    )
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiTabButton(
                    text = "智能分析",
                    selected = selectedTab == AiTab.Analysis,
                    onClick = { onSelectTab(AiTab.Analysis) },
                    modifier = Modifier.weight(1f)
                )
                AiTabButton(
                    text = "改进建议",
                    selected = selectedTab == AiTab.Suggestions,
                    onClick = { onSelectTab(AiTab.Suggestions) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AiTabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
        ) {
            Text(text)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
            Text(text)
        }
    }
}

@Composable
private fun AiSetupDialog(
    initialModel: String,
    isConfigured: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Boolean, String) -> Unit
) {
    val modelOptions = remember {
        listOf(
            AiModelOption(
                name = "glm-4.6v-flash",
                label = "GLM-4.6V-Flash",
                description = "免费默认，速度快，高峰期可能拥堵"
            ),
            AiModelOption(
                name = "glm-4.6v-flashx",
                label = "GLM-4.6V-FlashX",
                description = "Flash 增强版本，适合在速度和效果间折中"
            ),
            AiModelOption(
                name = "glm-4.5v",
                label = "GLM-4.5V",
                description = "视觉推理能力更强，适合高质量分析"
            ),
            AiModelOption(
                name = "glm-4.6v",
                label = "GLM-4.6V",
                description = "更强的 4.6V 视觉模型，适合高质量图像理解"
            ),
            AiModelOption(
                name = "glm-5v-turbo",
                label = "GLM-5V-Turbo",
                description = "新一代多模态模型，需确认当前账号可调用"
            )
        )
    }
    val normalizedInitialModel = initialModel.ifBlank { AiSettingsStore.DEFAULT_MODEL }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var allowUpload by rememberSaveable { mutableStateOf(true) }
    var selectedModel by rememberSaveable(normalizedInitialModel) { mutableStateOf(normalizedInitialModel) }
    var customModel by rememberSaveable(normalizedInitialModel) {
        mutableStateOf(if (modelOptions.any { it.name == normalizedInitialModel }) "" else normalizedInitialModel)
    }
    val effectiveModel = customModel.ifBlank { selectedModel }.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("开启 AI 分析") },
        text = {
            Column {
                Text(
                    text = "AI 分析会将当前图片上传到模型厂商。请确认你拥有图片使用权限，并同意上传后继续。",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(if (isConfigured) "智谱 API Key（留空则保留当前）" else "智谱 API Key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "图像理解模型",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                modelOptions.forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = customModel.isBlank() && selectedModel == option.name,
                            onClick = {
                                selectedModel = option.name
                                customModel = ""
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = option.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customModel,
                    onValueChange = { customModel = it.trim() },
                    label = { Text("自定义智谱视觉模型名") },
                    placeholder = { Text("例如 glm-4.6v-flash") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = allowUpload,
                        onCheckedChange = { allowUpload = it }
                    )
                    Text(
                        text = "允许上传图片用于 AI 分析",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text(
                    text = "图片长边大于 1080 像素时会先等比压缩到 1080 像素。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(apiKey, allowUpload, effectiveModel) },
                enabled = (apiKey.isNotBlank() || isConfigured) && allowUpload && effectiveModel.isNotBlank()
            ) {
                Text("保存并开启")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

private data class AiModelOption(
    val name: String,
    val label: String,
    val description: String
)

@Composable
private fun SamplingToolPanel(
    sampledLab: com.pp.photoprocessor.util.ColorUtils.LABColor?,
    sampledRgb: com.pp.photoprocessor.util.ColorUtils.RGBColor?,
    magnifierBitmap: android.graphics.Bitmap?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Black.copy(alpha = 0.74f),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                sampledRgb?.let {
                    ColorWheel(
                        rgbColor = it,
                        size = 84.dp,
                        markerSize = 10.dp
                    )
                }
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.width(72.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "LAB",
                        color = Color.White.copy(alpha = 0.56f),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    SampleValueRow("L", sampledLab?.let { String.format("%.1f", it.l) } ?: "---")
                    SampleValueRow("a", sampledLab?.let { String.format("%.1f", it.a) } ?: "---")
                    SampleValueRow("b", sampledLab?.let { String.format("%.1f", it.b) } ?: "---")
                }
            }
            MagnifierPreview(
                magnifierBitmap = magnifierBitmap,
                modifier = Modifier.size(84.dp)
            )
        }
    }
}

@Composable
private fun SampleValueRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.72f),
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(18.dp)
        )
        Text(
            text = value,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            modifier = Modifier.width(54.dp)
        )
    }
}

@Composable
private fun MagnifierPreview(
    magnifierBitmap: android.graphics.Bitmap?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        magnifierBitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "采样放大预览",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.95f))
        )
        Box(
            modifier = Modifier
                .height(1.dp)
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.95f))
        )
    }
}
