@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.xvox.music.features.artist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.toShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.zIndex
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.xvox.music.core.design.kit.XvoxAzRail
import com.xvox.music.core.design.kit.XvoxTopBand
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.core.ui.navigation.LocalXvoxBottomInset
import com.xvox.music.features.home.XvoxSongArtwork
import com.xvox.music.features.library.XvoxLibraryData
import com.xvox.music.features.library.xvoxDurationText
import com.xvox.music.features.library.xvoxHsv
import kotlinx.coroutines.launch

/*
 * Prototype 4 — Material 3 Expressive Artists.
 *
 * The directory keeps the big "Artists" title, a profile button that opens an anchored tonal
 * popover, letter sections with mono capitals, tall bordered artist cards with a tinted arrow
 * badge, and a right-side A–Z strip where letters without artists stay dim. The artist page paints
 * itself in the artist's own palette: 310dp hero bleeding into the page, centred name and album
 * count, the Shuffle | Play | + transport row with its anchored action menu, then collapsible album
 * blocks whose chevron flips and whose track pills outline the playing song.
 */

private class M3ArtTokens(isLight: Boolean) {
    val pageBg = if (isLight) Color(0xFFFFF8F6) else Color(0xFF1A110F)
    val surfaceLow = if (isLight) Color(0xFFFFF1ED) else Color(0xFF231917)
    val surfaceContainer = if (isLight) Color(0xFFFBE9E4) else Color(0xFF281D1A)
    val surfaceHigh = if (isLight) Color(0xFFF5E2DC) else Color(0xFF332623)
    val surfaceHighest = if (isLight) Color(0xFFEEDAD4) else Color(0xFF3E302D)
    val onSurface = if (isLight) Color(0xFF231917) else Color(0xFFF1DFDA)
    val onSurfaceVariant = if (isLight) Color(0xFF53433F) else Color(0xFFD8C2BC)
    val primary = if (isLight) Color(0xFF8E3622) else Color(0xFFFFB4A2)
    val onPrimary = if (isLight) Color.White else Color(0xFF591505)
    val primaryContainer = if (isLight) Color(0xFFFFDAD1) else Color(0xFF7A2612)
    val onPrimaryContainer = if (isLight) Color(0xFF3B0800) else Color(0xFFFFDAD1)
    val secondaryContainer = if (isLight) Color(0xFFB9ECEF) else Color(0xFF004F54)
    val onSecondaryContainer = if (isLight) Color(0xFF002022) else Color(0xFFB9ECEF)
    val outline = if (isLight) Color(0xFF85736E) else Color(0xFFA08C87)
    val outlineVariant = if (isLight) Color(0xFFD8C2BC) else Color(0xFF53433F)
}

private class ArtistPalette(hue: Float) {
    val detailBg = xvoxHsv(hue, 0.32f, 0.11f)
    val detailSurface = xvoxHsv(hue, 0.26f, 0.17f)
    val detailElevated = xvoxHsv(hue, 0.22f, 0.22f)
    val playBg = xvoxHsv(hue, 0.14f, 0.94f)
    val playFg = xvoxHsv(hue, 0.48f, 0.16f)
    val sideBtn = xvoxHsv(hue, 0.24f, 0.20f)
    val albumPlay = xvoxHsv((hue + 40f) % 360f, 0.44f, 0.52f)
    val albumPlayFg = xvoxHsv(hue, 0.10f, 0.97f)
    val onBg = xvoxHsv(hue, 0.08f, 0.96f)
    val onMuted = xvoxHsv(hue, 0.13f, 0.77f)
    val badgeBg = xvoxHsv(hue, 0.34f, 0.94f)
    val badgeFg = xvoxHsv(hue, 0.60f, 0.20f)
}

private const val M3AzLetters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"

@Composable
fun XvoxMaterialArtists(
    artists: List<XvoxArtist>,
    data: XvoxLibraryData,
    isLight: Boolean,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onSongOptions: (Song) -> Unit,
    onToggleLikedArtist: (String) -> Unit,
    onQueue: (List<Song>) -> Unit,
    onActiveListState: (LazyListState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val t = remember(isLight) { M3ArtTokens(isLight) }
    val haze = remember { HazeState() }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val latestActive by rememberUpdatedState(onActiveListState)
    SideEffect { latestActive(list) }

    var selectedName by remember { mutableStateOf<String?>(null) }
    var profileOpen by remember { mutableStateOf(false) }

    val ordered = remember(artists) { artists.sortedBy { it.name.lowercase() } }
    val groups = remember(ordered) {
        ordered.groupBy { artist -> artist.name.firstOrNull()?.uppercaseChar()?.toString() ?: "#" }
            .toSortedMap()
    }
    val letterIndex = remember(groups) { groups.keys.toList() }
    val selected = selectedName?.let { name -> ordered.firstOrNull { it.name == name } }

    BackHandler(enabled = selected != null) { selectedName = null }
    BackHandler(enabled = profileOpen) { profileOpen = false }

    Box(modifier.fillMaxSize().background(t.pageBg)) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().hazeSource(haze),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 11.dp,
                bottom = LocalXvoxBottomInset.current + 28.dp
            )
        ) {
            item(key = "header") {
                Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Artists",
                            color = t.onSurface,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1.2).sp,
                            modifier = Modifier.weight(1f)
                        )
                        // The Stage floats the shared profile button in this corner.
                        Spacer(Modifier.size(44.dp))
                    }

                }
            }

            item(key = "profile_popover") {
                AnimatedVisibility(
                    visible = profileOpen,
                    enter = fadeIn(tween(180)) + scaleIn(tween(300), initialScale = 0.95f),
                    exit = fadeOut(tween(150)) + scaleOut(tween(180), targetScale = 0.96f)
                ) {
                    Column(
                        Modifier
                            .padding(start = 16.dp, end = 16.dp, bottom = 18.dp)
                            .widthIn(max = 320.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(t.surfaceHigh)
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(42.dp)
                                    .clip(androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape())
                                    .background(t.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("M3", color = t.onPrimaryContainer, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Local Listener", color = t.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Text("Offline M3 Library", color = t.onSurfaceVariant, fontSize = 12.5.sp)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            M3StatPill("${data.likedArtistNames.size}", "Liked", t, Modifier.weight(1f))
                            M3StatPill("${data.playlists.size}", "Playlists", t, Modifier.weight(1f))
                            M3StatPill("${ordered.size}", "Artists", t, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(12.dp))
                        // Material 3 Expressive button group: the pressed button grows and its
                        // neighbour compresses, and the two overflow into a menu if they ever don't fit.
                        val likedFirst = ordered.firstOrNull { it.name in data.likedArtistNames }
                        androidx.compose.material3.ButtonGroup(
                            overflowIndicator = { },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            clickableItem(
                                onClick = {
                                    profileOpen = false
                                    if (likedFirst != null) selectedName = likedFirst.name
                                },
                                label = "Open Liked",
                                weight = 1f
                            )
                            clickableItem(
                                onClick = {
                                    profileOpen = false
                                    scope.launch { list.animateScrollToItem(0) }
                                },
                                label = "Reset",
                                weight = 1f
                            )
                        }
                    }
                }
            }

            if (letterIndex.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "No artists yet.",
                        color = t.onSurfaceVariant,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp)
                    )
                }
            }

            letterIndex.forEachIndexed { index, letter ->
                item(key = "group_$letter") {
                    Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                        Text(
                            letter,
                            color = t.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            modifier = Modifier.padding(start = 20.dp, bottom = 10.dp)
                        )
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            groups[letter].orEmpty().forEachIndexed { cardIndex, artist ->
                                M3ArtistCard(
                                    artist = artist,
                                    tokens = t,
                                    onOpen = { selectedName = artist.name }
                                )
                                if (cardIndex != groups[letter].orEmpty().lastIndex) {
                                    Spacer(Modifier.height(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        val bandShown by remember {
            androidx.compose.runtime.derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 40 }
        }
        val bandAlpha by animateFloatAsState(if (bandShown) 1f else 0f, tween(200), label = "artBand")
        XvoxTopBand(
            haze = haze,
            tint = t.pageBg,
            shown = { bandAlpha },
            modifier = Modifier.height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp),
        )

        val currentLetter by remember(letterIndex) {
            androidx.compose.runtime.derivedStateOf {
                letterIndex.getOrNull((list.firstVisibleItemIndex - 2).coerceAtLeast(0))?.firstOrNull() ?: 'A'
            }
        }
        XvoxAzRail(
            letters = M3AzLetters,
            isAvailable = { letter -> groups.containsKey(letter.toString()) },
            current = currentLetter,
            scrolling = list.isScrollInProgress,
            onJump = { letter ->
                val groupIndex = letterIndex.indexOf(letter.toString())
                // Header, then the popover slot, then one item per letter group.
                if (groupIndex >= 0) scope.launch { list.animateScrollToItem(groupIndex + 2) }
            },
            haze = haze,
            fill = t.surfaceHigh.copy(alpha = .72f),
            stroke = t.outlineVariant,
            ink = t.onSurface,
            invert = t.pageBg,
            bubble = t.surfaceHighest,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)
        )

        AnimatedVisibility(
            visible = selected != null,
            enter = fadeIn(tween(190)),
            exit = fadeOut(tween(150))
        ) {
            val artist = selected
            if (artist != null) {
                M3ArtistPage(
                    artist = artist,
                    data = data,
                    onBack = { selectedName = null },
                    onPlay = onPlay,
                    onTogglePlay = onTogglePlay,
                    onSongOptions = onSongOptions,
                    onToggleLikedArtist = onToggleLikedArtist,
                    onQueue = onQueue
                )
            }
        }
    }
}

/* ───────────────────────── directory pieces ───────────────────────── */

@Composable
private fun M3StatPill(value: String, label: String, t: M3ArtTokens, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(t.surfaceContainer)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = t.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = t.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun M3MiniButton(
    label: String,
    primary: Boolean,
    tokens: M3ArtTokens,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(if (primary) tokens.primaryContainer else tokens.surfaceHighest)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (primary) tokens.onPrimaryContainer else tokens.onSurface,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun M3ArtistCard(artist: XvoxArtist, tokens: M3ArtTokens, onOpen: () -> Unit) {
    val hue = remember(artist.name) {
        ((artist.name.hashCode() % 360) + 360) % 360
    }
    val palette = remember(hue) { ArtistPalette(hue.toFloat()) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(tokens.surfaceLow)
            .border(1.dp, tokens.outlineVariant, RoundedCornerShape(28.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onOpen() }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(184.dp)
                .clip(RoundedCornerShape(27.dp, 27.dp, 20.dp, 20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(xvoxHsv(hue.toFloat(), 0.55f, 0.42f), palette.detailSurface)
                    )
                )
        ) {
            XvoxSongArtwork(
                artwork = artist.customImageUri?.takeIf { it.isNotBlank() }?.let(android.net.Uri::parse)
                    ?: artist.coverSong?.artworkUri,
                fallbackSeed = artist.coverSong?.id?.hashCode() ?: artist.name.hashCode(),
                requestSize = 512,
                modifier = Modifier.fillMaxSize()
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    artist.name,
                    color = tokens.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${artist.songs.size} ${if (artist.songs.size == 1) "track" else "tracks"}",
                    color = tokens.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_xvox_caret_right),
                    contentDescription = null,
                    tint = palette.badgeFg,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/* ───────────────────────── artist page ───────────────────────── */

@Composable
private fun M3ArtistPage(
    artist: XvoxArtist,
    data: XvoxLibraryData,
    onBack: () -> Unit,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onSongOptions: (Song) -> Unit,
    onToggleLikedArtist: (String) -> Unit,
    onQueue: (List<Song>) -> Unit
) {
    val hue = remember(artist.name) { (((artist.name.hashCode() % 360) + 360) % 360).toFloat() }
    val p = remember(hue) { ArtistPalette(hue) }
    val albumGroups = remember(artist.songs) {
        artist.songs.groupBy { it.folderName.ifBlank { "Singles" } }
            .entries.sortedBy { it.key.lowercase() }
    }
    var plusMenu by remember { mutableStateOf(false) }
    var playlistPicker by remember { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(setOf<String>()) }
    var editing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()

    LaunchedEffect(status) {
        if (status != null) {
            kotlinx.coroutines.delay(2400)
            status = null
        }
    }

    val liked = artist.name in data.likedArtistNames
    val totalSongs = artist.songs.size
    val totalMinutes = remember(artist.songs) {
        (artist.songs.sumOf { it.duration } / 60000L).coerceAtLeast(1L)
    }
    val playingArtist = data.isPlaying && artist.songs.any { it.id == data.currentSongId }

    Box(Modifier.fillMaxSize().background(p.detailBg)) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = LocalXvoxBottomInset.current + 28.dp)
        ) {
            item(key = "hero") {
                Box(Modifier.fillMaxWidth().height(310.dp)) {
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
                                    0f to Color(0x57100A08),
                                    .36f to Color(0x0F100A08),
                                    .98f to p.detailBg,
                                    1f to p.detailBg
                                )
                            )
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp,
                                start = 16.dp,
                                end = 16.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xB818110E))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_xvox_arrow_left),
                                contentDescription = "Back",
                                tint = p.onBg,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (editing) p.playBg else Color(0xB818110E))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    editing = !editing
                                    status = if (editing) "Customize mode active" else "Saved ${artist.name} layout"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_xvox_edit),
                                contentDescription = "Edit",
                                tint = if (editing) p.playFg else p.onBg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            item(key = "title") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .offset(y = (-42).dp)
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        artist.name,
                        color = p.onBg,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.9).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${albumGroups.size} ${if (albumGroups.size == 1) "Album" else "Albums"}",
                        color = p.onMuted,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            item(key = "transport") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .offset(y = (-18).dp)
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .width(74.dp)
                                .height(50.dp)
                                .clip(CircleShape)
                                .background(p.sideBtn)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    val shuffled = artist.songs.shuffled()
                                    shuffled.firstOrNull()?.let {
                                        onPlay(shuffled, it)
                                        status = "Shuffling ${artist.name}"
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_xvox_shuffle),
                                contentDescription = "Shuffle",
                                tint = p.onBg,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Row(
                            Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clip(CircleShape)
                                .background(p.playBg)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    artist.songs.firstOrNull()?.let {
                                        onPlay(artist.songs, it)
                                        status = "Playing ${artist.name}"
                                    }
                                },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_xvox_play),
                                contentDescription = null,
                                tint = p.playFg,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (playingArtist) "Playing" else "Play",
                                color = p.playFg,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            Modifier
                                .width(74.dp)
                                .height(50.dp)
                                .clip(CircleShape)
                                .background(if (liked || plusMenu) p.albumPlay else p.sideBtn)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    plusMenu = !plusMenu
                                    if (!plusMenu) playlistPicker = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_xvox_add),
                                contentDescription = "More actions",
                                tint = if (liked || plusMenu) p.albumPlayFg else p.onBg,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = plusMenu,
                        modifier = Modifier.align(Alignment.End),
                        enter = fadeIn(tween(180)) + scaleIn(tween(300), initialScale = 0.94f),
                        exit = fadeOut(tween(140)) + scaleOut(tween(170), targetScale = 0.96f)
                    ) {
                        Column(
                            Modifier
                                .padding(top = 10.dp)
                                .width(268.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(p.detailElevated)
                                .padding(8.dp)
                        ) {
                            M3PlusItem(
                                label = if (liked) "Liked Artist" else "Add to Like",
                                icon = if (liked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline,
                                palette = p,
                                badge = if (liked) "LIKED" else null
                            ) {
                                onToggleLikedArtist(artist.name)
                                status = if (liked) "Removed ${artist.name} from Liked" else "Added ${artist.name} to Liked"
                                plusMenu = false
                                playlistPicker = false
                            }
                            M3PlusItem(
                                label = "Add to Playlist",
                                icon = R.drawable.ic_xvox_playlist,
                                palette = p,
                                badge = if (playlistPicker) "HIDE" else "LISTS"
                            ) {
                                playlistPicker = !playlistPicker
                            }
                            AnimatedVisibility(visible = playlistPicker) {
                                Column(
                                    Modifier
                                        .padding(horizontal = 4.dp, vertical = 6.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(p.detailSurface)
                                        .padding(8.dp)
                                ) {
                                    if (data.playlists.isEmpty()) {
                                        Text(
                                            "No playlists yet",
                                            color = p.onMuted,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    } else {
                                        data.playlists.take(5).forEach { playlist ->
                                            Row(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        status = "Added ${artist.name} to ${playlist.name}"
                                                        plusMenu = false
                                                        playlistPicker = false
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    playlist.name,
                                                    color = p.onBg,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    "${playlist.songIds.size}",
                                                    color = p.onMuted,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            M3PlusItem(
                                label = "Add to Queue",
                                icon = R.drawable.ic_xvox_queue,
                                palette = p,
                                badge = "+$totalSongs"
                            ) {
                                onQueue(artist.songs)
                                status = "Added $totalSongs songs by ${artist.name} to Queue"
                                plusMenu = false
                                playlistPicker = false
                            }
                        }
                    }
                }
            }

            item(key = "summary") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                    Text(
                        "$totalSongs ${if (totalSongs == 1) "Song" else "Songs"} · $totalMinutes min" +
                            if (editing) " · Editing" else "",
                        color = p.onMuted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    status?.let { text ->
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(p.detailElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text,
                                color = p.onBg,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "M3",
                                color = p.onMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            albumGroups.forEachIndexed { albumIndex, entry ->
                val key = entry.key
                val songs = entry.value
                val isCollapsed = key in collapsed
                item(key = "album_$key") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(p.detailSurface)
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                Modifier
                                    .weight(1f)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        collapsed = if (isCollapsed) collapsed - key else collapsed + key
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(p.detailElevated)
                                ) {
                                    XvoxSongArtwork(
                                        artwork = songs.firstOrNull { it.artworkUri != null }?.artworkUri,
                                        fallbackSeed = key.hashCode(),
                                        requestSize = 256,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        key,
                                        color = p.onBg,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        "${songs.size} ${if (songs.size == 1) "Song" else "Songs"}",
                                        color = p.onMuted,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            Box(
                                Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(p.albumPlay)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        songs.firstOrNull()?.let {
                                            onPlay(songs, it)
                                            status = "Playing \"$key\""
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_xvox_play),
                                    contentDescription = "Play album",
                                    tint = p.albumPlayFg,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        collapsed = if (isCollapsed) collapsed - key else collapsed + key
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_xvox_chevron_down),
                                    contentDescription = "Toggle",
                                    tint = p.onMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { rotationZ = if (isCollapsed) 180f else 0f }
                                )
                            }
                        }

                        if (!isCollapsed) {
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                songs.forEach { song ->
                                    val active = song.id == data.currentSongId
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(p.detailElevated)
                                            .then(
                                                if (active) {
                                                    Modifier.border(1.5.dp, p.playBg, RoundedCornerShape(18.dp))
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            Modifier
                                                .weight(1f)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    if (active) onTogglePlay() else onPlay(songs, song)
                                                }
                                                .padding(vertical = 4.dp)
                                        ) {
                                            Text(
                                                song.title,
                                                color = p.onBg,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                "${song.artist} · ${xvoxDurationText(song.duration)}",
                                                color = p.onMuted,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) { onSongOptions(song) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_xvox_more),
                                                contentDescription = "Options",
                                                tint = p.onMuted,
                                                modifier = Modifier.size(18.dp)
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
    }
}

@Composable
private fun M3PlusItem(
    label: String,
    icon: Int,
    palette: ArtistPalette,
    badge: String? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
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
            tint = palette.onBg,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            color = palette.onBg,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            Text(
                badge,
                color = palette.albumPlayFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.playBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
