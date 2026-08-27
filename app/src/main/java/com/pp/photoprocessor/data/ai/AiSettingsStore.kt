package com.pp.photoprocessor.data.ai

import android.content.Context

data class AiSettings(
    val provider: String = AiSettingsStore.PROVIDER_ZHIPU,
    val apiKey: String = "",
    val model: String = AiSettingsStore.DEFAULT_MODEL,
    val allowImageUpload: Boolean = true,
    val analysisPrompt: String = AiPrompts.DEFAULT_ANALYSIS_PROMPT.trim(),
    val improvementPrompt: String = AiPrompts.DEFAULT_IMPROVEMENT_PROMPT.trim()
) {
    val isConfigured: Boolean
        get() = provider == AiSettingsStore.PROVIDER_ZHIPU && apiKey.isNotBlank() && allowImageUpload
}

class AiSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSettings(): AiSettings = AiSettings(
        provider = prefs.getString(KEY_PROVIDER, PROVIDER_ZHIPU) ?: PROVIDER_ZHIPU,
        apiKey = prefs.getString(KEY_API_KEY, "") ?: "",
        model = prefs.getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL,
        allowImageUpload = prefs.getBoolean(KEY_ALLOW_UPLOAD, true),
        analysisPrompt = getAnalysisPrompt(),
        improvementPrompt = getImprovementPrompt()
    )

    fun saveSettings(settings: AiSettings) {
        prefs.edit()
            .putString(KEY_PROVIDER, settings.provider)
            .putString(KEY_API_KEY, settings.apiKey.trim())
            .putString(KEY_MODEL, settings.model.ifBlank { DEFAULT_MODEL })
            .putBoolean(KEY_ALLOW_UPLOAD, settings.allowImageUpload)
            .putString(KEY_ANALYSIS_PROMPT, settings.analysisPrompt.trim().ifBlank { AiPrompts.DEFAULT_ANALYSIS_PROMPT.trim() })
            .putString(KEY_IMPROVEMENT_PROMPT, settings.improvementPrompt.trim().ifBlank { AiPrompts.DEFAULT_IMPROVEMENT_PROMPT.trim() })
            .apply()
    }

    fun getAnalysisPrompt(): String = prefs.getString(KEY_ANALYSIS_PROMPT, null)
        ?.trim()?.takeIf { it.isNotBlank() } ?: AiPrompts.DEFAULT_ANALYSIS_PROMPT.trim()

    fun getImprovementPrompt(): String = prefs.getString(KEY_IMPROVEMENT_PROMPT, null)
        ?.trim()?.takeIf { it.isNotBlank() } ?: AiPrompts.DEFAULT_IMPROVEMENT_PROMPT.trim()

    fun savePrompts(analysisPrompt: String, improvementPrompt: String) {
        require(analysisPrompt.isNotBlank() && improvementPrompt.isNotBlank()) { "提示词不能为空" }
        prefs.edit()
            .putString(KEY_ANALYSIS_PROMPT, analysisPrompt.trim())
            .putString(KEY_IMPROVEMENT_PROMPT, improvementPrompt.trim())
            .apply()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_API_KEY).apply()
    }

    companion object {
        const val PROVIDER_ZHIPU = "ZhipuAI"
        const val DEFAULT_MODEL = "glm-4.6v-flash"
        private const val PREFS_NAME = "ai_settings"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_MODEL = "model"
        private const val KEY_ALLOW_UPLOAD = "allow_image_upload"
        private const val KEY_ANALYSIS_PROMPT = "analysis_prompt"
        private const val KEY_IMPROVEMENT_PROMPT = "improvement_prompt"
    }
}
