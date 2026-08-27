package com.pp.photoprocessor.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

@Composable
fun SamplingMagnifier(
    magnifierBitmap: Bitmap?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.Black, shape)
            .border(2.dp, Color.White.copy(alpha = 0.95f), shape),
        contentAlignment = Alignment.Center
    ) {
        magnifierBitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "十字采样放大框",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val center = center
            drawLine(Color.Black, start = center.copy(y = 0f), end = center.copy(y = size.height), strokeWidth = 3.dp.toPx())
            drawLine(Color.White, start = center.copy(y = 0f), end = center.copy(y = size.height), strokeWidth = 1.dp.toPx())
            drawLine(Color.Black, start = center.copy(x = 0f), end = center.copy(x = size.width), strokeWidth = 3.dp.toPx())
            drawLine(Color.White, start = center.copy(x = 0f), end = center.copy(x = size.width), strokeWidth = 1.dp.toPx())
            drawCircle(Color.Black, radius = 7.dp.toPx(), center = center, style = Stroke(3.dp.toPx()))
            drawCircle(Color.White, radius = 7.dp.toPx(), center = center, style = Stroke(1.dp.toPx()))
        }
    }
}
