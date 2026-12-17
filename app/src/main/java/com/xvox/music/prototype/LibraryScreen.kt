package com.xvox.music.prototype

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.zIndex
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

private val Light = Color(0xFFE6E6E6)
private val Dark1 = Color(0xFF121212)
private val Dark2 = Color(0xFF181818)
private val DarkHover = Color(0xFF222222)
private val InkLight = Color(0xFFF4F4F4)
private val InkDark = Color(0xFF0A0A0A)
private val Muted = Color(0xFF8A8A8A)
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
        "M21 5a3 3 0 1 1-6 0a3 3 0 1 1 6 0 M9 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0 " +
            "M21 19a3 3 0 1 1-6 0a3 3 0 1 1 6 0 M8.59 13.51L15.42 17.49 M15.41 6.51L8.59 10.49"
    )
}

private data class LibTheme(
    val fill: Color,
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
    val submitInk: Color
)

private enum class LibKey(
    val title: String,
    val unit: String,
    val addHint: String,
    val subHint: String,
    val newDuration: String,
    val theme: LibTheme,
    val mirrored: Boolean = false,
    val cornerAction: Boolean = true
) {
    AllTracks(
        "ALL TRACKS", "TRACKS", "Track name", "Artist name", "0:00",
        LibTheme(
            fill = Light, ink = InkDark, sub = InkDark.copy(alpha = 0.62f),
            rowHover = InkDark.copy(alpha = 0.05f), squircle = InkDark.copy(alpha = 0.06f),
            squircleInk = InkDark, activeBg = InkDark, activeInk = Light,
            inputBg = Color.White.copy(alpha = 0.6f), inputInk = InkDark,
            placeholder = InkDark.copy(alpha = 0.38f), submitBg = InkDark, submitInk = Light
        )
    ),
    Liked(
        "LIKED", "FAVS", "Title", "Artist", "0:00",
        LibTheme(
            fill = Dark1, ink = InkLight, sub = Color(0xFF848484), rowHover = DarkHover,
            squircle = Dark2, squircleInk = InkLight, activeBg = InkLight, activeInk = InkDark,
            inputBg = Dark2, inputInk = InkLight, placeholder = Color(0xFF848484),
            submitBg = InkLight, submitInk = Dark1
        ),
        mirrored = true
    ),
    Artists(
        "ARTISTS", "ARTISTS", "Artist name", "Genre", "0:00",
        LibTheme(
            fill = Dark2, ink = InkLight, sub = Muted, rowHover = DarkHover,
            squircle = Dark1, squircleInk = InkLight, activeBg = InkLight, activeInk = InkDark,
            inputBg = Dark1, inputInk = InkLight, placeholder = Muted,
            submitBg = InkLight, submitInk = Dark2
        ),
        mirrored = true, cornerAction = false
    ),
    Folders(
        "FOLDERS", "FOLDERS", "Folder name", "Path hint", "0:00",
        LibTheme(
            fill = Dark1, ink = InkLight, sub = Color(0xFF848484), rowHover = DarkHover,
            squircle = Dark2, squircleInk = InkLight, activeBg = InkLight, activeInk = InkDark,
            inputBg = Dark2, inputInk = InkLight, placeholder = Color(0xFF848484),
            submitBg = InkLight, submitInk = Dark1
        )
    ),
    Playlists(
        "PLAYLISTS", "PLAYLISTS", "Playlist name", "Description", "0:00",
        LibTheme(
            fill = Light, ink = InkDark, sub = InkDark.copy(alpha = 0.62f),
            rowHover = InkDark.copy(alpha = 0.05f), squircle = InkDark.copy(alpha = 0.06f),
            squircleInk = InkDark, activeBg = InkDark, activeInk = Light,
            inputBg = Color.White.copy(alpha = 0.6f), inputInk = InkDark,
            placeholder = InkDark.copy(alpha = 0.38f), submitBg = InkDark, submitInk = Light
        )
    )
}

private data class LibItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val duration: String
)

private fun track(id: String, title: String, artist: String, duration: String) =
    LibItem(id, title, artist, duration)

private val TrackSeeds = listOf(
    track("t1", "Aqua", "Ryuichi Sakamoto", "4:58"),
    track("t2", "Says", "Nils Frahm", "8:52"),
    track("t3", "Falaise", "Floating Points", "5:26"),
    track("t4", "Anenome", "Brian Eno", "4:32"),
    track("t5", "Avril 14th", "Aphex Twin", "2:06")
)

private val LikedSeeds = listOf(
    track("t2", "Says", "Nils Frahm", "8:52"),
    track("t4", "Anenome", "Brian Eno", "4:32"),
    track("t5", "Avril 14th", "Aphex Twin", "2:06")
)

private val ArtistSeeds = listOf(
    track("a1", "Ryuichi Sakamoto", "Modern Classical", "24"),
    track("a2", "Nils Frahm", "Ambient Piano", "18"),
    track("a3", "Floating Points", "Electronic", "31"),
    track("a4", "Brian Eno", "Ambient", "42")
)

private val FolderSeeds = listOf(
    track("f1", "Lossless_Masters", "/Music/Lossless_Masters", "312"),
    track("f2", "Night Drives", "/Music/Night Drives", "64"),
    track("f3", "Field Recordings", "/Music/Field Recordings", "27")
)

private val PlaylistSeeds = listOf(
    track("p1", "Night Tape", "Late ambient sessions", "22"),
    track("p2", "Monsoon Basslines", "Rainy low-end picks", "17"),
    track("p3", "Coding in Jaipur", "Focus electronic", "35"),
    track("p4", "High-Res FLAC Vault", "Audiophile picks", "12")
)

@Composable
fun LibraryScreen() {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val screenWidthPx = with(LocalDensity.current) { screenWidth.toPx() }

    var items by remember {
        mutableStateOf(
            mapOf(
                LibKey.AllTracks to TrackSeeds,
                LibKey.Liked to LikedSeeds,
                LibKey.Artists to ArtistSeeds,
                LibKey.Folders to FolderSeeds,
                LibKey.Playlists to PlaylistSeeds
            )
        )
    }
    var expanded by remember { mutableStateOf(setOf<LibKey>()) }
    var openAdd by remember { mutableStateOf(setOf<LibKey>()) }
    var grown by remember { mutableStateOf(setOf<LibKey>()) }
    var share by remember { mutableStateOf(setOf<LibKey>()) }
    var shuffling by remember { mutableStateOf(setOf<LibKey>()) }
    var reordering by remember { mutableStateOf<LibKey?>(null) }
    var playingId by remember { mutableStateOf("t1") }

    fun collapse(libKey: LibKey) {
        expanded = expanded - libKey
    }

    fun openAddBar(libKey: LibKey) {
        openAdd = openAdd + libKey
        expanded = expanded + libKey
        grown = grown - libKey
    }

    fun clearGrown() {
        grown = emptySet()
    }

    fun toggleReorder(libKey: LibKey) {
        reordering = if (reordering == libKey) null else libKey
    }

    fun moveItem(libKey: LibKey, from: Int, to: Int) {
        val current = items[libKey] ?: return
        if (to !in current.indices) return
        val next = current.toMutableList()
        next.add(to, next.removeAt(from))
        items = items + (libKey to next)
    }

    fun step(libKey: LibKey, delta: Int) {
        val list = items[libKey] ?: return
        val index = list.indexOfFirst { it.id == playingId }
        if (index >= 0) {
            val target = (index + delta).coerceIn(0, list.size - 1)
            if (target != index) {
                moveItem(libKey, index, target)
            }
        }
    }

    fun addItem(libKey: LibKey, title: String, subtitle: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val entry = LibItem(
            id = "${libKey.name}-${System.nanoTime()}",
            title = cleanTitle,
            subtitle = subtitle.trim(),
            duration = libKey.newDuration
        )
        items = items + (libKey to listOf(entry) + (items[libKey] ?: emptyList()))
    }

    BackHandler {
        when {
            openAdd.isNotEmpty() -> openAdd = emptySet()
            grown.isNotEmpty() -> grown = emptySet()
            share.isNotEmpty() -> share = emptySet()
            expanded.isNotEmpty() -> expanded = emptySet()
            reordering != null -> reordering = null
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .imePadding()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { clearGrown() })
            }
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 192.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LibWideButton(
                label = "Shuffle Play",
                modifier = Modifier.weight(1f),
                padding = PaddingValues(top = 22.dp, bottom = 10.dp, start = 10.dp, end = 10.dp)
            ) {
                shuffling = if (LibKey.AllTracks in shuffling) {
                    shuffling - LibKey.AllTracks
                } else {
                    shuffling + LibKey.AllTracks
                }
            }
            LibWideButton(
                label = if (reordering != null) "Done" else "Reorder",
                modifier = Modifier.weight(1f),
                padding = PaddingValues(top = 10.dp, bottom = 10.dp, start = 22.dp, end = 10.dp)
            ) {
                toggleReorder(LibKey.AllTracks)
            }
        }

        LibraryGrid(screenWidth = screenWidth) { libKey ->
            val theme = libKey.theme
            val list = items[libKey] ?: emptyList()
            val isExpanded = libKey in expanded
            val isAddOpen = libKey in openAdd
            val isReorder = reordering == libKey

            LibraryCard(
                libKey = libKey,
                theme = theme,
                count = list.size,
                screenWidth = screenWidth,
                expanded = isExpanded,
                addOpen = isAddOpen,
                grown = libKey in grown,
                share = libKey in share,
                shuffling = libKey in shuffling,
                reordering = isReorder,
                onCardTap = {
                    if (isExpanded) collapse(libKey) else expanded = expanded + libKey
                    clearGrown()
                },
                onCornerTap = {
                    if (libKey.cornerAction) {
                        when (libKey) {
                            LibKey.AllTracks -> shuffling =
                                if (libKey in shuffling) shuffling - libKey else shuffling + libKey

                            else -> openAddBar(libKey)
                        }
                    }
                },
                onCountTap = {
                    share = if (libKey in share) share - libKey else share + libKey
                    clearGrown()
                },
                onReorderToggle = { toggleReorder(libKey) },
                onStep = { delta -> step(libKey, delta) }
            ) {
                if (libKey == LibKey.Artists) {
                    ArtistGrid(
                        items = list,
                        theme = theme,
                        playingId = playingId,
                        onTap = { playingId = it.id }
                    )
                } else {
                    val reorderState = if (isReorder) libKey else null
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AddBar(
                            visible = isAddOpen,
                            theme = theme,
                            libKey = libKey,
                            onSave = { title, subtitle ->
                                addItem(libKey, title, subtitle)
                            }
                        )
                        list.forEachIndexed { index, item ->
                            key(item.id) {
                                ItemRow(
                                    item = item,
                                    index = index,
                                    theme = theme,
                                    active = item.id == playingId,
                                    reorder = reorderState,
                                    onMove = { from, to -> moveItem(libKey, from, to) },
                                    onStep = { delta -> step(libKey, delta) },
                                    onTap = {
                                        playingId = item.id
                                        clearGrown()
                                    }
                                )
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
    screenWidth: Dp,
    content: @Composable (LibKey) -> Unit
) {
    val columns = if (screenWidth < 720.dp) 1 else 2

    Layout(
        content = {
            LibKey.entries.forEach { libKey ->
                Box(Modifier.layoutId(libKey)) {
                    content(libKey)
                }
            }
        }
    ) { measurables, constraints ->
        val horizontalGap = 20.dp.roundToPx()
        val verticalGap = 24.dp.roundToPx()
        val columnWidth = if (columns == 1) {
            constraints.maxWidth
        } else {
            (constraints.maxWidth - horizontalGap) / 2
        }
        val itemConstraints = constraints.copy(
            minWidth = if (columns == 1) constraints.maxWidth else columnWidth,
            maxWidth = if (columns == 1) constraints.maxWidth else columnWidth
        )
        val placeables = measurables.map { measurable ->
            val id = measurable.layoutId as LibKey
            val spanConstraints = if (id == LibKey.Playlists) {
                constraints.copy(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
            } else {
                itemConstraints
            }
            measurable.measure(spanConstraints)
        }

        var y = 0
        var x = 0
        var rowHeight = 0
        val positions = mutableListOf<Offset>()
        placeables.forEachIndexed { index, placeable ->
            val id = measurables[index].layoutId as LibKey
            val spans = id == LibKey.Playlists
            if (spans && x > 0) {
                x = 0
                y += rowHeight + verticalGap
                rowHeight = 0
            }
            positions += Offset(x.toFloat(), y.toFloat())
            rowHeight = maxOf(rowHeight, placeable.height)
            x += placeable.width + horizontalGap
            if (spans || x >= constraints.maxWidth) {
                x = 0
                y += rowHeight + verticalGap
                rowHeight = 0
            }
        }
        val height = (y - verticalGap).coerceAtLeast(0)

        layout(constraints.maxWidth, height) {
            placeables.forEachIndexed { index, placeable ->
                placeable.place(positions[index].x.roundToInt(), positions[index].y.roundToInt())
            }
        }
    }
}

@Composable
private fun LibraryCard(
    libKey: LibKey,
    theme: LibTheme,
    count: Int,
    screenWidth: Dp,
    expanded: Boolean,
    addOpen: Boolean,
    grown: Boolean,
    share: Boolean,
    shuffling: Boolean,
    reordering: Boolean,
    onCardTap: () -> Unit,
    onCornerTap: () -> Unit,
    onCountTap: () -> Unit,
    onReorderToggle: () -> Unit,
    onStep: (Int) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val titleSize = (screenWidth.value * 0.062f).coerceIn(34.4f, 45.6f).sp
    val density = LocalDensity.current

    Column(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { size = it.size }
            .drawBehind {
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                if (w > 0f && h > 0f) {
                    drawPath(notchedPath(w, h, density, libKey.mirrored), theme.fill)
                }
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(164.dp)
                .pointerInput(libKey) { detectTapGestures(onTap = { onCardTap() }) }
        ) {
            Label(
                text = libKey.title,
                family = Display,
                size = titleSize,
                weight = FontWeight.ExtraBold,
                color = theme.ink,
                spacing = 0.02.em,
                lineHeight = 0.94.em,
                maxLines = 2,
                modifier = Modifier
                    .align(if (libKey.mirrored) Alignment.TopEnd else Alignment.TopStart)
                    .padding(start = 20.dp, top = 18.dp, end = 20.dp)
                    .widthIn(max = 220.dp)
            )

            if (libKey.cornerAction) {
                CornerAction(
                    libKey = libKey,
                    theme = theme,
                    grown = grown,
                    shuffling = shuffling,
                    onClick = onCornerTap,
                    modifier = Modifier
                        .align(if (libKey.mirrored) Alignment.TopStart else Alignment.TopEnd)
                        .padding(12.dp)
                )
            }

            if (reordering) {
                ReorderControls(
                    theme = theme,
                    enabled = true,
                    onToggle = onReorderToggle,
                    onStep = onStep,
                    modifier = Modifier
                        .align(if (libKey.mirrored) Alignment.BottomEnd else Alignment.BottomStart)
                        .padding(12.dp)
                )
            } else {
                CountPill(
                    libKey = libKey,
                    theme = theme,
                    count = count,
                    share = share,
                    onClick = onCountTap,
                    modifier = Modifier
                        .align(if (libKey.mirrored) Alignment.BottomEnd else Alignment.BottomStart)
                        .padding(12.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = tween(340, easing = EaseSpring),
                expandFrom = Alignment.Top
            ) + fadeIn(animationSpec = tween(240))
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
                content = content
            )
        }
    }
}

private fun Density.notchedPath(width: Float, height: Float, density: Density, mirrored: Boolean): Path {
    val gap = 7.dp.toPx()
    val big = 24.dp.toPx()
    val r = 14.dp.toPx()
    val action = 44.dp.toPx() + 12.dp.toPx() * 2
    val pill = 68.dp.toPx() + 12.dp.toPx() * 2

    fun x(v: Float): Float = if (mirrored) width - v else v

    return Path().apply {
        moveTo(x(big), 0f)
        lineTo(x(width - action - r), 0f)
        quadraticTo(x(width - action), 0f, x(width - action), r)
        lineTo(x(width - action), action - r - gap)
        quadraticTo(x(width - action), action - gap, x(width - action + r), action - gap)
        lineTo(x(width - r), action - gap)
        quadraticTo(x(width), action - gap, x(width), action - gap + r)
        lineTo(x(width), height - big)
        quadraticTo(x(width), height, x(width - big), height)
        lineTo(x(pill + r), height)
        quadraticTo(x(pill), height, x(pill), height - r)
        lineTo(x(pill), height - pill + gap + r)
        quadraticTo(x(pill), height - pill + gap, x(pill - r), height - pill + gap)
        lineTo(x(big * 0.6f), height - pill + gap)
        quadraticTo(x(0f), height - pill + gap, x(0f), height - pill + gap - big * 0.6f)
        lineTo(x(0f), big)
        quadraticTo(x(0f), 0f, x(big), 0f)
        close()
    }
}

@Composable
private fun CornerAction(
    libKey: LibKey,
    theme: LibTheme,
    grown: Boolean,
    shuffling: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val glyph = when (libKey) {
        LibKey.Liked -> LibGlyph.Heart
        LibKey.Folders -> LibGlyph.Folder
        LibKey.Playlists -> LibGlyph.Playlist
        else -> LibGlyph.Shuffle
    }
    val grownLabel = when (libKey) {
        LibKey.Liked -> "New Fav"
        LibKey.Folders -> "+ Folder"
        LibKey.Playlists -> "Create"
        else -> if (shuffling) "Shuffling" else "Shuffle All"
    }

    Row(
        modifier
            .graphicsLayer {
                val s = if (pressed) 0.95f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) theme.rowHover else Color.Transparent)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .height(44.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LibIcon(glyph, theme.squircleInk, 17.dp)
        AnimatedVisibility(
            visible = grown || shuffling,
            enter = expandHorizontally(animationSpec = tween(260, easing = EaseSpring)) +
                fadeIn(tween(180))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Label(
                    text = grownLabel,
                    family = Sans,
                    size = 12.6.sp,
                    weight = FontWeight.SemiBold,
                    color = theme.ink
                )
                when (libKey) {
                    LibKey.Liked -> Badge("+", theme)
                    LibKey.Playlists -> Badge("Z", theme)
                    else -> {}
                }
            }
        }
    }
}

@Composable
private fun Badge(text: String, theme: LibTheme) {
    Box(
        Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(theme.squircle),
        contentAlignment = Alignment.Center
    ) {
        Label(text, Sans, 10.sp, FontWeight.Bold, theme.ink)
    }
}

@Composable
private fun CountPill(
    libKey: LibKey,
    theme: LibTheme,
    count: Int,
    share: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    Row(
        modifier
            .graphicsLayer {
                val s = if (pressed) 0.95f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(999.dp))
            .background(if (pressed) theme.rowHover else theme.squircle)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (share) {
            LibIcon(LibGlyph.Share, theme.squircleInk, 13.dp)
            Label("Share", Mono, 11.sp, FontWeight.Medium, theme.ink)
        } else {
            Label("$count ${libKey.unit}", Mono, 11.sp, FontWeight.Medium, theme.sub)
        }
    }
}

@Composable
private fun ReorderControls(
    theme: LibTheme,
    enabled: Boolean,
    onToggle: () -> Unit,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.graphicsLayer { alpha = if (enabled) 1f else 0.3f },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Label("Drag", Mono, 10.6.sp, FontWeight.Medium, theme.sub)
        StepButton(LibGlyph.Up, theme, enabled) { onStep(-1) }
        StepButton(LibGlyph.Down, theme, enabled) { onStep(1) }
    }
}

@Composable
private fun StepButton(glyph: LibGlyph, theme: LibTheme, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    Box(
        Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (pressed) theme.rowHover else theme.squircle)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        LibIcon(glyph, theme.squircleInk, 13.dp)
    }
}

@Composable
private fun AddBar(
    visible: Boolean,
    theme: LibTheme,
    libKey: LibKey,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(300, easing = EaseSpring)) + fadeIn(tween(220))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LibField(
                value = title,
                onValueChange = { title = it },
                hint = libKey.addHint,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            LibField(
                value = subtitle,
                onValueChange = { subtitle = it },
                hint = libKey.subHint,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            LibSubmit(theme) {
                onSave(title, subtitle)
                title = ""
                subtitle = ""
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
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(theme.inputBg)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Label(hint, Sans, 12.4.sp, FontWeight.Normal, theme.placeholder)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = Sans,
                fontSize = 12.4.sp,
                fontWeight = FontWeight.Medium,
                color = theme.inputInk
            ),
            cursorBrush = SolidColor(theme.inputInk),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LibSubmit(theme: LibTheme, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    Box(
        Modifier
            .graphicsLayer {
                val s = if (pressed) 0.95f else 1f
                scaleX = s
                scaleY = s
            }
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(theme.submitBg)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Label("Save", Sans, 12.4.sp, FontWeight.SemiBold, theme.submitInk)
    }
}

@Composable
private fun ItemRow(
    item: LibItem,
    index: Int,
    theme: LibTheme,
    active: Boolean,
    reorder: LibKey?,
    onMove: (Int, Int) -> Unit,
    onStep: (Int) -> Unit,
    onTap: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var offset by remember { mutableStateOf(Offset.Zero) }
    var rowSize by remember { mutableStateOf(IntSize.Zero) }

    val background = when {
        active -> theme.activeBg
        pressed -> theme.rowHover
        else -> Color.Transparent
    }
    val ink = if (active) theme.activeInk else theme.ink
    val sub = if (active) theme.activeInk.copy(alpha = 0.62f) else theme.sub

    Row(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned {
                rowSize = it.size
            }
            .graphicsLayer {
                translationX = offset.x
                translationY = offset.y
            }
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(source, indication = null, role = Role.Button, onClick = onTap)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (reorder != null) {
            Box(
                Modifier
                    .size(34.dp)
                    .pointerInput(item.id) {
                        detectDragGestures(
                            onDrag = { change, drag ->
                                change.consume()
                                offset += drag
                            },
                            onDragEnd = {
                                val deltaRows = if (rowSize.height > 0) {
                                    (offset.y / rowSize.height).roundToInt()
                                } else {
                                    0
                                }
                                onMove(index, index + deltaRows)
                                offset = Offset.Zero
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                LibIcon(LibGlyph.Drag, sub, 15.dp)
            }
        } else {
            Label(
                text = (index + 1).toString().padStart(2, '0'),
                family = Mono,
                size = 11.sp,
                weight = FontWeight.Normal,
                color = sub
            )
        }

        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) theme.activeInk.copy(alpha = 0.12f) else theme.squircle),
            contentAlignment = Alignment.Center
        ) {
            if (active) {
                EqBars(ink)
            } else {
                val glyph = when (reorder) {
                    LibKey.Liked -> LibGlyph.Heart
                    LibKey.Folders -> LibGlyph.Folder
                    LibKey.Playlists -> LibGlyph.Playlist
                    else -> LibGlyph.Disc
                }
                LibIcon(glyph, theme.squircleInk, 15.dp)
            }
        }

        Column(Modifier.weight(1f)) {
            Label(
                text = item.title,
                family = Sans,
                size = 13.6.sp,
                weight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = ink
            )
            if (item.subtitle.isNotBlank()) {
                Label(
                    text = item.subtitle,
                    family = Sans,
                    size = 11.4.sp,
                    weight = FontWeight.Normal,
                    color = sub
                )
            }
        }

        Label(
            text = item.duration,
            family = Mono,
            size = 11.sp,
            weight = FontWeight.Normal,
            color = sub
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

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(columns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEach { item ->
                    val active = item.id == playingId
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()

                    Column(
                        Modifier
                            .weight(1f)
                            .graphicsLayer {
                                val s = if (pressed) 0.96f else 1f
                                scaleX = s
                                scaleY = s
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (pressed) theme.rowHover else Color.Transparent)
                            .clickable(source, indication = null, role = Role.Button) { onTap(item) }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            Modifier
                                .aspectRatio(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(theme.squircle),
                            contentAlignment = Alignment.Center
                        ) {
                            if (active) {
                                EqBars(theme.squircleInk)
                            } else {
                                LibIcon(LibGlyph.Disc, theme.squircleInk, 22.dp)
                            }
                        }
                        Label(
                            text = item.title,
                            family = Sans,
                            size = 12.2.sp,
                            weight = FontWeight.Medium,
                            color = theme.ink,
                            maxLines = 1
                        )
                        Label(
                            text = "${item.duration} releases",
                            family = Mono,
                            size = 10.sp,
                            weight = FontWeight.Normal,
                            color = theme.sub
                        )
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
private fun LibWideButton(
    label: String,
    modifier: Modifier = Modifier,
    padding: PaddingValues,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    Box(
        modifier
            .graphicsLayer {
                val s = if (pressed) 0.97f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 10.dp, bottomEnd = 10.dp, bottomStart = 10.dp))
            .background(if (pressed) DarkHover else Dark1)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .padding(padding),
        contentAlignment = Alignment.Center
    ) {
        Label(label, Sans, 13.6.sp, FontWeight.SemiBold, InkLight)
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
