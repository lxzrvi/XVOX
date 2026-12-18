package com.xvox.music.prototype

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance

private fun lightnessInvert(scale: Float, offset: Float): FloatArray {
    val r = 0.2126f
    val g = 0.7152f
    val b = 0.0722f
    return floatArrayOf(
        scale * (1f - 2f * r), scale * (-2f * g), scale * (-2f * b), 0f, offset,
        scale * (-2f * r), scale * (1f - 2f * g), scale * (-2f * b), 0f, offset,
        scale * (-2f * r), scale * (-2f * g), scale * (1f - 2f * b), 0f, offset,
        0f, 0f, 0f, 1f, 0f
    )
}

private fun surfaceLevel(surface: String, light: Boolean): Float = when (surface) {
    "Pitch Dark" -> if (light) 7f else 10f
    "Studio Grey" -> if (light) 16f else 22f
    else -> 0f
}

private fun themeMatrix(light: Boolean, surface: String): FloatArray? {
    val level = surfaceLevel(surface, light)
    val scale = (255f - level) / 255f
    return when {
        light -> lightnessInvert(scale, 255f * scale)
        level > 0f -> floatArrayOf(
            scale, 0f, 0f, 0f, level,
            0f, scale, 0f, 0f, level,
            0f, 0f, scale, 0f, level,
            0f, 0f, 0f, 1f, 0f
        )
        else -> null
    }
}

internal fun Modifier.xvoxTheme(light: Boolean, surface: String): Modifier {
    val matrix = themeMatrix(light, surface) ?: return this
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawIntoCanvas { canvas ->
                val paint = Paint()
                paint.colorFilter = ColorFilter.colorMatrix(ColorMatrix(matrix))
                canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            }
            drawContent()
            drawIntoCanvas { it.restore() }
        }
}

internal fun onAccent(accent: Color): Color =
    if (accent.luminance() > 0.3f) Color(0xFF0A0A0A) else Color.White
