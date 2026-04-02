package com.pp.photoprocessor.ui.histogram

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pp.photoprocessor.ui.theme.*
import com.pp.photoprocessor.util.ImageUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistogramScreen(
    onNavigateBack: () -> Unit,
    viewModel: HistogramViewModel = viewModel()
) {
    val context = LocalContext.current

    val image by viewModel.image.collectAsState()
    val bitmap by viewModel.bitmap.collectAsState()
    val histogramData by viewModel.histogramData.collectAsState()
    val histogramMode by viewModel.histogramMode.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("直方图") },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (image == null) {
                // Empty state
                Box(
                    modifier = Modifier.fillMaxSize(),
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
                            "选择图片查看直方图",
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
            } else {
                // Image preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Surface),
                    contentAlignment = Alignment.Center
                ) {
                    bitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "原图",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Image info
                Text(
                    text = image?.name ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Histogram display
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "RGB 直方图",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Histogram canvas - 16:9 aspect ratio
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Background)
                        ) {
                            histogramData?.let { data ->
                                HistogramCanvas(
                                    histogramData = data,
                                    mode = histogramMode,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Mode tabs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TabButton(
                                text = "明度",
                                isSelected = histogramMode == HistogramMode.LUMINANCE,
                                onClick = { viewModel.setHistogramMode(HistogramMode.LUMINANCE) },
                                modifier = Modifier.weight(1f)
                            )
                            TabButton(
                                text = "R",
                                isSelected = histogramMode == HistogramMode.RED,
                                onClick = { viewModel.setHistogramMode(HistogramMode.RED) },
                                color = Color.Red,
                                modifier = Modifier.weight(1f)
                            )
                            TabButton(
                                text = "G",
                                isSelected = histogramMode == HistogramMode.GREEN,
                                onClick = { viewModel.setHistogramMode(HistogramMode.GREEN) },
                                color = Color.Green,
                                modifier = Modifier.weight(1f)
                            )
                            TabButton(
                                text = "B",
                                isSelected = histogramMode == HistogramMode.BLUE,
                                onClick = { viewModel.setHistogramMode(HistogramMode.BLUE) },
                                color = Color.Blue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Re-select button
                OutlinedButton(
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
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary)
                ) {
                    Text("重新选择图片")
                }
            }
        }
    }
}

@Composable
fun HistogramCanvas(
    histogramData: ImageUtils.HistogramData,
    mode: HistogramMode,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val padding = 8f

        // Draw grid lines
        val gridColor = Color.Gray.copy(alpha = 0.3f)
        val gridLines = 4
        for (i in 1 until gridLines) {
            val y = padding + (height - 2 * padding) * i / gridLines
            drawLine(
                color = gridColor,
                start = Offset(padding, y),
                end = Offset(width - padding, y),
                strokeWidth = 1f
            )
        }
        for (i in 1 until gridLines) {
            val x = padding + (width - 2 * padding) * i / gridLines
            drawLine(
                color = gridColor,
                start = Offset(x, padding),
                end = Offset(x, height - padding),
                strokeWidth = 1f
            )
        }

        val maxValue = when (mode) {
            HistogramMode.LUMINANCE -> (histogramData.luminance.maxOrNull() ?: 1).toInt()
            HistogramMode.RED -> (histogramData.red.maxOrNull() ?: 1).toInt()
            HistogramMode.GREEN -> (histogramData.green.maxOrNull() ?: 1).toInt()
            HistogramMode.BLUE -> (histogramData.blue.maxOrNull() ?: 1).toInt()
        }.coerceAtLeast(1)

        val drawWidth = width - 2 * padding
        val drawHeight = height - 2 * padding

        // Helper to draw histogram curve
        fun drawCurve(values: IntArray, color: Color, alpha: Float = 1f) {
            val path = Path()
            val stepX = drawWidth / 255f

            path.moveTo(padding, height - padding)

            for (i in 0..255) {
                val x = padding + i * stepX
                val normalizedValue = values[i].toFloat() / maxValue
                val y = height - padding - normalizedValue * drawHeight
                if (i == 0) {
                    path.lineTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }
            path.lineTo(width - padding, height - padding)
            path.close()

            drawPath(
                path = path,
                color = color.copy(alpha = alpha)
            )

            // Draw stroke on top
            val strokePath = Path()
            for (i in 0..255) {
                val x = padding + i * stepX
                val normalizedValue = values[i].toFloat() / maxValue
                val y = height - padding - normalizedValue * drawHeight
                if (i == 0) {
                    strokePath.moveTo(x, y)
                } else {
                    strokePath.lineTo(x, y)
                }
            }
            drawPath(
                path = strokePath,
                color = color,
                style = Stroke(width = 2f)
            )
        }

        when (mode) {
            HistogramMode.LUMINANCE -> {
                drawCurve(histogramData.luminance, Color.White)
            }
            HistogramMode.RED -> {
                drawCurve(histogramData.red, Color.Red)
            }
            HistogramMode.GREEN -> {
                drawCurve(histogramData.green, Color.Green)
            }
            HistogramMode.BLUE -> {
                drawCurve(histogramData.blue, Color.Blue)
            }
        }
    }
}

@Composable
fun TabButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    color: Color = Primary,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) color else SurfaceVariant)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        TextButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = text,
                color = if (isSelected) Color.White else TextPrimary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun getFileName(context: android.content.Context, uri: Uri): String {
    var name = "image"
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(android.provider.MediaStore.Images.Media.DISPLAY_NAME)
        if (nameIndex >= 0 && cursor.moveToFirst()) {
            name = cursor.getString(nameIndex) ?: "image"
        }
    }
    return name
}
