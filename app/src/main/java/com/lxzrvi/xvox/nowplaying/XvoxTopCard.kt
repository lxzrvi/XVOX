package com.lxzrvi.xvox.nowplaying

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Top card. Covers have a FIXED height and are only clipped while the card shrinks (nothing is resized or
 * re-decoded), swiping moves exactly three slides [prev | current | next] and the neighbours are the ones the
 * player will really play next - so even with shuffle nothing jumps.
 */
@Composable
internal fun XvoxTopCard(
    current: XvoxTrack,
    previous: XvoxTrack?,
    next: XvoxTrack?,
    palette: XvoxPalette,
    expandedHeight: Dp,
    shrunkHeight: Dp,
    shrink: () -> Float,
    swipeEnabled: Boolean,
    onSwipeNext: () -> Unit,
    onSwipePrev: () -> Unit,
    onTap: () -> Unit,
    onSwipeUp: () -> Unit,
    artwork: @Composable (XvoxTrack, Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalXvoxColors.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var shown by remember { mutableStateOf(current) }
    var shownPrev by remember { mutableStateOf(previous) }
    var shownNext by remember { mutableStateOf(next) }
    var busy by remember { mutableStateOf(false) }
    val offset = remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableIntStateOf(0) }

    val padPx = with(density) { XvoxDims.PagerPad.toPx() }
    val gapPx = with(density) { XvoxDims.CoverGap.toPx() }
    val step = (widthPx - 2f * padPx + gapPx).coerceAtLeast(1f)
    val upPx = with(density) { 48.dp.toPx() }

    LaunchedEffect(current, previous, next) {
        if (!busy) {
            shown = current; shownPrev = previous; shownNext = next
        } else if (current == shown) {
            shownPrev = previous; shownNext = next
        }
    }

    fun commit(dir: Int) {
        scope.launch {
            busy = true
            animate(offset.floatValue, -dir * step, animationSpec = tween(360, easing = XvoxEase)) { v, _ ->
                offset.floatValue = v
            }
            // swap the three slots and reset the offset in the same frame -> seamless
            if (dir > 0) shownNext?.let { shownPrev = shown; shown = it }
            else shownPrev?.let { shownNext = shown; shown = it }
            offset.floatValue = 0f
            busy = false
            if (dir > 0) onSwipeNext() else onSwipePrev()
        }
    }

    val tap by rememberUpdatedState(onTap)
    val swipeUp by rememberUpdatedState(onSwipeUp)

    Box(
        modifier
            .onSizeChanged { widthPx = it.width }
            .pointerInput(Unit) { detectTapGestures(onTap = { tap() }) }
            .pointerInput(Unit) {
                var acc = 0f
                detectVerticalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = { if (acc < -upPx) swipeUp() },
                    onDragCancel = { },
                    onVerticalDrag = { _, dy -> acc += dy }
                )
            }
            .draggable(
                orientation = Orientation.Horizontal,
                enabled = swipeEnabled && !busy,
                state = rememberDraggableState { d ->
                    val lo = if (shownNext != null) -step else 0f
                    val hi = if (shownPrev != null) step else 0f
                    offset.floatValue = (offset.floatValue + d).coerceIn(lo, hi)
                },
                onDragStopped = { velocity ->
                    val off = offset.floatValue
                    val commitIt = abs(off) > step * 0.18f || (abs(velocity) > 450f && abs(off) > 24f)
                    val dir = if (off < 0f || (off == 0f && velocity < 0f)) 1 else -1
                    if (commitIt && ((dir > 0 && shownNext != null) || (dir < 0 && shownPrev != null))) {
                        commit(dir)
                    } else {
                        scope.launch {
                            animate(offset.floatValue, 0f, animationSpec = tween(320, easing = XvoxEase)) { v, _ ->
                                offset.floatValue = v
                            }
                        }
                    }
                }
            )
    ) {
        // ---- pager (fixed expanded height, top aligned, clipped by the shrinking parent)
        Box(
            Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .height(expandedHeight)
                .graphicsLayer { alpha = 1f - shrink() }
        ) {
            val slots = buildList {
                shownPrev?.let { add(-1 to it) }
                add(0 to shown)
                shownNext?.let { add(1 to it) }
            }
            slots.forEach { (slot, t) ->
                if (slot != 0 && t.id == shown.id) return@forEach
                val k = if (slot == 1 && shownPrev?.id == t.id) t.id + "#n" else t.id
                key(k) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = XvoxDims.PagerPad)
                            .graphicsLayer { translationX = offset.floatValue + slot * step }
                    ) {
                        artwork(t, Modifier.fillMaxSize().clip(RoundedCornerShape(34.dp)))
                    }
                }
            }
        }

        // ---- grab handle
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .width(44.dp)
                .height(4.dp)
                .graphicsLayer { alpha = 1f - shrink() }
                .clip(RoundedCornerShape(50))
                .background(colors.handle)
        )

        // ---- shrunk overlay (fixed height too): title + artist + faded art
        Box(
            Modifier
                .fillMaxWidth()
                .height(shrunkHeight)
                .padding(horizontal = XvoxDims.PagerPad)
                .graphicsLayer { alpha = shrink() }
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.horizontalGradient(
                        0f to palette.blend, 0.6f to palette.blend, 1f to palette.blend.copy(alpha = 0f)
                    )
                )
        ) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(0.54f).padding(start = 18.dp, end = 10.dp)) {
                    Text(
                        current.title.uppercase(), color = Color.White, fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        current.artist.uppercase(), color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Box(Modifier.weight(0.46f).fillMaxHeight()) {
                    artwork(current, Modifier.fillMaxSize())
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(
                                0f to palette.blend, 0.55f to palette.blend.copy(alpha = 0f),
                                1f to palette.blend.copy(alpha = 0f)
                            )
                        )
                    )
                }
            }
        }
    }
}
