package com.lxzrvi.xvox.nowplaying

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The dragged card. It is drawn by the screen root, so no list or card can crop it. */
@Stable
internal class XvoxDragOverlay(val track: XvoxTrack, val rect: Rect) {
    var dy by mutableFloatStateOf(0f)
}

private val RowH = 62.dp
private val RowGap = 6.dp

@Composable
internal fun XvoxQueuePanel(
    queue: List<XvoxTrack>,
    currentIndex: Int,
    shuffle: Boolean,
    repeat: Boolean,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onPlay: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    listState: LazyListState,
    overlay: MutableState<XvoxDragOverlay?>,
    scrollConnection: NestedScrollConnection,
    artwork: @Composable (XvoxTrack, Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalXvoxColors.current
    val backdrop = LocalXvoxBackdrop.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val stepPx = with(density) { (RowH + RowGap).toPx() }
    val edgePx = with(density) { 44.dp.toPx() }

    var dragFrom by remember { mutableIntStateOf(-1) }
    var dragTo by remember { mutableIntStateOf(-1) }
    var startScroll by remember { mutableFloatStateOf(0f) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var listBounds by remember { mutableStateOf(Rect.Zero) }
    val sizeNow by rememberUpdatedState(queue.size)

    fun absScroll() = listState.firstVisibleItemIndex * stepPx + listState.firstVisibleItemScrollOffset

    fun recompute() {
        val ov = overlay.value ?: return
        val dyc = ov.dy + (absScroll() - startScroll)
        dragTo = (dragFrom + (dyc / stepPx).roundToInt()).coerceIn(0, sizeNow - 1)
    }

    LaunchedEffect(dragFrom >= 0) {
        if (dragFrom < 0) return@LaunchedEffect
        while (isActive && dragFrom >= 0) {
            if (pointerY < listBounds.top + edgePx) listState.scrollBy(-10f)
            else if (pointerY > listBounds.bottom - edgePx) listState.scrollBy(10f)
            recompute()
            withFrameNanos { }
        }
    }

    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QueueChip("Shuffle", Icons.Rounded.Shuffle, shuffle, onToggleShuffle, Modifier.weight(1f))
            QueueChip("Repeat", Icons.Rounded.Repeat, repeat, onToggleRepeat, Modifier.weight(1f))
        }
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(RowGap),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { listBounds = it.boundsInWindow() }
                .nestedScroll(scrollConnection)
        ) {
            itemsIndexed(queue) { i, track ->
                val shift = when {
                    dragFrom < 0 || i == dragFrom -> 0f
                    dragFrom < dragTo && i > dragFrom && i <= dragTo -> -stepPx
                    dragTo < dragFrom && i >= dragTo && i < dragFrom -> stepPx
                    else -> 0f
                }
                val animShift by animateFloatAsState(shift, tween(220, easing = XvoxEase), label = "qShift")
                var rowBounds by remember { mutableStateOf(Rect.Zero) }
                var handleTop by remember { mutableFloatStateOf(0f) }
                val iNow by rememberUpdatedState(i)
                val trackNow by rememberUpdatedState(track)

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(RowH)
                        .onGloballyPositioned { rowBounds = it.boundsInWindow() }
                        .graphicsLayer {
                            translationY = if (dragFrom < 0) 0f else animShift
                            alpha = if (i == dragFrom) 0f else 1f
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (i == currentIndex) colors.rowActive else colors.row)
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                            onPlay(i)
                        }
                ) {
                    QueueRowBody(
                        track = track,
                        artwork = artwork,
                        handleModifier = Modifier
                            .onGloballyPositioned { handleTop = it.boundsInWindow().top }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragFrom = iNow
                                        dragTo = iNow
                                        startScroll = absScroll()
                                        pointerY = handleTop + it.y
                                        overlay.value = XvoxDragOverlay(
                                            trackNow, rowBounds.translate(-backdrop.windowPos)
                                        )
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        overlay.value?.let { it.dy += amount.y }
                                        pointerY = handleTop + change.position.y
                                        recompute()
                                    },
                                    onDragEnd = {
                                        val ov = overlay.value
                                        if (ov != null) {
                                            val from = dragFrom
                                            val to = dragTo
                                            pointerY = listBounds.center.y // stop auto-scroll while settling
                                            scope.launch {
                                                val target = (to - from) * stepPx - (absScroll() - startScroll)
                                                animate(ov.dy, target, animationSpec = tween(200, easing = XvoxEase)) { v, _ ->
                                                    ov.dy = v
                                                }
                                                if (to != from) onMove(from, to)
                                                overlay.value = null
                                                dragFrom = -1
                                                dragTo = -1
                                            }
                                        }
                                    },
                                    onDragCancel = { overlay.value = null; dragFrom = -1; dragTo = -1 }
                                )
                            }
                    )
                }
            }
        }
    }
}

@Composable
internal fun QueueRowBody(
    track: XvoxTrack,
    artwork: @Composable (XvoxTrack, Modifier) -> Unit,
    handleModifier: Modifier = Modifier
) {
    val colors = LocalXvoxColors.current
    Row(
        Modifier.fillMaxSize().padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        artwork(track, Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)))
        Column(Modifier.weight(1f)) {
            Text(
                track.title.uppercase(), color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                track.artist, color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            if (track.durationMs > 0) formatMs(track.durationMs) else "",
            color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
        )
        Box(handleModifier.size(width = 36.dp, height = 40.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.DragHandle, contentDescription = "Drag to reorder", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun XvoxDragOverlayHost(
    overlay: XvoxDragOverlay?,
    artwork: @Composable (XvoxTrack, Modifier) -> Unit
) {
    val ov = overlay ?: return
    val density = LocalDensity.current
    val colors = LocalXvoxColors.current
    Box(
        Modifier
            .offset { IntOffset(ov.rect.left.roundToInt(), (ov.rect.top + ov.dy).roundToInt()) }
            .size(with(density) { ov.rect.width.toDp() }, with(density) { ov.rect.height.toDp() })
            .graphicsLayer { scaleX = 1.04f; scaleY = 1.04f }
    ) {
        XvoxGlass(shape = { RoundedCornerShape(20.dp) }, tint = colors.glass, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().background(colors.rowActive))
            QueueRowBody(ov.track, artwork)
        }
    }
}

@Composable
private fun QueueChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val colors = LocalXvoxColors.current
    val bg = if (on) colors.textPrimary else colors.row
    val fg = if (on) colors.outer else colors.textSecondary
    Row(
        modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(14.dp))
        Text("  " + label.uppercase(), color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.04.sp)
    }
}
