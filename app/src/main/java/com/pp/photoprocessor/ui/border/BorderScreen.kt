package com.pp.photoprocessor.ui.border

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pp.photoprocessor.domain.model.LogoItem
import com.pp.photoprocessor.ui.theme.*
import com.pp.photoprocessor.util.ImageUtils.ExifPosition
import com.pp.photoprocessor.util.ImageUtils.LogoPosition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BorderScreen(
    onNavigateBack: () -> Unit,
    viewModel: BorderViewModel = viewModel()
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // States
    val images by viewModel.images.collectAsState()
    val currentBitmap by viewModel.currentBitmap.collectAsState()
    val previewBitmap by viewModel.previewBitmap.collectAsState()
    val logos by viewModel.logos.collectAsState()
    val selectedLogo by viewModel.selectedLogo.collectAsState()
    val leftRightTopRatio by viewModel.leftRightTopRatio.collectAsState()
    val bottomRatio by viewModel.bottomRatio.collectAsState()
    val logoScale by viewModel.logoScale.collectAsState()
    val logoPosition by viewModel.logoPosition.collectAsState()
    val showExif by viewModel.showExif.collectAsState()
    val showLogo by viewModel.showLogo.collectAsState()
    val exifData by viewModel.exifData.collectAsState()
    val fontSize by viewModel.fontSize.collectAsState()
    val exifPosition by viewModel.exifPosition.collectAsState()
    val borderColor by viewModel.borderColor.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val saveSuccess by viewModel.saveSuccess.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val saveQuality by viewModel.saveQuality.collectAsState()

    // Dialog states
    var showOverwriteDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showLogoDialog by remember { mutableStateOf(false) }
    var showExifDialog by remember { mutableStateOf(false) }
    var pendingLogoUri by remember { mutableStateOf<Uri?>(null) }
    var tempSaveQuality by remember { mutableStateOf(95) }

    // Image picker
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.loadImages(uris)
        }
    }

    // Logo picker
    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            pendingLogoUri = it
            showLogoDialog = true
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

    // Handle save success
    LaunchedEffect(saveSuccess) {
        if (saveSuccess) {
            showSaveDialog = false
            viewModel.clearSaveSuccess()
        }
    }

    // Handle error
    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            // Show snackbar or handle error
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("添加边框") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = TextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = { showSaveDialog = true }) {
                        Icon(Icons.Default.Save, contentDescription = "保存", tint = TextPrimary)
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
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (images.isEmpty()) {
            // Empty state - import images
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "点击下方按钮导入图片",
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
                        Text("选择图片 (最多20张)")
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                // Fixed top half - Preview area (50% of remaining space)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Surface),
                    contentAlignment = Alignment.Center
                ) {
                    previewBitmap?.let { bitmap ->
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "预览",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } ?: currentBitmap?.let { bitmap ->
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "预览",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                // Scrollable bottom half - Controls (50% of remaining space)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp)
                ) {
                    // Thumbnail strip if multiple images
                    if (images.size > 1) {
                        Text(
                            "已选择 ${images.size} 张图片",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Border controls
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "边框设置",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                "左右上边框 (${String.format("%.0f", leftRightTopRatio * 100)}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Slider(
                                value = leftRightTopRatio,
                                onValueChange = { viewModel.updateBorderRatios(it, bottomRatio) },
                                valueRange = 0.01f..0.3f,
                                colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                "下边框 (${String.format("%.0f", bottomRatio * 100)}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Slider(
                                value = bottomRatio,
                                onValueChange = { viewModel.updateBorderRatios(leftRightTopRatio, it) },
                                valueRange = 0.01f..0.3f,
                                colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                "边框颜色",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BorderColorButton(
                                    color = android.graphics.Color.WHITE,
                                    isSelected = borderColor == android.graphics.Color.WHITE,
                                    onClick = { viewModel.updateBorderColor(android.graphics.Color.WHITE) }
                                )
                                BorderColorButton(
                                    color = android.graphics.Color.BLACK,
                                    isSelected = borderColor == android.graphics.Color.BLACK,
                                    onClick = { viewModel.updateBorderColor(android.graphics.Color.BLACK) }
                                )
                                BorderColorButton(
                                    color = android.graphics.Color.TRANSPARENT,
                                    isSelected = borderColor == android.graphics.Color.TRANSPARENT,
                                    onClick = { viewModel.updateBorderColor(android.graphics.Color.TRANSPARENT) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Logo settings
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Logo设置", style = MaterialTheme.typography.titleMedium)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("显示", style = MaterialTheme.typography.bodySmall)
                                    Switch(
                                        checked = showLogo,
                                        onCheckedChange = { viewModel.updateShowLogo(it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Primary)
                                    )
                                    IconButton(
                                        onClick = { logoPicker.launch(arrayOf("image/png", "image/*")) }
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "添加Logo", tint = TextPrimary)
                                    }
                                    selectedLogo?.let {
                                        IconButton(
                                            onClick = { viewModel.removeLogo(it.id) }
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "删除Logo", tint = TextPrimary)
                                        }
                                    }
                                }
                            }

                            // Logo selector
                            if (logos.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(logos) { logo ->
                                        LogoChip(
                                            logo = logo,
                                            isSelected = selectedLogo?.id == logo.id,
                                            onClick = { viewModel.selectLogo(logo) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                            }

                            Text(
                                "Logo大小",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Slider(
                                    value = logoScale,
                                    onValueChange = { viewModel.updateLogoScale(it) },
                                    valueRange = 0.01f..0.3f,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                                )
                                OutlinedTextField(
                                    value = (logoScale * 100).toInt().toString(),
                                    onValueChange = { newValue ->
                                        newValue.toIntOrNull()?.let { v ->
                                            if (v in 1..30) {
                                                viewModel.updateLogoScale(v / 100f)
                                            }
                                        }
                                    },
                                    modifier = Modifier.width(70.dp),
                                    singleLine = true,
                                    textStyle = TextStyle(color = TextPrimary),
                                    suffix = { Text("%") }
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                "Logo位置",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PositionButton(
                                    text = "左",
                                    isSelected = logoPosition == LogoPosition.LEFT,
                                    onClick = { viewModel.updateLogoPosition(LogoPosition.LEFT) },
                                    modifier = Modifier.weight(1f)
                                )
                                PositionButton(
                                    text = "中",
                                    isSelected = logoPosition == LogoPosition.CENTER,
                                    onClick = { viewModel.updateLogoPosition(LogoPosition.CENTER) },
                                    modifier = Modifier.weight(1f)
                                )
                                PositionButton(
                                    text = "右",
                                    isSelected = logoPosition == LogoPosition.RIGHT,
                                    onClick = { viewModel.updateLogoPosition(LogoPosition.RIGHT) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // EXIF settings
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("拍摄参数", style = MaterialTheme.typography.titleMedium)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("显示", style = MaterialTheme.typography.bodySmall)
                                    Switch(
                                        checked = showExif,
                                        onCheckedChange = { viewModel.updateShowExif(it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Primary)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(onClick = { showExifDialog = true }) {
                                        Icon(Icons.Default.Edit, contentDescription = "编辑", tint = TextPrimary)
                                    }
                                }
                            }

                            // Display current EXIF
                            if (showExif) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    buildExifDisplayText(exifData),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextPrimary
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    "字号",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Slider(
                                        value = fontSize,
                                        onValueChange = { viewModel.updateFontSize(it) },
                                        valueRange = 8f..100f,
                                        modifier = Modifier.weight(1f),
                                        colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                                    )
                                    OutlinedTextField(
                                        value = fontSize.toInt().toString(),
                                        onValueChange = { newValue ->
                                            newValue.toIntOrNull()?.let { v ->
                                                if (v in 8..100) {
                                                    viewModel.updateFontSize(v.toFloat())
                                                }
                                            }
                                        },
                                        modifier = Modifier.width(70.dp),
                                        singleLine = true,
                                        textStyle = TextStyle(color = TextPrimary),
                                        suffix = { Text("px") }
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    "参数位置",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PositionButton(
                                        text = "左",
                                        isSelected = exifPosition == ExifPosition.LEFT,
                                        onClick = { viewModel.updateExifPosition(ExifPosition.LEFT) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    PositionButton(
                                        text = "中",
                                        isSelected = exifPosition == ExifPosition.CENTER,
                                        onClick = { viewModel.updateExifPosition(ExifPosition.CENTER) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    PositionButton(
                                        text = "右",
                                        isSelected = exifPosition == ExifPosition.RIGHT,
                                        onClick = { viewModel.updateExifPosition(ExifPosition.RIGHT) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Re-import button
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

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }

    // Save dialog
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("保存图片") },
            text = {
                Column {
                    Text("选择保存方式")
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "导出质量: $tempSaveQuality%",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = tempSaveQuality.toFloat(),
                        onValueChange = { tempSaveQuality = it.toInt() },
                        valueRange = 50f..100f,
                        colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateSaveQuality(tempSaveQuality)
                    viewModel.saveImage(overwrite = false)
                    showSaveDialog = false
                }) {
                    Text("另存为新图")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.updateSaveQuality(tempSaveQuality)
                    showOverwriteDialog = true
                }) {
                    Text("覆盖原图")
                }
            }
        )
    }

    // Overwrite confirmation dialog
    if (showOverwriteDialog) {
        AlertDialog(
            onDismissRequest = { showOverwriteDialog = false },
            title = { Text("确认覆盖") },
            text = { Text("确定要覆盖原图吗？此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveImage(overwrite = true)
                    showOverwriteDialog = false
                    showSaveDialog = false
                }) {
                    Text("确定覆盖")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverwriteDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // Logo name dialog
    if (showLogoDialog) {
        var logoName by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showLogoDialog = false },
            title = { Text("输入Logo名称") },
            text = {
                OutlinedTextField(
                    value = logoName,
                    onValueChange = { logoName = it },
                    label = { Text("名称（仅库内使用）") },
                    singleLine = true,
                    textStyle = TextStyle(color = TextPrimary)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingLogoUri?.let { uri ->
                            if (logoName.isNotBlank()) {
                                viewModel.addLogo(logoName, uri)
                            }
                        }
                        showLogoDialog = false
                        pendingLogoUri = null
                    }
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLogoDialog = false
                    pendingLogoUri = null
                }) {
                    Text("取消")
                }
            }
        )
    }

    // EXIF edit dialog
    if (showExifDialog) {
        var focalLength by remember { mutableStateOf(exifData.focalLength) }
        var shutterSpeed by remember { mutableStateOf(exifData.shutterSpeed) }
        var aperture by remember { mutableStateOf(exifData.aperture) }
        var iso by remember { mutableStateOf(exifData.iso) }

        AlertDialog(
            onDismissRequest = { showExifDialog = false },
            title = { Text("编辑拍摄参数") },
            text = {
                Column {
                    OutlinedTextField(
                        value = focalLength,
                        onValueChange = { focalLength = it },
                        label = { Text("焦距") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = shutterSpeed,
                        onValueChange = { shutterSpeed = it },
                        label = { Text("快门速度") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = aperture,
                        onValueChange = { aperture = it },
                        label = { Text("光圈") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = iso,
                        onValueChange = { iso = it },
                        label = { Text("ISO") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateExifData(
                        exifData.copy(
                            focalLength = focalLength,
                            shutterSpeed = shutterSpeed,
                            aperture = aperture,
                            iso = iso
                        )
                    )
                    showExifDialog = false
                }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExifDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
fun PositionButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) Primary else SurfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isSelected) OnPrimary else TextPrimary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun LogoChip(
    logo: LogoItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) Primary else SurfaceVariant)
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = if (isSelected) Primary else SurfaceVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = logo.name.take(6).uppercase(),
            style = MaterialTheme.typography.bodySmall,
            color = if (isSelected) OnPrimary else TextPrimary
        )
    }
}

@Composable
fun BorderColorButton(
    color: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderModifier = if (color == android.graphics.Color.TRANSPARENT) {
        Modifier.border(2.dp, TextSecondary, CircleShape)
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(color))
            .then(borderModifier)
            .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) Primary else TextSecondary,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (color == android.graphics.Color.TRANSPARENT) {
            // Draw a diagonal line for transparent indicator
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(Color.White, CircleShape)
            )
        }
    }
}

private fun buildExifDisplayText(exif: com.pp.photoprocessor.domain.model.ExifData): String {
    val parts = mutableListOf<String>()
    if (exif.focalLength.isNotEmpty()) parts.add("${exif.focalLength}mm")
    if (exif.shutterSpeed.isNotEmpty()) parts.add("${exif.shutterSpeed}s")
    if (exif.aperture.isNotEmpty()) parts.add("f${exif.aperture}")
    if (exif.iso.isNotEmpty()) parts.add("iso${exif.iso}")
    return parts.joinToString("  ")
}
