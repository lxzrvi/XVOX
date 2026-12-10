package com.xvox.music.features.artist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.xvox.music.features.home.XvoxSongArtwork
import com.xvox.music.features.library.XvoxLibraryData
import com.xvox.music.features.library.xvoxCoverGradient
import com.xvox.music.features.library.xvoxDurationText
import kotlinx.coroutines.launch

/*
 * Prototype 2 — iOS Artists.
 *
 * Three-column tall tiles (3 : 3.75) with a bottom scrim, a fixed right-side A–Z rail with a
 * floating scrub bubble, and a frosted profile popover. Tapping a tile opens the artist page:
 * a 365dp hero that blends into the artist's own colour, the centred name, circular
 * shuffle / white play / star controls with a frosted star sheet beneath, a recent EP card and
 * the "Top songs" list with hairline dividers and an equaliser on the playing row.
 */

private val IosArtBg = Color(0xFF0B0B0C)
private val IosArtCard = Color(0xFF141418)
private val IosArtSecondary = Color(0xB8FFFFFF)
private val IosArtTertiary = Color(0x8AFFFFFF)
private val IosArtHairline = Color(0x24FFFFFF)
private val IosArtStroke = Color(0x24FFFFFF)
private val IosArtChip = Color(0x17FFFFFF)

private const val AzLetters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"

@Composable
fun XvoxIosArtists(
    artists: List<XvoxArtist>,
    data: XvoxLibraryData,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onSongOptions: (Song) -> Unit,
    onToggleLikedArtist: (String) -> Unit,
    onQueue: (List<Song>) -> Unit,
    onActiveListState: (LazyListState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val latestActive by rememberUpdatedState(onActiveListState)
    SideEffect { latestActive(list) }

    var selectedName by remember { mutableStateOf<String?>(null) }
    var profileOpen by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubLetter by remember { mutableStateOf("A") }
    var toast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(toast) {
        if (toast != null) {
            kotlinx.coroutines.delay(1800)
            toast = null
        }
    }

    val ordered = remember(artists) { artists.sortedBy { it.name.lowercase() } }
    val rows = remember(ordered) { ordered.chunked(3) }
    val selected = selectedName?.let { name -> ordered.firstOrNull { it.name == name } }

    BackHandler(enabled = selected != null) { selectedName = null }
    BackHandler(enabled = profileOpen) { profileOpen = false }

    fun rowForLetter(letter: String): Int {
        val index = ordered.indexOfFirst { it.name.firstOrNull()?.uppercaseChar()?.toString() == letter }
        if (index < 0) return -1
        return index / 3
    }

    fun jump(letter: String) {
        scrubLetter = letter
        val row = rowForLetter(letter)
        if (row >= 0) scope.launch { list.animateScrollToItem(row + 1) }
    }

    Box(modifier.fillMaxSize().background(IosArtBg)) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
                bottom = LocalXvoxBottomInset.current + 28.dp
            )
        ) {
            item(key = "header") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(IosArtChip)
                            .border(1.dp, IosArtStroke, CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { scope.launch { list.animateScrollToItem(0) } },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_arrow_left),
                            contentDescription = "Back to top",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Artists",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(IosArtChip)
                            .border(1.dp, IosArtStroke, CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { profileOpen = !profileOpen },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_user),
                            contentDescription = "Profile",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            rows.forEachIndexed { rowIndex, chunk ->
                item(key = "row_$rowIndex") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 30.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        chunk.forEach { artist ->
                            IosArtistTile(
                                artist = artist,
                                count = artist.songs.size,
                                modifier = Modifier.weight(1f),
                                onOpen = { selectedName = artist.name }
                            )
                        }
                        if (chunk.size < 3) {
                            repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            if (rows.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "No artists yet.",
                        color = IosArtTertiary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                    )
                }
            }
        }

        // Right-side A–Z rail with its scrub bubble.
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 2.dp)
                .width(22.dp)
                .height(430.dp)
                .clip(CircleShape)
                .background(Color(0x8C121216))
                .border(1.dp, Color(0x14FFFFFF), CircleShape)
                .pointerInput(ordered) {
                    detectVerticalDragGestures(
                        onDragStart = { start ->
                            scrubbing = true
                            val i = ((start.y / size.height.toFloat()) * AzLetters.length)
                                .toInt().coerceIn(0, AzLetters.length - 1)
                            jump(AzLetters[i].toString())
                        },
                        onDragEnd = { scrubbing = false },
                        onDragCancel = { scrubbing = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val i = ((change.position.y / size.height.toFloat()) * AzLetters.length)
                                .toInt().coerceIn(0, AzLetters.length - 1)
                            jump(AzLetters[i].toString())
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier.fillMaxSize().padding(vertical = 6.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AzLetters.forEach { letter ->
                    val available = ordered.any { it.name.firstOrNull()?.uppercaseChar() == letter }
                    Box(
                        Modifier
                            .height(15.dp)
                            .width(16.dp)
                            .clip(CircleShape)
                            .background(if (scrubbing && scrubLetter == letter.toString()) Color.White else Color.Transparent)
                            .clickable(enabled = available) { jump(letter.toString()) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            letter.toString(),
                            color = if (scrubbing && scrubLetter == letter.toString()) IosArtBg
                            else if (available) Color.White.copy(alpha = .82f)
                            else Color.White.copy(alpha = .22f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = scrubbing,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                Modifier
                    .padding(end = 34.dp)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xE61C1C20))
                    .border(1.dp, Color(0x38FFFFFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(scrubLetter, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Frosted profile popover.
        AnimatedVisibility(
            visible = profileOpen,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { profileOpen = false }
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 60.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Column(
                    Modifier
                        .width(280.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xF018181D))
                        .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { }
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFFFB923C), Color(0xFF991B1B)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("AR", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Artist Catalog", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text("Offline Canvas Portraits", color = IosArtSecondary, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x1AFFFFFF)))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${ordered.size} Artists", color = Color.White.copy(alpha = .78f), fontSize = 12.sp)
                        Text(
                            "${data.likedArtistNames.size} Liked",
                            color = Color.White.copy(alpha = .78f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        toast?.let { text ->
            Text(
                text,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = LocalXvoxBottomInset.current + 20.dp)
                    .clip(CircleShape)
                    .background(Color(0xF0141418))
                    .border(1.dp, Color(0x26FFFFFF), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            )
        }

        AnimatedVisibility(
            visible = selected != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140))
        ) {
            val artist = selected
            if (artist != null) {
                IosArtistPage(
                    artist = artist,
                    data = data,
                    liked = artist.name in data.likedArtistNames,
                    onBack = { selectedName = null },
                    onPlay = onPlay,
                    onTogglePlay = onTogglePlay,
                    onSongOptions = onSongOptions,
                    onToggleLikedArtist = {
                        onToggleLikedArtist(artist.name)
                        toast = if (artist.name in data.likedArtistNames) "Removed ${artist.name}" else "Liked ${artist.name}"
                    },
                    onQueue = {
                        onQueue(artist.songs)
                        toast = "Added ${artist.songs.size} songs to queue"
                    },
                    onToast = { toast = it }
                )
            }
        }
    }
}

/* ───────────────────────── tiles ───────────────────────── */

@Composable
private fun IosArtistTile(
    artist: XvoxArtist,
    count: Int,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit
) {
    Box(
        modifier
            .aspectRatio(3f / 3.75f)
            .clip(RoundedCornerShape(14.dp))
            .background(IosArtCard)
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onOpen() }
    ) {
        XvoxSongArtwork(
            artwork = artist.customImageUri?.takeIf { it.isNotBlank() }?.let(android.net.Uri::parse)
                ?: artist.coverSong?.artworkUri,
            fallbackSeed = artist.coverSong?.id?.hashCode() ?: artist.name.hashCode(),
            requestSize = 384,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x050B0B0C),
                        .48f to Color(0x1F0B0B0C),
                        .8f to Color(0xD60B0B0C),
                        1f to Color(0xF70B0B0C)
                    )
                )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = 11.dp)) {
            Text(
                artist.name,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.26).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "$count ${if (count == 1) "track" else "tracks"}",
                color = Color.White.copy(alpha = 0.74f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/* ───────────────────────── artist page ───────────────────────── */

@Composable
private fun IosArtistPage(
    artist: XvoxArtist,
    data: XvoxLibraryData,
    liked: Boolean,
    onBack: () -> Unit,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onSongOptions: (Song) -> Unit,
    onToggleLikedArtist: () -> Unit,
    onQueue: () -> Unit,
    onToast: (String) -> Unit
) {
    val (warm, deep) = remember(artist.name) { xvoxCoverGradient(artist.name) }
    var starSheet by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val songs = artist.songs
    val epFolder = remember(songs) { songs.groupBy { it.folderName }.entries.maxByOrNull { it.value.size } }
    val topSongs = remember(songs) { songs.take(6) }

    Box(Modifier.fillMaxSize().background(deep.copy(alpha = 1f))) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = LocalXvoxBottomInset.current + 28.dp)
        ) {
            item(key = "hero") {
                Box(Modifier.fillMaxWidth().height(365.dp)) {
                    XvoxSongArtwork(
                        artwork = artist.customImageUri?.takeIf { it.isNotBlank() }?.let(android.net.Uri::parse)
                            ?: artist.coverSong?.artworkUri,
                        fallbackSeed = artist.coverSong?.id?.hashCode() ?: artist.name.hashCode(),
                        requestSize = 1024,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color(0x38000000),
                                    .24f to Color.Transparent,
                                    .5f to deep.copy(alpha = 0.38f),
                                    .78f to deep.copy(alpha = 0.84f),
                                    .96f to deep,
                                    1f to deep
                                )
                            )
                    )
                    // Floating controls, slightly lowered from the very top edge.
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 52.dp,
                                start = 16.dp,
                                end = 16.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0x9412100F))
                                .border(1.dp, Color(0x2EFFFFFF), CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_xvox_arrow_left),
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(Color(0x9412100F))
                                .border(1.dp, Color(0x2EFFFFFF), CircleShape)
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onToast("Shared ${artist.name}") },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_xvox_share),
                                    contentDescription = "Share",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onToast("${artist.name} · Artist Options") },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_xvox_more),
                                    contentDescription = "Options",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "title") {
                Column(
                    Modifier.fillMaxWidth().offset(y = (-36).dp).padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        artist.name,
                        color = Color.White,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.0).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${songs.size} ${if (songs.size == 1) "track" else "tracks"}",
                        color = Color.White.copy(alpha = 0.76f),
                        fontSize = 13.sp
                    )
                }
            }

            item(key = "actions") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0x24FFFFFF))
                            .border(1.dp, Color(0x24FFFFFF), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val shuffled = songs.shuffled()
                                shuffled.firstOrNull()?.let {
                                    onPlay(shuffled, it)
                                    onToast("Shuffling ${artist.name}")
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_shuffle),
                            contentDescription = "Shuffle",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(24.dp))
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val first = songs.firstOrNull()
                                if (first != null) {
                                    onPlay(songs, first)
                                    onToast("Playing ${artist.name}")
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_play),
                            contentDescription = "Play",
                            tint = Color(0xFF111111),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(24.dp))
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (liked) Color(0x33FFD60A) else Color(0x24FFFFFF))
                            .border(
                                1.dp,
                                if (liked) Color(0x80FFD60A) else Color(0x24FFFFFF),
                                CircleShape
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { starSheet = !starSheet },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_star),
                            contentDescription = "Star",
                            tint = if (liked) Color(0xFFFFD60A) else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            item(key = "star_sheet") {
                AnimatedVisibility(
                    visible = starSheet,
                    enter = fadeIn(tween(140)) + slideInVertically(tween(200)) { -it / 6 },
                    exit = fadeOut(tween(120))
                ) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                        Column(
                            Modifier
                                .width(340.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xE6141419))
                                .border(1.dp, Color(0x29FFFFFF), RoundedCornerShape(16.dp))
                                .padding(6.dp)
                        ) {
                            IosStarSheetItem(
                                label = "Add to Playing",
                                icon = R.drawable.ic_xvox_play,
                                onClick = {
                                    val first = songs.firstOrNull()
                                    if (first != null) {
                                        onPlay(songs, first)
                                        onToast("Added ${artist.name} to Playing")
                                    }
                                    starSheet = false
                                }
                            )
                            IosStarSheetItem(
                                label = "Add to Queue",
                                icon = R.drawable.ic_xvox_queue,
                                onClick = {
                                    onQueue()
                                    starSheet = false
                                }
                            )
                            IosStarSheetItem(
                                label = if (liked) "Liked Artist" else "Add to Liked",
                                icon = R.drawable.ic_xvox_star,
                                tint = if (liked) Color(0xFFFFD60A) else Color.White,
                                badge = if (liked) "Saved" else null,
                                onClick = {
                                    onToggleLikedArtist()
                                    starSheet = false
                                }
                            )
                        }
                    }
                }
            }

            item(key = "ep") {
                val ep = epFolder
                if (ep != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x14FFFFFF))
                            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(18.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val list = ep.value
                                list.firstOrNull()?.let {
                                    onPlay(list, it)
                                    onToast("Playing ${ep.key}")
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(warm, deep)))
                        ) {
                            XvoxSongArtwork(
                                artwork = ep.value.firstOrNull { it.artworkUri != null }?.artworkUri,
                                fallbackSeed = ep.key.hashCode(),
                                requestSize = 256,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "ALBUM · ${ep.value.size} TRACKS",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.44.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                ep.key.ifBlank { "Recent album" },
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Recent album",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_xvox_play),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = .6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            item(key = "songs_head") {
                Text(
                    "Top songs",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.44).sp,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 10.dp)
                )
            }

            topSongsList(
                songs = topSongs,
                data = data,
                onPlay = onPlay,
                onTogglePlay = onTogglePlay,
                onSongOptions = onSongOptions
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.topSongsList(
    songs: List<Song>,
    data: XvoxLibraryData,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onSongOptions: (Song) -> Unit
) {
    songs.forEachIndexed { index, song ->
        item(key = "topsong_${song.id}") {
            IosArtistSongRow(
                song = song,
                number = index + 1,
                current = song.id == data.currentSongId,
                playing = data.isPlaying,
                last = index == songs.lastIndex,
                onClick = { if (song.id == data.currentSongId) onTogglePlay() else onPlay(songs, song) },
                onMore = { onSongOptions(song) }
            )
        }
    }
}

@Composable
private fun IosArtistSongRow(
    song: Song,
    number: Int,
    current: Boolean,
    playing: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClick() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0x3D000000))
            ) {
                XvoxSongArtwork(
                    artwork = song.artworkUri,
                    fallbackSeed = song.id.hashCode(),
                    requestSize = 256,
                    modifier = Modifier.fillMaxSize()
                )
                if (current) {
                    Box(
                        Modifier.fillMaxSize().background(Color(0x8F000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        IosEqualizer(playing = playing)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = if (current) Color.White else Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.26).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    song.artist,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                xvoxDurationText(song.duration),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
            Box(
                Modifier
                    .size(34.dp)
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
                    tint = Color.White.copy(alpha = 0.74f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        if (!last) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(IosArtHairline))
        }
    }
}

@Composable
private fun IosStarSheetItem(
    label: String,
    icon: Int,
    tint: Color = Color.White,
    badge: String? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(label, color = tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (badge != null) {
            Text(badge, color = Color(0xE6FFD60A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Three bars: animated while this artist's row is playing, still while paused. */
@Composable
private fun IosEqualizer(playing: Boolean) {
    val transition = rememberInfiniteTransition(label = "iosEq")
    val a by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(620), RepeatMode.Reverse),
        label = "eqA"
    )
    val b by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(460), RepeatMode.Reverse),
        label = "eqB"
    )
    val c by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(710), RepeatMode.Reverse),
        label = "eqC"
    )
    val heights = if (playing) listOf(a, b, c) else listOf(0.62f, 0.38f, 0.84f)
    Row(
        Modifier.height(14.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        heights.forEach { fraction ->
            Box(
                Modifier
                    .width(3.dp)
                    .height((14f * fraction).dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}
