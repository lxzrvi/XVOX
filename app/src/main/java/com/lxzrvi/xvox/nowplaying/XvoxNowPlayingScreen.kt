package com.lxzrvi.xvox.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt

@Composable
fun XvoxNowPlayingScreen(
    state: XvoxPlayerState,
    actions: XvoxPlayerActions,
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
    /** set false if a parent (Scaffold) already applies status/navigation bar padding */
    applyInsets: Boolean = true,
    /** plug your XvoxSongArtwork here */
    artwork: @Composable (XvoxTrack, Modifier) -> Unit = { t, m -> XvoxGeneratedArtwork(t, xvoxHashPalette(t), m) },
    palette: (XvoxTrack) -> XvoxPalette = ::xvoxHashPalette,
    lyrics: (XvoxTrack, XvoxLyricsSource) -> List<XvoxLyricLine> = { _, _ -> emptyList() },
    onPickLyricsFile: () -> Unit = {},
    /** if set, the device button opens YOUR Bluetooth sheet instead of the inline list */
    onOpenDevices: (() -> Unit)? = null,
    outputDevices: List<String> = listOf("This Phone"),
    activeOutput: String = outputDevices.firstOrNull().orEmpty(),
    onSelectOutput: (String) -> Unit = {}
) {
    val cur = state.current
    if (cur == null) {
        Box(modifier.fillMaxSize())
        return
    }

    val colors = remember(darkTheme) { xvoxColors(darkTheme) }
    val pal = palette(cur)
    val mesh = rememberXvoxMesh(pal, colors.outer)
    val backdrop = remember { XvoxBackdrop() }
    XvoxBackdropSync(backdrop, mesh)

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var lastMain by rememberSaveable { mutableIntStateOf(0) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var sourceOrd by rememberSaveable { mutableIntStateOf(0) }
    var synced by rememberSaveable { mutableStateOf(true) }
    var crossfade by remember { mutableStateOf(false) }
    var sleepTimer by remember { mutableStateOf(false) }
    var controlsHidden by remember { mutableStateOf(false) }
    val dragOverlay = remember { mutableStateOf<XvoxDragOverlay?>(null) }

    val previewList = rememberLazyListState()
    val fullList = rememberLazyListState()
    val queueList = rememberLazyListState()

    fun switchTab(target: Int) {
        var t = target
        if (t != 4 && tab == t && t != 0) t = 0
        if (t < 4) lastMain = t
        tab = t
        if (t != 2) fullscreen = false
        controlsHidden = false
    }

    val shrink = remember { Animatable(0f) }
    val fs = remember { Animatable(0f) }
    // flip-style squash transition whenever the track changes (next/prev)
    val flip = remember { Animatable(1f) }
    LaunchedEffect(state.currentIndex) {
        flip.snapTo(0f)
        flip.animateTo(1f, tween(360, easing = XvoxEase))
    }
    LaunchedEffect(tab != 0) { shrink.animateTo(if (tab != 0) 1f else 0f, tween(340, easing = XvoxEase)) }
    LaunchedEffect(fullscreen) { fs.animateTo(if (fullscreen) 1f else 0f, tween(320, easing = XvoxEase)) }
    val resizing = shrink.isRunning || fs.isRunning
    val panelAlpha = remember { Animatable(1f) }
    LaunchedEffect(resizing) {
        if (resizing) panelAlpha.snapTo(0f) else panelAlpha.animateTo(1f, tween(220))
    }
    BackHandler(fullscreen) { fullscreen = false }

    val hideConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag || source == NestedScrollSource.UserInput) {
                    if (available.y < -6f) controlsHidden = true else if (available.y > 6f) controlsHidden = false
                }
                return Offset.Zero
            }
        }
    }

    val source = XvoxLyricsSource.values()[sourceOrd]
    val lines = remember(cur, source, lyrics) {
        lyrics(cur, source).ifEmpty { lyrics(cur, XvoxLyricsSource.Offline) }
    }

    CompositionLocalProvider(LocalXvoxColors provides colors, LocalXvoxBackdrop provides backdrop) {
        Box(
            modifier
                .fillMaxSize()
                .onSizeChanged { backdrop.size = it }
                .onGloballyPositioned { backdrop.windowPos = it.positionInWindow() }
                .drawBehind { drawXvoxMesh(mesh, size.width, size.height) }
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val statusPx = if (applyInsets) WindowInsets.statusBars.getTop(density) else 0
                val navPx = if (applyInsets) WindowInsets.navigationBars.getBottom(density) else 0
                val vPadPx = with(density) { 10.dp.roundToPx() }
                val hPadPx = with(density) { 12.dp.roundToPx() }
                val gapPx = with(density) { 12.dp.roundToPx() }
                val availPx = (constraints.maxHeight - statusPx - navPx - 2 * vPadPx).coerceAtLeast(0)
                val expandedPx = availPx * 0.54f
                val shrunkPx = availPx * 0.18f
                val cardRPx = with(density) { XvoxDims.CardR.toPx() }
                val nwPx = with(density) { XvoxDims.NotchW.toPx() }
                val nhPx = with(density) { XvoxDims.NotchH.toPx() }
                val rfPx = with(density) { XvoxDims.ConcaveR.toPx() }
                val rtPx = with(density) { XvoxDims.ConvexTopR.toPx() }
                val rrPx = with(density) { XvoxDims.ConvexRightR.toPx() }
                val headerTopPx = with(density) { 18.dp.roundToPx() }

                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.exactHeight { ((statusPx + vPadPx) * (1f - fs.value)).roundToInt() })

                    // ------------------------------------------------ top card
                    XvoxTopCard(
                        current = cur,
                        previous = state.queue.getOrNull(state.previousIndex),
                        next = state.queue.getOrNull(state.nextIndex),
                        palette = pal,
                        expandedHeight = with(density) { expandedPx.toDp() },
                        shrunkHeight = with(density) { shrunkPx.toDp() },
                        shrink = { shrink.value },
                        swipeEnabled = tab == 0 && !fullscreen,
                        onSwipeNext = actions.next,
                        onSwipePrev = actions.previous,
                        onTap = { switchTab(if (tab == 2) 0 else 2) },
                        onSwipeUp = { switchTab(1) },
                        artwork = artwork,
                        modifier = Modifier
                            .fillMaxWidth()
                            .exactHeight { (lerp(expandedPx, shrunkPx, shrink.value) * (1f - fs.value)).roundToInt() }
                            .androidxClip()
                            .graphicsLayer {
                                // flip-flip cover/text transition on track change
                                scaleX = flip.value.coerceIn(0.02f, 1f)
                                alpha = 0.35f + 0.65f * flip.value
                            }
                    )

                    Spacer(Modifier.exactHeight { (gapPx * (1f - fs.value)).roundToInt() })

                    // ------------------------------------------------ bottom shell
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .dynamicPadding(
                                start = { (hPadPx * (1f - fs.value)).roundToInt() },
                                end = { (hPadPx * (1f - fs.value)).roundToInt() }
                            )
                    ) {
                        XvoxGlass(
                            shape = {
                                XvoxNotchShape(
                                    cardR = cardRPx * (1f - fs.value),
                                    notchW = nwPx,
                                    notchH = nhPx + statusPx * fs.value,
                                    concaveR = rfPx, convexTopR = rtPx, convexRightR = rrPx
                                )
                            },
                            tint = colors.glass,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .padding(start = 18.dp, end = 18.dp)
                                    .dynamicPadding(
                                        top = { headerTopPx + (statusPx * fs.value).roundToInt() },
                                        bottom = { with(density) { 14.dp.roundToPx() } + (navPx * fs.value).roundToInt() }
                                    )
                            ) {
                                PlayerHeader(cur, fullscreen, artwork)

                                Box(
                                    Modifier
                                        .weight(0.76f)
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 6.dp)
                                        .graphicsLayer { alpha = panelAlpha.value }
                                ) {
                                    Crossfade(targetState = tab, animationSpec = tween(160), label = "panel") { t ->
                                        when (t) {
                                            0 -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                                                XvoxLyricsList(
                                                    lines, { state.positionMs }, synced, compact = true,
                                                    listState = previewList, onSeek = { state.positionMs = it; actions.seekTo(it) },
                                                    modifier = Modifier.weight(1f).fillMaxSize()
                                                )
                                                Box(
                                                    Modifier.padding(start = 8.dp).size(34.dp).clip(CircleShape)
                                                        .background(colors.row).clickable { switchTab(2) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.KeyboardArrowRight, "Open full lyrics", tint = colors.textPrimary)
                                                }
                                            }
                                            1 -> XvoxQueuePanel(
                                                queue = state.queue, currentIndex = state.currentIndex,
                                                shuffle = state.shuffle, repeat = state.repeat,
                                                onToggleShuffle = actions.toggleShuffle, onToggleRepeat = actions.toggleRepeat,
                                                onPlay = { actions.playIndex(it); switchTab(0) },
                                                onMove = actions.moveQueueItem,
                                                listState = queueList, overlay = dragOverlay,
                                                scrollConnection = hideConnection, artwork = artwork,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            2 -> Column(Modifier.fillMaxSize()) {
                                                LyricsSegRow(
                                                    sourceOrd = sourceOrd,
                                                    onSource = { i ->
                                                        sourceOrd = i
                                                        if (i == 2) onPickLyricsFile()
                                                    },
                                                    synced = synced, onSynced = { synced = it },
                                                    fullscreen = fullscreen, onFullscreen = { fullscreen = !fullscreen }
                                                )
                                                XvoxLyricsList(
                                                    lines, { state.positionMs }, synced, compact = false,
                                                    listState = fullList, onSeek = { state.positionMs = it; actions.seekTo(it) },
                                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                                    scrollConnection = hideConnection,
                                                    onIdleReturn = { controlsHidden = false }
                                                )
                                            }
                                            3 -> OptionsPanel(crossfade, { crossfade = !crossfade }, sleepTimer, { sleepTimer = !sleepTimer }, onClose = { switchTab(0) })
                                            else -> DevicesPanel(outputDevices, activeOutput, onSelectOutput, onClose = { switchTab(0) })
                                        }
                                    }
                                }

                                Spacer(Modifier.weight(0.24f))

                                AnimatedVisibility(
                                    visible = !controlsHidden,
                                    enter = expandVertically(tween(280, easing = XvoxEase)) + fadeIn(tween(200)),
                                    exit = shrinkVertically(tween(280, easing = XvoxEase)) + fadeOut(tween(200))
                                ) {
                                    XvoxControlsStack(
                                        state, actions, activeOutput,
                                        onDevices = { onOpenDevices?.invoke() ?: switchTab(4) }
                                    )
                                }
                            }
                        }

                        // pill: own live blur, separated from the card by the clear 10dp gap
                        XvoxGlass(
                            shape = { CircleShape },
                            tint = colors.glass,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset { IntOffset(0, (statusPx * fs.value).roundToInt()) }
                                .size(XvoxDims.PillW, XvoxDims.PillH)
                        ) {
                            val tabIcons = listOf(Icons.Rounded.MusicNote, Icons.Rounded.QueueMusic, Icons.Rounded.Subject, Icons.Rounded.MoreVert)
                            XvoxSegmented(
                                count = 4,
                                selected = if (tab == 4) lastMain else tab,
                                onSelect = { switchTab(it) },
                                indicatorColor = colors.pillActive,
                                modifier = Modifier.fillMaxSize(),
                                padding = 4.dp,
                                gap = 2.dp
                            ) { i, active ->
                                Icon(tabIcons[i], null, tint = if (active) colors.textPrimary else colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(Modifier.exactHeight { ((navPx + vPadPx) * (1f - fs.value)).roundToInt() })
                }
            }

            XvoxDragOverlayHost(dragOverlay.value, artwork)
        }
    }
}

private fun Modifier.androidxClip(): Modifier = this.then(Modifier.graphicsLayer { clip = true })

@Composable
private fun PlayerHeader(track: XvoxTrack, fullscreen: Boolean, artwork: @Composable (XvoxTrack, Modifier) -> Unit) {
    val colors = LocalXvoxColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(end = XvoxDims.NotchW - 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedVisibility(visible = fullscreen) {
            artwork(track, Modifier.size(54.dp).clip(RoundedCornerShape(15.dp)))
        }
        Column(Modifier.weight(1f)) {
            Text(
                track.title.uppercase(), color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black,
                letterSpacing = (-0.025).em, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                track.artist.uppercase(), color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.02).em, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (track.source.isNotEmpty()) {
                Text(track.source, color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LyricsSegRow(
    sourceOrd: Int, onSource: (Int) -> Unit,
    synced: Boolean, onSynced: (Boolean) -> Unit,
    fullscreen: Boolean, onFullscreen: () -> Unit
) {
    val colors = LocalXvoxColors.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val sources = listOf("Offline", "Online", "File")
        XvoxSegmented(
            count = 3, selected = sourceOrd, onSelect = onSource, indicatorColor = colors.pillActive,
            modifier = Modifier.weight(1.5f).height(36.dp), containerColor = colors.row, padding = 3.dp
        ) { i, active -> SegText(sources[i], active) }
        val modes = listOf("Synced", "Plain")
        XvoxSegmented(
            count = 2, selected = if (synced) 0 else 1, onSelect = { onSynced(it == 0) }, indicatorColor = colors.pillActive,
            modifier = Modifier.weight(1f).height(36.dp), containerColor = colors.row, padding = 3.dp
        ) { i, active -> SegText(modes[i], active) }
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(if (fullscreen) colors.textPrimary else colors.row).clickable { onFullscreen() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Full screen",
                tint = if (fullscreen) colors.outer else colors.textPrimary, modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SegText(text: String, active: Boolean) {
    val colors = LocalXvoxColors.current
    Text(text, color = if (active) colors.textPrimary else colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
}

@Composable
private fun OptionRow(label: String, value: String, on: Boolean, onClick: () -> Unit) {
    val colors = LocalXvoxColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (on) colors.rowActive else colors.row).clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label.uppercase(), color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.04.sp)
        Text(value.uppercase(), color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.04.sp)
    }
}

@Composable
private fun PanelHeader(title: String, onClose: () -> Unit) {
    val colors = LocalXvoxColors.current
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title.uppercase(), color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.08.sp)
        Text(
            "Close", color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(CircleShape).background(colors.row).clickable { onClose() }.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun OptionsPanel(crossfade: Boolean, onCrossfade: () -> Unit, sleep: Boolean, onSleep: () -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PanelHeader("Options", onClose)
        OptionRow("Crossfade", if (crossfade) "On" else "Off", crossfade, onCrossfade)
        OptionRow("Sleep timer", if (sleep) "30m" else "Off", sleep, onSleep)
    }
}

@Composable
private fun DevicesPanel(devices: List<String>, active: String, onSelect: (String) -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PanelHeader("Output devices", onClose)
        devices.forEach { OptionRow(it, if (it == active) "Connected" else "", it == active) { onSelect(it) } }
    }
}
