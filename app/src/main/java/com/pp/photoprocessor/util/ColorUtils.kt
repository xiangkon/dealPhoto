package com.pp.photoprocessor.util

import android.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

object ColorUtils {
    data class LABColor(
        val l: Double,
        val a: Double,
        val b: Double
    )

    data class RGBColor(
        val r: Int,
        val g: Int,
        val b: Int
    )

    data class ScreenColor(
        val lab: LABColor,
        val rgb: RGBColor
    )

    fun rgbToHex(r: Int, g: Int, b: Int): String =
        String.format("#%02X%02X%02X", r, g, b)

    fun rgbToHsv(r: Int, g: Int, b: Int): FloatArray {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        return hsv
    }

    fun rgbToLab(r: Int, g: Int, b: Int): LABColor {
        // RGB to XYZ
        var rNorm = r / 255.0
        var gNorm = g / 255.0
        var bNorm = b / 255.0

        rNorm = if (rNorm > 0.04045) Math.pow((rNorm + 0.055) / 1.055, 2.4) else rNorm / 12.92
        gNorm = if (gNorm > 0.04045) Math.pow((gNorm + 0.055) / 1.055, 2.4) else gNorm / 12.92
        bNorm = if (bNorm > 0.04045) Math.pow((bNorm + 0.055) / 1.055, 2.4) else bNorm / 12.92

        rNorm *= 100
        gNorm *= 100
        bNorm *= 100

        val x = rNorm * 0.4124564 + gNorm * 0.3575761 + bNorm * 0.1804375
        val y = rNorm * 0.2126729 + gNorm * 0.7151522 + bNorm * 0.0721750
        val z = rNorm * 0.0193339 + gNorm * 0.1191920 + bNorm * 0.9503041

        // XYZ to LAB (D65 illuminant)
        val refX = 95.047
        val refY = 100.0
        val refZ = 108.883

        var xNorm = x / refX
        var yNorm = y / refY
        var zNorm = z / refZ

        xNorm = if (xNorm > 0.008856) Math.pow(xNorm, 1.0 / 3.0) else (7.787 * xNorm) + (16.0 / 116.0)
        yNorm = if (yNorm > 0.008856) Math.pow(yNorm, 1.0 / 3.0) else (7.787 * yNorm) + (16.0 / 116.0)
        zNorm = if (zNorm > 0.008856) Math.pow(zNorm, 1.0 / 3.0) else (7.787 * zNorm) + (16.0 / 116.0)

        val l = (116 * yNorm) - 16
        val a = 500 * (xNorm - yNorm)
        val bVal = 200 * (yNorm - zNorm)

        return LABColor(
            l = Math.round(l * 10) / 10.0,
            a = Math.round(a * 10) / 10.0,
            b = Math.round(bVal * 10) / 10.0
        )
    }

    fun getColorAtPixel(bitmap: android.graphics.Bitmap, x: Int, y: Int): Int {
        val clampedX = x.coerceIn(0, bitmap.width - 1)
        val clampedY = y.coerceIn(0, bitmap.height - 1)
        return bitmap.getPixel(clampedX, clampedY)
    }

    // LAB to RGB conversion (inverse of rgbToLab)
    fun labToRgb(lab: LABColor): Int {
        // LAB to XYZ
        var yNorm = (lab.l + 16) / 116
        var xNorm = lab.a / 500 + yNorm
        var zNorm = yNorm - lab.b / 200

        val refX = 95.047
        val refY = 100.0
        val refZ = 108.883

        xNorm = if (Math.pow(xNorm, 3.0) > 0.008856) Math.pow(xNorm, 3.0) else (xNorm - 16.0 / 116.0) / 7.787
        yNorm = if (Math.pow(yNorm, 3.0) > 0.008856) Math.pow(yNorm, 3.0) else (yNorm - 16.0 / 116.0) / 7.787
        zNorm = if (Math.pow(zNorm, 3.0) > 0.008856) Math.pow(zNorm, 3.0) else (zNorm - 16.0 / 116.0) / 7.787

        val x = xNorm * refX
        val y = yNorm * refY
        val z = zNorm * refZ

        // XYZ to RGB
        var r = x * 3.2404542 + y * -1.5371385 + z * -0.4985314
        var g = x * -0.9692660 + y * 1.8760108 + z * 0.0415560
        var bValue = x * 0.0556434 + y * -0.2040259 + z * 1.0572252

        // Normalize to 0-255
        r /= 100.0
        g /= 100.0
        bValue /= 100.0

        r = if (r > 0.0031308) 1.055 * Math.pow(r, 1.0 / 2.4) - 0.055 else 12.92 * r
        g = if (g > 0.0031308) 1.055 * Math.pow(g, 1.0 / 2.4) - 0.055 else 12.92 * g
        bValue = if (bValue > 0.0031308) 1.055 * Math.pow(bValue, 1.0 / 2.4) - 0.055 else 12.92 * bValue

        val ri = (r * 255).toInt().coerceIn(0, 255)
        val gi = (g * 255).toInt().coerceIn(0, 255)
        val bi = (bValue * 255).toInt().coerceIn(0, 255)

        return android.graphics.Color.rgb(ri, gi, bi)
    }
}
