package com.pp.photoprocessor.data.ai

import android.content.Context

data class AiSettings(
    val provider: String = AiSettingsStore.PROVIDER_ZHIPU,
    val apiKey: String = "",
    val model: String = AiSettingsStore.DEFAULT_MODEL,
    val allowImageUpload: Boolean = true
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
        allowImageUpload = prefs.getBoolean(KEY_ALLOW_UPLOAD, true)
    )

    fun saveSettings(settings: AiSettings) {
        prefs.edit()
            .putString(KEY_PROVIDER, settings.provider)
            .putString(KEY_API_KEY, settings.apiKey.trim())
            .putString(KEY_MODEL, settings.model.ifBlank { DEFAULT_MODEL })
            .putBoolean(KEY_ALLOW_UPLOAD, settings.allowImageUpload)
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
    }
}
