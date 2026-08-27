package com.pp.photoprocessor.data.analysis

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.pp.photoprocessor.domain.model.AnalysisCardProject
import com.pp.photoprocessor.domain.model.AnalysisSource
import com.pp.photoprocessor.domain.model.ColorSamplePoint
import com.pp.photoprocessor.domain.model.TonalSamplePoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AnalysisCardRepository(private val context: Context) {
    private val projectDirectory = File(context.filesDir, "analysis_cards")

    suspend fun findBySource(sourceUri: String): AnalysisCardProject? = withContext(Dispatchers.IO) {
        if (!projectDirectory.exists()) return@withContext null
        projectDirectory.listFiles { file -> file.extension == "json" }
            ?.mapNotNull { runCatching { decode(it.readText()) }.getOrNull() }
            ?.filter { it.sourceImageUri == sourceUri }
            ?.maxByOrNull { it.updatedAt }
    }

    suspend fun load(id: String): AnalysisCardProject? = withContext(Dispatchers.IO) {
        val file = projectFile(id)
        if (!file.exists()) null else runCatching { decode(file.readText()) }.getOrNull()
    }

    suspend fun saveProject(project: AnalysisCardProject) = withContext(Dispatchers.IO) {
        projectDirectory.mkdirs()
        val target = projectFile(project.id)
        val temporary = File(projectDirectory, ".${project.id}.tmp")
        temporary.writeText(encode(project).toString(2))
        if (!temporary.renameTo(target)) {
            target.writeText(temporary.readText())
            temporary.delete()
        }
    }

    suspend fun saveRenderedJpeg(
        bitmap: Bitmap,
        sourceDisplayName: String,
        existingUri: String?
    ): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val existing = existingUri?.let(Uri::parse)
        if (existing != null) {
            val updated = runCatching {
                resolver.openOutputStream(existing, "wt")?.use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output))
                } ?: error("无法打开已有分析卡")
                existing
            }.getOrNull()
            if (updated != null) return@withContext updated
        }

        val stem = sourceDisplayName.substringBeforeLast('.').ifBlank { "Photo" }
            .replace(Regex("[^A-Za-z0-9_\\-\\u4e00-\\u9fa5]"), "_")
        val time = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Lumora_Analysis_${stem}_$time.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Analysis Card")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("无法创建分析卡文件")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output))
            } ?: error("无法写入分析卡")
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            uri
        } catch (throwable: Throwable) {
            resolver.delete(uri, null, null)
            throw throwable
        }
    }

    private fun projectFile(id: String) = File(projectDirectory, "$id.json")

    private fun encode(project: AnalysisCardProject) = JSONObject().apply {
        put("version", project.version)
        put("id", project.id)
        put("sourceImageUri", project.sourceImageUri)
        put("renderedImageUri", project.renderedImageUri)
        put("sourceWidth", project.sourceWidth)
        put("sourceHeight", project.sourceHeight)
        put("sourceDisplayName", project.sourceDisplayName)
        put("analysisText", project.analysisText)
        put("visibleTonalZones", JSONArray(project.visibleTonalZones))
        put("tonalOverlayAlpha", project.tonalOverlayAlpha.toDouble())
        put("analysisSource", project.analysisSource.name)
        put("createdAt", project.createdAt)
        put("updatedAt", project.updatedAt)
        put("colorPoints", JSONArray().apply {
            project.colorPoints.forEach { point -> put(JSONObject().apply {
                put("id", point.id); put("x", point.xNormalized); put("y", point.yNormalized)
                put("argb", point.colorArgb); put("hue", point.hue); put("saturation", point.saturation)
                put("brightness", point.brightness); put("labL", point.labL); put("labA", point.labA); put("labB", point.labB)
            }) }
        })
        put("tonalPoints", JSONArray().apply {
            project.tonalPoints.forEach { point -> put(JSONObject().apply {
                put("id", point.id); put("x", point.xNormalized); put("y", point.yNormalized)
                put("luminance", point.luminance); put("zone", point.zone)
            }) }
        })
    }

    private fun decode(text: String): AnalysisCardProject {
        val json = JSONObject(text)
        val colors = json.optJSONArray("colorPoints") ?: JSONArray()
        val tonals = json.optJSONArray("tonalPoints") ?: JSONArray()
        return AnalysisCardProject(
            version = json.optInt("version", 1), id = json.getString("id"),
            sourceImageUri = json.getString("sourceImageUri"),
            renderedImageUri = json.optString("renderedImageUri").takeIf { it.isNotBlank() && it != "null" },
            sourceWidth = json.getInt("sourceWidth"), sourceHeight = json.getInt("sourceHeight"),
            sourceDisplayName = json.optString("sourceDisplayName", "Photo"),
            colorPoints = (0 until colors.length()).map { index -> colors.getJSONObject(index).let { point ->
                ColorSamplePoint(point.getString("id"), point.getDouble("x").toFloat(), point.getDouble("y").toFloat(),
                    point.getInt("argb"), point.getDouble("hue").toFloat(), point.getDouble("saturation").toFloat(),
                    point.getDouble("brightness").toFloat(), point.getDouble("labL"), point.getDouble("labA"), point.getDouble("labB"))
            } },
            tonalPoints = (0 until tonals.length()).map { index -> tonals.getJSONObject(index).let { point ->
                TonalSamplePoint(point.getString("id"), point.getDouble("x").toFloat(), point.getDouble("y").toFloat(),
                    point.getDouble("luminance"), point.getInt("zone"))
            } },
            visibleTonalZones = json.optJSONArray("visibleTonalZones")?.let { zones ->
                (0 until zones.length()).map { zones.getInt(it) }.filter { it in 0..10 }
            }.orEmpty(),
            tonalOverlayAlpha = json.optDouble("tonalOverlayAlpha", 0.45).toFloat().coerceIn(0.15f, 0.85f),
            analysisText = json.optString("analysisText"),
            analysisSource = runCatching { AnalysisSource.valueOf(json.optString("analysisSource")) }.getOrDefault(AnalysisSource.MANUAL),
            createdAt = json.getLong("createdAt"), updatedAt = json.getLong("updatedAt")
        )
    }
}
