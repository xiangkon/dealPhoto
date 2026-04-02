package com.pp.photoprocessor.ui.imagecolorpicker

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pp.photoprocessor.ui.theme.*
import kotlin.math.roundToInt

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
    val isTouching by viewModel.isTouching.collectAsState()
    val touchX by viewModel.touchX.collectAsState()
    val touchY by viewModel.touchY.collectAsState()
    val magnifierOffsetX by viewModel.magnifierOffsetX.collectAsState()
    val magnifierOffsetY by viewModel.magnifierOffsetY.collectAsState()
    val magnifierSize by viewModel.magnifierSize.collectAsState()
    val zoomFactor by viewModel.zoomFactor.collectAsState()

    var imageContainerSize by remember { mutableStateOf(IntSize.Zero) }
    var imageDisplaySize by remember { mutableStateOf(IntSize.Zero) }
    var imageOffset by remember { mutableStateOf(Offset.Zero) }
    var displayScale by remember { mutableStateOf(1f) }

    var magnifierBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showControls by remember { mutableStateOf(false) }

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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Top info bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(16.dp)
                    .align(Alignment.TopCenter)
            ) {
                Text(
                    text = currentLabColor?.let {
                        String.format("L: %.1f  a: %.1f  b: %.1f", it.l, it.a, it.b)
                    } ?: "L: ---  a: ---  b: ---",
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            // Image display area with touch handling
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 80.dp, bottom = if (showControls) 280.dp else 80.dp)
                    .onGloballyPositioned { coordinates ->
                        imageContainerSize = coordinates.size
                    }
                    .pointerInput(bitmap) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                viewModel.setTouching(true)
                                viewModel.updateTouchPosition(offset.x, offset.y)
                                viewModel.sampleColorAtPoint(offset.x, offset.y)

                                // Update image display info for coordinate mapping
                                if (bitmap != null) {
                                    val imgW = bitmap!!.width.toFloat()
                                    val imgH = bitmap!!.height.toFloat()
                                    val boxW = imageContainerSize.width.toFloat()
                                    val boxH = imageContainerSize.height.toFloat()

                                    // FitCenter calculation
                                    val scale = minOf(boxW / imgW, boxH / imgH)
                                    displayScale = scale

                                    val scaledW = imgW * scale
                                    val scaledH = imgH * scale
                                    val offsetX = (boxW - scaledW) / 2
                                    val offsetY = (boxH - scaledH) / 2
                                    imageOffset = Offset(offsetX, offsetY)
                                    imageDisplaySize = IntSize(scaledW.toInt(), scaledH.toInt())

                                    viewModel.setImageDisplayInfo(offsetX, offsetY, scale)
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                viewModel.updateTouchPosition(change.position.x, change.position.y)
                                viewModel.sampleColorAtPoint(change.position.x, change.position.y)
                            },
                            onDragEnd = {
                                viewModel.setTouching(false)
                            }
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

                // Magnifier
                if (isTouching && bitmap != null) {
                    val sizePx = magnifierSize.toInt()
                    val zoomPx = zoomFactor.toInt()

                    // Magnifier position: directly above touch point, with user-adjustable offset
                    // Horizontal center aligned with touch point
                    val magnifierX = touchX - sizePx / 2 + magnifierOffsetX
                    // Vertical above touch point by magnifier height + offset
                    val magnifierY = touchY - sizePx - magnifierOffsetY

                    // Generate magnified bitmap
                    LaunchedEffect(touchX, touchY, zoomFactor, magnifierSize) {
                        magnifierBitmap = viewModel.getMagnifierBitmap(
                            touchX, touchY, sizePx, zoomPx
                        )
                    }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(magnifierX.roundToInt(), magnifierY.roundToInt()) }
                            .size(magnifierSize.dp)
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

                        // Crosshair - pure white, always visible
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(sizePx.dp)
                                    .background(Color.White.copy(alpha = 0.9f))
                            )
                            Box(
                                modifier = Modifier
                                    .width(sizePx.dp)
                                    .height(2.dp)
                                    .background(Color.White.copy(alpha = 0.9f))
                            )
                        }
                    }
                }
            }

            // Bottom action bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(16.dp)
                    .align(Alignment.BottomCenter)
            ) {
                Column {
                    // Control toggle button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            Text("重新选择图片")
                        }
                        OutlinedButton(
                            onClick = { showControls = !showControls },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Icon(
                                if (showControls) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (showControls) "隐藏设置" else "显示设置")
                        }
                        Button(
                            onClick = onNavigateBack,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Primary)
                        ) {
                            Text("返回首页")
                        }
                    }

                    // Control sliders
                    if (showControls) {
                        Spacer(modifier = Modifier.height(16.dp))

                        // Magnifier horizontal offset
                        Text(
                            "左右偏移: ${magnifierOffsetX.toInt()} px",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                        Slider(
                            value = magnifierOffsetX,
                            onValueChange = { viewModel.updateMagnifierOffsetX(it) },
                            valueRange = -2000f..2000f,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Magnifier vertical offset
                        Text(
                            "上下偏移: ${magnifierOffsetY.toInt()} px",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                        Slider(
                            value = magnifierOffsetY,
                            onValueChange = { viewModel.updateMagnifierOffsetY(it) },
                            valueRange = -2000f..2000f,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Magnifier size
                        Text(
                            "采样范围: ${magnifierSize.toInt()} px",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                        Slider(
                            value = magnifierSize,
                            onValueChange = { viewModel.updateMagnifierSize(it) },
                            valueRange = 80f..250f,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Zoom factor
                        Text(
                            "放大倍数: ${zoomFactor.toInt()}x",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                        Slider(
                            value = zoomFactor,
                            onValueChange = { viewModel.updateZoomFactor(it) },
                            valueRange = 2f..15f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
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
