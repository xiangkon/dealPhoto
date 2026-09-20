package com.pp.photoprocessor.ui.analysiscard

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pp.photoprocessor.domain.model.ColorSamplePoint
import com.pp.photoprocessor.domain.model.AnalysisLimits
import com.pp.photoprocessor.domain.model.TonalSamplePoint
import com.pp.photoprocessor.ui.components.SamplingMagnifier
import com.pp.photoprocessor.util.ImageUtils
import com.pp.photoprocessor.util.ZoneSystemUtils
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisCardEditorScreen(
    sourceUri: String,
    sourceDisplayName: String,
    onNavigateBack: () -> Unit,
    viewModel: AnalysisCardViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(sourceUri) { viewModel.prepare(sourceUri, sourceDisplayName) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditing) "编辑分析卡" else "创建分析卡") },
                navigationIcon = { IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    if (state.step == AnalysisCardStep.PREVIEW) {
                        IconButton(onClick = viewModel::save, enabled = !state.isSaving && state.previewBitmap != null) {
                            Icon(Icons.Default.Save, "保存分析卡")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (state.step != AnalysisCardStep.PREPARING) {
                NavigationBar(
                    step = state.step,
                    isSaving = state.isSaving,
                    onPrevious = viewModel::previous,
                    onNext = viewModel::next,
                    onSave = viewModel::save
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state.step) {
                AnalysisCardStep.PREPARING -> LoadingContent(state.error)
                AnalysisCardStep.COLOR -> ColorStep(state, viewModel)
                AnalysisCardStep.TONAL -> TonalStep(state, viewModel)
                AnalysisCardStep.ANALYSIS -> AnalysisStep(state, viewModel)
                AnalysisCardStep.PREVIEW -> PreviewStep(state, viewModel)
            }
        }
    }

    if (state.showRegenerateConfirmation) {
        AlertDialog(
            onDismissRequest = { viewModel.confirmAiRegeneration(false) },
            title = { Text("重新生成分析？") },
            text = { Text("重新生成会覆盖当前编辑内容，是否继续？") },
            confirmButton = { Button(onClick = { viewModel.confirmAiRegeneration(true) }) { Text("重新生成") } },
            dismissButton = { TextButton(onClick = { viewModel.confirmAiRegeneration(false) }) { Text("取消") } }
        )
    }
    state.savedUri?.let {
        AlertDialog(
            onDismissRequest = viewModel::clearMessage,
            title = { Text("保存成功") },
            text = { Text("JPG 已保存至 Pictures/Analysis Card，可随时从原照片再次编辑。") },
            confirmButton = { Button(onClick = viewModel::clearMessage) { Text("完成") } }
        )
    }
}

@Composable
private fun LoadingContent(error: String?) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (error == null) {
            CircularProgressIndicator(); Spacer(Modifier.height(16.dp)); Text("正在生成直方图与灰度图…")
        } else Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp), textAlign = TextAlign.Center)
    }
}

@Composable
private fun StepHeader(title: String, step: Int, hint: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("步骤 $step / 4", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(2.dp))
        Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2)
    }
}

@Composable
private fun ColorStep(state: AnalysisCardUiState, viewModel: AnalysisCardViewModel) {
    val bitmap = state.sourceBitmap ?: return
    Column(Modifier.fillMaxSize()) {
        StepHeader("色彩分析", 1, "点击照片添加最多 8 个取色点；拖动标记可实时更新，点击标记后可删除。")
        SampleEditor(
            bitmap = bitmap,
            colorPoints = state.colorPoints,
            tonalPoints = emptyList(),
            selectedId = state.selectedColorPointId,
            onTap = viewModel::addOrSelectColor,
            onMove = viewModel::moveColor,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        CompactColorPanel(state, viewModel::removeSelectedColor)
    }
}

@Composable
private fun CompactColorPanel(state: AnalysisCardUiState, onDelete: () -> Unit) {
    val selected = state.colorPoints.firstOrNull { it.id == state.selectedColorPointId }
        ?: state.colorPoints.lastOrNull()
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${state.colorPoints.size} / ${AnalysisLimits.MAX_COLOR_POINTS}", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(10.dp))
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.colorPoints.forEachIndexed { index, point ->
                        Box(
                            Modifier.size(28.dp).background(Color(point.colorArgb), CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Text("${index + 1}", color = contrasting(point.colorArgb), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                    }
                }
                IconButton(onClick = onDelete, enabled = state.selectedColorPointId != null, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Delete, "删除选中取色点", modifier = Modifier.size(20.dp))
                }
            }
            if (selected == null) {
                Text("点击图片即可查看该点的颜色数值", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(Color(selected.colorArgb), RoundedCornerShape(7.dp)))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("H ${selected.hue.roundToInt()}°   S ${selected.saturation.roundToInt()}%   B ${selected.brightness.roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
                        Text("L* ${one(selected.labL)}   a* ${one(selected.labA)}   b* ${one(selected.labB)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun TonalStep(state: AnalysisCardUiState, viewModel: AnalysisCardViewModel) {
    val bitmap = state.grayscaleBitmap ?: return
    val zoneCounts = state.histogram?.tonalZones ?: IntArray(11)
    val zonePixelCount = zoneCounts.sum().coerceAtLeast(1)
    val dominantZones = ZoneSystemUtils.dominantZones(zoneCounts)
    Column(Modifier.fillMaxSize()) {
        StepHeader("明度分析", 2, "完整灰度图已按亚当斯曝光区间分析，默认显示画面占比最高的三个 Zone。")
        SampleEditor(
            bitmap = bitmap,
            colorPoints = emptyList(),
            tonalPoints = state.tonalPoints,
            selectedId = state.selectedTonalPointId,
            onTap = viewModel::addOrSelectTonal,
            onMove = viewModel::moveTonal,
            overlayBitmap = state.tonalOverlayBitmap,
            overlayAlpha = state.tonalOverlayAlpha,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        val selected = state.tonalPoints.firstOrNull { it.id == state.selectedTonalPointId } ?: state.tonalPoints.lastOrNull()
        Surface(tonalElevation = 3.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)) {
                if (dominantZones.isNotEmpty()) {
                    Text(
                        dominantZones.joinToString("  ·  ") { zone ->
                            "Zone ${ZoneSystemUtils.roman(zone)} ${one(zoneCounts[zone] * 100.0 / zonePixelCount)}%"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                    )
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (0..10).forEach { zone ->
                        FilterChip(
                            selected = zone in state.selectedTonalZones,
                            onClick = { viewModel.toggleTonalZone(zone) },
                            label = { Text(ZoneSystemUtils.roman(zone)) },
                            leadingIcon = {
                                Box(Modifier.size(10.dp).background(Color(ZoneSystemUtils.zoneColor(zone)), CircleShape))
                            }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("蒙版", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = state.tonalOverlayAlpha,
                        onValueChange = viewModel::updateTonalOverlayAlpha,
                        valueRange = 0.15f..0.85f,
                        modifier = Modifier.weight(1f).height(32.dp)
                    )
                    Text("${(state.tonalOverlayAlpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    if (state.isZoneOverlayLoading) CircularProgressIndicator(Modifier.padding(start = 8.dp).size(16.dp), strokeWidth = 2.dp)
                    TextButton(onClick = viewModel::clearTonalZones, enabled = state.selectedTonalZones.isNotEmpty()) { Text("清除") }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${state.tonalPoints.size} / ${AnalysisLimits.MAX_TONAL_POINTS} 个明度点", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    selected?.let { Text("Zone ${ZoneSystemUtils.roman(it.zone)} · Y ${one(it.luminance * 100)}%", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall) }
                    IconButton(onClick = viewModel::removeSelectedTonal, enabled = state.selectedTonalPointId != null, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, "删除选中明度点", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalysisStep(state: AnalysisCardUiState, viewModel: AnalysisCardViewModel) {
    val bitmap = state.sourceBitmap ?: return
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        StepHeader("照片分析", 3, "可以完全手写，也可以让 AI 生成可编辑的初稿。", )
        Image(bitmap.asImageBitmap(), "原图小预览", Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Fit)
        Spacer(Modifier.height(12.dp))
        Button(onClick = viewModel::requestAiAnalysis, enabled = !state.isAiAnalyzing) {
            if (state.isAiAnalyzing) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text("正在分析…") }
            else Text(if (state.analysisText.isBlank()) "AI 分析" else "重新生成")
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        OutlinedTextField(
            value = state.analysisText,
            onValueChange = viewModel::updateAnalysisText,
            label = { Text("照片分析") },
            minLines = 8,
            supportingText = { Text("${state.analysisText.length} / 800") },
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PreviewStep(state: AnalysisCardUiState, viewModel: AnalysisCardViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StepHeader("完整预览", 4, "预览与最终 JPG 使用同一渲染结果。")
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { viewModel.goTo(AnalysisCardStep.COLOR) }, modifier = Modifier.weight(1f)) { Text("修改色彩") }
            OutlinedButton(onClick = { viewModel.goTo(AnalysisCardStep.TONAL) }, modifier = Modifier.weight(1f)) { Text("修改明度") }
            OutlinedButton(onClick = { viewModel.goTo(AnalysisCardStep.ANALYSIS) }, modifier = Modifier.weight(1f)) { Text("修改分析") }
        }
        Spacer(Modifier.height(12.dp))
        state.previewBitmap?.let { preview ->
            Image(preview.asImageBitmap(), "分析卡完整预览", Modifier.fillMaxWidth().aspectRatio(preview.width.toFloat() / preview.height), contentScale = ContentScale.Fit)
        } ?: Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
    }
}

@Composable
private fun NavigationBar(step: AnalysisCardStep, isSaving: Boolean, onPrevious: () -> Unit, onNext: () -> Unit, onSave: () -> Unit) {
    Surface(shadowElevation = 8.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onPrevious, enabled = step != AnalysisCardStep.COLOR && !isSaving, modifier = Modifier.weight(1f)) { Text("上一步") }
            Button(onClick = if (step == AnalysisCardStep.PREVIEW) onSave else onNext, enabled = !isSaving, modifier = Modifier.weight(1f)) {
                if (isSaving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(if (step == AnalysisCardStep.PREVIEW) "保存分析卡" else "下一步")
            }
        }
    }
}

@Composable
private fun SampleEditor(
    bitmap: Bitmap,
    colorPoints: List<ColorSamplePoint>,
    tonalPoints: List<TonalSamplePoint>,
    selectedId: String?,
    onTap: (Float, Float) -> Unit,
    onMove: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    overlayBitmap: Bitmap? = null,
    overlayAlpha: Float = 0.45f
) {
    val allPoints = colorPoints.map { Triple(it.id, it.xNormalized, it.yNormalized) } + tonalPoints.map { Triple(it.id, it.xNormalized, it.yNormalized) }
    val currentPoints by rememberUpdatedState(allPoints)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnMove by rememberUpdatedState(onMove)
    var magnifierBitmap by remember(bitmap) { mutableStateOf<Bitmap?>(null) }
    var magnifierPosition by remember { mutableStateOf<Offset?>(null) }
    Box(
        modifier
            .background(Color.Black)
            .pointerInput(bitmap) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val bounds = fittedImageBounds(size.width.toFloat(), size.height.toFloat(), bitmap.width, bitmap.height)
                    var lastMagnifierX = -1
                    var lastMagnifierY = -1
                    bounds.screenToNormalized(down.position)?.let { normalized ->
                        lastMagnifierX = (normalized.x * (bitmap.width - 1)).roundToInt()
                        lastMagnifierY = (normalized.y * (bitmap.height - 1)).roundToInt()
                        magnifierPosition = normalized
                        magnifierBitmap = ImageUtils.createMagnifierBitmap(bitmap, lastMagnifierX, lastMagnifierY)
                    }
                    val hitRadius = 40.dp.toPx()
                    val hitId = currentPoints.minByOrNull { (_, x, y) ->
                        (down.position - bounds.normalizedToScreen(x, y)).getDistance()
                    }?.takeIf { (_, x, y) ->
                        (down.position - bounds.normalizedToScreen(x, y)).getDistance() <= hitRadius
                    }?.first
                    var dragged = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!dragged) {
                                val hitPoint = currentPoints.firstOrNull { it.first == hitId }
                                if (hitPoint != null) {
                                    currentOnMove(hitPoint.first, hitPoint.second, hitPoint.third)
                                } else {
                                    bounds.screenToNormalized(down.position)?.let { currentOnTap(it.x, it.y) }
                                }
                            }
                            break
                        }
                        bounds.screenToNormalized(change.position)?.let { normalized ->
                            val bitmapX = (normalized.x * (bitmap.width - 1)).roundToInt()
                            val bitmapY = (normalized.y * (bitmap.height - 1)).roundToInt()
                            if (bitmapX != lastMagnifierX || bitmapY != lastMagnifierY) {
                                lastMagnifierX = bitmapX
                                lastMagnifierY = bitmapY
                                magnifierPosition = normalized
                                magnifierBitmap = ImageUtils.createMagnifierBitmap(bitmap, bitmapX, bitmapY)
                            }
                        }
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) dragged = true
                        if (dragged && hitId != null) {
                            bounds.screenToNormalized(change.position)?.let { currentOnMove(hitId, it.x, it.y) }
                            change.consume()
                        }
                    }
                    magnifierPosition = null
                    magnifierBitmap = null
                }
            }
    ) {
        Image(bitmap.asImageBitmap(), "完整分析图", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        overlayBitmap?.let { overlay ->
            Image(
                bitmap = overlay.asImageBitmap(),
                contentDescription = "Zone 明度区域蒙版",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                alpha = overlayAlpha
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val bounds = fittedImageBounds(size.width, size.height, bitmap.width, bitmap.height)
            colorPoints.forEachIndexed { index, point -> drawMarker(bounds.normalizedToScreen(point.xNormalized, point.yNormalized), (index + 1).toString(), point.id == selectedId, true) }
            tonalPoints.forEach { point -> drawMarker(bounds.normalizedToScreen(point.xNormalized, point.yNormalized), ZoneSystemUtils.roman(point.zone), point.id == selectedId, point.luminance < 0.48) }
        }
        if (magnifierPosition != null && magnifierBitmap != null) {
            val alignment = when {
                magnifierPosition!!.x < 0.5f && magnifierPosition!!.y < 0.5f -> Alignment.BottomEnd
                magnifierPosition!!.x >= 0.5f && magnifierPosition!!.y < 0.5f -> Alignment.BottomStart
                magnifierPosition!!.x < 0.5f -> Alignment.TopEnd
                else -> Alignment.TopStart
            }
            SamplingMagnifier(
                magnifierBitmap = magnifierBitmap,
                modifier = Modifier.align(alignment).padding(12.dp).size(96.dp)
            )
        }
    }
}

private data class FittedImageBounds(val left: Float, val top: Float, val width: Float, val height: Float) {
    fun normalizedToScreen(x: Float, y: Float) = Offset(left + x * width, top + y * height)

    fun screenToNormalized(point: Offset): Offset? {
        if (point.x < left || point.x > left + width || point.y < top || point.y > top + height) return null
        return Offset(((point.x - left) / width).coerceIn(0f, 1f), ((point.y - top) / height).coerceIn(0f, 1f))
    }
}

private fun fittedImageBounds(containerWidth: Float, containerHeight: Float, bitmapWidth: Int, bitmapHeight: Int): FittedImageBounds {
    val scale = minOf(containerWidth / bitmapWidth, containerHeight / bitmapHeight)
    val width = bitmapWidth * scale
    val height = bitmapHeight * scale
    return FittedImageBounds((containerWidth - width) / 2f, (containerHeight - height) / 2f, width, height)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMarker(center: Offset, label: String, selected: Boolean, light: Boolean) {
    val primary = if (light) Color.White else Color.Black
    val secondary = if (light) Color.Black else Color.White
    drawCircle(secondary, if (selected) 11.dp.toPx() else 9.5.dp.toPx(), center, style = Stroke(if (selected) 3.dp.toPx() else 2.5.dp.toPx()))
    drawCircle(primary, if (selected) 11.dp.toPx() else 9.5.dp.toPx(), center, style = Stroke(1.dp.toPx()))
    drawContext.canvas.nativeCanvas.drawText(label, center.x, center.y - (markerPaint.ascent() + markerPaint.descent()) / 2f, markerPaint.apply { color = primary.toArgb(); textSize = if (label.length > 2) 8.sp.toPx() else 10.sp.toPx() })
}

private val markerPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD }
private fun Color.toArgb() = android.graphics.Color.argb((alpha * 255).roundToInt(), (red * 255).roundToInt(), (green * 255).roundToInt(), (blue * 255).roundToInt())
private fun contrasting(argb: Int) = if (android.graphics.Color.luminance(argb) < 0.45f) Color.White else Color.Black
private fun one(value: Double) = String.format(java.util.Locale.US, "%.1f", value)
