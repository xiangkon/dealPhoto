package com.pp.photoprocessor.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.pp.photoprocessor.domain.model.AnalysisCardProject
import com.pp.photoprocessor.domain.model.ColorSamplePoint
import com.pp.photoprocessor.domain.model.TonalSamplePoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object AnalysisCardRenderer {
    const val OUTPUT_WIDTH = 1080
    private const val MARGIN = 72f
    private const val CONTENT_WIDTH = OUTPUT_WIDTH - MARGIN * 2
    private const val SECTION_GAP = 64f
    private const val COLOR_PALETTE_ROW_HEIGHT = 470f
    private const val COLOR_COLUMNS = 4

    fun render(
        project: AnalysisCardProject,
        source: Bitmap,
        grayscale: Bitmap,
        histogram: ImageUtils.HistogramData
    ): Bitmap {
        val imageWidth = reportImageWidth(source)
        val imageHeight = imageWidth * source.height / source.width.toFloat()
        val paletteHeight = colorPaletteHeight(project.colorPoints.size)
        val tonalLegendHeight = if (project.visibleTonalZones.isEmpty()) 0f else 60f
        val tonalContentHeight = imageHeight * 2f + 108f + tonalLegendHeight
        val analysisLines = wrapText(project.analysisText.ifBlank { "尚未填写照片分析。" }, bodyPaint(), CONTENT_WIDTH)
        val analysisHeight = 110f + analysisLines.size * 42f
        val totalHeight = (180f +
            sectionHeight(imageHeight + paletteHeight) +
            sectionHeight(300f) +
            sectionHeight(tonalContentHeight) +
            sectionHeight(imageHeight) +
            analysisHeight + SECTION_GAP + 100f).roundToInt()
        val bitmap = Bitmap.createBitmap(OUTPUT_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(246, 244, 239))
        var y = 72f

        canvas.drawText("PHOTO ANALYSIS", MARGIN, y, titlePaint())
        canvas.drawText("Lumora · 照片分析卡", MARGIN, y + 48f, subtitlePaint())
        canvas.drawText(SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date(project.updatedAt)), OUTPUT_WIDTH - MARGIN, y + 48f, metaPaint().apply { textAlign = Paint.Align.RIGHT })
        y += 132f

        y = drawColorSection(canvas, source, project.colorPoints, imageWidth, imageHeight, y)
        y = drawHistogramSection(canvas, histogram, y)
        y = drawTonalSection(canvas, source, grayscale, project.tonalPoints, project.visibleTonalZones, project.tonalOverlayAlpha, imageWidth, imageHeight, y)
        y = drawImageSection(canvas, "ORIGINAL", "原图", source, imageWidth, imageHeight, y)

        drawSectionHeader(canvas, "ANALYSIS", "照片分析", y)
        var textY = y + 92f
        analysisLines.forEach { line ->
            canvas.drawText(line, MARGIN, textY, bodyPaint())
            textY += 42f
        }
        canvas.drawLine(MARGIN, totalHeight - 76f, OUTPUT_WIDTH - MARGIN, totalHeight - 76f, dividerPaint())
        canvas.drawText("Created with Lumora", MARGIN, totalHeight - 38f, metaPaint())
        return bitmap
    }

    private fun drawImageSection(canvas: Canvas, english: String, chinese: String, image: Bitmap, width: Float, height: Float, top: Float): Float {
        drawSectionHeader(canvas, english, chinese, top)
        drawBitmapFit(canvas, image, centeredLeft(width), top + 84f, width, height)
        return top + sectionHeight(height)
    }

    private fun drawHistogramSection(canvas: Canvas, histogram: ImageUtils.HistogramData, top: Float): Float {
        drawSectionHeader(canvas, "HISTOGRAM", "直方图", top)
        val gap = 24f
        val panelWidth = (CONTENT_WIDTH - gap) / 2f
        val luminanceRect = RectF(MARGIN, top + 84f, MARGIN + panelWidth, top + 384f)
        val rgbRect = RectF(luminanceRect.right + gap, top + 84f, OUTPUT_WIDTH - MARGIN, top + 384f)
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(28, 29, 31) }
        canvas.drawRoundRect(luminanceRect, 12f, 12f, panelPaint)
        canvas.drawRoundRect(rgbRect, 12f, 12f, panelPaint)

        val panelLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 255, 255, 255)
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("LUMINANCE · 明度", luminanceRect.left + 16f, luminanceRect.top + 32f, panelLabelPaint)
        canvas.drawText("RGB", rgbRect.left + 16f, rgbRect.top + 32f, panelLabelPaint)

        val luminancePlot = RectF(luminanceRect.left + 12f, luminanceRect.top + 48f, luminanceRect.right - 12f, luminanceRect.bottom - 12f)
        val rgbPlot = RectF(rgbRect.left + 12f, rgbRect.top + 48f, rgbRect.right - 12f, rgbRect.bottom - 12f)
        drawHistogramChannel(canvas, histogram.luminance, luminancePlot, Color.argb(225, 235, 235, 235))
        drawHistogramChannel(canvas, histogram.red, rgbPlot, Color.argb(210, 245, 72, 72))
        drawHistogramChannel(canvas, histogram.green, rgbPlot, Color.argb(190, 72, 230, 115))
        drawHistogramChannel(canvas, histogram.blue, rgbPlot, Color.argb(205, 75, 135, 250))
        return top + sectionHeight(300f)
    }

    private fun drawHistogramChannel(canvas: Canvas, values: IntArray, rect: RectF, color: Int) {
        val maxValue = values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; strokeWidth = 3f; style = Paint.Style.STROKE }
        val path = android.graphics.Path()
        values.forEachIndexed { index, value ->
            val x = rect.left + index / 255f * rect.width()
            val y = rect.bottom - value.toFloat() / maxValue * (rect.height() - 12f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }

    private fun drawColorSection(canvas: Canvas, source: Bitmap, points: List<ColorSamplePoint>, width: Float, height: Float, top: Float): Float {
        drawSectionHeader(canvas, "COLOR ANALYSIS", "色彩分析", top)
        val left = centeredLeft(width)
        val imageTop = top + 84f
        drawBitmapFit(canvas, source, left, imageTop, width, height)
        points.forEachIndexed { index, point ->
            drawNumberMarker(canvas, left + point.xNormalized * width, imageTop + point.yNormalized * height, (index + 1).toString(), true)
        }
        if (points.isNotEmpty()) {
            val gap = 16f
            val columnCount = minOf(COLOR_COLUMNS, points.size)
            val cardWidth = minOf(210f, (CONTENT_WIDTH - gap * (columnCount - 1)) / columnCount)
            val wheelBitmap = createColorWheelBitmap(128)
            points.forEachIndexed { index, point ->
                val row = index / COLOR_COLUMNS
                val column = index % COLOR_COLUMNS
                val itemsInRow = minOf(COLOR_COLUMNS, points.size - row * COLOR_COLUMNS)
                val rowWidth = cardWidth * itemsInRow + gap * (itemsInRow - 1)
                val rowLeft = (OUTPUT_WIDTH - rowWidth) / 2f
                val x = rowLeft + column * (cardWidth + gap)
                val cardTop = imageTop + height + 24f + row * COLOR_PALETTE_ROW_HEIGHT
                val wheelSize = minOf(112f, cardWidth - 20f)
                val wheelLeft = x + (cardWidth - wheelSize) / 2f
                canvas.drawText("H / S 色轮", x + cardWidth / 2f, cardTop + 17f, colorGroupLabelPaint().apply { textAlign = Paint.Align.CENTER })
                val wheelTop = cardTop + 28f
                val wheelRect = RectF(wheelLeft, wheelTop, wheelLeft + wheelSize, wheelTop + wheelSize)
                canvas.drawBitmap(wheelBitmap, null, wheelRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                drawColorWheelMarker(canvas, point, wheelRect)

                val swatchTop = wheelRect.bottom + 16f
                canvas.drawRoundRect(RectF(x, swatchTop, x + cardWidth, swatchTop + 52f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = point.colorArgb })

                val numberY = swatchTop + 86f
                canvas.drawText(String.format(Locale.US, "%02d", index + 1), x, numberY, colorNumberPaint())
                canvas.drawText("HSB", x, numberY + 30f, colorGroupLabelPaint())
                canvas.drawText("H ${point.hue.roundToInt()}°", x, numberY + 56f, colorValuePaint())
                canvas.drawText("S ${point.saturation.roundToInt()}%  B ${point.brightness.roundToInt()}%", x, numberY + 80f, colorValuePaint())
                canvas.drawText("LAB", x, numberY + 112f, colorGroupLabelPaint())
                canvas.drawText("L* ${one(point.labL)}", x, numberY + 138f, colorValuePaint())
                canvas.drawText("a* ${one(point.labA)}", x, numberY + 162f, colorValuePaint())
                canvas.drawText("b* ${one(point.labB)}", x, numberY + 186f, colorValuePaint())
            }
            wheelBitmap.recycle()
        }
        return top + sectionHeight(height + colorPaletteHeight(points.size))
    }

    private fun createColorWheelBitmap(size: Int): Bitmap {
        val pixels = IntArray(size * size)
        val center = (size - 1) / 2f
        val radius = center
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = x - center
                val dy = y - center
                val distance = sqrt(dx * dx + dy * dy)
                if (distance <= radius) {
                    val hue = ((atan2(dy, dx) * 180.0 / PI + 360.0) % 360.0).toFloat()
                    val saturation = (distance / radius).coerceIn(0f, 1f)
                    pixels[y * size + x] = Color.HSVToColor(floatArrayOf(hue, saturation, 1f))
                } else {
                    pixels[y * size + x] = Color.TRANSPARENT
                }
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun drawColorWheelMarker(canvas: Canvas, point: ColorSamplePoint, rect: RectF) {
        val angle = point.hue / 180f * PI
        val radius = rect.width() / 2f * (point.saturation / 100f).coerceIn(0f, 1f)
        val centerX = rect.centerX()
        val centerY = rect.centerY()
        val markerX = centerX + cos(angle).toFloat() * radius
        val markerY = centerY + sin(angle).toFloat() * radius
        canvas.drawCircle(markerX, markerY, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 4f
        })
        canvas.drawCircle(markerX, markerY, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })
        canvas.drawCircle(rect.centerX(), rect.centerY(), rect.width() / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(130, 30, 30, 30)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        })
    }

    private fun drawTonalSection(
        canvas: Canvas,
        source: Bitmap,
        grayscale: Bitmap,
        points: List<TonalSamplePoint>,
        visibleZones: List<Int>,
        overlayAlpha: Float,
        width: Float,
        height: Float,
        top: Float
    ): Float {
        drawSectionHeader(canvas, "TONAL ANALYSIS", "明度分析", top)
        val left = centeredLeft(width)
        val contentTop = top + 84f
        val subsectionPaint = colorGroupLabelPaint().apply { textSize = 20f }

        canvas.drawText("CLEAN GRAYSCALE · 干净灰度图", left, contentTop + 22f, subsectionPaint)
        val cleanImageTop = contentTop + 36f
        drawBitmapFit(canvas, grayscale, left, cleanImageTop, width, height)

        val zoneLabelTop = cleanImageTop + height + 58f
        canvas.drawText("ZONE OVERLAY · 亚当斯分区", left, zoneLabelTop, subsectionPaint)
        val zoneImageTop = cleanImageTop + height + 72f
        drawBitmapFit(canvas, grayscale, left, zoneImageTop, width, height)
        if (visibleZones.isNotEmpty()) {
            ZoneSystemUtils.createZoneOverlay(source, visibleZones.toSet())?.let { overlay ->
                canvas.drawBitmap(
                    overlay,
                    null,
                    RectF(left, zoneImageTop, left + width, zoneImageTop + height),
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = (overlayAlpha.coerceIn(0.15f, 0.85f) * 255).roundToInt()
                    }
                )
                overlay.recycle()
            }
        }
        points.forEach { point ->
            drawNumberMarker(canvas, left + point.xNormalized * width, zoneImageTop + point.yNormalized * height, ZoneSystemUtils.roman(point.zone), point.luminance < 0.48)
        }
        if (visibleZones.isNotEmpty()) {
            val itemWidth = minOf(76f, CONTENT_WIDTH / visibleZones.size)
            val legendWidth = itemWidth * visibleZones.size
            var legendX = (OUTPUT_WIDTH - legendWidth) / 2f
            val legendY = zoneImageTop + height + 24f
            visibleZones.sorted().forEach { zone ->
                canvas.drawCircle(legendX + 10f, legendY, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ZoneSystemUtils.zoneColor(zone) })
                canvas.drawText("Z ${ZoneSystemUtils.roman(zone)}", legendX + 24f, legendY + 7f, colorValuePaint())
                legendX += itemWidth
            }
        }
        return top + sectionHeight(height * 2f + 108f + if (visibleZones.isEmpty()) 0f else 60f)
    }

    private fun drawBitmapFit(canvas: Canvas, bitmap: Bitmap, left: Float, top: Float, width: Float, height: Float) {
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + width, top + height), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawNumberMarker(canvas: Canvas, x: Float, y: Float, text: String, light: Boolean) {
        val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3.5f; color = if (light) Color.BLACK else Color.WHITE }
        val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f; color = if (light) Color.WHITE else Color.BLACK }
        canvas.drawCircle(x, y, 14.5f, outer); canvas.drawCircle(x, y, 14.5f, inner)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (light) Color.WHITE else Color.BLACK; textSize = if (text.length > 2) 12f else 15f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
        canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private fun drawSectionHeader(canvas: Canvas, english: String, chinese: String, top: Float) {
        canvas.drawText(english, MARGIN, top + 28f, labelPaint())
        canvas.drawText(chinese, OUTPUT_WIDTH - MARGIN, top + 28f, subtitlePaint().apply { textAlign = Paint.Align.RIGHT; textSize = 30f })
        canvas.drawLine(MARGIN, top + 52f, OUTPUT_WIDTH - MARGIN, top + 52f, dividerPaint())
    }

    private fun reportImageWidth(bitmap: Bitmap): Float {
        val aspect = bitmap.width.toFloat() / bitmap.height
        return when {
            aspect >= 1.15f -> CONTENT_WIDTH
            aspect >= 0.95f -> CONTENT_WIDTH * 0.85f
            aspect >= 0.65f -> CONTENT_WIDTH * 0.76f
            else -> CONTENT_WIDTH * 0.66f
        }
    }

    private fun sectionHeight(contentHeight: Float) = 84f + contentHeight + SECTION_GAP
    private fun colorPaletteHeight(pointCount: Int): Float =
        if (pointCount <= 0) 0f else ((pointCount + COLOR_COLUMNS - 1) / COLOR_COLUMNS) * COLOR_PALETTE_ROW_HEIGHT
    private fun centeredLeft(width: Float) = (OUTPUT_WIDTH - width) / 2f
    private fun one(value: Double) = String.format(Locale.US, "%.1f", value)

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.lines().forEach { paragraph ->
            if (paragraph.isEmpty()) { result += ""; return@forEach }
            var start = 0
            while (start < paragraph.length) {
                val count = max(1, paint.breakText(paragraph, start, paragraph.length, true, maxWidth, null))
                result += paragraph.substring(start, start + count)
                start += count
            }
        }
        return result
    }

    private fun titlePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(28, 29, 31); textSize = 50f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.12f }
    private fun subtitlePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(52, 53, 55); textSize = 29f }
    private fun labelPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(35, 36, 38); textSize = 26f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.08f }
    private fun bodyPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(49, 50, 52); textSize = 30f }
    private fun colorNumberPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(35, 36, 38); textSize = 28f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    private fun colorGroupLabelPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(95, 94, 90); textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.08f }
    private fun colorValuePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(55, 56, 58); textSize = 18f }
    private fun metaPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(115, 113, 108); textSize = 22f }
    private fun dividerPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(205, 201, 191); strokeWidth = 2f }
}
