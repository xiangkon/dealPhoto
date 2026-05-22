package com.pp.photoprocessor.ui.imagecolorpicker

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pp.photoprocessor.ui.theme.*
import com.pp.photoprocessor.ui.colorpicker.ColorWheel
import com.pp.photoprocessor.util.ColorUtils
import com.pp.photoprocessor.util.ImageUtils
import kotlin.math.min

// Fixed values
private const val MAGNIFIER_SIZE = 100
private const val ZOOM_FACTOR = 2
private const val COLOR_WHEEL_SIZE = 100f
private const val COLOR_WHEEL_MARKER_SIZE = 8f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageColorPickerScreen(
    onNavigateBack: () -> Unit,
    viewModel: ImageColorPickerViewModel = viewModel()
) {
    val context = LocalContext.current

    val image by viewModel.image.collectAsState()
    val bitmap by viewModel.bitmap.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val currentLabColor by viewModel.currentLabColor.collectAsState()
    val sampledPixelColor by viewModel.sampledPixelColor.collectAsState()
    val touchX by viewModel.touchX.collectAsState()
    val touchY by viewModel.touchY.collectAsState()
    val histogramData by viewModel.histogramData.collectAsState()

    var imageContainerSize by remember { mutableStateOf(IntSize.Zero) }
    var magnifierBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Image picker
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            val name = getFileName(context, it)
            val path = it.toString()
            viewModel.loadImage(it, name, path)
        }
    }

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            imagePicker.launch(arrayOf("image/*"))
        }
    }

    // Show image picker when no image loaded
    if (image == null && !isLoading) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("图片色彩采样") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Background,
                        titleContentColor = TextPrimary
                    )
                )
            },
            containerColor = Background
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Image,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "点击下方按钮选择图片",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Manifest.permission.READ_MEDIA_IMAGES
                            } else {
                                Manifest.permission.READ_EXTERNAL_STORAGE
                            }
                            if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                                imagePicker.launch(arrayOf("image/*"))
                            } else {
                                permissionLauncher.launch(permission)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        Text("选择图片")
                    }
                }
            }
        }
    } else if (isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    } else {
        // Main sampling UI
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Top info bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(16.dp)
            ) {
                // LAB values
                Text(
                    text = currentLabColor?.let {
                        String.format("L: %.1f  A: %.1f  B: %.1f", it.l, it.a, it.b)
                    } ?: "L: ---  A: ---  B: ---",
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                sampledPixelColor?.let { rgbInt ->
                    val r = (rgbInt shr 16) and 0xFF
                    val g = (rgbInt shr 8) and 0xFF
                    val b = rgbInt and 0xFF
                    Text(
                        text = "RGB: $r, $g, $b",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }

                // Color wheel, Histogram and Magnifier row
                if (sampledPixelColor != null && bitmap != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Left: Color wheel
                        val r = (sampledPixelColor!! shr 16) and 0xFF
                        val g = (sampledPixelColor!! shr 8) and 0xFF
                        val b = sampledPixelColor!! and 0xFF
                        ColorWheel(
                            rgbColor = ColorUtils.RGBColor(r, g, b),
                            size = COLOR_WHEEL_SIZE.dp,
                            markerSize = COLOR_WHEEL_MARKER_SIZE.dp
                        )

                        // Center: Histogram (height matches magnifier)
                        histogramData?.let { data ->
                            Box(
                                modifier = Modifier
                                    .width(150.dp)
                                    .height(MAGNIFIER_SIZE.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .border(1.dp, Color.White, RoundedCornerShape(4.dp))
                                    .background(Color.Black)
                            ) {
                                LuminanceHistogram(
                                    histogramData = data,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Right: Magnifier
                        Box(
                            modifier = Modifier
                                .size(MAGNIFIER_SIZE.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .border(2.dp, Color.White, RoundedCornerShape(4.dp))
                        ) {
                            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                                magnifierBitmap?.let { mbmp ->
                                    Image(
                                        bitmap = mbmp.asImageBitmap(),
                                        contentDescription = "放大镜",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                            // Crosshair
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(MAGNIFIER_SIZE.dp)
                                        .background(Color.White.copy(alpha = 0.9f))
                                )
                                Box(
                                    modifier = Modifier
                                        .width(MAGNIFIER_SIZE.dp)
                                        .height(2.dp)
                                        .background(Color.White.copy(alpha = 0.9f))
                                )
                            }
                        }
                    }
                }
            }

            // Generate magnifier bitmap when sampling
            LaunchedEffect(touchX, touchY, sampledPixelColor) {
                if (sampledPixelColor != null && bitmap != null) {
                    magnifierBitmap = viewModel.getMagnifierBitmap(
                        touchX, touchY, MAGNIFIER_SIZE, ZOOM_FACTOR
                    )
                }
            }

            LaunchedEffect(bitmap, imageContainerSize) {
                val bmp = bitmap
                if (bmp != null && imageContainerSize.width > 0 && imageContainerSize.height > 0) {
                    val scale = min(
                        imageContainerSize.width.toFloat() / bmp.width.toFloat(),
                        imageContainerSize.height.toFloat() / bmp.height.toFloat()
                    )
                    val displayedWidth = bmp.width * scale
                    val displayedHeight = bmp.height * scale
                    val offsetX = (imageContainerSize.width - displayedWidth) / 2f
                    val offsetY = (imageContainerSize.height - displayedHeight) / 2f

                    viewModel.setImageDisplayInfo(offsetX, offsetY, scale)
                }
            }

            // Image display area with touch handling
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onGloballyPositioned { coordinates ->
                        imageContainerSize = coordinates.size
                    }
                    .pointerInput(bitmap) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                viewModel.updateTouchPosition(offset.x, offset.y)
                                viewModel.sampleColorAtPoint(offset.x, offset.y)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                viewModel.updateTouchPosition(change.position.x, change.position.y)
                                viewModel.sampleColorAtPoint(change.position.x, change.position.y)
                            },
                            onDragEnd = { }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "待采样图片",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
            }

            // Bottom action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.clearImage()
                        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Manifest.permission.READ_MEDIA_IMAGES
                        } else {
                            Manifest.permission.READ_EXTERNAL_STORAGE
                        }
                        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                            imagePicker.launch(arrayOf("image/*"))
                        } else {
                            permissionLauncher.launch(permission)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Text("重新选择")
                }
                Button(
                    onClick = onNavigateBack,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text("返回首页")
                }
            }
        }
    }
}

private fun getFileName(context: Context, uri: Uri): String {
    var name = "image"
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(android.provider.MediaStore.Images.Media.DISPLAY_NAME)
        if (nameIndex >= 0 && cursor.moveToFirst()) {
            name = cursor.getString(nameIndex) ?: "image"
        }
    }
    return name
}

@Composable
fun LuminanceHistogram(
    histogramData: ImageUtils.HistogramData,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val padding = 4f

        val maxValue = histogramData.luminance.maxOrNull()?.toInt() ?: 1
        val drawWidth = width - 2 * padding
        val drawHeight = height - 2 * padding

        // Draw white luminance curve
        val path = Path()
        val stepX = drawWidth / 255f

        path.moveTo(padding, height - padding)
        for (i in 0..255) {
            val x = padding + i * stepX
            val normalizedValue = histogramData.luminance[i].toFloat() / maxValue
            val y = height - padding - normalizedValue * drawHeight
            path.lineTo(x, y)
        }
        path.lineTo(width - padding, height - padding)
        path.close()

        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.6f)
        )

        // Draw stroke on top
        val strokePath = Path()
        for (i in 0..255) {
            val x = padding + i * stepX
            val normalizedValue = histogramData.luminance[i].toFloat() / maxValue
            val y = height - padding - normalizedValue * drawHeight
            if (i == 0) {
                strokePath.moveTo(x, y)
            } else {
                strokePath.lineTo(x, y)
            }
        }
        drawPath(
            path = strokePath,
            color = Color.White,
            style = Stroke(width = 1.5f)
        )
    }
}
