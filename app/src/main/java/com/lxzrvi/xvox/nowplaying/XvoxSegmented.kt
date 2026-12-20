package com.lxzrvi.xvox.nowplaying

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Segmented pill: tap a segment, or put a finger on it and slide - the indicator follows the finger. */
@Composable
internal fun XvoxSegmented(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    indicatorColor: Color,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent,
    containerShape: Shape = CircleShape,
    indicatorShape: Shape = CircleShape,
    padding: Dp = 4.dp,
    gap: Dp = 0.dp,
    segment: @Composable (index: Int, active: Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val padPx = with(density) { padding.toPx() }
    val gapPx = with(density) { gap.toPx() }
    var widthPx by remember { mutableIntStateOf(0) }
    val segW = if (widthPx > 0) (widthPx - 2f * padPx - gapPx * (count - 1)) / count else 0f
    val pos = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    var hover by remember { mutableIntStateOf(selected) }
    var inited by remember { mutableStateOf(false) }
    val selectedNow by rememberUpdatedState(selected)
    val onSelectNow by rememberUpdatedState(onSelect)

    fun xFor(i: Int) = padPx + i * (segW + gapPx)
    fun nearest(x: Float): Int =
        if (segW <= 0f) selectedNow else ((x - padPx) / (segW + gapPx)).roundToInt().coerceIn(0, count - 1)

    LaunchedEffect(selected, segW) {
        if (segW <= 0f || dragging) return@LaunchedEffect
        if (!inited) {
            pos.snapTo(xFor(selected)); inited = true
        } else {
            pos.animateTo(xFor(selected), tween(260, easing = XvoxEase))
        }
    }

    val activeIdx = if (dragging) hover else selected

    Box(
        modifier
            .clip(containerShape)
            .background(containerColor)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(count, segW) {
                detectTapGestures { o ->
                    onSelectNow(((o.x - padPx) / (segW + gapPx)).toInt().coerceIn(0, count - 1))
                }
            }
            .pointerInput(count, segW) {
                var dragX = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragging = true
                        hover = selectedNow
                        dragX = pos.value
                    },
                    onDragEnd = {
                        dragging = false
                        val i = hover
                        if (i != selectedNow) onSelectNow(i)
                        scope.launch { pos.animateTo(xFor(i), tween(220, easing = XvoxEase)) }
                    },
                    onDragCancel = {
                        dragging = false
                        scope.launch { pos.animateTo(xFor(selectedNow), tween(220, easing = XvoxEase)) }
                    },
                    onHorizontalDrag = { change, dx ->
                        change.consume()
                        dragX = (dragX + dx).coerceIn(xFor(0), xFor(count - 1))
                        val v = dragX
                        hover = nearest(v)
                        scope.launch { pos.snapTo(v) }
                    }
                )
            }
    ) {
        Box(
            Modifier
                .padding(vertical = padding)
                .fillMaxHeight()
                .width(with(density) { segW.toDp() })
                .graphicsLayer { translationX = pos.value }
                .clip(indicatorShape)
                .background(indicatorColor)
        )
        Row(
            Modifier.fillMaxSize().padding(horizontal = padding),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            repeat(count) { i ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    segment(i, i == activeIdx)
                }
            }
        }
    }
}
