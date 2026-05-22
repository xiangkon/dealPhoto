package com.pp.photoprocessor.ui.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import kotlin.math.min

data class ImageViewport(
    val containerSize: IntSize,
    val bitmapSize: IntSize
) {
    private val scale: Float = min(
        containerSize.width.toFloat() / bitmapSize.width.toFloat(),
        containerSize.height.toFloat() / bitmapSize.height.toFloat()
    )

    private val drawnWidth: Float = bitmapSize.width * scale
    private val drawnHeight: Float = bitmapSize.height * scale
    private val offsetX: Float = (containerSize.width - drawnWidth) / 2f
    private val offsetY: Float = (containerSize.height - drawnHeight) / 2f

    fun screenToBitmap(point: Offset): Offset? {
        if (containerSize.width <= 0 || containerSize.height <= 0 ||
            bitmapSize.width <= 0 || bitmapSize.height <= 0
        ) {
            return null
        }

        val bitmapX = (point.x - offsetX) / scale
        val bitmapY = (point.y - offsetY) / scale

        if (bitmapX < 0f || bitmapY < 0f ||
            bitmapX >= bitmapSize.width || bitmapY >= bitmapSize.height
        ) {
            return null
        }

        return Offset(bitmapX, bitmapY)
    }
}
