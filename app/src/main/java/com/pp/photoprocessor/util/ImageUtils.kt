package com.pp.photoprocessor.util

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.pp.photoprocessor.domain.model.ExifData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.roundToInt

object ImageUtils {

    data class BorderParams(
        val leftRightTopRatio: Float,  // Ratio for left, right, top borders
        val bottomRatio: Float,        // Ratio for bottom border
        val logoScale: Float,           // Logo scale relative to image shortest edge
        val logoPosition: LogoPosition, // Logo position on bottom border
        val showExif: Boolean,
        val showLogo: Boolean,          // Whether to show logo
        val exifData: ExifData,
        val fontSize: Float,
        val exifPosition: ExifPosition,
        val borderColor: Int = Color.WHITE  // Border color
    )

    enum class LogoPosition { LEFT, CENTER, RIGHT }
    enum class ExifPosition { LEFT, CENTER, RIGHT }

    suspend fun loadBitmap(
        context: Context,
        uri: Uri,
        maxLongEdge: Int? = null
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                maxLongEdge?.takeIf { it > 0 }?.let { requestedEdge ->
                    val width = info.size.width
                    val height = info.size.height
                    val sourceLongEdge = maxOf(width, height)
                    if (sourceLongEdge > requestedEdge) {
                        val scale = requestedEdge.toFloat() / sourceLongEdge
                        decoder.setTargetSize(
                            (width * scale).roundToInt().coerceAtLeast(1),
                            (height * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }
            if (decoded.config == Bitmap.Config.ARGB_8888) {
                decoded
            } else {
                decoded.copy(Bitmap.Config.ARGB_8888, false)
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun loadBitmapWithExif(context: Context, uri: Uri): Pair<Bitmap?, ExifData> = withContext(Dispatchers.IO) {
        var bitmap: Bitmap? = null
        var exifData = ExifData()
        try {
            // Open stream twice - once for bitmap, once for EXIF
            // Because BitmapFactory consumes the stream
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                bitmap = BitmapFactory.decodeStream(inputStream)
            }
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                exifData = ExifUtils.readExif(inputStream)
            }
        } catch (e: Exception) {
            // Ignore
        }
        Pair(bitmap, exifData)
    }

    fun applyBorder(
        original: Bitmap,
        logo: Bitmap?,
        params: BorderParams
    ): Bitmap {
        val shortestEdge = minOf(original.width, original.height)

        val leftRightTop = (shortestEdge * params.leftRightTopRatio).toInt()
        val bottom = (shortestEdge * params.bottomRatio).toInt()
        val logoSize = (shortestEdge * params.logoScale).toInt()

        val newWidth = original.width + leftRightTop * 2
        val newHeight = original.height + leftRightTop + bottom

        val result = Bitmap.createBitmap(newWidth, newHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        // Fill with border color
        canvas.drawColor(params.borderColor)

        // Draw original image (with top border space)
        canvas.drawBitmap(original, leftRightTop.toFloat(), leftRightTop.toFloat(), null)

        // Calculate logo dimensions and position first (needed for EXIF alignment)
        var logoDrawn = false
        var logoBottomY = 0f
        var scaledH = 0

        logo?.let { logoBitmap ->
            if (params.showLogo && logoSize > 0) {
                // Maintain aspect ratio: scale based on shortest edge
                val logoAspect = logoBitmap.width.toFloat() / logoBitmap.height.toFloat()
                val (scaledW, scaledHTemp) = if (logoAspect > 1) {
                    // Landscape: width is longer
                    logoSize to (logoSize / logoAspect).toInt()
                } else {
                    // Portrait or square: height is longer or equal
                    (logoSize * logoAspect).toInt() to logoSize
                }
                scaledH = scaledHTemp
                val scaledLogo = Bitmap.createScaledBitmap(logoBitmap, scaledW, scaledH, true)

                // Logo Y position: center of bottom border area
                val logoY = original.height + leftRightTop + bottom / 2f - scaledH / 2f
                logoBottomY = logoY + scaledH

                val logoX = when (params.logoPosition) {
                    LogoPosition.LEFT -> leftRightTop.toFloat()
                    LogoPosition.CENTER -> leftRightTop + (original.width - scaledW) / 2f
                    LogoPosition.RIGHT -> leftRightTop + original.width - scaledW.toFloat()
                }

                canvas.drawBitmap(scaledLogo, logoX, logoY, null)
                logoDrawn = true
            }
        }

        // Draw EXIF text if enabled - positioned in bottom border area
        if (params.showExif && params.exifData.isNotEmpty()) {
            val text = buildExifString(params.exifData)
            val paint = Paint().apply {
                color = Color.BLACK
                textSize = params.fontSize * 3
                typeface = Typeface.MONOSPACE
                isAntiAlias = true
            }

            val textBounds = Rect()
            paint.getTextBounds(text, 0, text.length, textBounds)

            // Position X - same horizontal alignment as logo
            val textX = when (params.exifPosition) {
                ExifPosition.LEFT -> leftRightTop.toFloat()
                ExifPosition.CENTER -> leftRightTop + (original.width - textBounds.width()) / 2f
                ExifPosition.RIGHT -> leftRightTop + original.width - textBounds.width().toFloat()
            }

            // Position Y - if logo exists, align to logo bottom; otherwise center in bottom border
            val textY = if (logoDrawn) {
                // Align to logo bottom with 10px spacing
                logoBottomY + 10f
            } else {
                // Vertically centered in bottom border
                val bottomBorderCenterY = original.height + leftRightTop + bottom / 2f
                bottomBorderCenterY + (textBounds.height()) / 2f - paint.descent()
            }

            canvas.drawText(text, textX, textY, paint)
        }

        return result
    }

    private fun buildExifString(exif: ExifData): String {
        val parts = mutableListOf<String>()
        if (exif.focalLength.isNotEmpty()) parts.add("${exif.focalLength}mm")
        if (exif.shutterSpeed.isNotEmpty()) parts.add("${exif.shutterSpeed}s")
        if (exif.aperture.isNotEmpty()) parts.add("f${exif.aperture}")
        if (exif.iso.isNotEmpty()) parts.add("iso${exif.iso}")
        return parts.joinToString("  ")
    }

    private fun ExifData.isNotEmpty(): Boolean {
        return focalLength.isNotEmpty() || shutterSpeed.isNotEmpty() ||
                aperture.isNotEmpty() || iso.isNotEmpty()
    }

    suspend fun saveImage(
        context: Context,
        bitmap: Bitmap,
        originalUri: Uri,
        overwrite: Boolean,
        quality: Int = 95
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            if (overwrite) {
                // Get the original file path and overwrite
                context.contentResolver.openOutputStream(originalUri, "wt")?.use { outputStream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                }
                originalUri
            } else {
                // Save as new file with _PP suffix
                val fileName = getFileName(context, originalUri)
                val newFileName = fileName.replaceBeforeLast(".", "${fileName.substringBeforeLast(".")}_PP")
                    .replaceBeforeLast("/", "") + fileName.substringAfterLast("/")

                val displayName = newFileName.substringBeforeLast(".") + ".jpg"

                val contentValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
                }

                val newUri = context.contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                )

                newUri?.let { uri ->
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                    }
                }
                newUri
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun getFileName(context: Context, uri: Uri): String {
        var name = "image.jpg"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
            if (nameIndex >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(nameIndex) ?: name
            }
        }
        return name
    }

    fun calculateHistogram(bitmap: Bitmap): HistogramData {
        val r = IntArray(256)
        val g = IntArray(256)
        val b = IntArray(256)
        val l = IntArray(256) // luminance
        val zones = IntArray(11)

        // Reuse one scanline instead of allocating a full-size second copy of the image.
        // This substantially reduces GC pressure for high-resolution photos.
        val pixels = IntArray(bitmap.width)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(pixels, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (pixel in pixels) {
                val red = Color.red(pixel)
                val green = Color.green(pixel)
                val blue = Color.blue(pixel)
                r[red]++
                g[green]++
                b[blue]++
                // Conventional display-referred luminance histogram on a 0..255 axis.
                val displayLuminance = (0.299 * red + 0.587 * green + 0.114 * blue)
                    .roundToInt()
                    .coerceIn(0, 255)
                l[displayLuminance]++

                // Zone statistics use linear sRGB independently from the display histogram.
                val relativeLuminance = GrayscaleUtils.relativeLuminance(red, green, blue)
                zones[ZoneSystemUtils.zoneForLuminance(relativeLuminance)]++
            }
        }

        return HistogramData(r, g, b, l, zones)
    }

    fun createMagnifierBitmap(
        bitmap: Bitmap,
        centerX: Int,
        centerY: Int,
        previewSize: Int = 132,
        zoom: Float = 2.5f
    ): Bitmap {
        val sourceSize = (previewSize / zoom).roundToInt()
            .coerceIn(1, minOf(bitmap.width, bitmap.height))
        val half = sourceSize / 2
        val desiredLeft = centerX - half
        val desiredTop = centerY - half
        val sourceLeft = desiredLeft.coerceAtLeast(0)
        val sourceTop = desiredTop.coerceAtLeast(0)
        val sourceRight = (desiredLeft + sourceSize).coerceAtMost(bitmap.width)
        val sourceBottom = (desiredTop + sourceSize).coerceAtMost(bitmap.height)
        val previewScale = previewSize.toFloat() / sourceSize
        val result = Bitmap.createBitmap(previewSize, previewSize, Bitmap.Config.ARGB_8888)
        Canvas(result).apply {
            drawColor(Color.BLACK)
            drawBitmap(
                bitmap,
                Rect(sourceLeft, sourceTop, sourceRight, sourceBottom),
                RectF(
                    (sourceLeft - desiredLeft) * previewScale,
                    (sourceTop - desiredTop) * previewScale,
                    (sourceRight - desiredLeft) * previewScale,
                    (sourceBottom - desiredTop) * previewScale
                ),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = false }
            )
        }
        return result
    }

    data class HistogramData(
        val red: IntArray,
        val green: IntArray,
        val blue: IntArray,
        val luminance: IntArray,
        val tonalZones: IntArray = IntArray(11)
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false
            other as HistogramData
            return red.contentEquals(other.red) && green.contentEquals(other.green) &&
                   blue.contentEquals(other.blue) && luminance.contentEquals(other.luminance) &&
                   tonalZones.contentEquals(other.tonalZones)
        }

        override fun hashCode(): Int {
            var result = red.contentHashCode()
            result = 31 * result + green.contentHashCode()
            result = 31 * result + blue.contentHashCode()
            result = 31 * result + luminance.contentHashCode()
            result = 31 * result + tonalZones.contentHashCode()
            return result
        }
    }
}
