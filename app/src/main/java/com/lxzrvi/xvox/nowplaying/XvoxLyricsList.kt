package com.lxzrvi.xvox.nowplaying

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.max

private const val IdleMs = 3000L

internal suspend fun LazyListState.centerItem(index: Int, animate: Boolean) {
    if (index < 0) return
    var info = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (info == null) {
        scrollToItem(index)
        androidx.compose.runtime.snapshotFlow { layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        info = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    }
    val delta = (info.offset + info.size / 2f) - layoutInfo.viewportSize.height / 2f
    if (animate) animateScrollBy(delta, tween(450)) else scrollBy(delta)
}

@Composable
internal fun XvoxLyricsList(
    lines: List<XvoxLyricLine>,
    positionMs: () -> Long,
    synced: Boolean,
    compact: Boolean,
    listState: LazyListState,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    scrollConnection: NestedScrollConnection? = null,
    onIdleReturn: () -> Unit = {}
) {
    if (lines.isEmpty()) {
        val colors = LocalXvoxColors.current
        Box(modifier, Alignment.Center) {
            Text("No lyrics for this song", color = colors.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    } else {
        LyricsListContent(lines, positionMs, synced, compact, listState, onSeek, modifier, scrollConnection, onIdleReturn)
    }
}

@Composable
private fun LyricsListContent(
    lines: List<XvoxLyricLine>,
    positionMs: () -> Long,
    synced: Boolean,
    compact: Boolean,
    listState: LazyListState,
    onSeek: (Long) -> Unit,
    modifier: Modifier,
    scrollConnection: NestedScrollConnection?,
    onIdleReturn: () -> Unit
) {
    val active by remember(lines, synced) {
        derivedStateOf { if (!synced) -1 else lines.indexOfLast { it.timeMs <= positionMs() }.coerceAtLeast(0) }
    }
    var browsing by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    var stamp by remember { mutableLongStateOf(0L) }

    // user is reading: no blur; after IdleMs of nothing -> back to the main line
    LaunchedEffect(browsing, stamp) {
        if (!browsing || pressed) return@LaunchedEffect
        delay(IdleMs)
        if (!pressed) {
            browsing = false
            onIdleReturn()
            if (synced) listState.centerItem(active, animate = true)
        }
    }
    // follow the song while the user is not touching/scrolling the list —
    // single de-duplicated stream so reverse scrolling never spams
    LaunchedEffect(synced, lines) {
        androidx.compose.runtime.snapshotFlow { active }
            .distinctUntilChanged()
            .collect { a ->
                if (synced && !browsing) {
                    // never fight an in-progress user scroll
                    if (listState.isScrollInProgress) {
                        androidx.compose.runtime.snapshotFlow { listState.isScrollInProgress }
                            .first { !it }
                    }
                    if (!browsing && !listState.isScrollInProgress) {
                        listState.centerItem(a, animate = true)
                    }
                }
            }
    }
    LaunchedEffect(lines) {
        if (synced) listState.centerItem(active, animate = false)
    }

    val fade = remember {
        Brush.verticalGradient(
            0f to Color.Transparent, 0.2f to Color.Black, 0.8f to Color.Black, 1f to Color.Transparent
        )
    }

    BoxWithConstraints(modifier) {
        val pad = (maxHeight / 2 - if (compact) 12.dp else 18.dp).coerceAtLeast(8.dp)
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(vertical = pad),
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
            modifier = Modifier
                .fillMaxSize()
                .let { if (scrollConnection != null) it.nestedScroll(scrollConnection) else it }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent(PointerEventPass.Initial)
                            val down = e.changes.any { it.pressed }
                            if (down) {
                                pressed = true; browsing = true; stamp = System.nanoTime()
                            } else if (pressed) {
                                pressed = false; stamp = System.nanoTime()
                            }
                        }
                    }
                }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(fade, blendMode = BlendMode.DstIn)
                }
        ) {
            itemsIndexed(lines) { i, line ->
                LyricLine(
                    text = line.text,
                    dist = if (active < 0) 0 else abs(i - active),
                    active = i == active,
                    browsing = browsing,
                    plain = !synced,
                    compact = compact,
                    onClick = {
                        browsing = false
                        onSeek(line.timeMs)
                    }
                )
            }
        }
    }
}

@Composable
private fun LyricLine(
    text: String, dist: Int, active: Boolean, browsing: Boolean, plain: Boolean, compact: Boolean, onClick: () -> Unit
) {
    val colors = LocalXvoxColors.current
    val dens = LocalDensity.current
    val d = minOf(dist, 3)
    val far = dist >= 4
    val targetScale = if (plain || browsing || active) 1f else 0.84f
    val targetAlpha = when {
        plain -> 0.92f
        active -> 1f
        browsing -> 0.78f
        far -> 0.12f
        else -> max(0.16f, 1f - d * 0.27f)
    }
    val targetBlur = if (plain || browsing || active || far) 0f else d * 1.4f
    val ms = if (browsing) 200 else 420
    val scale by animateFloatAsState(targetScale, tween(ms, easing = XvoxEase), label = "lyricScale")
    val alpha by animateFloatAsState(targetAlpha, tween(ms), label = "lyricAlpha")
    val blurDp by animateFloatAsState(targetBlur, tween(ms), label = "lyricBlur")
    val size = when { plain && compact -> 15f; plain -> 17f; compact -> 17f; else -> 22f }

    Text(
        text = text,
        color = colors.textPrimary,
        fontSize = size.sp,
        lineHeight = (size * 1.2f).sp,
        letterSpacing = (-0.02).em,
        fontWeight = if (plain) FontWeight.Bold else FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClick() }
            .padding(horizontal = 6.dp, vertical = if (compact) 4.dp else 6.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                transformOrigin = TransformOrigin(0.5f, 0.5f)
                val px = blurDp * dens.density
                if (px > 0.5f && Build.VERSION.SDK_INT >= 31) {
                    renderEffect = BlurEffect(px, px, TileMode.Decal)
                }
            }
    )
}
