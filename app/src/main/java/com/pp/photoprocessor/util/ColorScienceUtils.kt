package com.pp.photoprocessor.util

import android.graphics.Bitmap
import android.graphics.Color
import com.pp.photoprocessor.domain.model.ColorSamplePoint
import java.util.UUID
import kotlin.math.pow

object ColorScienceUtils {
    data class Hsb(val hue: Float, val saturation: Float, val brightness: Float)
    data class Lab(val l: Double, val a: Double, val b: Double)

    fun rgbToHsb(red: Int, green: Int, blue: Int): Hsb {
        val hsv = FloatArray(3)
        Color.RGBToHSV(red, green, blue, hsv)
        return Hsb(hsv[0], hsv[1] * 100f, hsv[2] * 100f)
    }

    fun rgbToLab(red: Int, green: Int, blue: Int): Lab {
        val r = linearize(red / 255.0)
        val g = linearize(green / 255.0)
        val b = linearize(blue / 255.0)
        val x = (r * 0.4124564 + g * 0.3575761 + b * 0.1804375) / 0.95047
        val y = (r * 0.2126729 + g * 0.7151522 + b * 0.0721750)
        val z = (r * 0.0193339 + g * 0.1191920 + b * 0.9503041) / 1.08883
        val fx = labPivot(x)
        val fy = labPivot(y)
        val fz = labPivot(z)
        return Lab(116.0 * fy - 16.0, 500.0 * (fx - fy), 200.0 * (fy - fz))
    }

    fun sampleColor(bitmap: Bitmap, xNormalized: Float, yNormalized: Float, id: String = UUID.randomUUID().toString()): ColorSamplePoint {
        val x = (xNormalized.coerceIn(0f, 1f) * (bitmap.width - 1)).toInt()
        val y = (yNormalized.coerceIn(0f, 1f) * (bitmap.height - 1)).toInt()
        val argb = bitmap.getPixel(x, y)
        val hsb = rgbToHsb(Color.red(argb), Color.green(argb), Color.blue(argb))
        val lab = rgbToLab(Color.red(argb), Color.green(argb), Color.blue(argb))
        return ColorSamplePoint(
            id, xNormalized.coerceIn(0f, 1f), yNormalized.coerceIn(0f, 1f), argb,
            hsb.hue, hsb.saturation, hsb.brightness, lab.l, lab.a, lab.b
        )
    }

    private fun linearize(value: Double): Double =
        if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)

    private fun labPivot(value: Double): Double =
        if (value > 0.008856) value.pow(1.0 / 3.0) else 7.787 * value + 16.0 / 116.0
}
