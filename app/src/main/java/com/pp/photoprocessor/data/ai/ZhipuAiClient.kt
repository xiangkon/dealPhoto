package com.pp.photoprocessor.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class ZhipuAiClient(
    private val baseUrl: String = "https://open.bigmodel.cn/api/paas/v4"
) {
    suspend fun analyzeImage(
        apiKey: String,
        model: String,
        image: PreparedAiImage,
        analysisPrompt: String = AiPrompts.DEFAULT_ANALYSIS_PROMPT
    ): String = withContext(Dispatchers.IO) {
        val selectedModel = model.ifBlank { AiSettingsStore.DEFAULT_MODEL }
        val supportsVision = selectedModel.contains("v", ignoreCase = true)
        val userPrompt = buildString {
            append(analysisPrompt.trim())
            if (supportsVision) {
                append("\n\n请结合上传图片本身和 App 在本地提取的图像指标进行分析。图像指标用于辅助判断影调、色调、对比和后期空间，构图、主体和视觉焦点请以图片内容为准。\n\n")
            } else {
                append("\n\n注意：当前使用的是文本模型，不接收图片输入。请基于 App 在本地提取的图像指标，重点分析影调、色调、对比和后期空间；构图和视觉焦点只能给出有限判断，不要假装看到了画面主体。\n\n")
            }
            append(image.imageProfile)
        }

        val userMessage = if (supportsVision) {
            JSONObject()
                .put("role", "user")
                .put(
                    "content",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("type", "image_url")
                                .put(
                                    "image_url",
                                    JSONObject().put("url", image.base64Jpeg)
                                )
                        )
                        .put(JSONObject().put("type", "text").put("text", userPrompt))
                )
        } else {
            message("user", userPrompt)
        }

        val messages = JSONArray()
            .put(message("system", AiPrompts.SYSTEM.trim()))
            .put(userMessage)

        requestChatCompletion(apiKey, selectedModel, messages, maxTokens = 1600)
    }

    suspend fun generateSuggestions(
        apiKey: String,
        model: String,
        analysis: String,
        improvementPrompt: String = AiPrompts.DEFAULT_IMPROVEMENT_PROMPT
    ): String = withContext(Dispatchers.IO) {
        val userPrompt = buildString {
            append(improvementPrompt.trim())
            append("\n\n上一步分析内容：\n")
            append(analysis.trim())
        }
        val messages = JSONArray()
            .put(message("system", AiPrompts.SYSTEM.trim()))
            .put(message("user", userPrompt))

        requestChatCompletion(apiKey, model, messages, maxTokens = 1400)
    }

    private fun requestChatCompletion(
        apiKey: String,
        model: String,
        messages: JSONArray,
        maxTokens: Int
    ): String {
        val body = JSONObject()
            .put("model", model.ifBlank { AiSettingsStore.DEFAULT_MODEL })
            .put("messages", messages)
            .put("stream", false)
            .put("max_tokens", maxTokens)

        val connection = (URL("$baseUrl/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }

        try {
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
            }

            val responseCode = connection.responseCode
            val responseText = readResponse(connection, responseCode)
            if (responseCode !in 200..299) {
                throw IllegalStateException(parseError(responseText, responseCode))
            }

            val choice = JSONObject(responseText)
                .getJSONArray("choices")
                .getJSONObject(0)
            val finishReason = choice.optString("finish_reason")
            val content = choice
                .getJSONObject("message")
                .optString("content")
                .trim()

            if (content.isBlank()) {
                throw IllegalStateException("模型返回内容为空")
            }
            if (finishReason == "length") {
                throw IllegalStateException("模型输出被截断，请重试或切换更高配额模型")
            }
            return content
        } finally {
            connection.disconnect()
        }
    }

    private fun message(role: String, content: String): JSONObject =
        JSONObject().put("role", role).put("content", content)

    private fun readResponse(connection: HttpURLConnection, responseCode: Int): String {
        val stream = if (responseCode in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream ?: connection.inputStream
        }
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            reader.readText()
        }
    }

    private fun parseError(responseText: String, responseCode: Int): String {
        return runCatching {
            val error = JSONObject(responseText).optJSONObject("error")
            error?.optString("message")?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: "AI 请求失败，错误码 $responseCode"
    }
}
