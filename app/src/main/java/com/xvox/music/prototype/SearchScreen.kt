package com.xvox.music.prototype

import com.xvox.music.playback.XvoxPlayer
import com.xvox.music.playback.XvoxLibrary
import com.xvox.music.playback.LibSong
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onSizeChanged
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
import kotlinx.coroutines.launch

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

private val Dark1 = Color(0xFF121212)
private val Dark2 = Color(0xFF181818)
private val DarkHover = Color(0xFF222222)
private val Light = Color(0xFFE6E6E6)
private val InkLight = Color(0xFFF4F4F4)
private val InkDark = Color(0xFF0A0A0A)
private val Muted = Color(0xFF8A8A8A)
private val EaseSpring = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private enum class SearchGlyph(val data: String) {
    History("M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0 M12 7V12L15 15"),
    Disc("M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0 M14.5 12a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0"),
    User("M16 8a4 4 0 1 1-8 0a4 4 0 1 1 8 0 M4 20a8 8 0 0 1 16 0"),
    Playlist("M4 7H16 M4 12H16 M4 17H12 M16 14L21 17L16 20Z"),
    Folder("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7z"),
    ArrowRight("M5 12H19 M12 5L19 12L12 19")
}

private data class SearchItem(
    val id: String,
    val title: String,
    val glyph: SearchGlyph,
    val song: LibSong? = null
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(query: String = "") {
    val nav = LocalXvoxNav.current
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val wide = screenWidth >= 720
    val sectionGap = if (wide) 32.dp else 26.dp
    val headingSize = (screenWidth * 0.038f).coerceIn(23.2f, 29.6f).sp
    val scope = rememberCoroutineScope()

    val lib = XvoxLibrary.songs
    val liveId = XvoxPlayer.current?.id
    val q = query.trim()
    val songItems = remember(lib, q) {
        lib.filter { q.isEmpty() || it.title.contains(q, true) || it.artist.contains(q, true) }
            .take(if (q.isEmpty()) 5 else 40)
            .map { SearchItem("s${it.id}", it.title, SearchGlyph.Disc, it) }
    }
    val artistItems = remember(lib, q) {
        XvoxLibrary.artists()
            .filter { q.isEmpty() || it.first.contains(q, true) }
            .sortedByDescending { it.second.size }
            .take(if (q.isEmpty()) 4 else 20)
            .map { SearchItem("a:${it.first}", it.first, SearchGlyph.User) }
    }
    val folderItems = remember(lib, q) {
        XvoxLibrary.folders()
            .filter { q.isEmpty() || it.name.contains(q, true) }
            .sortedByDescending { it.songs.size }
            .take(if (q.isEmpty()) 4 else 20)
            .map { SearchItem("f:${it.name}", it.name, SearchGlyph.Folder) }
    }
    var recents by remember { mutableStateOf(emptyList<SearchItem>()) }
    var selectedId by remember { mutableStateOf("") }
    val playing = XvoxPlayer.isPlaying

    val quickFind = remember { BringIntoViewRequester() }
    val artists = remember { BringIntoViewRequester() }
    val playlists = remember { BringIntoViewRequester() }
    val finding = remember { BringIntoViewRequester() }

    fun select(item: SearchItem, recentLabel: String?) {
        if (item.id.startsWith("a:")) {
            nav.onOpenArtist(item.title)
            return
        }
        if (item.glyph == SearchGlyph.Folder) {
            nav.onOpenFolderTracks(item.title)
            return
        }
        val song = item.song ?: lib.firstOrNull { it.title.equals(item.title, ignoreCase = true) }
        if (song != null) {
            if (liveId == song.id) XvoxPlayer.toggle()
            else XvoxPlayer.playAll(lib, lib.indexOf(song).coerceAtLeast(0))
        }
        selectedId = item.id
        if (recentLabel != null && !item.id.startsWith("rs")) {
            val entry = SearchItem("rs-${System.nanoTime()}", recentLabel, SearchGlyph.History)
            val others = recents.filterNot { it.title.equals(recentLabel, ignoreCase = true) }
            recents = (listOf(entry) + others).take(4)
        }
    }

    @Composable
    fun Rows(
        items: List<SearchItem>,
        modifier: Modifier = Modifier,
        isSong: Boolean = false,
        inCard: Boolean = false
    ) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items.forEachIndexed { index, item ->
                key(item.id) {
                    val active = if (item.song != null) item.song.id == liveId else selectedId == item.id && item.glyph != SearchGlyph.History && XvoxPlayer.current != null
                    ItemRow(
                        item = item,
                        index = index,
                        active = active,
                        live = active && playing,
                        showBars = isSong && active && playing,
                        inCard = inCard,
                        onLongPress = {
                            if (isSong) nav.onSongOptions(item.title, "Local Library")
                        },
                        onClick = { select(item, if (inCard) null else item.title) }
                    )
                }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(LocalAppBg.current)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            Modifier
                .widthIn(max = 920.dp)
                .fillMaxWidth()
                .padding(
                    start = if (wide) 28.dp else 16.dp,
                    end = if (wide) 28.dp else 16.dp,
                    top = if (wide) 32.dp else 20.dp,
                    bottom = 266.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
            verticalArrangement = Arrangement.spacedBy(sectionGap)
        ) {
            RecentCard(onClear = { recents = emptyList() }) {
                Box(Modifier.padding(end = 82.dp, bottom = 12.dp)) {
                    Heading("RECENT SEARCH", headingSize)
                }
                if (recents.isEmpty()) {
                    Box(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                        Label("No recent searches", Mono, 11.52.sp, FontWeight.Normal, Muted)
                    }
                } else {
                    Rows(recents, inCard = true)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Heading("QUICK FIND", headingSize)
                JumpButton {
                    scope.launch { quickFind.bringIntoView() }
                    songItems.firstOrNull()?.let { select(it, it.title) }
                }
                if (songItems.isEmpty()) {
                    Label(
                        if (lib.isEmpty()) "No songs on this device yet" else "No songs found",
                        Mono, 11.52.sp, FontWeight.Normal, Muted
                    )
                }
                Rows(songItems, Modifier.bringIntoViewRequester(quickFind), isSong = true)
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("YOUR TOP ARTISTS", headingSize, "Albums") {
                    scope.launch { artists.bringIntoView() }
                }
                Rows(artistItems, Modifier.bringIntoViewRequester(artists))
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("YOUR FOLDERS", headingSize, null) {
                    scope.launch { playlists.bringIntoView() }
                }
                Rows(folderItems, Modifier.bringIntoViewRequester(playlists))
            }
        }
    }
}

@Composable
private fun RecentCard(onClear: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    var pill by remember { mutableStateOf(IntSize.Zero) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    val corners = LocalCorners.current
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val pillW = if (pill.width > 0) pill.width.toFloat() else 68.dp.toPx()
                val pillH = if (pill.height > 0) pill.height.toFloat() else 36.dp.toPx()
                drawPath(notchedCardPath(size, corners, mapOf(NotchCorner.TopEnd to NotchSpec(Size(pillW, pillH)))), Dark1)
            }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 20.dp),
            content = content
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .onSizeChanged { pill = it }
                .tap(source, 0.95f, onClear)
                .height(36.dp)
                .clip(NotchButtonShape(NotchCorner.TopEnd, corners))
                .background(if (pressed) LocalAccent.current else Dark2)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Label(
                "Clear", Mono, 11.2.sp, FontWeight.Medium,
                if (pressed) onAccent(LocalAccent.current) else InkLight, spacing = 0.02.em
            )
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun ItemRow(
    item: SearchItem,
    index: Int,
    active: Boolean,
    live: Boolean,
    showBars: Boolean,
    inCard: Boolean,
    onLongPress: () -> Unit = {},
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val accent = LocalAccent.current
    val activeInk = onAccent(accent)
    val rowBg = when {
        active -> accent
        pressed -> DarkHover
        inCard -> Dark2
        else -> Dark1
    }
    val thumbBg = when {
        active -> InkDark
        inCard -> Dark1
        else -> Dark2
    }
    val thumbInk = if (active) accent else InkLight

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = 1f
                scaleY = 1f
            }
            .combinedClickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onLongClick = onLongPress,
                onClick = onClick
            )
            .clip(RoundedCornerShape(13.dp))
            .background(rowBg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(thumbBg),
            contentAlignment = Alignment.Center
        ) {
            val art = rememberSongArt(item.song)
            when {
                art != null -> {
                    androidx.compose.foundation.Image(
                        bitmap = art,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().xvoxOriginalColors()
                    )
                    if (showBars) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                            EqBars(Color.White)
                        }
                    }
                }
                showBars -> EqBars(thumbInk)
                else -> SearchIcon(item.glyph, thumbInk)
            }
        }
        Box(Modifier.weight(1f)) {
            Label(
                item.title, Sans, 13.76.sp,
                if (active) FontWeight.Bold else FontWeight.Medium,
                if (active) activeInk else InkLight
            )
        }
        Label(
            if (live) "LIVE" else (index + 1).toString().padStart(2, '0'),
            Mono, 11.2.sp,
            if (active) FontWeight.SemiBold else FontWeight.Normal,
            if (active) activeInk else Muted
        )
    }
}

@Composable
private fun Heading(text: String, size: TextUnit) {
    Label(
        text, Display, size, FontWeight.ExtraBold, InkLight,
        spacing = 0.03.em, lineHeight = 0.96.em, maxLines = 2
    )
}

@Composable
private fun SectionHeader(title: String, size: TextUnit, link: String?, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink = if (pressed) LocalAccent.current else Muted

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.weight(1f)) { Heading(title, size) }
        Row(
            Modifier.tap(source, 0.96f, onClick).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (link != null) {
                Label(link, Mono, 11.2.sp, FontWeight.Normal, ink, spacing = 0.02.em)
            }
            SearchIcon(SearchGlyph.ArrowRight, ink)
        }
    }
}

@Composable
private fun JumpButton(onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink = if (pressed) LocalAccent.current else InkLight

    Row(
        Modifier
            .tap(source, 0.96f, onClick)
            .height(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (pressed) Dark2 else Dark1)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Label("Jump to all tracks", Sans, 12.sp, FontWeight.Medium, ink)
        SearchIcon(SearchGlyph.ArrowRight, ink)
    }
}

@Composable
private fun Modifier.tap(
    source: MutableInteractionSource,
    pressedScale: Float,
    onClick: () -> Unit
): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f, tween(140, easing = EaseSpring), label = "press"
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(source, indication = null, role = Role.Button, onClick = onClick)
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
    maxLines: Int = 1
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
        )
    )
}

@Composable
private fun SearchIcon(glyph: SearchGlyph, color: Color) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.data).toPath() }
    Canvas(Modifier.size(15.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
