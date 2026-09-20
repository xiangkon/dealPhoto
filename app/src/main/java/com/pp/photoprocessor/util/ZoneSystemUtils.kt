package com.pp.photoprocessor.util

import android.graphics.Bitmap
import android.graphics.Color
import com.pp.photoprocessor.domain.model.TonalSamplePoint
import java.util.UUID
import kotlin.math.ln
import kotlin.math.roundToInt

object ZoneSystemUtils {
    fun dominantZones(zoneCounts: IntArray, limit: Int = 3): List<Int> =
        zoneCounts.indices
            .filter { zoneCounts[it] > 0 }
            .sortedWith(compareByDescending<Int> { zoneCounts[it] }.thenBy { it })
            .take(limit.coerceAtLeast(0))

    fun sample(bitmap: Bitmap, xNormalized: Float, yNormalized: Float, id: String = UUID.randomUUID().toString()): TonalSamplePoint {
        val centerX = (xNormalized.coerceIn(0f, 1f) * (bitmap.width - 1)).roundToInt()
        val centerY = (yNormalized.coerceIn(0f, 1f) * (bitmap.height - 1)).roundToInt()
        var sum = 0.0
        var count = 0
        for (y in (centerY - 2).coerceAtLeast(0)..(centerY + 2).coerceAtMost(bitmap.height - 1)) {
            for (x in (centerX - 2).coerceAtLeast(0)..(centerX + 2).coerceAtMost(bitmap.width - 1)) {
                val color = bitmap.getPixel(x, y)
                sum += GrayscaleUtils.relativeLuminance(Color.red(color), Color.green(color), Color.blue(color))
                count++
            }
        }
        val luminance = sum / count.coerceAtLeast(1)
        val zone = zoneForLuminance(luminance)
        return TonalSamplePoint(id, xNormalized.coerceIn(0f, 1f), yNormalized.coerceIn(0f, 1f), luminance, zone)
    }

    fun zoneForLuminance(luminance: Double): Int =
        (5.0 + log2(luminance.coerceAtLeast(0.00001) / 0.18)).roundToInt().coerceIn(0, 10)

    fun createZoneOverlay(bitmap: Bitmap, selectedZones: Set<Int>, maxLongEdge: Int = 1080): Bitmap? {
        if (selectedZones.isEmpty()) return null
        val longEdge = maxOf(bitmap.width, bitmap.height)
        val scale = minOf(1f, maxLongEdge.toFloat() / longEdge)
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val working = if (width == bitmap.width && height == bitmap.height) bitmap else Bitmap.createScaledBitmap(bitmap, width, height, true)
        val overlay = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val sourceRow = IntArray(width)
        val overlayRow = IntArray(width)
        for (y in 0 until height) {
            working.getPixels(sourceRow, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                val pixel = sourceRow[x]
                val luminance = GrayscaleUtils.relativeLuminance(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
                val zone = zoneForLuminance(luminance)
                overlayRow[x] = if (zone in selectedZones) zoneColor(zone) else Color.TRANSPARENT
            }
            overlay.setPixels(overlayRow, 0, width, 0, y, width, 1)
        }
        if (working !== bitmap) working.recycle()
        return overlay
    }

    fun zoneColor(zone: Int): Int = intArrayOf(
        Color.rgb(80, 40, 180),
        Color.rgb(40, 80, 220),
        Color.rgb(20, 145, 230),
        Color.rgb(0, 180, 190),
        Color.rgb(0, 170, 95),
        Color.rgb(150, 190, 30),
        Color.rgb(245, 190, 20),
        Color.rgb(245, 125, 20),
        Color.rgb(225, 55, 45),
        Color.rgb(205, 45, 125),
        Color.rgb(145, 55, 175)
    )[zone.coerceIn(0, 10)]

    fun roman(zone: Int): String = listOf("0", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")[zone.coerceIn(0, 10)]

    private fun log2(value: Double): Double = ln(value) / ln(2.0)
}
