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

internal object XvoxThemeFilterState {
    var matrix: FloatArray? = null
}

/** y = A x + t  ->  x = A^-1 (y - t). Used so artwork can draw with ORIGINAL colours
 *  even when the app-wide light-theme matrix is active. */
private fun inverseColorMatrix(m: FloatArray): FloatArray {
    val a00 = m[0]; val a01 = m[1]; val a02 = m[2]
    val a10 = m[5]; val a11 = m[6]; val a12 = m[7]
    val a20 = m[10]; val a21 = m[11]; val a22 = m[12]
    val t0 = m[4]; val t1 = m[9]; val t2 = m[14]
    val det = a00 * (a11 * a22 - a12 * a21) - a01 * (a10 * a22 - a12 * a20) + a02 * (a10 * a21 - a11 * a20)
    if (det == 0f) return m
    val inv = 1f / det
    val i00 = (a11 * a22 - a12 * a21) * inv
    val i01 = (a02 * a21 - a01 * a22) * inv
    val i02 = (a01 * a12 - a02 * a11) * inv
    val i10 = (a12 * a20 - a10 * a22) * inv
    val i11 = (a00 * a22 - a02 * a20) * inv
    val i12 = (a02 * a10 - a00 * a12) * inv
    val i20 = (a10 * a21 - a11 * a20) * inv
    val i21 = (a01 * a20 - a00 * a21) * inv
    val i22 = (a00 * a11 - a01 * a10) * inv
    val o0 = -(i00 * t0 + i01 * t1 + i02 * t2)
    val o1 = -(i10 * t0 + i11 * t1 + i12 * t2)
    val o2 = -(i20 * t0 + i21 * t1 + i22 * t2)
    return floatArrayOf(
        i00, i01, i02, 0f, o0,
        i10, i11, i12, 0f, o1,
        i20, i21, i22, 0f, o2,
        0f, 0f, 0f, 1f, 0f
    )
}

/** Wrap album artwork in this: the nested inverse layer cancels the theme matrix
 *  exactly, so cover colours stay original in the light theme (no inversion). */
internal fun Modifier.xvoxOriginalColors(): Modifier =
    this.drawWithContent {
        val m = XvoxThemeFilterState.matrix
        if (m == null) {
            drawContent()
        } else {
            drawIntoCanvas { canvas ->
                val paint = Paint()
                paint.colorFilter = ColorFilter.colorMatrix(ColorMatrix(inverseColorMatrix(m)))
                canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            }
            drawContent()
            drawIntoCanvas { it.restore() }
        }
    }

/** Paint with the inverse theme filter - for drawImage inside drawBehind. */
internal fun originalArtPaint(): Paint? {
    val m = XvoxThemeFilterState.matrix ?: return null
    return Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix(inverseColorMatrix(m))) }
}

internal fun Modifier.xvoxTheme(light: Boolean, surface: String): Modifier {
    val matrix = themeMatrix(light, surface)
    XvoxThemeFilterState.matrix = matrix
    if (matrix == null) return this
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
