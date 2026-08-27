package com.pp.photoprocessor.util

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.pow
import kotlin.math.roundToInt

object GrayscaleUtils {
    fun create(bitmap: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(bitmap.width)
        for (row in 0 until bitmap.height) {
            bitmap.getPixels(pixels, 0, bitmap.width, 0, row, bitmap.width, 1)
            for (index in pixels.indices) {
                val color = pixels[index]
                val y = relativeLuminance(Color.red(color), Color.green(color), Color.blue(color))
                val gray = encodeSrgb(y)
                pixels[index] = Color.argb(Color.alpha(color), gray, gray, gray)
            }
            result.setPixels(pixels, 0, bitmap.width, 0, row, bitmap.width, 1)
        }
        return result
    }

    fun relativeLuminance(red: Int, green: Int, blue: Int): Double =
        0.2126 * linearize(red / 255.0) + 0.7152 * linearize(green / 255.0) + 0.0722 * linearize(blue / 255.0)

    private fun linearize(value: Double): Double =
        if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)

    private fun encodeSrgb(value: Double): Int {
        val encoded = if (value <= 0.0031308) value * 12.92 else 1.055 * value.pow(1.0 / 2.4) - 0.055
        return (encoded * 255.0).roundToInt().coerceIn(0, 255)
    }
}
