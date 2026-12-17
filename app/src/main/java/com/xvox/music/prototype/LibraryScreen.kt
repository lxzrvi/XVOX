package com.xvox.music.prototype

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.xvox.setup.R
import kotlin.math.roundToInt

private val Display = FontFamily(Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold))
private val Sans = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold)
)
private val Mono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium)
)

private val EaseSpring = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private enum class LibGlyph(val data: String) {
    Shuffle("M16 3H21V8 M4 20L21 3 M21 16V21H16 M15 15L21 21 M4 4L9 9"),
    Drag("M4 7H20 M4 12H20 M4 17H20"),
    Up("M18 15L12 9L6 15"),
    Down("M6 9L12 15L18 9"),
    Playlist("M4 7H16 M4 12H16 M4 17H12 M16 14L21 17L16 20Z"),
    Disc("M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0 M14.5 12a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0"),
    Heart(
        "M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.6l-1-1a5.5 5.5 0 0 0-7.8 7.8l1 1" +
            "L12 21.2l7.8-7.8 1-1a5.5 5.5 0 0 0 0-7.8z"
    ),
    Folder("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7z"),
    Share(
        "M18 5a3 3 0 1 1-6 0a3 3 0 1 1 6 0 M6 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0 " +
            "M18 19a3 3 0 1 1-6 0a3 3 0 1 1 6 0 M8.59 13.51L15.42 17.49 M15.41 6.51L8.59 10.49"
    )
}

private data class LibTheme(
    val fill: Color,
    val hover: Color,
    val ink: Color,
    val sub: Color,
    val rowHover: Color,
    val squircle: Color,
    val squircleInk: Color,
    val activeBg: Color,
    val activeInk: Color,
    val inputBg: Color,
    val inputInk: Color,
    val placeholder: Color,
    val submitBg: Color,
    val submitInk: Color,
    val pillFill: Color,
    val pillInk: Color
)

private val LightTheme = LibTheme(
    fill = Color(0xFFE6E6E6),
    hover = Color(0xFFF2F2F2),
    ink = Color(0xFF0A0A0A),
    sub = Color(0x9E0A0A0A),
    rowHover = Color(0x0B0A0A0A),
    squircle = Color(0x140A0A0A),
    squircleInk = Color(0xFF0A0A0A),
    activeBg = Color(0xFF0A0A0A),
    activeInk = Color(0xFFF4F4F4),
    inputBg = Color(0x0F0A0A0A),
    inputInk = Color(0xFF0A0A0A),
    placeholder = Color(0x730A0A0A),
    submitBg = Color(0xFF0A0A0A),
    submitInk = Color(0xFFFFFFFF),
    pillFill = Color(0xFFE6E6E6),
    pillInk = Color(0xFF0A0A0A)
)

private val Dark1Theme = LibTheme(
    fill = Color(0xFF121212),
    hover = Color(0xFF222222),
    ink = Color(0xFFF4F4F4),
    sub = Color(0xFF848484),
    rowHover = Color(0x09FFFFFF),
    squircle = Color(0xFF1C1C1C),
    squircleInk = Color(0xFFE4E4E4),
    activeBg = Color(0xFFFFFFFF),
    activeInk = Color(0xFF000000),
    inputBg = Color(0xFF1A1A1A),
    inputInk = Color(0xFFFFFFFF),
    placeholder = Color(0xFF6C6C6C),
    submitBg = Color(0xFFFFFFFF),
    submitInk = Color(0xFF000000),
    pillFill = Color(0xFF121212),
    pillInk = Color(0xFFF4F4F4)
)

private val Dark2Theme = LibTheme(
    fill = Color(0xFF181818),
    hover = Color(0xFF222222),
    ink = Color(0xFFF4F4F4),
    sub = Color(0xFF8A8A8A),
    rowHover = Color(0x0AFFFFFF),
    squircle = Color(0xFF242424),
    squircleInk = Color(0xFFEAEAEA),
    activeBg = Color(0xFFFFFFFF),
    activeInk = Color(0xFF000000),
    inputBg = Color(0xFF222222),
    inputInk = Color(0xFFFFFFFF),
    placeholder = Color(0xFF737373),
    submitBg = Color(0xFFFFFFFF),
    submitInk = Color(0xFF000000),
    pillFill = Color(0xFF181818),
    pillInk = Color(0xFFF4F4F4)
)

private enum class LibKey(
    val title: String,
    val unit: String,
    val addHint: String,
    val subHint: String,
    val theme: LibTheme,
    val hasAction: Boolean,
    val mirrored: Boolean,
    val defaultDuration: String,
    val rowGlyph: LibGlyph
) {
    AllTracks(
        "ALL TRACKS", "Tracks", "Track title...", "Artist", LightTheme,
        hasAction = true, mirrored = false, defaultDuration = "03:48", rowGlyph = LibGlyph.Disc
    ),
    Liked(
        "LIKED", "Liked", "New favorite track...", "Artist", Dark1Theme,
        hasAction = true, mirrored = true, defaultDuration = "03:48", rowGlyph = LibGlyph.Heart
    ),
    Artists(
        "ARTISTS", "Artists", "Artist name...", "Albums", Dark2Theme,
        hasAction = false, mirrored = true, defaultDuration = "00:42:10", rowGlyph = LibGlyph.Disc
    ),
    Folders(
        "FOLDERS", "Folders", "Folder path (/Name)...", "Size", Dark1Theme,
        hasAction = true, mirrored = false, defaultDuration = "01.2 GB", rowGlyph = LibGlyph.Folder
    ),
    Playlists(
        "PLAYLISTS", "Playlists", "Playlist title...", "Tracks", LightTheme,
        hasAction = true, mirrored = false, defaultDuration = "00:42:10", rowGlyph = LibGlyph.Playlist
    )
}

private data class LibItem(
    val id: String,
    val title: String,
    val sub: String,
    val duration: String
)

private val InitialItems: Map<LibKey, List<LibItem>> = mapOf(
    LibKey.AllTracks to listOf(
        LibItem("t1", "Aqua", "Ryuichi Sakamoto", "04:18"),
        LibItem("t2", "Says", "Nils Frahm", "08:06"),
        LibItem("t3", "Falaise", "Floating Points", "06:42"),
        LibItem("t4", "Anenome", "Brian Eno", "04:17"),
        LibItem("t5", "Avril 14th", "Aphex Twin", "02:05")
    ),
    LibKey.Liked to listOf(
        LibItem("l1", "Merry Christmas Mr. Lawrence", "Ryuichi Sakamoto", "04:49"),
        LibItem("l2", "All Melody", "Nils Frahm", "09:34"),
        LibItem("l3", "Solitude", "Ryuichi Sakamoto", "05:12"),
        LibItem("l4", "Subterraneans", "David Bowie", "05:39")
    ),
    LibKey.Artists to listOf(
        LibItem("a1", "Ryuichi Sakamoto", "14 Albums", "06:14:20"),
        LibItem("a2", "Nils Frahm", "9 Albums", "04:42:10"),
        LibItem("a3", "Floating Points", "6 Albums", "03:18:45"),
        LibItem("a4", "Brian Eno", "18 Albums", "08:05:12")
    ),
    LibKey.Folders to listOf(
        LibItem("f1", "/Lossless_Masters", "984 FLAC files", "51.2 GB"),
        LibItem("f2", "/Film_Scores", "312 WAV files", "12.8 GB"),
        LibItem("f3", "/Piano_Works", "186 FLAC files", "04.4 GB"),
        LibItem("f4", "/Ambient_Tapes", "94 AIFF files", "03.1 GB")
    ),
    LibKey.Playlists to listOf(
        LibItem("p1", "Night Tape", "64 tracks", "04:12:00"),
        LibItem("p2", "Still Room", "92 tracks", "07:45:18"),
        LibItem("p3", "Raw Acoustics", "38 tracks", "02:56:40"),
        LibItem("p4", "Late Focus", "51 tracks", "03:34:12")
    )
)

@Composable
fun LibraryScreen() {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val wide = screenWidth >= 720.dp

    var order by remember { mutableStateOf(LibKey.entries.toList()) }
    var items by remember { mutableStateOf(InitialItems) }
    var expandedKey by remember { mutableStateOf<LibKey?>(null) }
    var openAddKey by remember { mutableStateOf<LibKey?>(null) }
    var grownKey by remember { mutableStateOf<LibKey?>(null) }
    var shufflingCorner by remember { mutableStateOf(false) }
    var shareKey by remember { mutableStateOf<LibKey?>(null) }
    var reorderMode by remember { mutableStateOf(false) }
    var playingId by remember { mutableStateOf("t1") }
    var shufflePlay by remember { mutableStateOf(false) }

    fun moveCard(from: Int, to: Int) {
        if (to !in order.indices) return
        val next = order.toMutableList()
        next.add(to, next.removeAt(from))
        order = next
    }

    fun addItem(key: LibKey, title: String, sub: String) {
        if (title.isBlank()) return
        val entry = LibItem(
            id = "$key-${System.nanoTime()}",
            title = title.trim(),
            sub = sub.trim().ifEmpty { "Offline Library" },
            duration = key.defaultDuration
        )
        items = items + (key to listOf(entry) + (items[key] ?: emptyList()))
        openAddKey = null
    }

    BackHandler {
        when {
            openAddKey != null -> openAddKey = null
            grownKey != null -> grownKey = null
            shareKey != null -> shareKey = null
            expandedKey != null -> expandedKey = null
            reorderMode -> reorderMode = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .imePadding()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { grownKey = null })
            }
            .verticalScroll(rememberScrollState())
            .padding(
                start = if (wide) 28.dp else 16.dp,
                end = if (wide) 28.dp else 16.dp,
                top = if (wide) 32.dp else 20.dp,
                bottom = 192.dp
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TopUtilityButton(
                label = "Shuffle Play",
                glyph = LibGlyph.Shuffle,
                active = shufflePlay,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 10.dp, bottomEnd = 10.dp, bottomStart = 10.dp),
                onClick = {
                    shufflePlay = !shufflePlay
                    if (shufflePlay) {
                        val tracks = items[LibKey.AllTracks].orEmpty()
                        if (tracks.isNotEmpty()) {
                            playingId = tracks.random().id
                        }
                    }
                }
            )
            TopUtilityButton(
                label = "Reorder",
                glyph = LibGlyph.Drag,
                active = reorderMode,
                shape = RoundedCornerShape(topStart = 10.dp, topEnd = 22.dp, bottomEnd = 10.dp, bottomStart = 10.dp),
                onClick = { reorderMode = !reorderMode }
            )
        }

        Spacer(Modifier.height(6.dp))

        LibraryGrid(order = order, wide = wide) { key ->
            var unitDragOffset by remember { mutableStateOf(Offset.Zero) }
            var unitDragging by remember { mutableStateOf(false) }

            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = unitDragOffset.x
                        translationY = unitDragOffset.y
                        alpha = if (unitDragging) 0.5f else 1f
                        val s = if (unitDragging) 0.985f else 1f
                        scaleX = s
                        scaleY = s
                    }
                    .pointerInput(key, reorderMode) {
                        if (reorderMode) {
                            detectDragGestures(
                                onDragStart = { unitDragging = true },
                                onDrag = { change, drag ->
                                    change.consume()
                                    unitDragOffset += drag
                                },
                                onDragEnd = {
                                    val slots = ((unitDragOffset.y + 120f) / 380f).roundToInt()
                                    val index = order.indexOf(key)
                                    moveCard(index, (index + slots).coerceIn(0, order.size - 1))
                                    unitDragOffset = Offset.Zero
                                    unitDragging = false
                                },
                                onDragCancel = {
                                    unitDragOffset = Offset.Zero
                                    unitDragging = false
                                }
                            )
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (reorderMode) {
                    ReorderControls(
                        theme = key.theme,
                        isFirst = order.firstOrNull() == key,
                        isLast = order.lastOrNull() == key,
                        onMove = { delta ->
                            val index = order.indexOf(key)
                            moveCard(index, index + delta)
                        }
                    )
                }

                val list = items[key].orEmpty()
                LibraryCard(
                    key = key,
                    count = list.size,
                    screenWidth = screenWidth,
                    expanded = expandedKey == key,
                    grown = grownKey == key,
                    shuffling = shufflingCorner && key == LibKey.AllTracks,
                    share = shareKey == key,
                    onCardTap = {
                        if (reorderMode) return@LibraryCard
                        grownKey = null
                        expandedKey = if (expandedKey == key) null else key
                    },
                    onCornerTap = {
                        if (key == LibKey.AllTracks) {
                            if (grownKey != key) {
                                grownKey = key
                            } else {
                                shufflingCorner = !shufflingCorner
                            }
                        } else {
                            if (grownKey != key) {
                                grownKey = key
                            } else {
                                expandedKey = key
                                openAddKey = key
                            }
                        }
                    },
                    onShareTap = {
                        shareKey = if (shareKey == key) null else key
                    }
                ) {
                    val showAdd = openAddKey == key
                    AddBar(
                        visible = showAdd,
                        key = key,
                        onSave = { title, sub -> addItem(key, title, sub) }
                    )
                    if (key == LibKey.Artists) {
                        ArtistGrid(
                            items = list,
                            theme = key.theme,
                            playingId = playingId,
                            onTap = { playingId = it.id }
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            list.forEachIndexed { index, item ->
                                androidx.compose.runtime.key(item.id) {
                                    ItemRow(
                                        item = item,
                                        index = index,
                                        glyph = key.rowGlyph,
                                        theme = key.theme,
                                        playing = item.id == playingId,
                                        onTap = { playingId = item.id }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryGrid(
    order: List<LibKey>,
    wide: Boolean,
    content: @Composable (LibKey) -> Unit
) {
    Layout(
        content = {
            order.forEach { key ->
                Box(Modifier.layoutId(key)) {
                    content(key)
                }
            }
        }
    ) { measurables, constraints ->
        val columns = if (wide) 2 else 1
        val hGap = 20.dp.roundToPx()
        val vGap = 24.dp.roundToPx()
        val colWidth = if (columns == 1) {
            constraints.maxWidth
        } else {
            (constraints.maxWidth - hGap) / 2
        }

        val placeables = measurables.map { measurable ->
            val id = measurable.layoutId as LibKey
            val span = id == LibKey.Playlists
            val targetWidth = if (span || columns == 1) constraints.maxWidth else colWidth
            measurable.measure(
                constraints.copy(minWidth = targetWidth, maxWidth = targetWidth)
            )
        }

        val positions = mutableListOf<Offset>()
        var x = 0
        var y = 0
        var rowHeight = 0
        placeables.forEachIndexed { index, placeable ->
            val id = measurables[index].layoutId as LibKey
            val spans = id == LibKey.Playlists
            if (spans && x > 0) {
                x = 0
                y += rowHeight + vGap
                rowHeight = 0
            }
            positions += Offset(x.toFloat(), y.toFloat())
            rowHeight = maxOf(rowHeight, placeable.height)
            x += placeable.width + hGap
            if (spans || x >= constraints.maxWidth) {
                x = 0
                y += rowHeight + vGap
                rowHeight = 0
            }
        }

        layout(constraints.maxWidth, (y - vGap).coerceAtLeast(0)) {
            placeables.forEachIndexed { index, placeable ->
                placeable.place(positions[index].x.roundToInt(), positions[index].y.roundToInt())
            }
        }
    }
}

@Composable
private fun LibraryCard(
    key: LibKey,
    count: Int,
    screenWidth: Dp,
    expanded: Boolean,
    grown: Boolean,
    shuffling: Boolean,
    share: Boolean,
    onCardTap: () -> Unit,
    onCornerTap: () -> Unit,
    onShareTap: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = key.theme
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var btnSize by remember { mutableStateOf(IntSize.Zero) }
    var pillSize by remember { mutableStateOf(IntSize.Zero) }
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        if (pressed) 0.988f else 1f, tween(200, easing = EaseSpring), label = "cardPress"
    )
    val titleSize = (screenWidth.value * 0.062f).coerceIn(34.4f, 45.6f).sp

    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .onGloballyPositioned { cardSize = it.size }
            .drawBehind {
                val w = cardSize.width.toFloat()
                val h = cardSize.height.toFloat()
                if (w > 0f && h > 0f) {
                    drawPath(
                        notchedPath(
                            w, h,
                            if (key.hasAction) (if (btnSize.width > 0) btnSize.width else 44).toFloat() else 0f,
                            if (key.hasAction) (if (btnSize.height > 0) btnSize.height else 44).toFloat() else 0f,
                            (if (pillSize.width > 0) pillSize.width else 86).toFloat(),
                            (if (pillSize.height > 0) pillSize.height else 36).toFloat(),
                            key.hasAction,
                            key.mirrored
                        ),
                        theme.fill
                    )
                }
            }
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .clickable(
                        interactionSource = pressSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onCardTap
                    ),
                contentAlignment = Alignment.Center
            ) {
                Label(
                    text = key.title,
                    family = Display,
                    size = titleSize,
                    weight = FontWeight.ExtraBold,
                    color = theme.ink,
                    spacing = 1.14.sp,
                    lineHeight = 0.94.em,
                    maxLines = 1
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(340, easing = EaseSpring), expandFrom = Alignment.Top) +
                    fadeIn(tween(240, easing = EaseSpring))
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, top = 4.dp, end = 18.dp, bottom = 56.dp),
                    content = content
                )
            }
        }

        if (key.hasAction) {
            CornerAction(
                key = key,
                theme = theme,
                grown = grown,
                shuffling = shuffling,
                onClick = onCornerTap,
                onSizeChange = { btnSize = it },
                modifier = Modifier
                    .align(if (key.mirrored) Alignment.TopStart else Alignment.TopEnd)
            )
        }

        CountPill(
            key = key,
            theme = theme,
            count = count,
            share = share,
            onClick = onShareTap,
            onSizeChange = { pillSize = it },
            modifier = Modifier
                .align(if (key.mirrored) Alignment.BottomEnd else Alignment.BottomStart)
        )
    }
}

private fun notchedPath(
    w: Float,
    h: Float,
    btnW: Float,
    btnH: Float,
    pillW: Float,
    pillH: Float,
    hasAction: Boolean,
    mirrored: Boolean
): Path {
    val gap = 7f
    val bigR = 24f
    val r = 14f
    val c1W = if (hasAction) minOf(w - bigR - r - 8f, btnW + gap) else 0f
    val c1H = if (hasAction) btnH + gap else 0f
    val c2W = minOf(w - bigR - r - 8f, pillW + gap)
    val c2H = pillH + gap

    val path = Path()
    if (!mirrored) {
        if (hasAction) {
            path.moveTo(bigR, 0f)
            path.lineTo(w - c1W - r, 0f)
            path.quadraticTo(w - c1W, 0f, w - c1W, r)
            path.lineTo(w - c1W, c1H - r)
            path.quadraticTo(w - c1W, c1H, w - c1W + r, c1H)
            path.lineTo(w - r, c1H)
            path.quadraticTo(w, c1H, w, c1H + r)
            path.lineTo(w, h - bigR)
            path.quadraticTo(w, h, w - bigR, h)
            path.lineTo(c2W + r, h)
            path.quadraticTo(c2W, h, c2W, h - r)
            path.lineTo(c2W, h - c2H + r)
            path.quadraticTo(c2W, h - c2H, c2W - r, h - c2H)
            path.lineTo(r, h - c2H)
            path.quadraticTo(0f, h - c2H, 0f, h - c2H - r)
            path.lineTo(0f, bigR)
            path.quadraticTo(0f, 0f, bigR, 0f)
        } else {
            path.moveTo(bigR, 0f)
            path.lineTo(w - bigR, 0f)
            path.quadraticTo(w, 0f, w, bigR)
            path.lineTo(w, h - bigR)
            path.quadraticTo(w, h, w - bigR, h)
            path.lineTo(c2W + r, h)
            path.quadraticTo(c2W, h, c2W, h - r)
            path.lineTo(c2W, h - c2H + r)
            path.quadraticTo(c2W, h - c2H, c2W - r, h - c2H)
            path.lineTo(r, h - c2H)
            path.quadraticTo(0f, h - c2H, 0f, h - c2H - r)
            path.lineTo(0f, bigR)
            path.quadraticTo(0f, 0f, bigR, 0f)
        }
    } else {
        if (hasAction) {
            path.moveTo(c1W + r, 0f)
            path.lineTo(w - bigR, 0f)
            path.quadraticTo(w, 0f, w, bigR)
            path.lineTo(w, h - c2H - r)
            path.quadraticTo(w, h - c2H, w - r, h - c2H)
            path.lineTo(w - c2W + r, h - c2H)
            path.quadraticTo(w - c2W, h - c2H, w - c2W, h - c2H + r)
            path.lineTo(w - c2W, h - r)
            path.quadraticTo(w - c2W, h, w - c2W - r, h)
            path.lineTo(bigR, h)
            path.quadraticTo(0f, h, 0f, h - bigR)
            path.lineTo(0f, c1H + r)
            path.quadraticTo(0f, c1H, r, c1H)
            path.lineTo(c1W - r, c1H)
            path.quadraticTo(c1W, c1H, c1W, c1H - r)
            path.lineTo(c1W, r)
            path.quadraticTo(c1W, 0f, c1W + r, 0f)
        } else {
            path.moveTo(bigR, 0f)
            path.lineTo(w - bigR, 0f)
            path.quadraticTo(w, 0f, w, bigR)
            path.lineTo(w, h - c2H - r)
            path.quadraticTo(w, h - c2H, w - r, h - c2H)
            path.lineTo(w - c2W + r, h - c2H)
            path.quadraticTo(w - c2W, h - c2H, w - c2W, h - c2H + r)
            path.lineTo(w - c2W, h - r)
            path.quadraticTo(w - c2W, h, w - c2W - r, h)
            path.lineTo(bigR, h)
            path.quadraticTo(0f, h, 0f, h - bigR)
            path.lineTo(0f, bigR)
            path.quadraticTo(0f, 0f, bigR, 0f)
        }
    }
    path.close()
    return path
}

@Composable
private fun CornerAction(
    key: LibKey,
    theme: LibTheme,
    grown: Boolean,
    shuffling: Boolean,
    onClick: () -> Unit,
    onSizeChange: (IntSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val activeState = shuffling
    val bg by animateColorAsState(
        when {
            grown || activeState -> Color.White
            else -> theme.pillFill
        },
        tween(220, easing = EaseSpring), label = "cornerBg"
    )
    val ink by animateColorAsState(
        when {
            grown || activeState -> Color.Black
            else -> theme.pillInk
        },
        tween(220, easing = EaseSpring), label = "cornerInk"
    )
    val glyph = when (key) {
        LibKey.Liked -> LibGlyph.Heart
        LibKey.Folders -> LibGlyph.Folder
        LibKey.Playlists -> LibGlyph.Playlist
        else -> LibGlyph.Shuffle
    }
    val grownLabel = when (key) {
        LibKey.Liked -> "New Fav"
        LibKey.Folders -> "+ Folder"
        LibKey.Playlists -> "Create"
        else -> if (shuffling) "Shuffling" else "Shuffle All"
    }

    Row(
        modifier
            .onGloballyPositioned { onSizeChange(it.size) }
            .graphicsLayer {
                val s = if (pressed) 0.95f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .height(44.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        LibIcon(glyph, ink, 17.dp)
        AnimatedVisibility(
            visible = grown,
            enter = expandHorizontally(tween(320, easing = EaseSpring)) + fadeIn(tween(220))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(start = 7.dp)
            ) {
                Label(
                    text = grownLabel,
                    family = Sans,
                    size = 12.16.sp,
                    weight = FontWeight.SemiBold,
                    color = ink,
                    spacing = (-0.12).sp
                )
                when (key) {
                    LibKey.Liked -> Box(
                        Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0x1F000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Label("+", Sans, 13.6.sp, FontWeight.Bold, Color.Black)
                    }

                    LibKey.Playlists -> Box(
                        Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Label("Z", Mono, 11.52.sp, FontWeight.Bold, Color.White)
                    }

                    else -> {}
                }
            }
        }
    }
}

@Composable
private fun CountPill(
    key: LibKey,
    theme: LibTheme,
    count: Int,
    share: Boolean,
    onClick: () -> Unit,
    onSizeChange: (IntSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(
        if (share) Color.White else theme.pillFill,
        tween(190, easing = EaseSpring), label = "pillBg"
    )
    val ink by animateColorAsState(
        if (share) Color.Black else theme.pillInk,
        tween(190, easing = EaseSpring), label = "pillInk"
    )

    Row(
        modifier
            .onGloballyPositioned { onSizeChange(it.size) }
            .graphicsLayer {
                val s = if (pressed) 0.95f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .height(36.dp)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (share) {
            LibIcon(LibGlyph.Share, ink, 13.dp)
            Label("Share", Sans, 11.2.sp, FontWeight.SemiBold, ink)
        } else {
            Label("$count ${key.unit}", Mono, 11.2.sp, FontWeight.Medium, ink, spacing = 0.22.sp)
        }
    }
}

@Composable
private fun ReorderControls(
    theme: LibTheme,
    isFirst: Boolean,
    isLast: Boolean,
    onMove: (Int) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            LibIcon(LibGlyph.Drag, theme.sub, 15.dp)
            Label("Drag", Mono, 10.88.sp, FontWeight.Medium, theme.sub)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StepButton(LibGlyph.Up, theme, !isFirst) { onMove(-1) }
            StepButton(LibGlyph.Down, theme, !isLast) { onMove(1) }
        }
    }
}

@Composable
private fun StepButton(glyph: LibGlyph, theme: LibTheme, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    Box(
        Modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.3f }
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed && enabled) Color.White else theme.pillFill)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        LibIcon(glyph, if (pressed && enabled) Color.Black else theme.pillInk, 13.dp)
    }
}

@Composable
private fun TopUtilityButton(
    label: String,
    glyph: LibGlyph,
    active: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(
        when {
            active -> Color.White
            pressed -> Color(0xFF181818)
            else -> Color(0xFF121212)
        },
        tween(180, easing = EaseSpring), label = "topBg"
    )
    val ink by animateColorAsState(
        if (active) Color.Black else Color(0xFFF4F4F4),
        tween(180, easing = EaseSpring), label = "topInk"
    )

    Row(
        Modifier
            .graphicsLayer {
                val s = if (pressed) 0.96f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(bg)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .height(34.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        LibIcon(glyph, ink, 15.dp)
        Label(
            text = label,
            family = Sans,
            size = 12.48.sp,
            weight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = ink,
            spacing = (-0.12).sp
        )
    }
}

@Composable
private fun AddBar(
    visible: Boolean,
    key: LibKey,
    onSave: (String, String) -> Unit
) {
    val theme = key.theme
    var title by remember { mutableStateOf("") }
    var sub by remember { mutableStateOf("") }

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(260, easing = EaseSpring)) + fadeIn(tween(200))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LibField(
                value = title,
                onValueChange = { title = it },
                hint = key.addHint,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            LibField(
                value = sub,
                onValueChange = { sub = it },
                hint = key.subHint,
                theme = theme,
                modifier = Modifier.widthIn(max = 132.dp)
            )
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            Box(
                Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (pressed) theme.submitInk else theme.submitBg)
                    .clickable(source, indication = null, role = Role.Button) {
                        onSave(title, sub)
                        title = ""
                        sub = ""
                    }
                    .padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Label(
                    "Save", Sans, 12.16.sp, FontWeight.SemiBold,
                    if (pressed) theme.submitBg else theme.submitInk
                )
            }
        }
    }
}

@Composable
private fun LibField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    theme: LibTheme,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(theme.inputBg)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Label(hint, Sans, 12.8.sp, FontWeight.Normal, theme.placeholder)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = Sans,
                fontSize = 12.8.sp,
                fontWeight = FontWeight.Normal,
                color = theme.inputInk
            ),
            cursorBrush = SolidColor(theme.inputInk),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ItemRow(
    item: LibItem,
    index: Int,
    glyph: LibGlyph,
    theme: LibTheme,
    playing: Boolean,
    onTap: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(
        when {
            pressed -> theme.rowHover
            else -> Color.Transparent
        },
        tween(160, easing = EaseSpring), label = "rowBg"
    )
    val squareBg by animateColorAsState(
        if (playing) theme.activeBg else theme.squircle,
        tween(200, easing = EaseSpring), label = "sqBg"
    )
    val squareInk by animateColorAsState(
        if (playing) theme.activeInk else theme.squircleInk,
        tween(200, easing = EaseSpring), label = "sqInk"
    )

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .clickable(source, indication = null, role = Role.Button, onClick = onTap)
            .padding(horizontal = 4.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Label(
            text = (index + 1).toString().padStart(2, '0'),
            family = Mono,
            size = 11.2.sp,
            weight = if (playing) FontWeight.Bold else FontWeight.Medium,
            color = if (playing) theme.ink else theme.sub,
            modifier = Modifier.width(22.dp)
        )
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(squareBg),
            contentAlignment = Alignment.Center
        ) {
            if (playing) {
                EqBars(squareInk)
            } else {
                LibIcon(glyph, squareInk, 16.dp)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Label(
                text = item.title,
                family = Sans,
                size = 13.6.sp,
                weight = if (playing) FontWeight.Bold else FontWeight.Medium,
                color = theme.ink
            )
            if (item.sub.isNotBlank()) {
                Label(item.sub, Sans, 11.36.sp, FontWeight.Normal, theme.sub)
            }
        }
        Label(
            text = item.duration,
            family = Mono,
            size = 11.52.sp,
            weight = if (playing) FontWeight.SemiBold else FontWeight.Normal,
            color = if (playing) theme.ink else theme.sub
        )
    }
}

@Composable
private fun ArtistGrid(
    items: List<LibItem>,
    theme: LibTheme,
    playingId: String,
    onTap: (LibItem) -> Unit
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val columns = if (screenWidth >= 520.dp) 4 else 2

    Column(
        Modifier.padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.chunked(columns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { item ->
                    val playing = item.id == playingId
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    val bg by animateColorAsState(
                        when {
                            pressed -> theme.hover
                            playing -> theme.rowHover
                            else -> theme.squircle
                        },
                        tween(180, easing = EaseSpring), label = "artistBg"
                    )

                    Column(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .clickable(source, indication = null, role = Role.Button) { onTap(item) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (playing) {
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.rowHover),
                                contentAlignment = Alignment.Center
                            ) {
                                EqBars(theme.ink)
                            }
                        }
                        Column {
                            Label(
                                text = item.title,
                                family = Sans,
                                size = 13.44.sp,
                                weight = FontWeight.SemiBold,
                                color = theme.ink,
                                lineHeight = 16.13.sp,
                                maxLines = 2
                            )
                            Label(
                                text = "${item.sub} · ${item.duration}",
                                family = Mono,
                                size = 10.88.sp,
                                weight = FontWeight.Normal,
                                color = theme.sub
                            )
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun EqBars(color: Color) {
    val transition = rememberInfiniteTransition(label = "eq")
    val heights = listOf(0, 220, 420).map { delayMs ->
        transition.animateFloat(
            initialValue = 3f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(
                animation = tween(780, easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(delayMs)
            ),
            label = "bar"
        )
    }
    Canvas(Modifier.size(11.dp)) {
        heights.forEachIndexed { i, height ->
            val bar = height.value.dp.toPx()
            drawRoundRect(
                color = color,
                topLeft = Offset((i * 4).dp.toPx(), size.height - bar),
                size = Size(2.dp.toPx(), bar),
                cornerRadius = CornerRadius(1.dp.toPx())
            )
        }
    }
}

@Composable
private fun Label(
    text: String,
    family: FontFamily,
    size: TextUnit,
    weight: FontWeight,
    color: Color,
    spacing: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    BasicText(
        text = text,
        maxLines = maxLines,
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
        ),
        modifier = modifier
    )
}

@Composable
private fun LibIcon(glyph: LibGlyph, color: Color, iconSize: Dp = 15.dp) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.data).toPath() }
    Canvas(Modifier.size(iconSize)) {
        scale(iconSize.toPx() / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
