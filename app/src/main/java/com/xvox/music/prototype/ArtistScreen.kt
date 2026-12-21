package com.xvox.music.prototype

import com.xvox.music.playback.XvoxArtistArt
import com.xvox.music.playback.XvoxPlayer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* =====================================================================
   ARTIST PAGE — tall monochrome hero blended into pure #000000,
   non-sticky overlaid header with expandable search, artist identity,
   action row, track list, footer + toast pill.
   ===================================================================== */

private val ArBg = Color(0xFF000000)
private val ArInk = Color(0xFFF4F4F4)
private val ArMuted = Color(0xFF8A8A8A)
private val ArTile = Color(0xFF181818)
private val ArTileHover = Color(0xFF222222)

@Composable
internal fun ArtistScreen(
    artistName: String = "Luna Eclipse",
    onClose: () -> Unit = {},
    tracks: List<SimpleTrack> = SampleTracks,
    onPlayTrack: ((Int) -> Unit)? = null
) {
    val nav = LocalXvoxNav.current
    val config = LocalConfiguration.current
    val wide = config.screenWidthDp >= 640
    val scroll = rememberScrollState()

    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var shuffleOn by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf(1) }
    var added by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf("") }
    var toastVisible by remember { mutableStateOf(false) }

    val live = onPlayTrack != null
    val liveId = XvoxPlayer.current?.id
    val curId = if (live) (tracks.firstOrNull { liveId != null && it.song?.id == liveId }?.id ?: -1) else current
    val isPlaying = if (live) XvoxPlayer.isPlaying else playing

    val nameSize = (config.screenWidthDp * 0.09f).coerceIn(38.4f, 57.6f).sp
    val filtered = remember(query, tracks) {
        tracks.filter {
            query.isBlank() ||
                it.title.contains(query, ignoreCase = true) ||
                it.sub.contains(query, ignoreCase = true)
        }
    }

    fun fire(message: String) {
        toast = message
        toastVisible = true
    }

    LaunchedEffect(toastVisible) {
        if (toastVisible) {
            kotlinx.coroutines.delay(2100)
            toastVisible = false
        }
    }

    Box(Modifier.fillMaxSize().background(ArBg)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(bottom = 64.dp)
        ) {
            // ---------------- artist hero with blended portrait ----------------
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(if (wide) 430.dp else 360.dp)
            ) {
                // hero media — real artist portrait (free Deezer catalog API), blended
                val heroArt = androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, artistName) {
                    value = XvoxArtistArt.fetch(artistName)
                }.value
                if (heroArt != null) {
                    androidx.compose.foundation.Image(
                        bitmap = heroArt,
                        contentDescription = artistName,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().xvoxOriginalColors()
                    )
                } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            drawRect(
                                Brush.radialGradient(
                                    0f to Color(0xFF3D3D3D),
                                    0.46f to Color(0xFF1A1A1A),
                                    0.88f to Color(0xFF050505),
                                    1f to Color(0xFF000000),
                                    center = Offset(size.width * 0.52f, size.height * 0.24f),
                                    radius = size.maxDimension
                                )
                            )
                        }
                )
                }
                // top vignette 112px
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0xB8000000),
                                0.55f to Color(0x57000000),
                                1f to Color(0x00000000)
                            )
                        )
                )
                // bottom blend into #000000
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0x00000000),
                                0.38f to Color(0x14000000),
                                0.62f to Color(0x73000000),
                                0.84f to Color(0xE0000000),
                                1f to Color(0xFF000000)
                            )
                        )
                )

                // non-sticky overlaid header (scrolls with hero)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(64.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HeaderIcon(Icons.Outlined.ArrowBack, "Go back", RoundedCornerShape(20.dp, 10.dp, 10.dp, 10.dp), onClick = onClose)

                    // expandable search shell
                    Row(
                        Modifier
                            .weight(1f)
                            .height(40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        val shellWidth by animateFloatAsState(if (searchOpen) 1f else 0f, tween(360, easing = XsSpring), label = "searchW")
                        Row(
                            Modifier
                                .width((40 + (config.screenWidthDp - 140) * shellWidth).dp)
                                .height(40.dp)
                                .clip(if (searchOpen) RoundedCornerShape(20.dp) else RoundedCornerShape(10.dp))
                                .background(if (searchOpen) ArTile else ArTile.copy(alpha = 0.82f))
                                .padding(start = if (searchOpen) 11.dp else 0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { searchOpen = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Search, contentDescription = "Search tracks", tint = ArInk, modifier = Modifier.size(17.dp))
                            }
                            if (searchOpen) {
                                Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                                    if (query.isEmpty()) {
                                        Text(
                                            "Search tracks...",
                                            color = ArInk.copy(alpha = 0.45f),
                                            fontSize = 13.8.sp,
                                            fontFamily = XsSans
                                        )
                                    }
                                    BasicTextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = ArInk, fontSize = 13.8.sp, fontFamily = XsSans),
                                        cursorBrush = SolidColor(ArInk),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Box(
                                    Modifier
                                        .padding(end = 4.dp)
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            query = ""
                                            searchOpen = false
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Close search", tint = ArInk.copy(alpha = 0.6f), modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }

                    HeaderIcon(Icons.Outlined.Share, "Share artist", RoundedCornerShape(10.dp), tint = ArInk) {
                        fire("Artist link copied!")
                    }
                    HeaderIcon(Icons.Outlined.MoreVert, "More options", RoundedCornerShape(10.dp, 20.dp, 10.dp, 10.dp), tint = ArInk) {
                        fire("$artistName")
                    }
                }

                // artist identity pinned to bottom of hero
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = if (wide) 24.dp else 14.dp, end = if (wide) 24.dp else 14.dp, bottom = if (wide) 24.dp else 20.dp)
                ) {
                    Text(
                        artistName.uppercase(),
                        color = Color.White,
                        fontSize = nameSize,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = XsDisplay,
                        lineHeight = nameSize * 0.92f,
                        letterSpacing = nameSize * 0.02f
                    )
                    Text(
                        "${tracks.size} TRACKS",
                        color = ArMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = XsMono,
                        letterSpacing = 1.15.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }

            // ---------------- full-width 3-button action row ----------------
            Box(
                Modifier.padding(
                    start = if (wide) 24.dp else 14.dp,
                    end = if (wide) 24.dp else 14.dp,
                    top = 4.dp,
                    bottom = 22.dp
                )
            ) {
                HeroActionRow(
                    shuffleOn = shuffleOn,
                    playing = isPlaying,
                    added = added,
                    onShuffle = {
                        shuffleOn = !shuffleOn
                        if (live) XvoxPlayer.setShuffle(shuffleOn)
                        fire(if (shuffleOn) "Shuffle enabled" else "Shuffle off")
                    },
                    onPlay = {
                        if (live) {
                            if (curId < 0) onPlayTrack?.invoke(0) else XvoxPlayer.toggle()
                        } else {
                            playing = !playing
                            fire(if (playing) "Playing: ${tracks.firstOrNull { it.id == current }?.title ?: ""}" else "Paused")
                        }
                    },
                    onAdd = {
                        added = !added
                        fire(if (added) "Added to your library" else "Removed from library")
                    },
                    rowHeight = 46.dp
                )
            }

            // ---------------- track list ----------------
            Column(
                Modifier.padding(
                    start = if (wide) 24.dp else 14.dp,
                    end = if (wide) 24.dp else 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (filtered.isEmpty()) {
                    Text(
                        "No tracks found matching your search.",
                        color = ArMuted,
                        fontSize = 12.5.sp,
                        fontFamily = XsMono,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp, horizontal = 16.dp)
                    )
                } else {
                    filtered.forEach { t ->
                        SongListRow(
                            track = t,
                            active = t.id == curId,
                            playing = isPlaying,
                            onClick = {
                                if (live) {
                                    if (curId == t.id) XvoxPlayer.toggle()
                                    else onPlayTrack?.invoke(tracks.indexOf(t))
                                } else {
                                    if (current == t.id) playing = !playing
                                    else {
                                        current = t.id
                                        playing = true
                                    }
                                }
                            },
                            onMenu = { nav.onSongOptions(t.title, t.sub) },
                            onLongPress = { nav.onSongOptions(t.title, t.sub) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(56.dp))
            Text(
                "-------thats it-------",
                color = Color(0x5CF4F4F4),
                fontSize = 11.8.sp,
                fontFamily = XsMono,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)
            )
        }

        XvoxToastPill(
            message = toast,
            visible = toastVisible,
            bg = ArTile,
            borderColor = Color.Transparent,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )
    }
}
