package com.xvox.music.player.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xvox.music.R
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.features.home.XvoxSongArtwork
import com.xvox.music.player.playback.RepeatMode

/** Everything the iOS and Material queues need from the player. */
class XvoxAltQueue(
    val open: Boolean,
    val songs: List<Song>,
    val ids: List<String>,
    val currentIndex: Int,
    val onClose: () -> Unit,
    val onPlay: (Int) -> Unit,
    val onMove: (Int, Int) -> Unit,
    val onRemove: (Int) -> Unit,
    val onSleep: (Int?) -> Unit,
    val onOptions: (Int) -> Unit = {}
) {
    private val stableIds = ids.size == songs.size && ids.toHashSet().size == ids.size

    /** Duplicate lazy keys would crash, so occurrence ids are used only when they are unique. */
    fun keyAt(index: Int): String = if (stableIds) ids[index] else "$index:${songs[index].id}"
}

/** Drag a handle up or down to move that queue row; rows swap as the finger passes them. */
@Composable
private fun Modifier.queueHandle(
    index: Int,
    queue: XvoxAltQueue,
    rowHeight: Dp,
    onOffset: (Float) -> Unit
): Modifier {
    val latest by rememberUpdatedState(queue)
    val at by rememberUpdatedState(index)
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    return this.pointerInput(rowPx) {
        var position = 0
        var offset = 0f
        detectDragGestures(
            onDragStart = { position = at; offset = 0f },
            onDragEnd = { onOffset(0f) },
            onDragCancel = { onOffset(0f) }
        ) { change, amount ->
            change.consume()
            offset += amount.y
            if (offset > rowPx / 2f && position < latest.songs.lastIndex) {
                latest.onMove(position, position + 1)
                position++
                offset -= rowPx
            } else if (offset < -rowPx / 2f && position > latest.currentIndex + 1) {
                latest.onMove(position, position - 1)
                position--
                offset += rowPx
            }
            onOffset(offset)
        }
    }
}

@Composable
private fun Modifier.plainClick(onClick: () -> Unit): Modifier =
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)

// ─────────────────────────────────────── iOS ───────────────────────────────────────

/** The iOS queue sits where the cover was, above the transport. */
@Composable
internal fun IosQueuePanel(queue: XvoxAltQueue, modifier: Modifier = Modifier, onScrolled: (Boolean) -> Unit = {}) {
    BackHandler(enabled = queue.open, onBack = queue.onClose)
    val white = Color.White
    val first = queue.currentIndex + 1
    val upcoming = (first until queue.songs.size).toList()
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Queue", color = white, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${upcoming.size} next", color = white.copy(alpha = .62f), fontSize = 15.sp)
        }
        if (upcoming.isEmpty()) {
            Text("Nothing up next", color = white.copy(alpha = .6f), fontSize = 15.sp, modifier = Modifier.padding(horizontal = 26.dp, vertical = 14.dp))
        }
        val listState = rememberLazyListState()
        val scrolledNow by rememberUpdatedState(onScrolled)
        androidx.compose.runtime.LaunchedEffect(listState) {
            androidx.compose.runtime.snapshotFlow { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8 }
                .collect { scrolledNow(it) }
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f)
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // Rows melt into the player at both ends instead of being cut off.
                    val fade = (28.dp.toPx()).coerceAtMost(size.height / 3f)
                    val f = if (size.height > 0f) fade / size.height else 0f
                    drawRect(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to Color.Transparent, f to Color.Black, 1f - f to Color.Black, 1f to Color.Transparent
                        ),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
                    )
                },
            state = listState,
            contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp)
        ) {
            items(upcoming, key = { queue.keyAt(it) }) { index ->
                val song = queue.songs[index]
                var offset by remember { mutableFloatStateOf(0f) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .zIndex(if (offset != 0f) 1f else 0f)
                        .graphicsLayer { translationY = offset }
                        .plainClick { queue.onPlay(index) }
                        .padding(start = 26.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    XvoxSongArtwork(artwork = song.artworkUri, requestSize = 128, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(6.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(song.title, color = white, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, color = white.copy(alpha = .6f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(
                        Modifier.size(44.dp).queueHandle(index, queue, 54.dp) { offset = it },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(Modifier.width(18.dp).height(2.dp).background(white.copy(alpha = .5f), CircleShape))
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.width(18.dp).height(2.dp).background(white.copy(alpha = .5f), CircleShape))
                    }
                }
            }
        }
    }
}

// ────────────────────────────────────── Material ──────────────────────────────────────

@Composable
private fun MoreDots(tint: Color, vertical: Boolean) {
    val dot: @Composable () -> Unit = { Box(Modifier.size(4.dp).background(tint, CircleShape)) }
    if (vertical) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { dot(); dot(); dot() }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { dot(); dot(); dot() }
    }
}

/** Thin scroll thumb on the right edge of the queue list. */
private fun Modifier.scrollThumb(state: LazyListState, color: Color, track: Color): Modifier = drawWithContent {
    drawContent()
    val info = state.layoutInfo
    val total = info.totalItemsCount
    val visible = info.visibleItemsInfo.size
    if (total > visible && visible > 0) {
        val width = 6.dp.toPx()
        val x = size.width - width - 6.dp.toPx()
        val top = 10.dp.toPx()
        val length = size.height - top * 2
        val thumb = (length * visible / total).coerceAtLeast(40.dp.toPx())
        val y = top + (length - thumb) * (state.firstVisibleItemIndex.toFloat() / (total - visible)).coerceIn(0f, 1f)
        val radius = CornerRadius(width / 2f, width / 2f)
        drawRoundRect(track, Offset(x, top), Size(width, length), radius)
        drawRoundRect(color, Offset(x, y), Size(width, thumb), radius)
    }
}

/** One round tool of the queue toolbar. */
@Composable
private fun QueueTool(
    icon: Int, active: Boolean, ink: Color, accent: Color, page: Color, card: Color, onClick: () -> Unit
) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(if (active) accent else page).plainClick(onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), null, tint = if (active) card else ink, modifier = Modifier.size(20.dp))
    }
}

/** Material 3 "Next up" sheet with its floating toolbar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MaterialQueueSheet(
    queue: XvoxAltQueue,
    source: String,
    palette: XvoxMaterialColors,
    dark: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = queue.open, onBack = queue.onClose)
    val page = if (dark) Color(0xFF1F2025) else Color(0xFFF6F6FA)
    val well = if (dark) Color(0xFF2A2B30) else Color(0xFFECECF2)
    val card = if (dark) Color(0xFF0F1013) else Color.White
    val ink = if (dark) Color(0xFFE6E6EA) else Color(0xFF17181C)
    val muted = ink.copy(alpha = .72f)
    val accent = if (dark) palette.light else palette.surface
    val plum = androidx.compose.ui.graphics.lerp(palette.tertiary, card, if (dark) .64f else .3f)
    val rows = (queue.currentIndex.coerceAtLeast(0) until queue.songs.size).toList()
    val list = rememberLazyListState()
    var sleepOpen by remember { mutableStateOf(false) }

    Box(modifier.fillMaxSize().background(page).pointerInput(Unit) { detectTapGestures { } }) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // Pull the header down to close.
            Column(
                Modifier.fillMaxWidth().pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total > 60.dp.toPx()) queue.onClose() }
                    ) { _, amount -> total += amount }
                }
            ) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp)
                        .size(36.dp, 4.dp).background(ink.copy(alpha = .2f), CircleShape)
                        .plainClick(queue.onClose)
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Next up", color = ink, fontSize = 32.sp)
                        Text("${(rows.size - 1).coerceAtLeast(0)} tracks lined up.", color = muted, fontSize = 14.sp)
                    }
                    Row(
                        Modifier.clip(CircleShape).background(well).padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_xvox_queue), null, tint = muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(source, color = muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(well)) {
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize().scrollThumb(list, accent, ink.copy(alpha = .08f)),
                    contentPadding = PaddingValues(start = 12.dp, end = 26.dp, top = 12.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(rows, key = { queue.keyAt(it) }) { index ->
                        val song = queue.songs[index]
                        val current = index == queue.currentIndex
                        var offset by remember { mutableFloatStateOf(0f) }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(66.dp)
                                .zIndex(if (offset != 0f) 1f else 0f)
                                .graphicsLayer { translationY = offset }
                                .clip(RoundedCornerShape(if (current) 33.dp else 22.dp))
                                .background(card)
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onLongClick = { queue.onOptions(index) },
                                    onClick = { queue.onPlay(index) }
                                )
                                .padding(start = if (current) 16.dp else 6.dp, end = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!current) {
                                Box(
                                    Modifier.size(38.dp, 48.dp).queueHandle(index, queue, 73.dp) { offset = it },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(painterResource(R.drawable.ic_xvox_drag_dots), "Reorder", tint = muted, modifier = Modifier.size(20.dp))
                                }
                            }
                            XvoxSongArtwork(
                                artwork = song.artworkUri,
                                requestSize = 128,
                                modifier = Modifier.size(38.dp).clip(if (current) CircleShape else RoundedCornerShape(6.dp))
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(song.title, color = if (current) accent else ink, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(song.artist, color = if (current) accent.copy(alpha = .8f) else muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (current) {
                                Box(Modifier.padding(end = 10.dp)) { MoreDots(ink, vertical = false) }
                            }
                            Box(
                                Modifier.size(28.dp, 40.dp).plainClick { queue.onOptions(index) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier.size(20.dp, 32.dp).clip(CircleShape).background(if (current) plum else well),
                                    contentAlignment = Alignment.Center
                                ) { MoreDots(ink, vertical = true) }
                            }
                        }
                    }
                }
            }
        }

        // Floating toolbar: shuffle, repeat and sleep timer in one group, "more" beside it.
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                Modifier
                    .height(62.dp)
                    .clip(RoundedCornerShape(topStart = 31.dp, bottomStart = 31.dp, topEnd = 8.dp, bottomEnd = 8.dp))
                    .background(if (dark) Color(0xFF34353B) else Color(0xFFDDDDE6))
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QueueTool(R.drawable.ic_xvox_shuffle, isShuffleEnabled, ink, accent, page, card, onShuffle)
                QueueTool(
                    if (repeatMode == RepeatMode.ONE) R.drawable.ic_xvox_repeat_one else R.drawable.ic_xvox_repeat,
                    repeatMode != RepeatMode.OFF, ink, accent, page, card, onRepeat
                )
                Box {
                    QueueTool(R.drawable.ic_xvox_timer, false, ink, accent, page, card) { sleepOpen = true }
                    DropdownMenu(expanded = sleepOpen, onDismissRequest = { sleepOpen = false }) {
                        listOf<Int?>(null, 15, 30, 45, 60).forEach { minutes ->
                            DropdownMenuItem(
                                text = { Text(if (minutes == null) "Timer off" else "$minutes minutes") },
                                onClick = { sleepOpen = false; queue.onSleep(minutes) }
                            )
                        }
                    }
                }
            }
            Box(
                Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 31.dp, bottomEnd = 31.dp))
                    .background(plum)
                    .plainClick(onMore),
                contentAlignment = Alignment.Center
            ) { MoreDots(ink, vertical = false) }
        }
    }
}
