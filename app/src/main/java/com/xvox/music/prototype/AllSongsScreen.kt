package com.xvox.music.prototype

import com.xvox.music.playback.XvoxPlayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/* =====================================================================
   ALL SONGS / folder tracks page — sticky 64px header (back, title,
   refresh 580ms spin, share), hero meta, Shuffle/Play/Add row, flat
   track rows with anchored context menu, footer + mono toast pill.
   Label is "ALL SONGS" for the all-songs page, or the folder name.
   ===================================================================== */

private val PgBg = Color(0xFF000000)
private val PgInk = Color(0xFFF4F4F4)
private val PgMuted = Color(0xFF8A8A8A)
private val PgTile = Color(0xFF181818)

internal data class SimpleTrack(
    val id: Int,
    val title: String,
    val sub: String,
    val dur: String,
    val gA: Color,
    val gB: Color,
    val song: com.xvox.music.playback.LibSong? = null
)

internal val SampleTracks = listOf(
    SimpleTrack(1, "Midnight Drive", "Luna Eclipse · Nocturne", "3:42", Color(0xFF525252), Color(0xFF171717)),
    SimpleTrack(2, "Silver Shadows", "Luna Eclipse · Nocturne", "4:05", Color(0xFF737373), Color(0xFF262626)),
    SimpleTrack(3, "Velvet Echoes", "Luna Eclipse · Static Bloom", "2:58", Color(0xFF404040), Color(0xFF0A0A0A)),
    SimpleTrack(4, "Moonlit Concrete", "Luna Eclipse · After Hours", "3:29", Color(0xFFA3A3A3), Color(0xFF262626)),
    SimpleTrack(5, "Afterglow", "Luna Eclipse · Nocturne", "3:51", Color(0xFF525252), Color(0xFF0A0A0A)),
    SimpleTrack(6, "Paper Satellites", "Luna Eclipse · Static Bloom", "3:14", Color(0xFFD4D4D4), Color(0xFF404040)),
    SimpleTrack(7, "Lost in Static", "Luna Eclipse · After Hours", "4:22", Color(0xFF404040), Color(0xFF171717)),
    SimpleTrack(8, "Ghost Frequency", "Luna Eclipse · Monochrome Tape", "3:37", Color(0xFF737373), Color(0xFF0A0A0A)),
    SimpleTrack(9, "Still Water", "Luna Eclipse · Monochrome Tape", "5:04", Color(0xFF525252), Color(0xFF262626)),
    SimpleTrack(10, "Fade to Black", "Luna Eclipse · Nocturne", "3:48", Color(0xFF262626), Color(0xFF000000))
)

internal fun totalDurationText(tracks: List<SimpleTrack>): String {
    var total = 0
    tracks.forEach { t ->
        val parts = t.dur.split(":")
        total += parts[0].toInt() * 60 + parts[1].toInt()
    }
    return "%d:%02d".format(total / 60, total % 60)
}

/* ---------------- shared: 3-bar equalizer bounce (800ms, 200ms stagger) -------- */
@Composable
internal fun EqBars3() {
    val t = rememberInfiniteTransition(label = "eq")
    Row(
        Modifier.width(24.dp).height(16.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)
    ) {
        listOf(0, 200, 400).forEach { delayMs ->
            val phase by t.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(400, delayMillis = delayMs, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "eq$delayMs"
            )
            Canvas(Modifier.width(3.dp).height(16.dp)) {
                val h = (4f + 10f * phase).dp.toPx()
                drawRoundRect(
                    Color.White,
                    topLeft = Offset(0f, size.height - h),
                    size = Size(3.dp.toPx(), h),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
            }
        }
    }
}

/* ---------------- shared: action row — Shuffle / Play / Add ------------------- */
@Composable
internal fun HeroActionRow(
    shuffleOn: Boolean,
    playing: Boolean,
    added: Boolean,
    rowHeight: androidx.compose.ui.unit.Dp = 44.dp,
    onShuffle: () -> Unit,
    onPlay: () -> Unit,
    onAdd: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(rowHeight),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Shuffle — left pill 24/10/10/24, active → white / full pill
        Row(
            Modifier
                .weight(1f)
                .height(rowHeight)
                .clip(
                    if (shuffleOn) RoundedCornerShape(24.dp)
                    else RoundedCornerShape(24.dp, 10.dp, 10.dp, 24.dp)
                )
                .background(if (shuffleOn) Color.White else PgTile)
                .xsPress(0.96f, CircleShape, onClick = onShuffle)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Outlined.Shuffle,
                contentDescription = null,
                tint = if (shuffleOn) Color.Black else PgInk,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                "Shuffle",
                color = if (shuffleOn) Color.Black else PgInk,
                fontSize = 12.2.sp,
                fontWeight = if (shuffleOn) FontWeight.SemiBold else FontWeight.Medium,
                fontFamily = XsMono,
                letterSpacing = 0.5.sp
            )
        }
        // Play — solid white r12 ↔ Pause
        Row(
            Modifier
                .weight(1f)
                .height(rowHeight)
                .clip(if (playing) RoundedCornerShape(24.dp) else RoundedCornerShape(12.dp))
                .background(Color.White)
                .xsPress(0.96f, CircleShape, onClick = onPlay)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                if (playing) "Pause" else "Play",
                color = Color.Black,
                fontSize = 12.2.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = XsMono,
                letterSpacing = 0.5.sp
            )
        }
        // Add — right pill 10/24/24/10, active → white + "Added"
        Row(
            Modifier
                .weight(1f)
                .height(rowHeight)
                .clip(
                    if (added) RoundedCornerShape(24.dp)
                    else RoundedCornerShape(10.dp, 24.dp, 24.dp, 10.dp)
                )
                .background(if (added) Color.White else PgTile)
                .xsPress(0.96f, CircleShape, onClick = onAdd)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                if (added) Icons.Outlined.Check else Icons.Outlined.Add,
                contentDescription = null,
                tint = if (added) Color.Black else PgInk,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                if (added) "Added" else "Add",
                color = if (added) Color.Black else PgInk,
                fontSize = 12.2.sp,
                fontWeight = if (added) FontWeight.SemiBold else FontWeight.Medium,
                fontFamily = XsMono,
                letterSpacing = 0.5.sp
            )
        }
    }
}

/* ---------------- shared: flat track row -------------------------------------- */
@Composable
internal fun SongListRow(
    track: SimpleTrack,
    active: Boolean,
    playing: Boolean,
    onClick: () -> Unit,
    onMenu: (Offset) -> Unit,
    onLongPress: () -> Unit
) {
    var anchor by remember { mutableStateOf(Offset.Zero) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .pointerInput(track.id) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongPress() }
                )
            }
            .background(if (active) Color.White.copy(alpha = 0.05f) else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 24px num / eq bars when active + playing
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) {
            if (active && playing) {
                EqBars3()
            } else {
                Text(
                    "%02d".format(track.id),
                    color = if (active) Color.White else PgMuted,
                    fontSize = 12.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    fontFamily = XsMono
                )
            }
        }
        // 44px art r11 grey gradient + music icon
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.linearGradient(listOf(track.gA, track.gB))),
            contentAlignment = Alignment.Center
        ) {
            val art = rememberSongArt(track.song)
            if (art != null) {
                androidx.compose.foundation.Image(
                    bitmap = art,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().xvoxOriginalColors()
                )
            } else {
                Icon(
                    Icons.Outlined.MusicNote,
                    contentDescription = null,
                    tint = Color(0xCCFFFFFF),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (active) Color.White else Color(0xEBF4F4F4),
                fontSize = 14.7.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = XsSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                track.sub,
                color = PgMuted,
                fontSize = 12.5.sp,
                fontFamily = XsSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            track.dur,
            color = PgMuted,
            fontSize = 12.2.sp,
            fontFamily = XsMono,
            modifier = Modifier.padding(end = 4.dp)
        )
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .onGloballyPositioned { anchor = it.boundsInWindow().center }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onMenu(anchor) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = "More options for ${track.title}",
                tint = Color(0x7AF4F4F4),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/* ---------------- shared: 40px header icon button ----------------------------- */
@Composable
internal fun HeaderIcon(
    icon: ImageVector,
    desc: String,
    shape: RoundedCornerShape,
    tint: Color = PgInk,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(40.dp)
            .clip(shape)
            .background(PgTile)
            .xsPress(0.94f, shape, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(17.dp))
    }
}

/* =====================================================================
   ALL SONGS PAGE
   ===================================================================== */
@Composable
internal fun AllSongsScreen(
    label: String = "ALL SONGS",
    onClose: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    tracks: List<SimpleTrack> = SampleTracks,
    onPlayTrack: ((Int) -> Unit)? = null
) {
    val nav = LocalXvoxNav.current
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    var shuffleOn by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var current by remember { mutableIntStateOf(1) }
    var added by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf("") }
    var toastVisible by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Int?>(null) }
    var menuAnchor by remember { mutableStateOf(Offset.Zero) }
    val spin = remember { Animatable(0f) }

    // when rows are real library songs, active/playing follow the real player
    val live = onPlayTrack != null
    val liveId = XvoxPlayer.current?.id
    val curId = if (live) (tracks.firstOrNull { liveId != null && it.song?.id == liveId }?.id ?: -1) else current
    val isPlaying = if (live) XvoxPlayer.isPlaying else playing

    val meta = "${tracks.size} TRACKS • ${totalDurationText(tracks)}"
    val titleSize = (config.screenWidthDp * 0.038f).coerceIn(23.2f, 29.6f).sp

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
    // context menu closes on scroll
    LaunchedEffect(menuFor) {
        if (menuFor != null) {
            snapshotFlow { scroll.value }.drop(1).collect { menuFor = null }
        }
    }

    Box(Modifier.fillMaxSize().background(PgBg)) {
        Column(Modifier.fillMaxSize()) {
            // Sticky 64px header — scrim rgba(0,0,0,.86) once scrolled
            val scrolled by remember { derivedStateOf { scroll.value > 8 } }
            val headerBg by animateFloatAsState(if (scrolled) 0.86f else 0f, tween(220), label = "hdrBg")
            Box(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(64.dp)
                    .background(Color.Black.copy(alpha = headerBg))
                    .padding(horizontal = 14.dp)
            ) {
                Row(
                    Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeaderIcon(Icons.Outlined.ArrowBack, "Go back", RoundedCornerShape(20.dp, 10.dp, 10.dp, 10.dp), onClick = onClose)
                    Text(
                        label.uppercase(),
                        color = PgInk,
                        fontSize = titleSize,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = XsDisplay,
                        letterSpacing = 0.7.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 6.dp)
                    )
                    // refresh — 580ms 360° spin on tap
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PgTile)
                            .xsPress(0.94f, RoundedCornerShape(10.dp)) {
                                scope.launch {
                                    spin.snapTo(0f)
                                    spin.animateTo(1f, tween(580))
                                }
                                fire("Library refreshed")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = "Refresh",
                            tint = PgInk,
                            modifier = Modifier
                                .size(17.dp)
                                .rotate(spin.value * 360f)
                        )
                    }
                    HeaderIcon(Icons.Outlined.Share, "Share", RoundedCornerShape(10.dp, 20.dp, 10.dp, 10.dp)) {
                        fire("Link copied")
                    }
                }
            }

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(bottom = 120.dp)
            ) {
                // hero meta
                Text(
                    meta,
                    color = PgMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = XsMono,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp)
                )
                // action row
                Box(Modifier.padding(horizontal = 14.dp)) {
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
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))

                Column(
                    Modifier.padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    tracks.forEachIndexed { idx, t ->
                        SongListRow(
                            track = t,
                            active = t.id == curId,
                            playing = isPlaying,
                            onClick = {
                                if (live) {
                                    if (curId == t.id) XvoxPlayer.toggle() else onPlayTrack?.invoke(idx)
                                } else {
                                    if (current == t.id) playing = !playing
                                    else {
                                        current = t.id
                                        playing = true
                                    }
                                }
                            },
                            onMenu = { offset ->
                                menuAnchor = offset
                                menuFor = if (menuFor == t.id) null else t.id
                            },
                            onLongPress = { nav.onSongOptions(t.title, t.sub) }
                        )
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
                    modifier = Modifier.fillMaxWidth().padding(bottom = 64.dp)
                )
            }
        }

        // anchored context menu — 196px r16 #181818, scale .94→1, flips near bottom
        val menuTrack = tracks.firstOrNull { it.id == menuFor }
        if (menuTrack != null) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { menuFor = null }
                        )
                )
                val metrics = with(density) {
                    val menuW = 196.dp.toPx()
                    val menuH = 172.dp.toPx()
                    val screenH = config.screenHeightDp.dp.toPx()
                    val flip = menuAnchor.y + menuH > screenH - 24.dp.toPx()
                    val x = (menuAnchor.x - menuW + 17.dp.toPx()).coerceAtLeast(10.dp.toPx())
                    val y = if (flip) menuAnchor.y - menuH - 10.dp.toPx() else menuAnchor.y + 24.dp.toPx()
                    Triple(x, y, menuW)
                }
                val (mx, my, mw) = metrics
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180, easing = XsSpring)),
                    modifier = Modifier.offset { IntOffset(mx.roundToInt(), my.roundToInt()) }
                ) {
                    Column(
                        Modifier
                            .width(with(density) { mw.toDp() })
                            .clip(RoundedCornerShape(16.dp))
                            .background(PgTile)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        MenuRow("Play Next") { menuFor = null; fire("Play next set") }
                        MenuRow("Add to Playlist") { menuFor = null; fire("Added to playlist") }
                        MenuRow("Share Track") { menuFor = null; fire("Link copied") }
                        MenuRow("Go to Artist") {
                            menuFor = null
                            onClose()
                            onOpenArtist(menuTrack.sub.substringBefore(" ·"))
                        }
                    }
                }
            }
        }

        XvoxToastPill(
            message = toast,
            visible = toastVisible,
            bg = PgTile,
            borderColor = Color.Transparent,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )
    }
}

@Composable
private fun MenuRow(text: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed) Color.White.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(text, color = PgInk, fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = XsSans)
    }
}
