package com.xvox.music.features.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.zIndex
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.xvox.music.core.design.kit.XvoxAzRail
import com.xvox.music.core.design.kit.XvoxTopBand
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xvox.music.R
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.core.ui.navigation.LocalXvoxBottomInset
import com.xvox.music.data.preferences.XvoxPlaylist
import com.xvox.music.features.home.XvoxSongArtwork
import kotlinx.coroutines.launch

/*
 * Prototype 1 — iOS Library.
 *
 * A cardless page: the header carries a round profile button, a sun/moon theme pill and a red
 * Edit/Done action; the body opens with a 34sp "Library" title and four reorderable quick rows
 * (Recent Played / Artist / Liked / Playlist) split by straight hairlines. Below them sit the
 * "Recent Liked Playlists" cover row, the "More Liked Playlists" two-column grid and the
 * "Liked Playlists List" of 44dp rows. Playlists open a full detail page in place, and a slide-up
 * sheet previews one playlist over a dimmed page. Banner feedback is the small rounded pill.
 */

private val IosRed = Color(0xFFFA243C)
private val IosRedPink = Color(0xFFFF375F)

private class IosLibTokens(isLight: Boolean) {
    val bg = if (isLight) Color(0xFFF6F6F8) else Color(0xFF0B0B0C)
    val card = if (isLight) Color(0xFFFFFFFF) else Color(0xFF141418)
    val text = if (isLight) Color(0xFF0B0B0C) else Color(0xFFFFFFFF)
    val secondary = if (isLight) Color(0x99000000) else Color(0xB8FFFFFF)
    val tertiary = if (isLight) Color(0x59000000) else Color(0x8AFFFFFF)
    val hairline = if (isLight) Color(0x14000000) else Color(0x1FFFFFFF)
    val stroke = if (isLight) Color(0x1F000000) else Color(0x24FFFFFF)
    val chip = if (isLight) Color(0x11000000) else Color(0x17FFFFFF)
    val accent = if (isLight) IosRed else IosRedPink
}

private class IosQuickRowMeta(
    val key: String,
    val label: String,
    val icon: Int
)

private val IosQuickRows = listOf(
    IosQuickRowMeta("recent", "Recent Played", R.drawable.ic_xvox_recent),
    IosQuickRowMeta("artists", "Artist", R.drawable.ic_xvox_artist),
    IosQuickRowMeta("liked", "Liked", R.drawable.ic_xvox_heart),
    IosQuickRowMeta("playlists", "Playlist", R.drawable.ic_xvox_playlist)
)

@Composable
fun XvoxIosLibrary(
    data: XvoxLibraryData,
    isLight: Boolean,
    onToggleTheme: () -> Unit,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onSongOptions: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onToggleLikedPlaylist: (String) -> Unit,
    onOpenArtists: () -> Unit,
    onActiveListState: (LazyListState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val t = remember(isLight) { IosLibTokens(isLight) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val latestActive by rememberUpdatedState(onActiveListState)
    SideEffect { latestActive(list) }

    var banner by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    var order by remember {
        mutableStateOf(IosQuickRows.map { it.key })
    }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragShift by remember { mutableFloatStateOf(0f) }
    var openPlaylistId by remember { mutableStateOf<String?>(null) }
    var sheetPlaylistId by remember { mutableStateOf<String?>(null) }
    // Recent Played / Liked / Playlists open their own page.
    var listPage by remember { mutableStateOf<String?>(null) }
    var lastListPage by remember { mutableStateOf("recent") }
    LaunchedEffect(listPage) { listPage?.let { lastListPage = it } }
    val haze = remember { HazeState() }

    // Banner copy lives for 1.8s, exactly like the prototype's inline pill.
    LaunchedEffect(banner) {
        if (banner != null) {
            kotlinx.coroutines.delay(1800)
            banner = null
        }
    }

    val rowHeightPx = with(LocalDensity.current) { 46.dp.toPx() }
    val compact by remember {
        derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 36 }
    }
    val compactAlpha by animateFloatAsState(if (compact) 1f else 0f, tween(200), label = "iosLibTitle")

    val featured = remember(data.playlists, data.likedPlaylistIds) { data.featuredPlaylists }
    val openPlaylist = openPlaylistId?.let { id -> data.playlists.firstOrNull { it.id == id } }
    val sheetPlaylist = sheetPlaylistId?.let { id -> data.playlists.firstOrNull { it.id == id } }

    BackHandler(enabled = openPlaylist != null) { openPlaylistId = null }
    BackHandler(enabled = sheetPlaylist != null) { sheetPlaylistId = null }
    BackHandler(enabled = listPage != null && openPlaylist == null) { listPage = null }

    fun moveRow(key: String, dir: Int) {
        val from = order.indexOf(key)
        val to = (from + dir).coerceIn(0, order.lastIndex)
        if (from < 0 || to == from) return
        order = order.toMutableList().also { it.removeAt(from); it.add(to, key) }
    }

    Box(modifier.fillMaxSize().background(t.bg)) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().hazeSource(haze),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 66.dp,
                bottom = LocalXvoxBottomInset.current + 28.dp
            )
        ) {
            item(key = "title") {
                Text(
                    "Library",
                    color = t.text,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.9).sp,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
                )
            }

            // Cardless quick rows, split by straight hairlines, reorderable while editing.
            item(key = "quick_rows") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    order.forEachIndexed { index, key ->
                        val meta = IosQuickRows.first { it.key == key }
                        val dragging = dragKey == key
                        Column(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (dragging) 1f else 0f)
                                    .graphicsLayer {
                                        translationY = if (dragging) dragShift else 0f
                                        if (dragging) {
                                            scaleX = 1.02f
                                            scaleY = 1.02f
                                        }
                                    }
                                    .pointerInput(editing, order) {
                                        if (!editing) return@pointerInput
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                dragKey = key
                                                dragShift = 0f
                                            },
                                            onDragCancel = {
                                                dragKey = null
                                                dragShift = 0f
                                            },
                                            onDragEnd = {
                                                dragKey = null
                                                dragShift = 0f
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dragShift += amount.y
                                                val dir = when {
                                                    dragShift > rowHeightPx / 2f -> 1
                                                    dragShift < -rowHeightPx / 2f -> -1
                                                    else -> 0
                                                }
                                                if (dir != 0) {
                                                    moveRow(key, dir)
                                                    dragShift = 0f
                                                    banner = "Moved ${meta.label}"
                                                }
                                            }
                                        )
                                    }
                                    .clickable(
                                        enabled = !editing,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        when (key) {
                                            "recent" -> listPage = "recent"
                                            "artists" -> onOpenArtists()
                                            "liked" -> listPage = "liked"
                                            else -> listPage = "playlists"
                                        }
                                    }
                                    .height(46.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(meta.icon),
                                        contentDescription = null,
                                        tint = t.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Text(
                                        meta.label,
                                        color = t.text,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = (-0.2).sp,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (editing) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_xvox_drag_dots),
                                            contentDescription = "Reorder ${meta.label}",
                                            tint = t.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_xvox_caret_right),
                                            contentDescription = null,
                                            tint = t.tertiary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            if (index != order.lastIndex) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(t.hairline)
                                )
                            }
                        }
                    }
                }
            }

            // Recent Liked Playlists — 235 / 215 x 132 cover cards that open their own page.
            item(key = "recent_liked") {
                Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                    IosLibSectionTitle("Recent Liked Playlists", t)
                    val cards = featured.take(6)
                    if (cards.isEmpty()) {
                        IosLibEmptyRow("Liked playlists appear here.", t)
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(cards, key = { "recent_${it.id}" }) { playlist ->
                                val first = cards.firstOrNull()?.id == playlist.id
                                IosRecentPlaylistCard(
                                    playlist = playlist,
                                    data = data,
                                    tokens = t,
                                    wide = first,
                                    liked = playlist.id in data.likedPlaylistIds,
                                    onOpen = { openPlaylistId = playlist.id },
                                    onToggleLike = {
                                        onToggleLikedPlaylist(playlist.id)
                                        banner = if (playlist.id in data.likedPlaylistIds) {
                                            "Removed ${playlist.name}"
                                        } else {
                                            "Liked ${playlist.name}"
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // More Liked Playlists — square covers in two columns.
            item(key = "more_liked") {
                Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                    IosLibSectionTitle("More Liked Playlists", t)
                    val grid = featured.drop(1).ifEmpty { featured }
                    if (grid.isEmpty()) {
                        IosLibEmptyRow("Nothing else liked yet.", t)
                    } else {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                            grid.chunked(2).forEach { rowItems ->
                                Row(
                                    Modifier.fillMaxWidth().padding(bottom = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    rowItems.forEach { playlist ->
                                        IosGridPlaylistCard(
                                            playlist = playlist,
                                            data = data,
                                            tokens = t,
                                            modifier = Modifier.weight(1f),
                                            onOpen = { openPlaylistId = playlist.id }
                                        )
                                    }
                                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Liked Playlists List — flat 44dp rows.
            item(key = "liked_list") {
                Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp)) {
                    IosLibSectionTitle("Liked Playlists List", t)
                    val rows = featured
                    if (rows.isEmpty()) {
                        IosLibEmptyRow("Like a playlist and it lands here.", t)
                    } else {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                            rows.forEachIndexed { index, playlist ->
                                IosLikedPlaylistRow(
                                    playlist = playlist,
                                    count = data.songsOf(playlist).size,
                                    tokens = t,
                                    onOpen = { openPlaylistId = playlist.id }
                                )
                                if (index != rows.lastIndex) {
                                    Box(Modifier.fillMaxWidth().height(1.dp).background(t.hairline))
                                }
                            }
                        }
                    }
                }
            }
        }

        IosLibraryHeader(
            haze = haze,
            tokens = t,
            isLight = isLight,
            editing = editing,
            compactAlpha = compactAlpha,
            onToggleTheme = onToggleTheme,
            onToggleEdit = {
                editing = !editing
                dragKey = null
                dragShift = 0f
                banner = if (editing) "Hold a row to reorder" else "Library order saved"
            }
        )

        banner?.let { text ->
            IosStatusBanner(text, t, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalXvoxBottomInset.current + 20.dp))
        }

        AnimatedVisibility(
            visible = listPage != null,
            enter = fadeIn(tween(180)) + slideInHorizontally(tween(320)) { it / 8 },
            exit = fadeOut(tween(140))
        ) {
            when (listPage ?: lastListPage) {
                "recent" -> IosSongsPage(
                    title = "Recent Played",
                    songs = data.recent,
                    data = data,
                    tokens = t,
                    onBack = { listPage = null },
                    onPlay = onPlay,
                    onTogglePlay = onTogglePlay,
                    onToggleLike = onToggleLike,
                    onSongOptions = onSongOptions
                )
                "liked" -> IosSongsPage(
                    title = "Liked",
                    songs = remember(data) { data.likedSongs },
                    data = data,
                    tokens = t,
                    onBack = { listPage = null },
                    onPlay = onPlay,
                    onTogglePlay = onTogglePlay,
                    onToggleLike = onToggleLike,
                    onSongOptions = onSongOptions
                )
                else -> IosPlaylistsPage(
                    playlists = data.playlists,
                    data = data,
                    tokens = t,
                    onBack = { listPage = null },
                    onOpen = { openPlaylistId = it.id }
                )
            }
        }

        // Playlist page replaces the library in place.
        AnimatedVisibility(
            visible = openPlaylist != null,
            enter = fadeIn(tween(180)) + slideInHorizontally(tween(320)) { it / 8 },
            exit = fadeOut(tween(140))
        ) {
            val playlist = openPlaylist
            if (playlist != null) {
                IosPlaylistPage(
                    playlist = playlist,
                    songs = data.songsOf(playlist),
                    data = data,
                    tokens = t,
                    onBack = { openPlaylistId = null },
                    onPlay = onPlay,
                    onTogglePlay = onTogglePlay,
                    onToggleLike = onToggleLike,
                    onSongOptions = onSongOptions,
                    onToggleLikedPlaylist = onToggleLikedPlaylist,
                    onBanner = { banner = it }
                )
            }
        }

        // Slide-up preview sheet.
        val sheet = sheetPlaylist
        AnimatedVisibility(
            visible = sheet != null,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { sheetPlaylistId = null }
            )
        }
        AnimatedVisibility(
            visible = sheet != null,
            enter = slideInVertically(tween(300)) { it },
            exit = slideOutVertically(tween(220)) { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            if (sheet != null) {
                IosPlaylistSheet(
                    playlist = sheet,
                    songs = data.songsOf(sheet),
                    tokens = t,
                    onClose = { sheetPlaylistId = null },
                    onOpenPage = {
                        sheetPlaylistId = null
                        openPlaylistId = sheet.id
                    },
                    onPlay = onPlay
                )
            }
        }
    }
}

/* ───────────────────────── header ───────────────────────── */

@Composable
private fun IosLibraryHeader(
    haze: HazeState,
    tokens: IosLibTokens,
    isLight: Boolean,
    editing: Boolean,
    compactAlpha: Float,
    onToggleTheme: () -> Unit,
    onToggleEdit: () -> Unit
) {
    Box(Modifier.fillMaxWidth()) {
    XvoxTopBand(
        haze = haze,
        tint = tokens.bg,
        shown = { compactAlpha },
        modifier = Modifier.matchParentSize()
    )
    Box(
        Modifier
            .fillMaxWidth()
            .padding(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 11.dp,
                bottom = 10.dp
            )
            .padding(horizontal = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            // The title sits on the left, on the same line as the floating profile button, and
            // stays put instead of fading in with the scroll.
            Text(
                "Library",
                color = tokens.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                maxLines = 1
            )
            Spacer(Modifier.weight(1f))

            Text(
                if (editing) "Done" else "Edit",
                color = tokens.accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onToggleEdit() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            // Room for the floating profile button.
            Spacer(Modifier.width(52.dp))
        }

    }
    }
}

@Composable
private fun IosThemeGlyph(isLight: Boolean, tint: Color, size: androidx.compose.ui.unit.Dp) {
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        if (isLight) {
            drawCircle(tint, radius = r * 0.52f, center = c)
            for (i in 0 until 8) {
                val a = (Math.PI / 4.0 * i).toFloat()
                val from = Offset(c.x + kotlin.math.cos(a) * r * 0.76f, c.y + kotlin.math.sin(a) * r * 0.76f)
                val to = Offset(c.x + kotlin.math.cos(a) * r, c.y + kotlin.math.sin(a) * r)
                drawLine(tint, from, to, strokeWidth = r * 0.18f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        } else {
            val disc = Path().apply { addOval(Rect(center = c, radius = r * 0.92f)) }
            val cut = Path().apply {
                addOval(Rect(center = Offset(c.x + r * 0.52f, c.y - r * 0.42f), radius = r * 0.86f))
            }
            val crescent = Path()
            crescent.op(disc, cut, PathOperation.Difference)
            drawPath(crescent, tint)
        }
    }
}

/* ───────────────────────── sections ───────────────────────── */

@Composable
private fun IosLibSectionTitle(text: String, tokens: IosLibTokens) {
    Text(
        text,
        color = tokens.text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
    )
}

@Composable
private fun IosLibEmptyRow(text: String, tokens: IosLibTokens) {
    Text(
        text,
        color = tokens.tertiary,
        fontSize = 13.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)
    )
}

@Composable
private fun IosRecentPlaylistCard(
    playlist: XvoxPlaylist,
    data: XvoxLibraryData,
    tokens: IosLibTokens,
    wide: Boolean,
    liked: Boolean,
    onOpen: () -> Unit,
    onToggleLike: () -> Unit
) {
    val songs = data.songsOf(playlist)
    val (c1, c2) = remember(playlist.id, playlist.name) { xvoxCoverGradient(playlist.id + playlist.name) }
    Box(
        Modifier
            .width(if (wide) 235.dp else 215.dp)
            .height(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(c1, c2)))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onOpen() }
    ) {
        XvoxSongArtwork(
            artwork = songs.firstOrNull()?.artworkUri,
            fallbackSeed = playlist.id.hashCode(),
            requestSize = 384,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = .18f }
        )
        // Badge pill + heart.
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${songs.size} ${if (songs.size == 1) "Song" else "Songs"}",
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.32f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onToggleLike() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(if (liked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline),
                    contentDescription = "Like",
                    tint = if (liked) Color.White else Color.White.copy(alpha = .8f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(
                playlist.name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Playlist · ${songs.size} songs",
                color = Color.White.copy(alpha = 0.74f),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IosGridPlaylistCard(
    playlist: XvoxPlaylist,
    data: XvoxLibraryData,
    tokens: IosLibTokens,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit
) {
    val songs = data.songsOf(playlist)
    val (c1, c2) = remember(playlist.id, playlist.name) { xvoxCoverGradient(playlist.name + playlist.id) }
    Column(
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) { onOpen() }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(156.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(c1, c2)))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
        ) {
            XvoxSongArtwork(
                artwork = songs.firstOrNull()?.artworkUri,
                fallbackSeed = playlist.id.hashCode(),
                requestSize = 384,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = .18f }
            )
            Text(
                "${songs.size}",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.32f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            playlist.name,
            color = tokens.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "${songs.size} ${if (songs.size == 1) "Song" else "Songs"}",
            color = tokens.secondary,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun IosLikedPlaylistRow(
    playlist: XvoxPlaylist,
    count: Int,
    tokens: IosLibTokens,
    onOpen: () -> Unit
) {
    val (c1, c2) = remember(playlist.id) { xvoxCoverGradient(playlist.name + "row") }
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onOpen() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Brush.linearGradient(listOf(c1, c2)))
        )
        Spacer(Modifier.width(12.dp))
        Text(
            playlist.name,
            color = tokens.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            "$count",
            color = tokens.tertiary,
            fontSize = 12.sp
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            painter = painterResource(R.drawable.ic_xvox_caret_right),
            contentDescription = null,
            tint = tokens.tertiary,
            modifier = Modifier.size(13.dp)
        )
    }
}

/* ───────────────────────── playlist page ───────────────────────── */

@Composable
private fun IosPlaylistPage(
    playlist: XvoxPlaylist,
    songs: List<Song>,
    data: XvoxLibraryData,
    tokens: IosLibTokens,
    onBack: () -> Unit,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onSongOptions: (Song) -> Unit,
    onToggleLikedPlaylist: (String) -> Unit,
    onBanner: (String) -> Unit
) {
    val (c1, c2) = remember(playlist.id) { xvoxCoverGradient(playlist.name + playlist.id) }
    val listState = rememberLazyListState()

    Box(Modifier.fillMaxSize().background(tokens.bg)) {
        // Colour wash from the playlist cover, fading into the page.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to c1.copy(alpha = 0.25f),
                        .38f to c2.copy(alpha = 0.10f),
                        1f to tokens.bg
                    )
                )
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
                bottom = LocalXvoxBottomInset.current + 28.dp
            )
        ) {
            item(key = "back") {
                Row(
                    Modifier
                        .padding(start = 16.dp)
                        .clip(CircleShape)
                        .background(tokens.chip)
                        .border(1.dp, tokens.stroke, CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onBack() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_xvox_arrow_left),
                        contentDescription = "Back",
                        tint = tokens.text,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Liked", color = tokens.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            item(key = "head") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Brush.linearGradient(listOf(c1, c2))),
                        contentAlignment = Alignment.Center
                    ) {
                        XvoxSongArtwork(
                            artwork = songs.firstOrNull()?.artworkUri,
                            fallbackSeed = playlist.id.hashCode(),
                            requestSize = 256,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "PLAYLIST · ${songs.size} SONGS",
                            color = tokens.tertiary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            playlist.name,
                            color = tokens.text,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Your own playlist · device audio",
                            color = tokens.secondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item(key = "actions") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(tokens.accent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val first = songs.firstOrNull()
                                if (first != null) {
                                    onPlay(songs, first)
                                    onBanner("Playing ${playlist.name}")
                                } else {
                                    onBanner("Playlist is empty")
                                }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_play),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("Play", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(tokens.chip)
                            .border(1.dp, tokens.stroke, RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val shuffled = songs.shuffled()
                                val first = shuffled.firstOrNull()
                                if (first != null) {
                                    onPlay(shuffled, first)
                                    onBanner("Shuffling ${playlist.name}")
                                } else {
                                    onBanner("Playlist is empty")
                                }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_shuffle),
                            contentDescription = null,
                            tint = tokens.text,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("Shuffle", color = tokens.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item(key = "songs_head") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Songs",
                        color = tokens.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        painter = painterResource(
                            if (playlist.id in data.likedPlaylistIds) R.drawable.ic_xvox_heart
                            else R.drawable.ic_xvox_heart_outline
                        ),
                        contentDescription = "Like playlist",
                        tint = tokens.accent,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onToggleLikedPlaylist(playlist.id)
                                onBanner(
                                    if (playlist.id in data.likedPlaylistIds) "Removed like" else "Liked ${playlist.name}"
                                )
                            }
                    )
                }
            }

            itemsIndexedSongs(
                songs = songs,
                data = data,
                tokens = tokens,
                onPlay = onPlay,
                onTogglePlay = onTogglePlay,
                onToggleLike = onToggleLike,
                onSongOptions = onSongOptions,
                queue = songs
            )
        }
    }
}

/** Numbered rows: index tile, title/artist, duration and a heart. */
private fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexedSongs(
    songs: List<Song>,
    data: XvoxLibraryData,
    tokens: IosLibTokens,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onSongOptions: (Song) -> Unit,
    queue: List<Song>
) {
    items(songs, key = { "psong_${it.id}" }) { song ->
        val current = song.id == data.currentSongId
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(56.dp)
                .clickable(
                    interactionSource = MutableInteractionSource(),
                    indication = null
                ) {
                    if (current) onTogglePlay() else onPlay(queue, song)
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (current) tokens.accent else tokens.chip),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${songs.indexOf(song) + 1}",
                    color = if (current) Color.White else tokens.secondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = if (current) tokens.accent else tokens.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    song.artist,
                    color = tokens.secondary,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                xvoxDurationText(song.duration),
                color = tokens.tertiary,
                fontSize = 12.sp
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                painter = painterResource(
                    if (song.id in data.likedSongIds) R.drawable.ic_xvox_heart
                    else R.drawable.ic_xvox_heart_outline
                ),
                contentDescription = "Like song",
                tint = if (song.id in data.likedSongIds) tokens.accent else tokens.tertiary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(
                        interactionSource = MutableInteractionSource(),
                        indication = null
                    ) { onToggleLike(song) }
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                painter = painterResource(R.drawable.ic_xvox_more),
                contentDescription = "Options",
                tint = tokens.tertiary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable(
                        interactionSource = MutableInteractionSource(),
                        indication = null
                    ) { onSongOptions(song) }
            )
        }
    }
}

/* ───────────────────────── preview sheet ───────────────────────── */

@Composable
private fun IosPlaylistSheet(
    playlist: XvoxPlaylist,
    songs: List<Song>,
    tokens: IosLibTokens,
    onClose: () -> Unit,
    onOpenPage: () -> Unit,
    onPlay: (List<Song>, Song) -> Unit
) {
    val (c1, c2) = remember(playlist.id) { xvoxCoverGradient(playlist.name + "sheet") }
    val highlight = remember(songs, playlist.id) {
        if (songs.isEmpty()) null else songs[(playlist.name.hashCode() and 0x7FFFFFFF) % songs.size]
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(tokens.card)
            .border(1.dp, tokens.stroke, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .padding(bottom = LocalXvoxBottomInset.current + 16.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(tokens.tertiary)
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(c1, c2)))
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "PLAYLIST · ${songs.size} SONGS",
                    color = tokens.tertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    playlist.name,
                    color = tokens.text,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(tokens.chip)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_xvox_close),
                    contentDescription = "Close",
                    tint = tokens.text,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        if (highlight != null) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(tokens.accent.copy(alpha = 0.16f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onPlay(songs, highlight) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_xvox_sparkle),
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    "Random Song Highlight · ${highlight.title}",
                    color = tokens.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth()) {
            songs.take(6).forEachIndexed { index, song ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onPlay(songs, song) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        song.title,
                        color = tokens.text,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        xvoxDurationText(song.duration),
                        color = tokens.tertiary,
                        fontSize = 12.sp
                    )
                }
                if (index != songs.take(6).lastIndex) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.chip)
                .border(1.dp, tokens.stroke, RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onOpenPage() },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Open playlist", color = tokens.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/* ───────────────────────── banner ───────────────────────── */

@Composable
private fun IosStatusBanner(text: String, tokens: IosLibTokens, modifier: Modifier = Modifier) {
    Text(
        text,
        color = tokens.text,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(CircleShape)
            .background(tokens.card)
            .border(1.dp, tokens.stroke, CircleShape)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    )
}

/* ───────────────────────── Recent / Liked / Playlists pages ───────────────────────── */

@Composable
private fun IosLibBackChip(label: String, tokens: IosLibTokens, onBack: () -> Unit) {
    Row(
        Modifier
            .padding(start = 16.dp)
            .clip(CircleShape)
            .background(tokens.chip)
            .border(1.dp, tokens.stroke, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onBack() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_xvox_arrow_left),
            contentDescription = "Back",
            tint = tokens.text,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, color = tokens.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A plain song list page (Recent Played, Liked) with Play / Shuffle. */
@Composable
private fun IosSongsPage(
    title: String,
    songs: List<Song>,
    data: XvoxLibraryData,
    tokens: IosLibTokens,
    onBack: () -> Unit,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onSongOptions: (Song) -> Unit
) {
    Box(Modifier.fillMaxSize().background(tokens.bg).clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null
    ) { }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
                bottom = LocalXvoxBottomInset.current + 28.dp
            )
        ) {
            item(key = "back") { IosLibBackChip("Library", tokens, onBack) }
            item(key = "head") {
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp)) {
                    Text(
                        title,
                        color = tokens.text,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.9).sp
                    )
                    Text(
                        "${songs.size} songs",
                        color = tokens.tertiary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            item(key = "actions") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(tokens.accent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { songs.firstOrNull()?.let { onPlay(songs, it) } },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_play),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("Play", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(tokens.chip)
                            .border(1.dp, tokens.stroke, RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val shuffled = songs.shuffled()
                                shuffled.firstOrNull()?.let { onPlay(shuffled, it) }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_shuffle),
                            contentDescription = null,
                            tint = tokens.text,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("Shuffle", color = tokens.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item(key = "gap") { Spacer(Modifier.height(18.dp)) }
            if (songs.isEmpty()) item(key = "empty") { IosLibEmptyRow("Nothing here yet.", tokens) }
            itemsIndexedSongs(
                songs = songs,
                data = data,
                tokens = tokens,
                onPlay = onPlay,
                onTogglePlay = onTogglePlay,
                onToggleLike = onToggleLike,
                onSongOptions = onSongOptions,
                queue = songs
            )
        }
    }
}

/** Every playlist in one list; a tap opens that playlist's own page. */
@Composable
private fun IosPlaylistsPage(
    playlists: List<XvoxPlaylist>,
    data: XvoxLibraryData,
    tokens: IosLibTokens,
    onBack: () -> Unit,
    onOpen: (XvoxPlaylist) -> Unit
) {
    Box(Modifier.fillMaxSize().background(tokens.bg).clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null
    ) { }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
                bottom = LocalXvoxBottomInset.current + 28.dp
            )
        ) {
            item(key = "back") { IosLibBackChip("Library", tokens, onBack) }
            item(key = "head") {
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp)) {
                    Text(
                        "Playlists",
                        color = tokens.text,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.9).sp
                    )
                    Text(
                        "${playlists.size} playlists",
                        color = tokens.tertiary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            if (playlists.isEmpty()) item(key = "empty") { IosLibEmptyRow("No playlists yet.", tokens) }
            items(playlists, key = { "pl_${it.id}" }) { playlist ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    IosLikedPlaylistRow(
                        playlist = playlist,
                        count = data.songsOf(playlist).size,
                        tokens = tokens,
                        onOpen = { onOpen(playlist) }
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
                }
            }
        }
    }
}
