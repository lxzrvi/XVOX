package com.xvox.music.prototype

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import com.xvox.music.playback.LibSong
import com.xvox.music.playback.XvoxLibrary
import com.xvox.music.playback.XvoxPlayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.zIndex
import com.xvox.setup.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Canvas0 = Color(0xFF000000)
private val Dark1 = Color(0xFF121212)
private val Dark2 = Color(0xFF181818)
private val InkLight = Color(0xFFF4F4F4)
private val InkDark = Color(0xFF0A0A0A)
private val Muted = Color(0xFF8A8A8A)
private val EaseSpring = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private val Display = FontFamily(
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold)
)
private val Sans = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold)
)
private val Mono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium)
)

private data class CardTheme(val fill: Color, val ink: Color, val sub: Color)

private val Themes = listOf(
    CardTheme(Color(0xFFE6E6E6), InkDark, InkDark.copy(alpha = 0.62f)),
    CardTheme(Dark1, InkLight, Color(0xFF848484)),
    CardTheme(Dark2, InkLight, Muted)
)

private val Palettes = listOf(
    Color(0xFFE6E6E6) to InkDark,
    Color(0xFF1A1A1A) to InkLight,
    Color(0xFF242424) to Color(0xFFE8E8E8),
    Color(0xFFD4D4D4) to InkDark
)

private val Durations = listOf(
    "03:24", "02:58", "04:05", "03:41", "02:49",
    "03:52", "04:19", "03:12", "02:57", "04:10"
)

private enum class SectionId(val title: String) {
    TopPicks("TOP PICKS"), QuickPicks("QUICK PICKS"),
    Folders("YOURS FOLDERS"), AllSongs("ALL TRACKS")
}

private fun pad(n: Int) = n.toString().padStart(2, '0')

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicLibraryHome() {
    val nav = LocalXvoxNav.current
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val wide = screenWidth >= 720
    val sectionGap = if (wide) 34.dp else 28.dp
    val sidePad = if (wide) 28.dp else 16.dp
    val gapPx = with(LocalDensity.current) { sectionGap.toPx() }
    val scope = rememberCoroutineScope()

    val context = LocalContext.current
    val libSongs = XvoxLibrary.songs
    val libFolders = remember(libSongs) { XvoxLibrary.folders() }
    fun fmtDur(sec: Int) = "%d:%02d".format(sec / 60, sec % 60)
    fun playLib(index: Int) {
        if (libSongs.isNotEmpty()) XvoxPlayer.playAll(libSongs, index.coerceIn(0, libSongs.lastIndex))
    }
    val layoutStore = remember { XvoxLayoutStore(context) }
    val order = remember {
        mutableStateListOf<SectionId>().apply {
            addAll(layoutStore.load("home", SectionId.values().map { it.name }).map { SectionId.valueOf(it) })
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { order.map { it.name } }.collect { layoutStore.save("home", it) }
    }
    val heights = remember { mutableStateMapOf<SectionId, Int>() }
    var reordering by remember { mutableStateOf(false) }
    var dragged by remember { mutableStateOf<SectionId?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }

    var shuffleActive by remember { mutableStateOf(false) }
    val topPicks = remember(libSongs) { mutableStateListOf<Int>().apply { repeat(min(6, libSongs.size)) { add(it + 1) } } }
    val shuffleScale = remember { Animatable(1f) }
    var folderCount by remember(libFolders) { mutableIntStateOf(min(8, libFolders.size)) }
    val activePills = remember { mutableStateListOf<String>() }

    var playingSong by remember { mutableStateOf<Int?>(null) }
    var playingQuick by remember { mutableStateOf<Int?>(null) }
    var songMore by remember { mutableStateOf<Int?>(null) }
    var quickMore by remember { mutableStateOf<Int?>(null) }

    var toast by remember { mutableStateOf("") }
    var toastTick by remember { mutableIntStateOf(0) }
    var toastVisible by remember { mutableStateOf(false) }

    val topState = rememberLazyListState()
    val quickState = rememberLazyListState()
    val folderState = rememberLazyListState()
    val firstSong = remember { BringIntoViewRequester() }

    fun feedback(message: String) {
        toast = message
        toastTick++
    }

    LaunchedEffect(toastTick) {
        if (toastTick > 0) {
            toastVisible = true
            delay(1600)
            toastVisible = false
        }
    }

    LaunchedEffect(folderCount) {
        if (folderCount > 6) folderState.animateScrollToItem(folderCount - 1)
    }

    fun shuffleTopPicks() {
        val next = topPicks.shuffled()
        topPicks.clear()
        topPicks.addAll(next)
        scope.launch { topState.animateScrollToItem(0) }
        scope.launch {
            shuffleScale.snapTo(0.97f)
            shuffleScale.animateTo(1f, tween(200, easing = EaseSpring))
        }
        feedback("Shuffled TOP PICKS")
    }

    fun togglePill(key: String, message: String) {
        if (!activePills.remove(key)) activePills.add(key)
        feedback(message)
    }

    fun move(id: SectionId, step: Int) {
        val from = order.indexOf(id)
        val to = from + step
        if (to in order.indices) order.add(to, order.removeAt(from))
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 920.dp)
                    .fillMaxWidth()
                    .padding(start = sidePad, end = sidePad, top = if (wide) 32.dp else 20.dp, bottom = 192.dp),
                verticalArrangement = Arrangement.spacedBy(sectionGap)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TopButton(
                        "Shuffle Play", Glyph.Shuffle, shuffleActive,
                        RoundedCornerShape(22.dp, 10.dp, 10.dp, 10.dp)
                    ) {
                        shuffleActive = !shuffleActive
                        shuffleTopPicks()
                    }
                    TopButton(
                        "Reorder", Glyph.Drag, reordering,
                        RoundedCornerShape(10.dp, 22.dp, 10.dp, 10.dp)
                    ) { reordering = !reordering }
                }

                order.forEach { id ->
                    key(id) {
                        val isDragged = dragged == id
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragged) 1f else 0f)
                                .onSizeChanged { heights[id] = it.height }
                                .graphicsLayer {
                                    if (isDragged) {
                                        translationY = dragY
                                        alpha = 0.5f
                                        scaleX = 0.988f
                                        scaleY = 0.988f
                                    }
                                }
                        ) {
                            if (reordering) {
                                val handle = Modifier.pointerInput(id) {
                                    fun end() {
                                        dragged = null
                                        dragY = 0f
                                    }
                                    detectDragGestures(
                                        onDragStart = { dragged = id; dragY = 0f },
                                        onDragEnd = { end() },
                                        onDragCancel = { end() }
                                    ) { change, amount ->
                                        change.consume()
                                        dragY += amount.y
                                        val i = order.indexOf(id)
                                        if (i < order.lastIndex) {
                                            val step = (heights[order[i + 1]] ?: 0) + gapPx
                                            if (dragY > step / 2) {
                                                order.add(i, order.removeAt(i + 1))
                                                dragY -= step
                                            }
                                        }
                                        val j = order.indexOf(id)
                                        if (j > 0) {
                                            val step = (heights[order[j - 1]] ?: 0) + gapPx
                                            if (dragY < -step / 2) {
                                                order.add(j, order.removeAt(j - 1))
                                                dragY += step
                                            }
                                        }
                                    }
                                }
                                ReorderBar(
                                    handle = handle,
                                    canUp = order.first() != id,
                                    canDown = order.last() != id,
                                    onUp = { move(id, -1) },
                                    onDown = { move(id, 1) }
                                )
                            }

                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val size = (screenWidth * 0.038f).coerceIn(23.2f, 29.6f)
                                Label(
                                    id.title, Display, size.sp, FontWeight.ExtraBold,
                                    InkLight, spacing = 0.03.em, lineHeight = 0.96.em
                                )
                                when (id) {
                                    SectionId.TopPicks ->
                                        HeaderAction("Shuffle", Glyph.Shuffle) { shuffleTopPicks() }
                                    SectionId.Folders ->
                                        HeaderAction("Add", Glyph.Add) {
                                            if (folderCount < libFolders.size) folderCount++
                                            feedback("Folders: $folderCount of ${libFolders.size}")
                                        }
                                    SectionId.AllSongs ->
                                        HeaderAction("More", Glyph.ArrowRight) { nav.onOpenAllSongs() }
                                    else -> Unit
                                }
                            }

                            when (id) {
                                SectionId.TopPicks -> LazyRow(
                                    state = topState,
                                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    items(topPicks, key = { it }) { n ->
                                        val song = libSongs.getOrNull(n - 1)
                                        if (song != null) {
                                            val art = rememberLibArt(song)
                                            NotchedCard(
                                                title = song.title,
                                                sub = song.artist,
                                                theme = Themes[(n - 1) % 3],
                                                topRight = false,
                                                pillText = pad(n),
                                                pillActive = "top$n" in activePills,
                                                extraScale = { shuffleScale.value },
                                                art = art,
                                                onPill = { togglePill("top$n", "Queued " + song.title) },
                                                onLongPress = { nav.onSongOptions(song.title, song.artist) },
                                                onClick = { playLib(n - 1); feedback(song.title + " · " + song.artist) }
                                            )
                                        }
                                    }
                                }

                                SectionId.QuickPicks -> {
                                    val columnWidth = minOf(312f, screenWidth * 0.85f).dp
                                    LazyRow(
                                        state = quickState,
                                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                                    ) {
                                        items(libSongs.take(16).chunked(4)) { group ->
                                            Column(
                                                Modifier.width(columnWidth),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                group.forEach { song ->
                                                    val n = libSongs.indexOf(song) + 1
                                                    QuickPickRow(
                                                        n = n,
                                                        title = song.title,
                                                        sub = song.artist,
                                                        art = rememberLibArt(song),
                                                        duration = fmtDur(song.durationSec),
                                                        playing = playingQuick == n,
                                                        moreActive = quickMore == n,
                                                        onMore = {
                                                            quickMore = if (quickMore == n) null else n
                                                            nav.onSongOptions(song.title, song.artist)
                                                        },
                                                        onClick = {
                                                            playingSong = null
                                                            playingQuick = if (playingQuick == n) null else n
                                                            playLib(n - 1)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                SectionId.Folders -> LazyRow(
                                    state = folderState,
                                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    items((1..folderCount).toList(), key = { it }) { n ->
                                        val folder = libFolders.getOrNull(n - 1)
                                        if (folder != null) {
                                            val title = folder.name
                                            val sub = folder.songs.size.toString() + " tracks"
                                            NotchedCard(
                                                title = title,
                                                sub = sub,
                                                art = rememberFolderBlend(folder.songs),
                                                theme = Themes[(n - 1) % 3],
                                                topRight = true,
                                                pillText = "Open",
                                                pillActive = "folder$n" in activePills,
                                                onPill = {
                                                    togglePill("folder$n", "Opened $title")
                                                    nav.onOpenFolderTracks(title)
                                                },
                                                onLongPress = { nav.onOpenFolderTracks(title) },
                                                onClick = { nav.onOpenFolderTracks(title) }
                                            )
                                        }
                                    }
                                }

                                SectionId.AllSongs -> Column {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        for ((i, song) in libSongs.take(10).withIndex()) {
                                            val n = i + 1
                                            SongRow(
                                                n = n,
                                                title = song.title,
                                                sub = song.artist,
                                                art = rememberLibArt(song),
                                                duration = fmtDur(song.durationSec),
                                                playing = playingSong == n,
                                                moreActive = songMore == n,
                                                modifier = if (n == 1) {
                                                    Modifier.bringIntoViewRequester(firstSong)
                                                } else Modifier,
                                                onMore = {
                                                    songMore = if (songMore == n) null else n
                                                    quickMore = null
                                                    nav.onSongOptions(song.title, song.artist)
                                                },
                                                onLongPress = { nav.onSongOptions(song.title, song.artist) },
                                                onClick = {
                                                    playingQuick = null
                                                    playingSong = if (playingSong == n) null else n
                                                    playLib(i)
                                                }
                                            )
                                        }
                                    }
                                    Box(
                                        Modifier.fillMaxWidth().padding(top = 14.dp),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        OpenAll {
                                            playingQuick = null
                                            playingSong = 1
                                            playLib(0)
                                            scope.launch { firstSong.bringIntoView() }
                                            feedback("Playing all " + min(10, libSongs.size) + " songs")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FeedbackPill(
            toast, toastVisible,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 152.dp)
        )
    }
}

@Composable
private fun Modifier.tap(
    source: MutableInteractionSource = remember { MutableInteractionSource() },
    pressedScale: Float = 1f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        tween(150, easing = EaseSpring), label = "press"
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick
        )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Modifier.tapLong(
    source: MutableInteractionSource = remember { MutableInteractionSource() },
    pressedScale: Float = 1f,
    enabled: Boolean = true,
    onLongPress: () -> Unit = {},
    onClick: () -> Unit
): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        tween(150, easing = EaseSpring), label = "press"
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onLongClick = onLongPress,
            onClick = onClick
        )
}

@Composable
internal fun TopButton(
    text: String,
    glyph: Glyph,
    active: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    val accent = LocalAccent.current
    val bg by animateColorAsState(
        if (active) accent else Dark1, tween(180, easing = EaseSpring), label = "bg"
    )
    val ink by animateColorAsState(
        if (active) onAccent(accent) else InkLight, tween(180, easing = EaseSpring), label = "ink"
    )
    Row(
        Modifier
            .tap(pressedScale = 0.96f, onClick = onClick)
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(glyph, ink)
        Label(
            text, Sans, 12.48.sp,
            if (active) FontWeight.SemiBold else FontWeight.Medium,
            ink, spacing = (-0.01).em
        )
    }
}

@Composable
private fun HeaderAction(text: String, glyph: Glyph, onClick: () -> Unit) {
    Row(
        Modifier
            .tap(pressedScale = 0.95f, onClick = onClick)
            .height(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Dark1)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(glyph, InkLight)
        Label(text, Sans, 12.sp, FontWeight.Medium, InkLight)
    }
}

@Composable
private fun OpenAll(onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val accent = LocalAccent.current
    val bg by animateColorAsState(if (pressed) accent else Dark1, tween(160), label = "bg")
    val ink by animateColorAsState(if (pressed) onAccent(accent) else InkLight, tween(160), label = "ink")
    Row(
        Modifier
            .tap(source, 0.96f, onClick = onClick)
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Label("OPEN ALL", Display, 16.8.sp, FontWeight.Bold, ink, spacing = 0.04.em)
        Icon(Glyph.ArrowRight, ink)
    }
}

@Composable
internal fun ReorderBar(
    handle: Modifier,
    canUp: Boolean,
    canDown: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            handle.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Glyph.Drag, Muted)
            Label("Drag section", Mono, 10.88.sp, FontWeight.Normal, Muted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StepButton(Glyph.Up, canUp, onUp)
            StepButton(Glyph.Down, canDown, onDown)
        }
    }
}

@Composable
internal fun StepButton(glyph: Glyph, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier
            .tap(source, enabled = enabled, onClick = onClick)
            .size(28.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.3f }
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) LocalAccent.current else Dark2),
        contentAlignment = Alignment.Center
    ) {
        Icon(glyph, if (pressed) onAccent(LocalAccent.current) else InkLight)
    }
}

@Composable
private fun NotchedCard(
    title: String,
    sub: String,
    theme: CardTheme,
    topRight: Boolean,
    pillText: String,
    pillActive: Boolean,
    onPill: () -> Unit,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {},
    extraScale: () -> Float = { 1f },
    art: ImageBitmap? = null
) {
    val source = remember { MutableInteractionSource() }
    var pill by remember { mutableStateOf(IntSize.Zero) }
    val cardRadius = 24.dp
    val corner = if (topRight) NotchCorner.TopEnd else NotchCorner.BottomEnd
    val dom = rememberDominant(art)
    val pillFill = if (art != null && dom != null) dom else theme.fill
    val pillBg by animateColorAsState(
        if (pillActive) LocalAccent.current else pillFill, tween(180, easing = EaseSpring), label = "pill"
    )
    val pillInk = if (pillActive) onAccent(LocalAccent.current)
    else if (art != null && dom != null) onAccent(dom) else theme.ink
    val textInk = if (art != null) Color.White else theme.ink
    val textSub = if (art != null) Color.White.copy(alpha = 0.72f) else theme.sub

    Box(
        Modifier
            .graphicsLayer { scaleX = extraScale(); scaleY = extraScale() }
            .tapLong(source, 0.985f, onLongPress = onLongPress, onClick = onClick)
            .size(if (topRight) 236.dp else 220.dp, if (topRight) 146.dp else 296.dp)
    ) {
        Box(
            Modifier.matchParentSize().drawBehind {
                val pillW = if (pill.width > 0) pill.width.toFloat() else 68.dp.toPx()
                val pillH = if (pill.height > 0) pill.height.toFloat() else 36.dp.toPx()
                drawPath(notchedCardPath(size, cardRadius, mapOf(corner to NotchSpec(Size(pillW, pillH)))), theme.fill)
                if (art != null) {
                    val cardPath = notchedCardPath(size, cardRadius, mapOf(corner to NotchSpec(Size(pillW, pillH))))
                    clipPath(cardPath) {
                        // zoom-crop: fill the card at the cover's own aspect (no stretch)
                        val targetRatio = size.width / size.height
                        val srcRatio = art.width.toFloat() / art.height.toFloat()
                        val sw: Int
                        val sh: Int
                        val sx: Int
                        val sy: Int
                        if (srcRatio > targetRatio) {
                            sw = (art.height * targetRatio).toInt().coerceAtLeast(1)
                            sh = art.height
                            sx = (art.width - sw) / 2
                            sy = 0
                        } else {
                            sw = art.width
                            sh = (art.width / targetRatio).toInt().coerceAtLeast(1)
                            sx = 0
                            sy = (art.height - sh) / 2
                        }
                        drawImage(
                            art,
                            srcOffset = androidx.compose.ui.unit.IntOffset(sx, sy),
                            srcSize = androidx.compose.ui.unit.IntSize(sw, sh),
                            dstSize = androidx.compose.ui.unit.IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            colorFilter = originalArtPaint()?.colorFilter
                        )
                    }
                    // eased gradient from the cover's own dominant colour (cover stays clear above it)
                    val scrimColor = (dom ?: Color(0xFF111111)).darkened()
                    clipPath(cardPath) {
                        drawRect(
                            brush = easedScrim(scrimColor),
                            topLeft = androidx.compose.ui.geometry.Offset(0f, size.height * 0.30f),
                            size = Size(size.width, size.height * 0.70f),
                            colorFilter = originalArtPaint()?.colorFilter
                        )
                    }
                }
            }
        )
        Column(
            Modifier
                .fillMaxSize()
                .then(if (art != null) Modifier.xvoxOriginalColors() else Modifier)
                .padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom)
        ) {
            Label(
                title, Display, if (topRight) 24.8.sp else 29.6.sp, FontWeight.ExtraBold,
                textInk, spacing = 0.02.em, lineHeight = 0.95.em
            )
            Label(sub, Mono, 11.52.sp, FontWeight.Normal, textSub)
        }
        Box(
            Modifier
                .align(if (topRight) Alignment.TopEnd else Alignment.BottomEnd)
                .onSizeChanged { pill = it }
                .tap(pressedScale = 0.95f, onClick = onPill)
                .then(if (art != null) Modifier.xvoxOriginalColors() else Modifier)
                .height(36.dp)
                .widthIn(min = 36.dp)
                .clip(NotchButtonShape(corner, cardRadius))
                .background(pillBg)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Label(
                pillText, Mono, 11.2.sp,
                if (pillActive) FontWeight.SemiBold else FontWeight.Medium,
                pillInk, spacing = 0.02.em
            )
        }
    }
}

@Composable
private fun QuickPickRow(
    n: Int,
    title: String,
    sub: String,
    duration: String,
    playing: Boolean,
    moreActive: Boolean,
    art: ImageBitmap? = null,
    onMore: () -> Unit,
    onLongPress: () -> Unit = {},
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .tapLong(onLongPress = onLongPress, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Cover(n, playing, art) { ink ->
                if (playing) EqBars(ink) else Icon(Glyph.Play, ink, 16.dp)
            }
            SongInfo(title, sub, playing, Modifier.weight(1f))
        }
        SongActions(duration, playing, moreActive, onMore)
    }
}

@Composable
private fun SongRow(
    n: Int,
    title: String,
    sub: String,
    duration: String,
    playing: Boolean,
    moreActive: Boolean,
    art: ImageBitmap? = null,
    modifier: Modifier,
    onMore: () -> Unit,
    onLongPress: () -> Unit = {},
    onClick: () -> Unit
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .tapLong(onLongPress = onLongPress, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.width(22.dp)) {
            if (playing) EqBars(LocalAccent.current)
            else Label(pad(n), Mono, 11.52.sp, FontWeight.Medium, Muted)
        }
        Cover(n + 1, playing, art) { ink -> if (!playing && art == null) Icon(Glyph.Disc, ink, 16.dp) }
        SongInfo(title, sub, playing, Modifier.weight(1f))
        SongActions(duration, playing, moreActive, onMore)
    }
}

@Composable
private fun Cover(seed: Int, playing: Boolean, art: ImageBitmap? = null, content: @Composable (Color) -> Unit) {
    val (paletteBg, paletteInk) = Palettes[seed % Palettes.size]
    val accent = LocalAccent.current
    val bg by animateColorAsState(
        if (playing) accent else paletteBg, tween(200, easing = EaseSpring), label = "cover"
    )
    Box(
        Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)).background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().xvoxOriginalColors()
            )
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = if (playing) 0.25f else 0f)))
        }
        content(if (playing) onAccent(accent) else paletteInk)
    }
}

@Composable
private fun rememberLibArt(song: LibSong?): ImageBitmap? {
    val ctx = LocalContext.current
    return androidx.compose.runtime.produceState<ImageBitmap?>(null, song?.id) {
        value = if (song == null) null else XvoxLibrary.artFor(ctx, song)
    }.value
}

/* Blended collage of up to 3 folder covers (grid style). */
@Composable
private fun rememberFolderBlend(songs: List<LibSong>): ImageBitmap? {
    val ctx = LocalContext.current
    return androidx.compose.runtime.produceState<ImageBitmap?>(null, songs.size, songs.firstOrNull()?.id) {
        val arts = songs.take(3).mapNotNull { XvoxLibrary.artFor(ctx, it) }
        value = when (arts.size) {
            0 -> null
            1 -> arts[0]
            else -> blendCovers(arts)
        }
    }.value
}

private fun blendCovers(arts: List<ImageBitmap>): ImageBitmap {
    val size = 256
    val out = ImageBitmap(size, size)
    val c = androidx.compose.ui.graphics.Canvas(out)
    if (arts.size >= 3) {
        drawCrop(c, arts[0], androidx.compose.ui.geometry.Rect(0f, 0f, size.toFloat(), size / 2f))
        drawCrop(c, arts[1], androidx.compose.ui.geometry.Rect(0f, size / 2f, size / 2f, size.toFloat()))
        drawCrop(c, arts[2], androidx.compose.ui.geometry.Rect(size / 2f, size / 2f, size.toFloat(), size.toFloat()))
    } else {
        drawCrop(c, arts[0], androidx.compose.ui.geometry.Rect(0f, 0f, size.toFloat(), size / 2f))
        drawCrop(c, arts[1], androidx.compose.ui.geometry.Rect(0f, size / 2f, size.toFloat(), size.toFloat()))
    }
    return out
}

private fun drawCrop(
    c: androidx.compose.ui.graphics.Canvas,
    bmp: ImageBitmap,
    dst: androidx.compose.ui.geometry.Rect
) {
    val srcRatio = bmp.width.toFloat() / bmp.height.toFloat()
    val dstRatio = dst.width / dst.height
    val sw: Float
    val sh: Float
    if (srcRatio > dstRatio) {
        sh = bmp.height.toFloat()
        sw = sh * dstRatio
    } else {
        sw = bmp.width.toFloat()
        sh = sw / dstRatio
    }
    val sx = (bmp.width - sw) / 2f
    val sy = (bmp.height - sh) / 2f
    c.drawImageRect(
        bmp,
        androidx.compose.ui.unit.IntOffset(sx.toInt(), sy.toInt()),
        androidx.compose.ui.unit.IntSize(sw.toInt().coerceAtLeast(1), sh.toInt().coerceAtLeast(1)),
        androidx.compose.ui.unit.IntOffset(dst.left.toInt(), dst.top.toInt()),
        androidx.compose.ui.unit.IntSize(dst.width.toInt().coerceAtLeast(1), dst.height.toInt().coerceAtLeast(1)),
        androidx.compose.ui.graphics.Paint()
    )
}

@Composable
private fun SongInfo(name: String, artist: String, playing: Boolean, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label(
            name, Sans, 13.76.sp,
            if (playing) FontWeight.Bold else FontWeight.Medium,
            if (playing) LocalAccent.current else InkLight, lineHeight = 1.25.em
        )
        Label(artist, Sans, 11.52.sp, FontWeight.Normal, Muted, lineHeight = 1.25.em)
    }
}

@Composable
private fun SongActions(duration: String, playing: Boolean, moreActive: Boolean, onMore: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Label(
            duration, Mono, 11.52.sp,
            if (playing) FontWeight.SemiBold else FontWeight.Normal,
            if (playing) LocalAccent.current else Muted
        )
        Box(Modifier.tap(pressedScale = 0.92f, onClick = onMore).padding(4.dp)) {
            Icon(Glyph.More, if (moreActive) LocalAccent.current else Muted)
        }
    }
}

@Composable
private fun EqBars(color: Color) {
    val transition = rememberInfiniteTransition(label = "eq")
    val heights = listOf(0, 220, 420).map { offset ->
        transition.animateFloat(
            initialValue = 3f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(
                animation = tween(780, easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(offset)
            ),
            label = "bar"
        )
    }
    Canvas(Modifier.size(11.dp)) {
        heights.forEachIndexed { i, height ->
            val barHeight = height.value.dp.toPx()
            drawRoundRect(
                color = color,
                topLeft = Offset((i * 4).dp.toPx(), size.height - barHeight),
                size = Size(2.dp.toPx(), barHeight),
                cornerRadius = CornerRadius(1.dp.toPx())
            )
        }
    }
}

@Composable
private fun FeedbackPill(message: String, visible: Boolean, modifier: Modifier) {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(180), label = "alpha")
    val shift by animateDpAsState(
        if (visible) 0.dp else 10.dp, tween(200, easing = EaseSpring), label = "shift"
    )
    Box(
        modifier
            .graphicsLayer { this.alpha = alpha; translationY = shift.toPx() }
            .clip(RoundedCornerShape(50))
            .background(Dark2)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Label(message, Mono, 11.52.sp, FontWeight.Normal, InkLight)
    }
}

@Composable
internal fun Label(
    text: String,
    family: FontFamily,
    size: TextUnit,
    weight: FontWeight,
    color: Color,
    spacing: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    BasicText(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = family,
            fontSize = size,
            fontWeight = weight,
            color = color,
            letterSpacing = spacing,
            lineHeight = lineHeight,
            lineHeightStyle = LineHeightStyle(
                LineHeightStyle.Alignment.Center,
                LineHeightStyle.Trim.None
            )
        )
    )
}

internal enum class Glyph { Shuffle, Drag, Up, Down, Add, Disc, ArrowRight, Play, More }

@Composable
internal fun Icon(glyph: Glyph, color: Color, size: Dp = 15.dp) {
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun line(vararg p: Float) {
                val path = Path().apply {
                    moveTo(p[0], p[1])
                    for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
                }
                drawPath(path, color, style = stroke)
            }
            when (glyph) {
                Glyph.Shuffle -> {
                    line(16f, 3f, 21f, 3f, 21f, 8f)
                    line(4f, 20f, 21f, 3f)
                    line(21f, 16f, 21f, 21f, 16f, 21f)
                    line(15f, 15f, 21f, 21f)
                    line(4f, 4f, 9f, 9f)
                }
                Glyph.Drag -> {
                    line(4f, 7f, 20f, 7f)
                    line(4f, 12f, 20f, 12f)
                    line(4f, 17f, 20f, 17f)
                }
                Glyph.Up -> line(18f, 15f, 12f, 9f, 6f, 15f)
                Glyph.Down -> line(6f, 9f, 12f, 15f, 18f, 9f)
                Glyph.Add -> {
                    line(12f, 5f, 12f, 19f)
                    line(5f, 12f, 19f, 12f)
                }
                Glyph.Disc -> {
                    drawCircle(color, 9f, Offset(12f, 12f), style = stroke)
                    drawCircle(color, 2.5f, Offset(12f, 12f), style = stroke)
                }
                Glyph.ArrowRight -> {
                    line(5f, 12f, 19f, 12f)
                    line(12f, 5f, 19f, 12f, 12f, 19f)
                }
                Glyph.Play -> {
                    val path = Path().apply {
                        moveTo(7f, 4f)
                        lineTo(20f, 12f)
                        lineTo(7f, 20f)
                        close()
                    }
                    drawPath(path, color)
                }
                Glyph.More -> listOf(5f, 12f, 19f).forEach { y ->
                    drawCircle(color, 2f, Offset(12f, y))
                }
            }
        }
    }
}
