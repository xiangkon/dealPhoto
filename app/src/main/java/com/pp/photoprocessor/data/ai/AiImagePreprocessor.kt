package com.pp.photoprocessor.data.ai

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.sqrt

data class PreparedAiImage(
    val base64Jpeg: String,
    val width: Int,
    val height: Int,
    val wasResized: Boolean,
    val imageProfile: String
)

object AiImagePreprocessor {
    private const val MAX_LONG_EDGE = 1080
    private const val JPEG_QUALITY = 90

    suspend fun prepare(bitmap: Bitmap): PreparedAiImage = withContext(Dispatchers.Default) {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        val uploadBitmap = if (longEdge > MAX_LONG_EDGE) {
            val scale = MAX_LONG_EDGE.toFloat() / longEdge.toFloat()
            val targetWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
            val targetHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } else {
            bitmap
        }

        val output = ByteArrayOutputStream()
        uploadBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        val uploadWidth = uploadBitmap.width
        val uploadHeight = uploadBitmap.height
        val imageProfile = buildImageProfile(uploadBitmap, uploadWidth, uploadHeight, longEdge > MAX_LONG_EDGE)
        if (uploadBitmap !== bitmap) {
            uploadBitmap.recycle()
        }

        PreparedAiImage(
            base64Jpeg = encoded,
            width = uploadWidth,
            height = uploadHeight,
            wasResized = longEdge > MAX_LONG_EDGE,
            imageProfile = imageProfile
        )
    }

    private fun buildImageProfile(bitmap: Bitmap, width: Int, height: Int, wasResized: Boolean): String {
        val sampleStep = maxOf(1, maxOf(width, height) / 360)
        var count = 0
        var redSum = 0L
        var greenSum = 0L
        var blueSum = 0L
        var luminanceSum = 0.0
        var luminanceSquaredSum = 0.0
        val luminanceHistogram = IntArray(256)

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                val red = Color.red(pixel)
                val green = Color.green(pixel)
                val blue = Color.blue(pixel)
                val luminance = (0.299 * red + 0.587 * green + 0.114 * blue).toInt().coerceIn(0, 255)
                redSum += red
                greenSum += green
                blueSum += blue
                luminanceSum += luminance
                luminanceSquaredSum += luminance * luminance
                luminanceHistogram[luminance]++
                count++
                x += sampleStep
            }
            y += sampleStep
        }

        val safeCount = count.coerceAtLeast(1)
        val averageRed = (redSum / safeCount).toInt()
        val averageGreen = (greenSum / safeCount).toInt()
        val averageBlue = (blueSum / safeCount).toInt()
        val averageLuminance = luminanceSum / safeCount
        val variance = (luminanceSquaredSum / safeCount) - (averageLuminance * averageLuminance)
        val contrast = sqrt(variance.coerceAtLeast(0.0))
        val shadowRatio = luminanceHistogram.take(51).sum().toFloat() / safeCount
        val highlightRatio = luminanceHistogram.drop(205).sum().toFloat() / safeCount
        val midtoneRatio = 1f - shadowRatio - highlightRatio
        val dominantTone = when {
            averageLuminance < 82 -> "偏暗"
            averageLuminance > 172 -> "偏亮"
            else -> "中间调为主"
        }
        val colorTemperature = when {
            averageRed - averageBlue > 16 -> "偏暖"
            averageBlue - averageRed > 16 -> "偏冷"
            else -> "冷暖相对中性"
        }

        return """
本地提取的图像指标：
- 上传尺寸：${width}x${height}，${if (wasResized) "已按长边 1080px 等比压缩" else "未压缩"}
- 平均 RGB：R $averageRed，G $averageGreen，B $averageBlue
- 平均亮度：${String.format("%.1f", averageLuminance)} / 255，整体影调：$dominantTone
- 亮度对比：${String.format("%.1f", contrast)}，数值越高代表明暗反差越强
- 阴影占比：${String.format("%.1f", shadowRatio * 100)}%
- 中间调占比：${String.format("%.1f", midtoneRatio * 100)}%
- 高光占比：${String.format("%.1f", highlightRatio * 100)}%
- 色温倾向：$colorTemperature
""".trim()
    }
}
