package com.xvox.music.prototype

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sqrt

internal val NotchGap = 6.dp
private const val LipRatio = 0.65f

internal val NotchButtonShape = CircleShape

internal enum class NotchCorner { TopStart, TopEnd, BottomStart, BottomEnd }

private data class Arc(val center: Offset, val radius: Float, val start: Float, val sweep: Float)

private fun notchArcs(width: Float, button: Size, gap: Float, cardRadius: Float): List<Arc> {
    val a = button.height / 2f
    val buttonWidth = button.width.coerceAtLeast(button.height)
    val around = a + gap
    val lip = minOf(cardRadius, a * LipRatio)
    val dy = lip - a
    val dx = sqrt((around + lip) * (around + lip) - dy * dy)
    val theta = (atan2(a - lip, dx) * 180.0 / PI).toFloat()

    val inner = Offset(width - buttonWidth + a, a)
    val outer = Offset(width - a, a)
    return listOf(
        Arc(Offset(inner.x - dx, lip), lip, 270f, theta + 90f),
        Arc(inner, around, theta + 180f, -(theta + 90f)),
        Arc(outer, around, 90f, -theta),
        Arc(Offset(width - lip, a + dx), lip, 270f - theta, theta + 90f)
    )
}

internal fun Density.notchedCardPath(size: Size, card: Dp, notches: Map<NotchCorner, Size>): Path {
    val w = size.width
    val h = size.height
    val big = card.toPx()
    val gap = NotchGap.toPx()
    val path = Path()

    fun add(arc: Arc) {
        path.arcTo(Rect(arc.center, arc.radius), arc.start, arc.sweep, false)
    }

    fun notch(button: Size, flipX: Boolean, flipY: Boolean) {
        var arcs = notchArcs(w, button, gap, big).map { arc ->
            var x = arc.center.x
            var y = arc.center.y
            var start = arc.start
            var sweep = arc.sweep
            if (flipX) {
                x = w - x
                start = 180f - start
                sweep = -sweep
            }
            if (flipY) {
                y = h - y
                start = -start
                sweep = -sweep
            }
            Arc(Offset(x, y), arc.radius, start, sweep)
        }
        if (flipX != flipY) {
            arcs = arcs.asReversed().map { Arc(it.center, it.radius, it.start + it.sweep, -it.sweep) }
        }
        arcs.forEach(::add)
    }

    fun corner(at: NotchCorner, plain: Arc, flipX: Boolean, flipY: Boolean) {
        val button = notches[at]
        if (button == null) add(plain) else notch(button, flipX, flipY)
    }

    corner(NotchCorner.TopStart, Arc(Offset(big, big), big, 180f, 90f), flipX = true, flipY = false)
    corner(NotchCorner.TopEnd, Arc(Offset(w - big, big), big, 270f, 90f), flipX = false, flipY = false)
    corner(NotchCorner.BottomEnd, Arc(Offset(w - big, h - big), big, 0f, 90f), flipX = false, flipY = true)
    corner(NotchCorner.BottomStart, Arc(Offset(big, h - big), big, 90f, 90f), flipX = true, flipY = true)

    path.close()
    return path
}
