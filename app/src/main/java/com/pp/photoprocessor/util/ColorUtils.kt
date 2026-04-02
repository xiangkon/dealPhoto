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
}
