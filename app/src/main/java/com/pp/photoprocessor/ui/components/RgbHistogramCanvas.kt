package com.pp.photoprocessor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.pp.photoprocessor.util.ImageUtils

@Composable
fun RgbHistogramCanvas(
    histogramData: ImageUtils.HistogramData,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val padding = 8f
        val drawWidth = size.width - padding * 2
        val drawHeight = size.height - padding * 2
        val maxValue = maxOf(
            histogramData.red.maxOrNull() ?: 1,
            histogramData.green.maxOrNull() ?: 1,
            histogramData.blue.maxOrNull() ?: 1,
            1
        ).toFloat()

        repeat(4) { index ->
            val y = padding + drawHeight * (index + 1) / 5f
            drawLine(
                color = Color.White.copy(alpha = 0.16f),
                start = Offset(padding, y),
                end = Offset(size.width - padding, y),
                strokeWidth = 1f
            )
        }

        fun linePath(values: IntArray): Path {
            val path = Path()
            values.forEachIndexed { index, value ->
                val x = padding + drawWidth * index / 255f
                val y = size.height - padding - (value / maxValue) * drawHeight
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            return path
        }

        fun areaPath(values: IntArray): Path {
            val path = linePath(values)
            path.lineTo(size.width - padding, size.height - padding)
            path.lineTo(padding, size.height - padding)
            path.close()
            return path
        }

        drawPath(areaPath(histogramData.red), Color.Red.copy(alpha = 0.28f))
        drawPath(areaPath(histogramData.green), Color.Green.copy(alpha = 0.24f))
        drawPath(areaPath(histogramData.blue), Color.Blue.copy(alpha = 0.28f))

        drawPath(linePath(histogramData.red), Color.Red.copy(alpha = 0.9f), style = Stroke(2f))
        drawPath(linePath(histogramData.green), Color.Green.copy(alpha = 0.9f), style = Stroke(2f))
        drawPath(linePath(histogramData.blue), Color.Blue.copy(alpha = 0.9f), style = Stroke(2f))
    }
}
