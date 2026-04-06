package com.pp.photoprocessor.ui.colorpicker

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pp.photoprocessor.ui.theme.*
import com.pp.photoprocessor.util.ColorUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerScreen(
    onNavigateBack: () -> Unit,
    viewModel: ColorPickerViewModel = viewModel()
) {
    val context = LocalContext.current

    val hasOverlayPermission by viewModel.hasOverlayPermission.collectAsState()
    val hasMediaProjection by viewModel.hasMediaProjection.collectAsState()
    val isServiceRunning by viewModel.isServiceRunning.collectAsState()
    val zoomLevel by viewModel.zoomLevel.collectAsState()

    var showPermissionDialog by remember { mutableStateOf(false) }
    var showProjectionDialog by remember { mutableStateOf(false) }

    // Check permissions on launch
    LaunchedEffect(Unit) {
        viewModel.updateOverlayPermission()
    }

    // MediaProjection launcher
    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val mediaProjectionManager =
                context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mediaProjectionManager.getMediaProjection(
                result.resultCode,
                result.data!!
            )
            projection?.let {
                // Start service and apply projection when connected
                viewModel.startServiceWithProjection(context, it)
            }
        }
    }

    // Overlay permission launcher
    val overlayLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.updateOverlayPermission()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("屏幕取色") },
                navigationIcon = {
                    IconButton(onClick = {
                        if (isServiceRunning) {
                            viewModel.hideFloatingWindow()
                            viewModel.stopService(context)
                        }
                        onNavigateBack()
                    }) {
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
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Colorize,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = Primary
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Status card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    StatusRow("悬浮窗权限", hasOverlayPermission)
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusRow("屏幕截取", hasMediaProjection)
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusRow("服务运行中", isServiceRunning)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Zoom control
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "放大倍数: ${String.format("%.1f", zoomLevel)}x",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    Slider(
                        value = zoomLevel,
                        onValueChange = { viewModel.updateZoomLevel(it) },
                        valueRange = 1f..5f,
                        steps = 8,
                        colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Instructions
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "使用方法",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    InstructionItem("1. 点击下方按钮开启悬浮窗")
                    InstructionItem("2. 首次需授权悬浮窗权限")
                    InstructionItem("3. 拖动悬浮图标调整位置")
                    InstructionItem("4. 点击图标进入取色模式")
                    InstructionItem("5. 触摸屏幕任意位置取色")
                    InstructionItem("6. LAB数值显示在右上角")
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Action buttons
            if (!isServiceRunning) {
                Button(
                    onClick = {
                        if (!hasOverlayPermission) {
                            showPermissionDialog = true
                        } else if (!hasMediaProjection) {
                            showProjectionDialog = true
                        } else {
                            viewModel.startService(context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text(
                        when {
                            !hasOverlayPermission -> "开启悬浮窗权限"
                            !hasMediaProjection -> "开启屏幕截取权限"
                            else -> "启动取色服务"
                        }
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.showFloatingWindow() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary)
                    ) {
                        Text("显示悬浮窗")
                    }
                    Button(
                        onClick = {
                            viewModel.hideFloatingWindow()
                            viewModel.stopService(context)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Error)
                    ) {
                        Text("停止服务")
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // Overlay permission dialog
    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text("需要悬浮窗权限") },
            text = {
                Text("此功能需要您授权悬浮窗权限，以便在屏幕上显示取色工具。")
            },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionDialog = false
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    overlayLauncher.launch(intent)
                }) {
                    Text("去授权")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // MediaProjection dialog
    if (showProjectionDialog) {
        AlertDialog(
            onDismissRequest = { showProjectionDialog = false },
            title = { Text("需要屏幕截取权限") },
            text = {
                Text("此权限仅用于屏幕颜色采样，不会录制或存储您的屏幕内容。")
            },
            confirmButton = {
                TextButton(onClick = {
                    showProjectionDialog = false
                    val mediaProjectionManager =
                        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    val intent = mediaProjectionManager.createScreenCaptureIntent()
                    projectionLauncher.launch(intent)
                }) {
                    Text("继续")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProjectionDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
fun StatusRow(label: String, isActive: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isActive) Color(0xFF4CAF50L) else Error)
        )
    }
}

@Composable
fun InstructionItem(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}
