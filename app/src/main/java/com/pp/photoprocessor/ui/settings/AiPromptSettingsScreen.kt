package com.pp.photoprocessor.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.pp.photoprocessor.data.ai.AiModelCatalog
import com.pp.photoprocessor.data.ai.AiPrompts
import com.pp.photoprocessor.data.ai.AiSettings
import com.pp.photoprocessor.data.ai.AiSettingsStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiPromptSettingsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { AiSettingsStore(context) }
    val saved = remember { store.getSettings() }
    val knownModel = remember(saved.model) { AiModelCatalog.visionModels.any { it.id == saved.model } }
    var apiKey by rememberSaveable { mutableStateOf(saved.apiKey) }
    var allowUpload by rememberSaveable { mutableStateOf(saved.allowImageUpload) }
    var selectedModel by rememberSaveable { mutableStateOf(if (knownModel) saved.model else AiSettingsStore.DEFAULT_MODEL) }
    var customModel by rememberSaveable { mutableStateOf(if (knownModel) "" else saved.model) }
    var analysisPrompt by rememberSaveable { mutableStateOf(saved.analysisPrompt) }
    var improvementPrompt by rememberSaveable { mutableStateOf(saved.improvementPrompt) }
    var isConfigured by remember { mutableStateOf(saved.isConfigured) }
    var message by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val effectiveModel = customModel.trim().ifBlank { selectedModel }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); message = null } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI 设置") },
                navigationIcon = { IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("智谱 API", style = MaterialTheme.typography.headlineSmall)
            Text("API Key 仅保存在本机。AI 分析会把当前照片上传到智谱服务。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (isConfigured) "当前状态：已配置" else "当前状态：未配置",
                color = if (isConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelLarge
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("智谱 API Key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = allowUpload, onCheckedChange = { allowUpload = it })
                Text("允许上传图片用于 AI 分析")
            }

            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Text("图像理解模型", style = MaterialTheme.typography.headlineSmall)
            Text("模型目录已按智谱开放平台的视觉模型更新；具体可用性与费用取决于账号权限。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            AiModelCatalog.visionModels.forEach { option ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    RadioButton(
                        selected = customModel.isBlank() && selectedModel == option.id,
                        onClick = { selectedModel = option.id; customModel = "" }
                    )
                    Column(Modifier.weight(1f).padding(top = 10.dp)) {
                        Text(option.label, style = MaterialTheme.typography.titleSmall)
                        Text(option.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(option.id, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            OutlinedTextField(
                value = customModel,
                onValueChange = { customModel = it.trim() },
                label = { Text("自定义视觉模型 ID") },
                placeholder = { Text("例如 glm-4.6v-flash") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Text("AI 提示词", style = MaterialTheme.typography.headlineSmall)
            Text("分析提示词同时影响照片观看页和 Analysis Card；修改建议提示词影响照片观看页的改进建议。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            PromptEditor(
                title = "AI 分析提示词", value = analysisPrompt,
                onValueChange = { if (it.length <= 8000) analysisPrompt = it },
                onReset = { analysisPrompt = AiPrompts.DEFAULT_ANALYSIS_PROMPT.trim() }
            )
            PromptEditor(
                title = "修改建议提示词", value = improvementPrompt,
                onValueChange = { if (it.length <= 8000) improvementPrompt = it },
                onReset = { improvementPrompt = AiPrompts.DEFAULT_IMPROVEMENT_PROMPT.trim() }
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    when {
                        effectiveModel.isBlank() -> message = "请选择或输入视觉模型"
                        analysisPrompt.isBlank() || improvementPrompt.isBlank() -> message = "提示词不能为空"
                        else -> {
                            store.saveSettings(
                                AiSettings(
                                    provider = AiSettingsStore.PROVIDER_ZHIPU,
                                    apiKey = apiKey,
                                    model = effectiveModel,
                                    allowImageUpload = allowUpload,
                                    analysisPrompt = analysisPrompt,
                                    improvementPrompt = improvementPrompt
                                )
                            )
                            isConfigured = apiKey.isNotBlank() && allowUpload
                            message = "AI 设置已保存"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("保存全部设置") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PromptEditor(title: String, value: String, onValueChange: (String) -> Unit, onReset: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onReset) { Text("恢复默认") }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        minLines = 8,
        supportingText = { Text("${value.length} / 8000") },
        modifier = Modifier.fillMaxWidth()
    )
}
