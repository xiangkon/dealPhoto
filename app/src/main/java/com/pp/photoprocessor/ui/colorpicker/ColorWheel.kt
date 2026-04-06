package com.pp.photoprocessor.ui.colorpicker

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pp.photoprocessor.util.ColorUtils
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A proper HSV color wheel with hue 0 (red) at top, increasing clockwise.
 * Center = white (saturation=0), Edge = saturated colors (saturation=1).
 * The current sampled color is marked with a black circle outline and the color fill.
 */
@Composable
fun ColorWheel(
    rgbColor: ColorUtils.RGBColor,
    modifier: Modifier = Modifier,
    size: Dp = 150.dp,
    markerSize: Dp = 16.dp
) {
    val sizePx = (size.value * 3).toInt().coerceAtLeast(100)

    val wheelBitmap = remember(sizePx) {
        createColorWheelBitmap(sizePx)
    }

    // Convert RGB to HSV
    val hsv = ColorUtils.rgbToHsv(rgbColor.r, rgbColor.g, rgbColor.b)
    val hue = hsv[0]
    val saturation = hsv[1]

    // Calculate marker position
    // Hue 0 (red) at top, increasing clockwise: top=0, right=60, bottom=120, left=180
    // Standard atan2: 0° at right, 90° at bottom, 180° at left, 270° at top
    // We need: hueAngle so that hue 0 → 270°, hue 60 → 0°, hue 120 → 90°, hue 180 → 180°
    // Formula: hueAngle = (hue - 90 + 360) % 360 converted to radians
    val hueAngleRadians = Math.toRadians(((hue - 90 + 360) % 360).toDouble())
    val markerRadius = saturation * (sizePx / 2f)
    val markerX = sizePx / 2f + markerRadius * cos(hueAngleRadians).toFloat()
    val markerY = sizePx / 2f - markerRadius * sin(hueAngleRadians).toFloat()

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size).clip(CircleShape)) {
            val canvasSize = this.size.minDimension
            val canvasCenter = canvasSize / 2
            val canvasRadius = canvasCenter

            drawImage(
                image = wheelBitmap.asImageBitmap(),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(canvasSize.toInt(), canvasSize.toInt())
            )

            drawCircle(
                color = Color.White,
                radius = canvasRadius,
                center = Offset(canvasCenter, canvasCenter),
                style = Stroke(width = 2.dp.toPx())
            )

            val scale = canvasSize / sizePx
            val markerOuterRadius = markerSize.toPx() / 2
            val markerInnerRadius = markerOuterRadius - 2.dp.toPx()

            drawCircle(
                color = Color.Black,
                radius = markerOuterRadius,
                center = Offset(markerX * scale, markerY * scale)
            )
            drawCircle(
                color = Color(rgbColor.r, rgbColor.g, rgbColor.b),
                radius = markerInnerRadius,
                center = Offset(markerX * scale, markerY * scale)
            )
        }
    }
}

/**
 * Creates a color wheel bitmap where:
 * - Hue 0 (red) at top
 * - Hue increases clockwise
 * - Center = white (saturation=0)
 * - Edge = saturated colors
 */
private fun createColorWheelBitmap(size: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val center = size / 2f
    val radius = center

    val pixels = IntArray(size * size)

    for (y in 0 until size) {
        for (x in 0 until size) {
            val dx = x - center
            val dy = center - y  // Flip Y so top is 0°
            val distance = hypot(dx.toDouble(), dy.toDouble())

            if (distance <= radius) {
                // Calculate hue from angle: atan2 gives angle from right, 0° at right, clockwise
                // We want: 0° at top (12 o'clock), going clockwise
                // atan2: right=0°, bottom=90°, left=180°, top=270°
                // So: hue = (atan2 + 270) % 360 = (atan2 - 90 + 360) % 360
                var angle = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())) + 90
                if (angle < 0) angle += 360
                val hue = angle.toFloat() % 360

                val saturation = (distance / radius).toFloat()
                val value = 1f

                val pixelColor = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value))
                pixels[y * size + x] = pixelColor
            } else {
                pixels[y * size + x] = AndroidColor.TRANSPARENT
            }
        }
    }

    bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
    return bitmap
}

@Composable
fun ColorSwatch(
    rgbColor: ColorUtils.RGBColor,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(rgbColor.r, rgbColor.g, rgbColor.b))
    )
}
