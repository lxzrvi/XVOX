package com.xvox.music.features.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.zIndex
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.xvox.music.core.design.kit.XvoxAzRail
import com.xvox.music.core.design.kit.XvoxTopBand
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.core.ui.navigation.LocalXvoxBottomInset
import com.xvox.music.data.preferences.XvoxPlaylist
import com.xvox.music.features.home.XvoxSongArtwork
import kotlin.math.roundToInt

/*
 * Prototype 3 — Material 3 Expressive Library.
 *
 * A tonal page: the brand mark with "Library" and a "+ New" filled button, an uncropped four-tab
 * bar whose pill follows the pointer and snaps to the nearest tab, a Recent row of expressive
 * shape tiles, the Liked Songs banner above equal-sized tinted playlist cards, flat cardless song
 * rows, and two bottom sheets (playlist detail, new playlist with a shape picker).
 */

/** Mixes two colours without pulling in a second `lerp` import name. */
private fun m3Mix(a: Color, b: Color, f: Float): Color = androidx.compose.ui.graphics.lerp(a, b, f)

/**
 * Material tones, built from the theme accent instead of a fixed seed purple: every container is
 * the surface with the accent mixed in, so a red, blue or green app reads as that colour while the
 * page stays a tonal surface rather than a flat painted background.
 */
private class M3LibTokens(val isLight: Boolean, private val accent: Color) {
    private val base = if (isLight) Color(0xFFFEF9FA) else Color(0xFF141216)
    val surface = m3Mix(base, accent, if (isLight) .04f else .07f)
    val surfaceLow = if (isLight) m3Mix(surface, accent, .07f) else m3Mix(surface, Color.White, .05f)
    val surfaceContainer = if (isLight) m3Mix(surface, accent, .10f) else m3Mix(surface, Color.White, .08f)
    val surfaceHigh = if (isLight) m3Mix(surface, accent, .14f) else m3Mix(surface, Color.White, .11f)
    val surfaceHighest = if (isLight) m3Mix(surface, accent, .19f) else m3Mix(surface, Color.White, .15f)
    val onSurface = if (isLight) m3Mix(Color(0xFF16131A), accent, .10f) else m3Mix(Color(0xFFEDE7EA), accent, .14f)
    val onSurfaceVariant = if (isLight) m3Mix(Color(0xFF4A4550), accent, .14f) else m3Mix(Color(0xFFC9C2C6), accent, .16f)
    val primary = if (isLight) m3Mix(accent, Color.Black, .16f) else m3Mix(accent, Color.White, .24f)
    val onPrimary = if (primary.luminance() > .55f) Color(0xFF17121A) else Color.White
    val primaryContainer = if (isLight) m3Mix(surface, accent, .21f) else m3Mix(surface, accent, .32f)
    val onPrimaryContainer = if (isLight) m3Mix(accent, Color.Black, .44f) else m3Mix(accent, Color.White, .74f)
    val secondaryContainer = if (isLight) m3Mix(surface, accent, .13f) else m3Mix(surface, accent, .23f)
    val onSecondaryContainer = if (isLight) m3Mix(accent, Color.Black, .38f) else m3Mix(accent, Color.White, .70f)
    val tertiaryContainer = if (isLight) m3Mix(surface, m3Mix(accent, Color.White, .38f), .24f)
    else m3Mix(surface, m3Mix(accent, Color.Black, .40f), .34f)
    val onTertiaryContainer = onPrimaryContainer
    val outline = if (isLight) m3Mix(Color(0xFF7C757B), accent, .12f) else m3Mix(Color(0xFF948D93), accent, .14f)
    val outlineVariant = if (isLight) m3Mix(surface, accent, .17f) else m3Mix(surface, Color.White, .17f)
    val like = Color(0xFFB3261E)
    val likeContainer = if (isLight) m3Mix(surface, Color(0xFFB3261E), .16f) else m3Mix(surface, Color(0xFFB3261E), .42f)
}

private val M3TabLabels = listOf("All", "Recent", "Liked", "Playlists")

private class M3RecentItem(
    val kind: String,
    val id: String,
    val title: String,
    val sub: String,
    val icon: Int,
    val shapeIndex: Int,
    val container: Int,
    val artwork: Any?,
    val seed: Int
)

/** Expressive M3 corner treatments: squircle, clover, pill, asymmetric. */
private fun expressiveShape(index: Int) = when (index % 4) {
    0 -> RoundedCornerShape(28.dp)
    1 -> RoundedCornerShape(44.dp, 56.dp, 48.dp, 52.dp)
    2 -> RoundedCornerShape(999.dp)
    else -> RoundedCornerShape(20.dp, 34.dp, 20.dp, 34.dp)
}

@Composable
fun XvoxMaterialLibrary(
    data: XvoxLibraryData,
    isLight: Boolean,
    /** The theme accent: every tonal colour on this page is mixed from it. */
    accent: Color,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onSongOptions: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onToggleLikedPlaylist: (String) -> Unit,
    onCreatePlaylist: (String, Set<Long>) -> Unit,
    onAddToPlaylist: (String, Song) -> Unit = { _, _ -> },
    onActiveListState: (LazyListState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val t = remember(isLight, accent) { M3LibTokens(isLight, accent) }
    val haze = remember { HazeState() }
    val list = rememberLazyListState()
    val latestActive by rememberUpdatedState(onActiveListState)
    SideEffect { latestActive(list) }

    var tab by remember { mutableIntStateOf(0) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var detailSheet by remember { mutableStateOf<Pair<String, String>?>(null) } // kind to id
    var createSheet by remember { mutableStateOf(false) }

    LaunchedEffect(status) {
        if (status != null) {
            kotlinx.coroutines.delay(2200)
            status = null
        }
    }

    val playlists = remember(data.playlists, data.likedPlaylistIds, tab) {
        if (tab == 2) data.likedPlaylists else data.playlists
    }
    val recentArtists = remember(data.songs) {
        data.songs.groupBy { it.artist }.entries
            .sortedByDescending { it.value.size }
            .take(4)
            .map { it.key to it.value }
    }
    val recentItems = remember(data.recent, playlists, recentArtists) {
        val out = mutableListOf<M3RecentItem>()
        playlists.take(3).forEachIndexed { i, pl ->
            out += M3RecentItem(
                kind = "playlist", id = pl.id, title = pl.name,
                sub = "${pl.songIds.size} tracks", icon = R.drawable.ic_xvox_playlist,
                shapeIndex = i, container = i % 3,
                artwork = songListByIdOrFirst(data.songs, pl.id).firstOrNull()?.artworkUri,
                seed = pl.name.hashCode()
            )
        }
        recentArtists.forEachIndexed { i, entry ->
            out += M3RecentItem(
                kind = "artist", id = entry.first, title = entry.first,
                sub = "${entry.second.size} tracks", icon = R.drawable.ic_xvox_artist,
                shapeIndex = i + 1, container = (i + 2) % 3,
                artwork = entry.second.firstOrNull()?.artworkUri,
                seed = entry.first.hashCode()
            )
        }
        data.recent.take(3).forEachIndexed { i, song ->
            out += M3RecentItem(
                kind = "song", id = song.id.toString(), title = song.title,
                sub = song.artist, icon = R.drawable.ic_xvox_music_note,
                shapeIndex = i + 2, container = (i + 1) % 3,
                artwork = song.artworkUri,
                seed = song.id.hashCode()
            )
        }
        out
    }

    val songsForTab = remember(data, tab) {
        when (tab) {
            1 -> data.recent
            2 -> data.likedSongs
            else -> data.songs
        }
    }

    BackHandler(enabled = createSheet) { createSheet = false }
    BackHandler(enabled = detailSheet != null) { detailSheet = null }

    Box(modifier.fillMaxSize().background(t.surface)) {
        XvoxTopBand(
            haze = haze,
            tint = t.surface,
            shown = { if (list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 60) 1f else 0f },
            modifier = Modifier.height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp).zIndex(1f),
            label = "Library",
            labelColor = t.onSurface,
            labelTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 11.dp
        )
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().hazeSource(haze),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
                bottom = LocalXvoxBottomInset.current + 28.dp
            )
        ) {
            item(key = "header") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 68.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(18.dp, 24.dp, 16.dp, 24.dp))
                            .background(t.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_music_note),
                            contentDescription = null,
                            tint = t.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Library",
                            color = t.onSurface,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.7).sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${data.playlists.size} playlists · ${data.likedSongs.size} liked · ${data.songs.size} tracks",
                            color = t.onSurfaceVariant,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(
                        Modifier
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(t.primary)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { createSheet = true }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_add),
                            contentDescription = null,
                            tint = t.onPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("New", color = t.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item(key = "tabs") {
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    val tabWidth = (maxWidth - 12.dp) / 4
                    val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }
                    val fraction = dragFraction ?: tab.toFloat()
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(t.surfaceContainer)
                            .border(1.dp, t.outlineVariant, CircleShape)
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    tab = (offset.x / tabWidthPx).toInt().coerceIn(0, 3)
                                    dragFraction = null
                                }
                            }
                            .pointerInput(tabWidthPx) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        dragFraction = (offset.x / tabWidthPx).coerceIn(0f, 3.99f)
                                    },
                                    onDragEnd = {
                                        tab = (dragFraction ?: tab.toFloat()).roundToInt().coerceIn(0, 3)
                                        dragFraction = null
                                    },
                                    onDragCancel = { dragFraction = null },
                                    onHorizontalDrag = { change, amount ->
                                        change.consume()
                                        dragFraction = ((dragFraction ?: tab.toFloat()) + amount / tabWidthPx)
                                            .coerceIn(0f, 3.99f)
                                    }
                                )
                            }
                            .padding(6.dp)
                    ) {
                        Box(Modifier.fillMaxWidth().height(40.dp)) {
                            // Sliding pill: follows the pointer, snaps to the nearest tab.
                            Box(
                                Modifier
                                    .graphicsLayer {
                                        translationX = fraction * tabWidthPx
                                        shape = if (dragFraction != null) {
                                            RoundedCornerShape(22.dp)
                                        } else {
                                            RoundedCornerShape(999.dp)
                                        }
                                        clip = true
                                    }
                                    .width(tabWidth)
                                    .height(40.dp)
                                    .background(t.primaryContainer)
                            )
                            Row(Modifier.fillMaxWidth()) {
                                M3TabLabels.forEachIndexed { index, label ->
                                    val selected = index == tab
                                    Box(
                                        Modifier.weight(1f).height(40.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            label,
                                            color = if (selected) t.onPrimaryContainer else t.onSurfaceVariant,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (tab == 0 || tab == 1) {
                item(key = "recent") {
                    Column(Modifier.fillMaxWidth().padding(bottom = 22.dp)) {
                        M3SectionHeader("Recent", "${recentItems.size} items", t)
                        if (recentItems.isEmpty()) {
                            M3Empty("No recent items yet.", t)
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(recentItems, key = { "${it.kind}_${it.id}" }) { item ->
                                    M3RecentTile(
                                        item = item,
                                        tokens = t,
                                        onOpen = {
                                            when (item.kind) {
                                                "playlist" -> detailSheet = "playlist" to item.id
                                                "artist" -> detailSheet = "artist" to item.id
                                                else -> {
                                                    val song = data.songs.firstOrNull { it.id.toString() == item.id }
                                                    if (song != null) onPlay(data.songs, song)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (tab == 0 || tab == 2 || tab == 3) {
                item(key = "playlists") {
                    Column(Modifier.fillMaxWidth().padding(bottom = 22.dp)) {
                        M3SectionHeader(
                            if (tab == 2) "Liked playlists" else "Playlists",
                            "${playlists.size} ${if (playlists.size == 1) "playlist" else "playlists"}",
                            t
                        )
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            // Liked Songs banner.
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(t.primaryContainer)
                                    .border(1.dp, t.outlineVariant, RoundedCornerShape(24.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { detailSheet = "liked" to "" }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(t.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_xvox_heart),
                                        contentDescription = null,
                                        tint = t.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Liked Songs",
                                        color = t.onPrimaryContainer,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "${data.likedSongs.size} liked songs",
                                        color = t.onPrimaryContainer.copy(alpha = 0.88f),
                                        fontSize = 12.5.sp
                                    )
                                }
                                Icon(
                                    painter = painterResource(R.drawable.ic_xvox_caret_right),
                                    contentDescription = null,
                                    tint = t.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            if (playlists.isEmpty()) {
                                M3Empty("No playlists in this view.", t)
                            } else {
                                playlists.forEachIndexed { index, playlist ->
                                    M3PlaylistCard(
                                        playlist = playlist,
                                        count = data.songsOf(playlist).size,
                                        index = index,
                                        liked = playlist.id in data.likedPlaylistIds,
                                        cover = data.songsOf(playlist).firstOrNull()?.artworkUri,
                                        tokens = t,
                                        onOpen = { detailSheet = "playlist" to playlist.id },
                                        onToggleLike = {
                                            onToggleLikedPlaylist(playlist.id)
                                            status = if (playlist.id in data.likedPlaylistIds) {
                                                "Removed ${playlist.name}"
                                            } else {
                                                "Liked ${playlist.name}"
                                            }
                                        }
                                    )
                                    if (index != playlists.lastIndex) Spacer(Modifier.height(12.dp))
                                }
                            }
                        }
                    }
                }
            }

            item(key = "songs") {
                Column(Modifier.fillMaxWidth()) {
                    M3SectionHeader(
                        when (tab) {
                            1 -> "Recently played songs"
                            2 -> "Liked songs"
                            else -> "All songs"
                        },
                        null,
                        t
                    )
                    if (songsForTab.isEmpty()) {
                        M3Empty("No items available in this view.", t)
                    } else {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            songsForTab.forEachIndexed { index, song ->
                                M3SongRow(
                                    song = song,
                                    index = index,
                                    playing = song.id == data.currentSongId,
                                    isPlaying = data.isPlaying,
                                    liked = song.id in data.likedSongIds,
                                    tokens = t,
                                    onPlay = {
                                        if (song.id == data.currentSongId) onTogglePlay()
                                        else onPlay(songsForTab, song)
                                    },
                                    onLike = { onToggleLike(song) },
                                    onMore = { onSongOptions(song) }
                                )
                            }
                        }
                    }
                }
            }
        }

        status?.let { text ->
            Text(
                text,
                color = t.surface,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = LocalXvoxBottomInset.current + 18.dp)
                    .clip(CircleShape)
                    .background(t.onSurface)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }

        // Playlist / liked / artist detail sheet.
        val detail = detailSheet
        AnimatedVisibility(
            visible = detail != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(140))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x701D1B20))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { detailSheet = null }
            )
        }
        AnimatedVisibility(
            visible = detail != null,
            enter = slideInVertically(tween(300)) { it },
            exit = slideOutVertically(tween(220)) { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val pair = detail
            if (pair != null) {
                val kind = pair.first
                val id = pair.second
                val playlist = data.playlists.firstOrNull { it.id == id }
                val artistEntry = recentArtists.firstOrNull { it.first == id }
                val tracks = when {
                    kind == "liked" -> data.likedSongs
                    kind == "playlist" && playlist != null -> data.songsOf(playlist)
                    kind == "artist" && artistEntry != null -> artistEntry.second
                    else -> songListByIdOrFirst(data.songs, id)
                }
                val title = when {
                    kind == "liked" -> "Liked Songs"
                    kind == "playlist" && playlist != null -> playlist.name
                    kind == "artist" -> id
                    else -> "Playlist"
                }
                val subtitle = when {
                    kind == "playlist" && playlist != null -> "${playlist.songIds.size} tracks"
                    else -> "${tracks.size} tracks"
                }
                M3DetailSheet(
                    kind = kind,
                    title = title,
                    subtitle = subtitle,
                    tracks = tracks,
                    likedSongIds = data.likedSongIds,
                    addable = if (kind == "playlist" && playlist != null) {
                        data.songs.filterNot { it.id in playlist.songIds }
                    } else emptyList(),
                    cover = tracks.firstOrNull()?.artworkUri,
                    tokens = t,
                    onClose = { detailSheet = null },
                    onPlay = onPlay,
                    onTogglePlay = onTogglePlay,
                    onToggleLike = onToggleLike,
                    onAdd = { song ->
                        if (playlist != null) {
                            onAddToPlaylist(playlist.id, song)
                            status = "Added ${song.title} to ${playlist.name}"
                        }
                    }
                )
            }
        }

        // Create playlist sheet.
        AnimatedVisibility(
            visible = createSheet,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(140))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x701D1B20))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { createSheet = false }
            )
        }
        AnimatedVisibility(
            visible = createSheet,
            enter = slideInVertically(tween(300)) { it },
            exit = slideOutVertically(tween(220)) { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            M3CreateSheet(
                tokens = t,
                onClose = { createSheet = false },
                onCreate = { name, note ->
                    onCreatePlaylist(name, emptySet())
                    createSheet = false
                    status = "Created $name"
                }
            )
        }
    }
}

private fun songListByIdOrFirst(songs: List<Song>, id: String): List<Song> {
    val song = songs.firstOrNull { it.id.toString() == id } ?: return emptyList()
    return listOf(song)
}

/* ───────────────────────── pieces ───────────────────────── */

@Composable
private fun M3SectionHeader(title: String, count: String?, t: M3LibTokens) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = t.onSurface,
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp,
            modifier = Modifier.weight(1f)
        )
        if (count != null) {
            Text(
                count,
                color = t.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(t.surfaceContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun M3Empty(text: String, t: M3LibTokens) {
    Text(
        text,
        color = t.onSurfaceVariant,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(t.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 26.dp)
    )
}

@Composable
private fun M3RecentTile(item: M3RecentItem, tokens: M3LibTokens, onOpen: () -> Unit) {
    val bg = when (item.container) {
        0 -> tokens.primaryContainer
        1 -> tokens.tertiaryContainer
        else -> tokens.secondaryContainer
    }
    val fg = when (item.container) {
        0 -> tokens.onPrimaryContainer
        1 -> tokens.onTertiaryContainer
        else -> tokens.onSecondaryContainer
    }
    Column(
        Modifier
            .width(144.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(tokens.surfaceLow)
            .border(1.dp, tokens.outlineVariant, RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onOpen() }
            .padding(10.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(expressiveShape(item.shapeIndex))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            XvoxSongArtwork(
                artwork = item.artwork,
                fallbackSeed = item.seed,
                requestSize = 320,
                modifier = Modifier.fillMaxSize()
            )
            // The tile stays tonal: the accent washes over the cover instead of replacing it.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(bg.copy(alpha = .08f), bg.copy(alpha = .30f), bg.copy(alpha = .52f))
                        )
                    )
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(tokens.surface.copy(alpha = .84f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(item.icon),
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            item.title,
            color = tokens.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(1.dp))
        Text(
            item.sub,
            color = tokens.onSurfaceVariant,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun M3PlaylistCard(
    playlist: XvoxPlaylist,
    count: Int,
    index: Int,
    liked: Boolean,
    /** First track's cover, so the card shows real art over the tonal tint. */
    cover: Any?,
    tokens: M3LibTokens,
    onOpen: () -> Unit,
    onToggleLike: () -> Unit
) {
    val tint = when (index % 3) {
        0 -> tokens.primaryContainer.copy(alpha = if (tokens.isLight) .35f else .22f)
        1 -> tokens.tertiaryContainer.copy(alpha = if (tokens.isLight) .40f else .22f)
        else -> tokens.secondaryContainer.copy(alpha = if (tokens.isLight) .45f else .22f)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(tint)
            .border(1.dp, tokens.outlineVariant, RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onOpen() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(50.dp)
                .clip(expressiveShape(index))
                .background(tokens.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (cover != null) {
                XvoxSongArtwork(
                    artwork = cover,
                    fallbackSeed = playlist.name.hashCode(),
                    requestSize = 160,
                    modifier = Modifier.fillMaxSize()
                )
                Box(Modifier.fillMaxSize().background(tokens.primaryContainer.copy(alpha = .20f)))
            } else {
                Text(
                    m3Monogram(playlist.name),
                    color = tokens.onPrimaryContainer,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                playlist.name,
                color = tokens.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "$count tracks",
                color = tokens.onSurfaceVariant,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (liked) tokens.likeContainer else Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onToggleLike() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(
                    if (liked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline
                ),
                contentDescription = "Like playlist",
                tint = if (liked) tokens.like else tokens.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun M3SongRow(
    song: Song,
    index: Int,
    playing: Boolean,
    isPlaying: Boolean,
    liked: Boolean,
    tokens: M3LibTokens,
    onPlay: () -> Unit,
    onLike: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (playing) tokens.secondaryContainer else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onPlay() }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (playing) tokens.primaryContainer
                else when (index % 3) {
                    0 -> tokens.primaryContainer.copy(alpha = .55f)
                    1 -> tokens.secondaryContainer.copy(alpha = .7f)
                    else -> tokens.tertiaryContainer.copy(alpha = .6f)
                }),
            contentAlignment = Alignment.Center
        ) {
            XvoxSongArtwork(
                song = song,
                requestSize = 144,
                modifier = Modifier.fillMaxSize()
            )
            if (playing) {
                Box(Modifier.fillMaxSize().background(tokens.surface.copy(alpha = .46f)))
                Icon(
                    painter = painterResource(
                        if (isPlaying) R.drawable.ic_xvox_pause else R.drawable.ic_xvox_play
                    ),
                    contentDescription = null,
                    tint = tokens.onSurface,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                color = tokens.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                song.artist,
                color = tokens.onSurfaceVariant,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            xvoxDurationText(song.duration),
            color = tokens.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (liked) tokens.likeContainer else Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onLike() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(
                    if (liked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline
                ),
                contentDescription = "Like song",
                tint = if (liked) tokens.like else tokens.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onMore() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_xvox_more),
                contentDescription = "Options",
                tint = tokens.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/* ───────────────────────── sheets ───────────────────────── */

@Composable
private fun M3DetailSheet(
    kind: String,
    title: String,
    subtitle: String,
    tracks: List<Song>,
    likedSongIds: Set<Long>,
    addable: List<Song>,
    /** Cover shown beside the sheet title (first track of the open list). */
    cover: Any?,
    tokens: M3LibTokens,
    onClose: () -> Unit,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onAdd: (Song) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(tokens.surfaceLow)
            .border(1.dp, tokens.outlineVariant, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = LocalXvoxBottomInset.current + 24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(tokens.outline)
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (cover != null) {
                    XvoxSongArtwork(
                        artwork = cover,
                        fallbackSeed = title.hashCode(),
                        requestSize = 160,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (kind == "liked") {
                    Icon(
                        painter = painterResource(R.drawable.ic_xvox_heart),
                        contentDescription = null,
                        tint = tokens.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        m3Monogram(title),
                        color = tokens.onPrimaryContainer,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = tokens.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = tokens.onSurfaceVariant, fontSize = 13.sp)
            }
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tokens.surfaceHigh)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_xvox_close),
                    contentDescription = "Close",
                    tint = tokens.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        if (tracks.isEmpty()) {
            M3Empty("No tracks in this playlist yet.", tokens)
        } else {
            tracks.forEachIndexed { index, song ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onPlay(tracks, song) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(tokens.surfaceHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        XvoxSongArtwork(
                            song = song,
                            requestSize = 144,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (index == 0) {
                            Box(Modifier.fillMaxSize().background(tokens.surface.copy(alpha = .34f)))
                            Icon(
                                painter = painterResource(R.drawable.ic_xvox_play),
                                contentDescription = null,
                                tint = tokens.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title,
                            color = tokens.onSurface,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${song.artist} · ${xvoxDurationText(song.duration)}",
                            color = tokens.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onToggleLike(song) },
                        contentAlignment = Alignment.Center
                    ) {
                        val liked = song.id in likedSongIds
                        Icon(
                            painter = painterResource(
                                if (liked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline
                            ),
                            contentDescription = "Like",
                            tint = if (liked) tokens.like else tokens.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        if (addable.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Add tracks", color = tokens.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            addable.take(6).forEach { song ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title,
                            color = tokens.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${song.artist} · ${xvoxDurationText(song.duration)}",
                            color = tokens.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "Add",
                        color = tokens.onSecondaryContainer,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.secondaryContainer)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onAdd(song) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun M3CreateSheet(
    tokens: M3LibTokens,
    onClose: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var shape by remember { mutableIntStateOf(0) }
    val shapeNames = listOf("Squircle", "Clover", "Pill", "Asym")

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(tokens.surfaceLow)
            .border(1.dp, tokens.outlineVariant, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = LocalXvoxBottomInset.current + 24.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(tokens.outline)
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "New playlist",
                    color = tokens.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(2.dp))
                Text("Appears in Recent right away", color = tokens.onSurfaceVariant, fontSize = 13.sp)
            }
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tokens.surfaceHigh)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_xvox_close),
                    contentDescription = "Close",
                    tint = tokens.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Playlist title", color = tokens.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            textStyle = TextStyle(color = tokens.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(tokens.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.surfaceContainer)
                .border(1.dp, tokens.outline, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text("Subtitle or mood", color = tokens.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = note,
            onValueChange = { note = it },
            singleLine = true,
            textStyle = TextStyle(color = tokens.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(tokens.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.surfaceContainer)
                .border(1.dp, tokens.outline, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        )

        Spacer(Modifier.height(14.dp))
        Text("Expressive shape", color = tokens.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            shapeNames.forEachIndexed { index, label ->
                val selected = index == shape
                Box(
                    Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(if (selected) tokens.primaryContainer else tokens.surfaceContainer)
                        .border(
                            1.dp,
                            if (selected) tokens.primary else tokens.outlineVariant,
                            CircleShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { shape = index },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (selected) tokens.onPrimaryContainer else tokens.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                "Cancel",
                color = tokens.onSecondaryContainer,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tokens.secondaryContainer)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onClose() }
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "Create",
                color = if (name.isBlank()) tokens.onSurfaceVariant else tokens.onPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (name.isBlank()) tokens.surfaceHighest else tokens.primary)
                    .clickable(
                        enabled = name.isNotBlank(),
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onCreate(name.trim(), note.trim()) }
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    }
}

private fun m3Monogram(title: String): String {
    val parts = title.trim().split(" ").filter { it.isNotBlank() }
    val letters = parts.take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
    return letters.ifBlank { "M3" }
}
