package com.xvox.music.features.home

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.zIndex
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.xvox.music.core.design.kit.XvoxAzRail
import com.xvox.music.core.design.kit.XvoxTopBand
import androidx.compose.runtime.collectAsState
import com.xvox.music.data.preferences.UserPreferencesRepository
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.core.ui.navigation.LocalXvoxBottomInset
import com.xvox.music.core.ui.overlay.LocalXvoxOverlayController
import com.xvox.music.player.playback.MainPlayerViewModel

/*
 * iOS home, built to the prototype: a black page, the XVOX mark scrolling away with the content,
 * "Top Picks for You" as 268 x 355 cover cards with a soft bottom plate, "Recent Played" as 130 dp
 * squares, and All Songs as inset iOS rows with hairlines. Light hairline scrim appears only once
 * the page has actually scrolled.
 */

private val IosBg: Color
    @Composable get() = if (com.xvox.music.core.design.theme.XvoxTheme.colors.isLight) Color(0xFFF6F6F8) else Color(0xFF030303)
private val IosInk: Color
    @Composable get() = if (com.xvox.music.core.design.theme.XvoxTheme.colors.isLight) Color(0xFF111114) else Color.White
private val IosCardBg = Color(0xFF181615)
private val IosWell: Color
    @Composable get() = if (com.xvox.music.core.design.theme.XvoxTheme.colors.isLight) Color(0xFFE5E5EA) else Color(0xFF1C1C1E)
private val IosSecondary = Color(0xFF8E8E93)
private val IosHairline: Color
    @Composable get() = if (com.xvox.music.core.design.theme.XvoxTheme.colors.isLight) Color(0x1F000000) else Color(0x1FFFFFFF)
private val IosStroke = Color(0x29FFFFFF)
private val IosGlyph = Color(0xFFD1D1D6)

private fun iosIcon(name: String, d: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(PathParser().parsePathString(d).toNodes(), fill = SolidColor(Color.Black))
        .build()

private val IOS_MORE = iosIcon("more", "M12 4a2 2 0 1 0 0 4 2 2 0 0 0 0-4zm0 6a2 2 0 1 0 0 4 2 2 0 0 0 0-4zm0 6a2 2 0 1 0 0 4 2 2 0 0 0 0-4z")
private val IOS_BACK = iosIcon("back", "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z")

/** Opens the app's own (non-Material) song menu for the iOS home. */
@Composable
fun rememberIosSongOptions(
    playerViewModel: MainPlayerViewModel,
    viewModel: HomeViewModel
): (Song) -> Unit {
    val overlays = LocalXvoxOverlayController.current
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<Song?>(null) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val gone = pendingDelete
        if (result.resultCode == Activity.RESULT_OK && gone != null) {
            playerViewModel.removeFromQueue(gone.id)
            viewModel.refresh()
            overlays.showP("Deleted from device")
        }
        pendingDelete = null
    }
    return { song ->
        val library = viewModel.state.value
        showSongOptionsOverlay(
            overlays = overlays,
            context = context,
            song = song,
            isLiked = song.id in library.likedSongIds,
            viewModel = viewModel,
            playerViewModel = playerViewModel,
            ios = true,
            playlists = library.playlists,
            songs = library.songs,
            deleteLauncher = deleteLauncher,
            onPendingDelete = { pendingDelete = it }
        )
    }
}

/* ───────────────────────── brand mark ───────────────────────── */

/** The prototype's mark, drawn from its own polygon coordinates (viewBox 100 x 84). */
@Composable
@Suppress("unused")
private fun IosBrandMark(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier) {
        val scale = minOf(size.width / 100f, size.height / 84f)
        val dx = (size.width - 100f * scale) / 2f
        val dy = (size.height - 84f * scale) / 2f
        fun p(x: Float, y: Float) = Offset(dx + x * scale, dy + y * scale)

        fun poly(vararg pts: Float) {
            val path = Path()
            for (i in pts.indices step 2) {
                val o = p(pts[i], pts[i + 1])
                if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            }
            path.close()
            drawPath(path, tint)
        }

        poly(8f, 24f, 22f, 42f, 8f, 60f)
        poly(56f, 14f, 78f, 14f, 67f, 32f)
        poly(56f, 70f, 78f, 70f, 67f, 52f)
        poly(75f, 42f, 91f, 24f, 91f, 60f)

        val ribbon = Path().apply {
            val a = p(24f, 14f); moveTo(a.x, a.y)
            val b = p(46f, 14f); lineTo(b.x, b.y)
            val c = p(64f, 42f); lineTo(c.x, c.y)
            val d = p(46f, 70f); lineTo(d.x, d.y)
            val e = p(24f, 70f); lineTo(e.x, e.y)
            val f = p(42f, 42f); lineTo(f.x, f.y)
            close()
        }
        drawPath(ribbon, tint, style = Stroke(width = 5.5f * scale, join = StrokeJoin.Round))
    }
}

/* ───────────────────────── screen ───────────────────────── */

@Composable
fun XvoxIosHome(
    songs: List<Song>,
    recent: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onSongOptions: (Song) -> Unit,
    /** False while another tab is up: the surface is composed but takes no Back. */
    active: Boolean = true,
    /** Bumped when the Home tab is tapped again: the opened page closes. */
    resetKey: Int = 0,
    modifier: Modifier = Modifier
) {
    val list = rememberLazyListState()
    var showAll by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showAll && active) { showAll = false }
    androidx.compose.runtime.LaunchedEffect(active) { if (!active) showAll = false }
    androidx.compose.runtime.LaunchedEffect(resetKey) { if (resetKey > 0) showAll = false }

    val scrolled by remember {
        derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 10 }
    }
    val scrim = animateFloatAsState(if (scrolled) 1f else 0f, tween(220), label = "iosScrim").value
    val haze = remember { HazeState() }

    // A new shuffle every time the page is opened: the picks are not the same six every launch.
    val pickSeed = remember { kotlin.random.Random.nextInt() }
    val picks = remember(songs, pickSeed) { iosPicks(songs, 6, pickSeed) }
    val recentList = remember(recent, picks) { if (recent.isNotEmpty()) recent.take(8) else picks }
    val queue = remember(songs) { songs }

    fun tap(song: Song) {
        if (song.id == currentSongId) onTogglePlay() else onPlay(queue, song)
    }

    Box(modifier.fillMaxSize().background(IosBg)) {
        LazyColumn(
            Modifier.fillMaxSize().hazeSource(haze),
            state = list,
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                bottom = LocalXvoxBottomInset.current + 24.dp
            )
        ) {
            item {
                val context = LocalContext.current
                val prefs = remember(context) { UserPreferencesRepository(context.applicationContext) }
                val saved by prefs.preferences.collectAsState(initial = null)
                IosTopBar(saved?.username.orEmpty().trim())
            }
            item {
                IosSection(
                    title = "Top Picks for You",
                    seeAll = null,
                    first = true,
                    large = true,
                    subLines = listOf("Picked from your own files", "Refreshed as you listen")
                ) {
                    if (picks.isEmpty()) {
                        IosEmpty("Add some music and your picks appear here.")
                    } else {
                        LazyRow(
                            Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(start = 10.dp, end = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(picks, key = { "pick${it.id}" }) { song ->
                                IosTopPickCard(
                                    song = song,
                                    onOpen = { tap(song) },
                                    onOptions = { onSongOptions(song) }
                                )
                            }
                        }
                    }
                }
            }
            item {
                IosSection(title = "Recent Played", seeAll = null) {
                    if (recentList.isEmpty()) {
                        IosEmpty("Nothing played yet.")
                    } else {
                        LazyRow(
                            Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(start = 10.dp, end = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(recentList, key = { "rec${it.id}" }) { song ->
                                IosRecentCard(song = song, onOpen = { tap(song) }, onOptions = { onSongOptions(song) })
                            }
                        }
                    }
                }
            }
            item {
                IosSection(title = "All Songs", seeAll = "See All", onSeeAll = { showAll = true }) {
                    val rows = remember(songs) { songs.take(8) }
                    if (rows.isEmpty()) {
                        IosEmpty("No songs on this device yet.")
                    } else {
                        Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp)) {
                            rows.forEachIndexed { i, song ->
                                IosSongRow(
                                    song = song,
                                    current = song.id == currentSongId,
                                    playing = isPlaying,
                                    last = i == rows.lastIndex,
                                    onClick = { tap(song) },
                                    onMore = { onSongOptions(song) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live-blurred top that fades out downwards; the label arrives with the scroll.
        XvoxTopBand(
            haze = haze,
            tint = IosBg,
            shown = { scrim },
            modifier = Modifier.height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp).zIndex(1f)
        )

        AnimatedVisibility(
            visible = showAll,
            enter = slideInVertically(tween(420, easing = CubicBezierEasing(.2f, 0f, 0f, 1f))) { it },
            exit = slideOutVertically(tween(280, easing = CubicBezierEasing(.2f, 0f, 0f, 1f))) { it }
        ) {
            IosAllSongsPage(
                songs = songs,
                currentSongId = currentSongId,
                playing = isPlaying,
                onTap = { song -> if (song.id == currentSongId) onTogglePlay() else onPlay(queue, song) },
                onMore = onSongOptions,
                onPlayAll = { song, shuffle -> onPlay(if (shuffle) queue.shuffled() else queue, song) },
                onBack = { showAll = false }
            )
        }
    }
}

/** Stable pseudo-random picks for one opening of the page (the seed is drawn per open). */
private fun iosPicks(songs: List<Song>, count: Int, seed: Int): List<Song> =
    songs.sortedBy { ((it.id * 2654435761L) + seed) % 1_000_003L }.take(count)

/* ───────────────────────── header ───────────────────────── */

@Composable
private fun IosTopBar(name: String) {
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, top = 11.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.xvox.music.R.drawable.xvox),
            contentDescription = "XVOX",
            // The mark follows the ink colour, so it is pure black on the light page and white on
            // the dark one instead of staying white on white.
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(IosInk),
            modifier = Modifier.size(58.dp)
        )
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            if (name.isBlank()) {
                Text(
                    "Hello", color = IosInk, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-.3).sp, maxLines = 1
                )
            } else {
                Text("Hello,", color = IosSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(
                    name, color = IosInk, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        // The Stage floats its profile button in this corner.
        Spacer(Modifier.size(44.dp))
    }
}

/* ───────────────────────── sections ───────────────────────── */

@Composable
private fun IosSection(
    title: String,
    seeAll: String?,
    onSeeAll: (() -> Unit)? = null,
    first: Boolean = false,
    /** Optional smaller lines under the heading, already resolved for the section. */
    subLines: List<String> = emptyList(),
    /** Bigger heading, used by the lead section. */
    large: Boolean = false,
    content: @Composable () -> Unit
) {
    val accent = com.xvox.music.core.design.theme.XvoxTheme.colors.primaryAccent
    Column(Modifier.fillMaxWidth().padding(top = if (first) 6.dp else 20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title, color = IosInk, fontSize = if (large) 23.sp else 18.5.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = (-.4).sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                subLines.forEach { line ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        line, color = IosSecondary, fontSize = 11.5.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (seeAll != null) {
                Text(
                    seeAll, color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSeeAll?.invoke() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
        content()
    }
}

@Composable
private fun IosEmpty(text: String) {
    Text(
        text, color = IosSecondary, fontSize = 13.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp)
    )
}

/* ───────────────────────── cards ───────────────────────── */

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IosTopPickCard(song: Song, onOpen: () -> Unit, onOptions: () -> Unit) {
    Box(
        Modifier
            .width(268.dp)
            .height(355.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(IosCardBg)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onLongClick = onOptions,
                onClick = onOpen
            )
    ) {
        XvoxSongArtwork(
            artwork = song.artworkUri,
            requestSize = 800,
            modifier = Modifier.fillMaxSize()
        )
        // The plate behind the label is blurred and fades out upwards, so the cover melts into
        // the text instead of ending on a hard line.
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(150.dp)
                .blur(16.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x00201818),
                        .50f to Color(0xC44A3532),
                        1f to Color(0xF0221A19)
                    )
                )
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
        ) {
            Text(
                "From ${song.artist}", color = Color.White.copy(alpha = .72f), fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(
                song.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(
                iosMeta(song), color = Color.White.copy(alpha = .68f), fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IosRecentCard(song: Song, onOpen: () -> Unit, onOptions: () -> Unit) {
    Column(Modifier.width(130.dp)) {
        Box(
            Modifier
                .size(130.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(IosWell)
                .combinedClickableLong(onLong = onOptions, onClick = onOpen)
        ) {
            XvoxSongArtwork(artwork = song.artworkUri, requestSize = 400, modifier = Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(3.dp))
        Text(
            song.title, color = IosInk, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            song.artist, color = IosSecondary, fontSize = 11.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

private fun iosMeta(song: Song): String {
    val s = (song.duration / 1000).coerceAtLeast(0)
    val dur = "%d:%02d".format(s / 60, s % 60)
    val album = song.folderName.trim()
    return if (album.isEmpty()) "Song • $dur" else "$album • $dur"
}

/* ───────────────────────── rows ───────────────────────── */

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IosSongRow(
    song: Song,
    current: Boolean,
    playing: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onLongClick = onMore,
                onClick = onClick
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(7.dp)).background(IosWell)
        ) {
            XvoxSongArtwork(artwork = song.artworkUri, requestSize = 200, modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 6.dp)) {
                    Text(
                        song.title,
                        color = if (current) com.xvox.music.core.design.theme.XvoxTheme.colors.primaryAccent else IosInk,
                        fontSize = 14.5.sp, fontWeight = FontWeight.Medium, letterSpacing = (-.2).sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        song.artist, color = IosSecondary, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onMore
                        ),
                    contentAlignment = Alignment.Center
                ) { Icon(IOS_MORE, "More", tint = IosSecondary, modifier = Modifier.size(18.dp)) }
            }
            if (!last) Box(Modifier.fillMaxWidth().height(.5.dp).background(IosHairline))
        }
    }
}

/** Long press + tap without pulling combinedClickable into every call site's signature. */
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableLong(onLong: () -> Unit, onClick: () -> Unit): Modifier =
    this.combinedClickable(
        interactionSource = MutableInteractionSource(),
        indication = null,
        onLongClick = onLong,
        onClick = onClick
    )

/* ───────────────────────── all songs page ───────────────────────── */

private enum class IosSort(val label: String) {
    ABC("ABC"), ZYX("Z – A"), ARTIST("Artist"), NEWEST("Newest"), OLDEST("Oldest")
}

private fun List<Song>.iosSorted(sort: IosSort): List<Song> = when (sort) {
    IosSort.ABC -> sortedBy { it.title.lowercase() }
    IosSort.ZYX -> sortedByDescending { it.title.lowercase() }
    IosSort.ARTIST -> sortedBy { it.artist.lowercase() }
    IosSort.NEWEST -> sortedByDescending { it.id }
    IosSort.OLDEST -> sortedBy { it.id }
}

/** Play, Shuffle and the sort menu that sit above the All Songs list. */
@Composable
private fun IosAllSongsBar(
    sort: IosSort,
    onSort: (IosSort) -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit
) {
    val accent = com.xvox.music.core.design.theme.XvoxTheme.colors.primaryAccent
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ioPill("Play", R.drawable.ic_xvox_play, accent, filled = true, onClick = onPlay)
            Spacer(Modifier.size(8.dp))
            ioPill("Shuffle", R.drawable.ic_xvox_shuffle, accent, filled = false, onClick = onShuffle)
            Spacer(Modifier.weight(1f))
            ioPill(sort.label, null, accent, filled = false, trailingChevron = true) { menu = !menu }
        }
        if (menu) {
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 14.dp, top = 44.dp)
                    .width(150.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (IosLightness()) Color.White else Color(0xFF1C1C1E))
                    .border(1.dp, IosHairline, RoundedCornerShape(14.dp))
                    .padding(vertical = 4.dp)
            ) {
                IosSort.entries.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (option == sort) accent.copy(alpha = .14f) else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSort(option); menu = false }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (option) {
                                IosSort.ABC -> "Title A – Z"
                                IosSort.ZYX -> "Title Z – A"
                                IosSort.ARTIST -> "Artist"
                                IosSort.NEWEST -> "Newest first"
                                IosSort.OLDEST -> "Oldest first"
                            },
                            color = if (option == sort) accent else IosInk,
                            fontSize = 13.5.sp,
                            fontWeight = if (option == sort) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IosLightness(): Boolean =
    com.xvox.music.core.design.theme.XvoxTheme.colors.isLight

@Composable
private fun ioPill(
    label: String,
    icon: Int?,
    accent: Color,
    filled: Boolean,
    trailingChevron: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (filled) accent else accent.copy(alpha = .12f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = if (filled) Color.White else accent,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.size(6.dp))
        }
        Text(
            label,
            color = if (filled) Color.White else accent,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        if (trailingChevron) {
            Spacer(Modifier.size(4.dp))
            Text("▾", color = if (filled) Color.White else accent, fontSize = 11.sp)
        }
    }
}

@Composable
private fun IosAllSongsPage(
    songs: List<Song>,
    currentSongId: Long?,
    playing: Boolean,
    onTap: (Song) -> Unit,
    onMore: (Song) -> Unit,
    onPlayAll: (Song, Boolean) -> Unit,
    onBack: () -> Unit
) {
    val bottomInset = LocalXvoxBottomInset.current
    var sort by rememberSaveable { mutableStateOf(IosSort.ABC) }
    val sorted = remember(songs, sort) { songs.iosSorted(sort) }
    Column(Modifier.fillMaxSize().background(IosBg)) {
        Row(
            Modifier.fillMaxWidth()
                .padding(
                    start = 6.dp, end = 16.dp,
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
                    bottom = 4.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onBack),
                contentAlignment = Alignment.Center
            ) { Icon(IOS_BACK, "Back", tint = IosInk, modifier = Modifier.size(22.dp)) }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    "All Songs", color = IosInk, fontSize = 18.5.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-.3).sp, maxLines = 1
                )
                // The count sits directly under the label, not across the row.
                Text(
                    "${songs.size} tracks", color = IosSecondary, fontSize = 11.5.sp,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
        }
        IosAllSongsBar(
            sort = sort,
            onSort = { sort = it },
            onPlay = { sorted.firstOrNull()?.let { onPlayAll(it, false) } },
            onShuffle = { sorted.firstOrNull()?.let { onPlayAll(it, true) } }
        )
        if (songs.isEmpty()) {
            IosEmpty("No songs on this device yet.")
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = bottomInset + 24.dp)
        ) {
            items(sorted, key = { it.id }) { song ->
                IosSongRow(
                    song = song,
                    current = song.id == currentSongId,
                    playing = playing,
                    last = song.id == sorted.last().id,
                    onClick = { onTap(song) },
                    onMore = { onMore(song) }
                )
            }
        }
    }
}
