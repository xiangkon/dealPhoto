package com.pp.photoprocessor.ui.viewer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.pp.photoprocessor.ui.colorpicker.ColorWheel
import com.pp.photoprocessor.ui.components.RgbHistogramCanvas

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoViewerScreen(
    albumId: String,
    startIndex: Int,
    onNavigateBack: () -> Unit,
    viewModel: PhotoViewerViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val pagerState = rememberPagerState(pageCount = { uiState.photos.size.coerceAtLeast(1) })
    var viewerSize by remember { mutableStateOf(IntSize.Zero) }
    var didInitialScroll by remember(albumId, startIndex) { mutableStateOf(false) }

    LaunchedEffect(albumId, startIndex) {
        viewModel.loadAlbum(albumId, startIndex)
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
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !uiState.isSamplingEnabled
            ) { page ->
                val photo = uiState.photos.getOrNull(page)
                if (page == uiState.currentIndex && uiState.currentBitmap != null) {
                    Image(
                        bitmap = uiState.currentBitmap!!.asImageBitmap(),
                        contentDescription = photo?.displayName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    AsyncImage(
                        model = photo?.uri,
                        contentDescription = photo?.displayName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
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
            onNavigateBack = onNavigateBack,
            onToggleHistogram = viewModel::toggleHistogram,
            onToggleSampling = viewModel::toggleSampling,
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
                labText = uiState.sampledLab?.let {
                    String.format("L: %.1f   a: %.1f   b: %.1f", it.l, it.a, it.b)
                } ?: "L: ---   a: ---   b: ---",
                rgbText = uiState.sampledRgb?.let { "RGB: ${it.r}, ${it.g}, ${it.b}" },
                sampledRgb = uiState.sampledRgb,
                magnifierBitmap = uiState.magnifierBitmap,
                modifier = panelModifier
            )
        }
    }
}

@Composable
private fun ViewerTopBar(
    current: Int,
    total: Int,
    histogramSelected: Boolean,
    samplingSelected: Boolean,
    onNavigateBack: () -> Unit,
    onToggleHistogram: () -> Unit,
    onToggleSampling: () -> Unit,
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
    }
}

@Composable
private fun SamplingToolPanel(
    labText: String,
    rgbText: String?,
    sampledRgb: com.pp.photoprocessor.util.ColorUtils.RGBColor?,
    magnifierBitmap: android.graphics.Bitmap?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Black.copy(alpha = 0.74f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = labText,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.titleMedium
            )
            if (rgbText != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = rgbText,
                    color = Color.White.copy(alpha = 0.76f),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (sampledRgb != null || magnifierBitmap != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    sampledRgb?.let {
                        ColorWheel(
                            rgbColor = it,
                            size = 108.dp,
                            markerSize = 12.dp
                        )
                    }
                    MagnifierPreview(
                        magnifierBitmap = magnifierBitmap,
                        modifier = Modifier.size(108.dp)
                    )
                }
            }
        }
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
