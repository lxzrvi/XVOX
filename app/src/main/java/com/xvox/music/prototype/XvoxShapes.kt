package com.xvox.music.prototype

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal val NotchGap = 6.dp
private val InnerRadius = 14.dp
private val FilletRadius = 12.dp

internal enum class NotchCorner { TopStart, TopEnd, BottomStart, BottomEnd }

internal class NotchSpec(val size: Size, val roundInner: Boolean = size.width <= size.height * 1.15f)

internal class NotchButtonShape(private val at: NotchCorner, private val card: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val h = size.height
        if (size.width <= h * 1.15f) {
            return Outline.Rounded(RoundRect(0f, 0f, size.width, h, CornerRadius(h / 2f)))
        }
        val outer = CornerRadius(minOf(density.run { card.toPx() }, h / 2f))
        val inner = CornerRadius(minOf(density.run { InnerRadius.toPx() }, h / 2f))
        return Outline.Rounded(
            RoundRect(
                0f, 0f, size.width, h,
                topLeftCornerRadius = if (at == NotchCorner.TopStart) outer else inner,
                topRightCornerRadius = if (at == NotchCorner.TopEnd) outer else inner,
                bottomRightCornerRadius = if (at == NotchCorner.BottomEnd) outer else inner,
                bottomLeftCornerRadius = if (at == NotchCorner.BottomStart) outer else inner
            )
        )
    }
}

private class Arc(val center: Offset, val radius: Float, val start: Float, val sweep: Float)

private fun notchArcs(width: Float, spec: NotchSpec, gap: Float, inner: Float, fillet: Float): List<Arc> {
    val bw = spec.size.width
    val bh = spec.size.height
    val ownInner = if (spec.roundInner) bh / 2f else minOf(inner, bh / 2f)
    val concave = ownInner + gap
    val f = minOf(fillet, bh + gap - concave, bw + gap - concave).coerceAtLeast(0f)
    val left = width - bw - gap
    return listOf(
        Arc(Offset(left - f, f), f, 270f, 90f),
        Arc(Offset(left + concave, bh + gap - concave), concave, 180f, -90f),
        Arc(Offset(width - f, bh + gap + f), f, 270f, 90f)
    )
}

internal fun Density.notchedCardPath(size: Size, card: Dp, notches: Map<NotchCorner, NotchSpec>): Path {
    val w = size.width
    val h = size.height
    val big = card.toPx()
    val gap = NotchGap.toPx()
    val inner = InnerRadius.toPx()
    val fillet = FilletRadius.toPx()
    val path = Path()

    fun add(arc: Arc) {
        path.arcTo(Rect(arc.center, arc.radius), arc.start, arc.sweep, false)
    }

    fun plain(cx: Float, cy: Float, start: Float) = add(Arc(Offset(cx, cy), big, start, 90f))

    fun notch(spec: NotchSpec, flipX: Boolean, flipY: Boolean) {
        var arcs = notchArcs(w, spec, gap, inner, fillet).map { arc ->
            var x = arc.center.x
            var y = arc.center.y
            var start = arc.start
            var sweep = arc.sweep
            if (flipX) {
                x = w - x; start = 180f - start; sweep = -sweep
            }
            if (flipY) {
                y = h - y; start = -start; sweep = -sweep
            }
            Arc(Offset(x, y), arc.radius, start, sweep)
        }
        if (flipX != flipY) {
            arcs = arcs.asReversed().map { Arc(it.center, it.radius, it.start + it.sweep, -it.sweep) }
        }
        arcs.forEach(::add)
    }

    notches[NotchCorner.TopStart]?.let { notch(it, true, false) } ?: plain(big, big, 180f)
    notches[NotchCorner.TopEnd]?.let { notch(it, false, false) } ?: plain(w - big, big, 270f)
    notches[NotchCorner.BottomEnd]?.let { notch(it, false, true) } ?: plain(w - big, h - big, 0f)
    notches[NotchCorner.BottomStart]?.let { notch(it, true, true) } ?: plain(big, h - big, 90f)

    path.close()
    return path
}
