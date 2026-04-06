package com.pp.photoprocessor.ui.colorpicker

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
 * A proper HSV/RGB color wheel that displays all colors in the hue spectrum,
 * with saturation represented radially from center (center=white, edge=saturated).
 * The current sampled color is marked with a black circle outline and the color fill.
 */
@Composable
fun ColorWheel(
    rgbColor: ColorUtils.RGBColor,
    modifier: Modifier = Modifier,
    size: Dp = 150.dp,
    markerSize: Dp = 16.dp
) {
    val sizePx = (size.value * 3).toInt().coerceAtLeast(100) // 3x for quality

    // Generate the color wheel bitmap
    val wheelBitmap = remember(sizePx) {
        createColorWheelBitmap(sizePx)
    }

    // Convert RGB to HSV to find marker position
    val hsv = ColorUtils.rgbToHsv(rgbColor.r, rgbColor.g, rgbColor.b)
    val hue = hsv[0]
    val saturation = hsv[1]

    val center = sizePx / 2f
    val radius = center

    // Calculate marker position
    // Hue angle: 0° = Red, 60° = Yellow, 120° = Green, 180° = Cyan, 240° = Blue, 300° = Magenta
    // In our coordinate system: 0° is at top, going clockwise
    val hueAngle = Math.toRadians(hue.toDouble() - 90) // Adjust so red starts at top
    val markerRadius = saturation * radius
    val markerX = center + (markerRadius * cos(hueAngle)).toFloat()
    val markerY = center - (markerRadius * sin(hueAngle)).toFloat()

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size).clip(CircleShape)) {
            val canvasSize = this.size.minDimension
            val canvasCenter = canvasSize / 2
            val canvasRadius = canvasCenter

            // Draw the color wheel bitmap scaled to fit
            drawImage(
                image = wheelBitmap.asImageBitmap(),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(canvasSize.toInt(), canvasSize.toInt())
            )

            // Draw white border
            drawCircle(
                color = Color.White,
                radius = canvasRadius,
                center = Offset(canvasCenter, canvasCenter),
                style = Stroke(width = 2.dp.toPx())
            )

            // Draw marker for current color
            val scale = canvasSize / sizePx
            val markerOuterRadius = markerSize.toPx() / 2
            val markerInnerRadius = markerOuterRadius - 2.dp.toPx()

            // Black outline marker
            drawCircle(
                color = Color.Black,
                radius = markerOuterRadius,
                center = Offset(markerX * scale, markerY * scale)
            )
            // Color fill
            drawCircle(
                color = Color(rgbColor.r, rgbColor.g, rgbColor.b),
                radius = markerInnerRadius,
                center = Offset(markerX * scale, markerY * scale)
            )
        }
    }
}

/**
 * Creates a color wheel bitmap using HSV color space.
 * Center = white (saturation=0), Edge = saturated colors (saturation=1)
 * Angle around circle = hue (0-360°)
 */
private fun createColorWheelBitmap(size: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val center = size / 2f
    val radius = center

    val pixels = IntArray(size * size)

    for (y in 0 until size) {
        for (x in 0 until size) {
            val dx = x - center
            val dy = y - center
            val distance = hypot(dx.toDouble(), dy.toDouble())

            if (distance <= radius) {
                // Calculate hue from angle (0-360)
                var angle = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())) + 180
                val hue = angle.toFloat() // 0-360

                // Calculate saturation from distance (0 at center, 1 at edge)
                val saturation = (distance / radius).toFloat()

                // Value is always 1 (full brightness) for the color wheel
                val value = 1f

                // Convert HSV to RGB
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
            .border(1.dp, Color.White, CircleShape)
    )
}
