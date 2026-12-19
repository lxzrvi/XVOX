package com.xvox.music.prototype

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* =====================================================================
   VAULT DASHBOARD — local listening stats
   opens from profile "Check dashboard". Top profile card with
   backdrop pattern, 3 stat tiles, Top 3, fav artist / playlist
   cycling cards, top folders, Share + two-tap Reset footer.
   ===================================================================== */

private val VdCard = Color(0xFF0A0A0A)
private val VdTile = Color(0xFF121212)
private val VdHairline = Color(0xFF242424)
private val VdHairlineHi = Color(0xFF3A3A3A)
private val VdInk = Color(0xFFF4F4F4)
private val VdSub = Color(0xFF8E8E93)

private data class TopSong(val rank: String, val title: String, val artist: String, var plays: Int)
private data class FavArtist(val name: String, val plays: Int, val hours: String)
private data class TopPlaylist(val name: String, val hours: String, val tracks: String)
private data class TopFolder(val path: String, val clock: String, val hours: String, val metric: String)

@Composable
fun VaultDashboardScreen(onClose: () -> Unit = {}) {
    val config = LocalConfiguration.current
    val wide = config.screenWidthDp >= 640
    val clipboard = LocalClipboardManager.current

    val topThree = remember {
        mutableStateListOf(
            TopSong("01", "SWIM", "BTS", 84),
            TopSong("02", "Risk It All", "Bruno Mars", 69),
            TopSong("03", "Self Aware", "Temper City", 54)
        )
    }
    val artists = remember {
        listOf(
            FavArtist("BTS", 112, "9.4h"),
            FavArtist("Bruno Mars", 88, "7.1h"),
            FavArtist("Temper City", 63, "5.2h")
        )
    }
    val playlists = remember {
        listOf(
            TopPlaylist("Midnight Loop", "14.8h", "64 trk"),
            TopPlaylist("Lossless Drive", "11.2h", "48 trk"),
            TopPlaylist("Late Static", "8.6h", "37 trk")
        )
    }
    val folders = remember {
        listOf(
            TopFolder("/FLAC/NIGHT", "23:15", "16.4h", "312 trk"),
            TopFolder("/WAV/DRIVE", "18:40", "12.1h", "228 trk"),
            TopFolder("/MP3/LOFI", "01:20", "8.7h", "194 trk")
        )
    }

    var selectedSong by remember { mutableIntStateOf(0) }
    var artistIndex by remember { mutableIntStateOf(0) }
    var playlistIndex by remember { mutableIntStateOf(0) }
    var folderIndex by remember { mutableIntStateOf(0) }

    var inlineFeedback by remember { mutableStateOf("LOCAL VAULT") }
    var inlineHot by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf("") }
    var toastVisible by remember { mutableStateOf(false) }

    var resetArmed by remember { mutableStateOf(false) }
    var shareLabel by remember { mutableStateOf("Share") }
    var resetLabel by remember { mutableStateOf("Reset") }

    fun setFeedback(msg: String, showToast: Boolean = false) {
        inlineFeedback = msg
        inlineHot = true
        if (showToast) {
            toast = msg
            toastVisible = true
        }
    }

    LaunchedEffect(inlineHot) {
        if (inlineHot) {
            kotlinx.coroutines.delay(2200)
            inlineFeedback = "LOCAL VAULT"
            inlineHot = false
        }
    }
    LaunchedEffect(toastVisible) {
        if (toastVisible) {
            kotlinx.coroutines.delay(2000)
            toastVisible = false
        }
    }
    LaunchedEffect(resetArmed) {
        if (resetArmed) {
            kotlinx.coroutines.delay(3000)
            if (resetArmed) {
                resetArmed = false
                resetLabel = "Reset"
            }
        }
    }

    val activeFolder = folders[folderIndex]
    val peakTime = activeFolder.clock

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 24.dp, bottom = 24.dp)
                .widthIn(max = 440.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            /* ---------- 1. top profile & hours summary ---------- */
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(44.dp, 44.dp, 26.dp, 26.dp))
                    .background(VdCard)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box {
                    // backdrop pattern: radial glow + 12px stripe rhythm, masked fade-down
                    Box(
                        Modifier
                            .matchParentSize()
                            .drawPattern()
                    )
                    Column {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("xvox", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = XsSans)
                                    Text("@aarav", color = VdSub, fontSize = 11.sp, fontFamily = XsMono)
                                }
                                Text(
                                    inlineFeedback,
                                    color = if (inlineHot) Color.White else VdSub,
                                    fontSize = 11.sp,
                                    fontFamily = XsMono,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Row(
                                Modifier
                                    .clip(CircleShape)
                                    .background(VdTile)
                                    .border(1.dp, VdHairline, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Outlined.RadioButtonChecked, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                Text("OFFLINE", color = Color.White, fontSize = 11.sp, fontFamily = XsMono)
                            }
                        }
                    }
                }

                // compact stat tiles
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Peak Time", peakTime, Modifier.weight(1f))
                    StatTile("Total Hours", "42.6h", Modifier.weight(1f))
                    StatTile("Offline", "1,284", Modifier.weight(1f))
                }
            }

            /* ---------- 2. top 3 ---------- */
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(VdCard)
                    .border(1.dp, VdHairline, RoundedCornerShape(28.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "TOP 3",
                        color = VdSub,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = XsMono,
                        letterSpacing = 1.1.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${topThree.sumOf { it.plays }} PLAYS",
                        color = VdSub,
                        fontSize = 11.sp,
                        fontFamily = XsMono
                    )
                }
                topThree.forEachIndexed { idx, song ->
                    val isSelected = idx == selectedSong
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    val sc by animateFloatAsState(if (pressed) 0.985f else 1f, tween(180), label = "topSongPress")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .scale(sc)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSelected) Color(0xFF161616) else VdTile)
                            .border(1.dp, if (isSelected) Color.White else VdHairline, RoundedCornerShape(18.dp))
                            .clickable(interactionSource = source, indication = null) {
                                if (selectedSong == idx) {
                                    song.plays += 1
                                    setFeedback("#${song.rank} ${song.title.uppercase()} • ${song.plays} PLAYS (+1)")
                                } else {
                                    selectedSong = idx
                                    setFeedback("#${song.rank} ${song.title.uppercase()} • ${song.plays} PLAYS")
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            song.rank,
                            color = if (isSelected) Color.White else VdSub,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = XsMono
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(start = 10.dp)
                        ) {
                            Text(
                                song.title,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = XsSans,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            song.artist,
                            color = VdSub,
                            fontSize = 11.sp,
                            fontFamily = XsSans,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 78.dp).padding(end = 8.dp)
                        )
                        Text(
                            "${song.plays} plays",
                            color = if (isSelected) Color.White else VdSub,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            fontFamily = XsMono
                        )
                    }
                }
            }

            /* ---------- 3. fav artist & top playlist ---------- */
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val artist = artists[artistIndex]
                CycleCard(
                    label = "Most Fav Artist",
                    name = artist.name,
                    metric = "${artist.plays} plays • ${artist.hours}",
                    slot = "%02d/%02d".format(artistIndex + 1, artists.size),
                    icon = { Icon(Icons.Outlined.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.weight(1f),
                    onClick = {
                        artistIndex = (artistIndex + 1) % artists.size
                        val item = artists[artistIndex]
                        setFeedback("ARTIST: ${item.name.uppercase()} • ${item.hours}")
                    }
                )
                val playlist = playlists[playlistIndex]
                CycleCard(
                    label = "Most Played Playlist",
                    name = playlist.name,
                    metric = "${playlist.hours} • ${playlist.tracks}",
                    slot = "%02d/%02d".format(playlistIndex + 1, playlists.size),
                    icon = { Icon(Icons.Outlined.PlaylistPlay, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.weight(1f),
                    onClick = {
                        playlistIndex = (playlistIndex + 1) % playlists.size
                        val item = playlists[playlistIndex]
                        setFeedback("PLAYLIST: ${item.name.uppercase()} • ${item.hours}")
                    }
                )
            }

            /* ---------- 4. top folders ---------- */
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(VdCard)
                    .border(1.dp, VdHairline, RoundedCornerShape(28.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "TOP FOLDERS",
                        color = VdSub,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = XsMono,
                        letterSpacing = 1.1.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(activeFolder.path, color = VdSub, fontSize = 11.sp, fontFamily = XsMono, maxLines = 1)
                }
                folders.forEachIndexed { idx, folder ->
                    val isSelected = idx == folderIndex
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    val sc by animateFloatAsState(if (pressed) 0.985f else 1f, tween(180), label = "topFolderPress")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .scale(sc)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSelected) Color(0xFF161616) else VdTile)
                            .border(1.dp, if (isSelected) Color.White else VdHairline, RoundedCornerShape(18.dp))
                            .clickable(interactionSource = source, indication = null) {
                                folderIndex = idx
                                setFeedback("${folder.path} • ${folder.clock} • ${folder.hours}")
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(VdCard)
                                .border(1.dp, VdHairline, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else VdSub,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            folder.path,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = XsMono,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(folder.clock, color = VdSub, fontSize = 11.sp, fontFamily = XsMono)
                        Text(
                            folder.hours,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            fontFamily = XsMono
                        )
                        if (wide) {
                            Text(folder.metric, color = VdSub, fontSize = 11.sp, fontFamily = XsMono)
                        }
                    }
                }
            }

            /* ---------- 5. footer actions ---------- */
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            ) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(VdHairline))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shareSource = remember { MutableInteractionSource() }
                    val sharePressed by shareSource.collectIsPressedAsState()
                    Row(
                        Modifier
                            .scale(if (sharePressed) 0.96f else 1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(interactionSource = shareSource, indication = null) {
                                val summary = buildString {
                                    append("xvox • Peak ${activeFolder.clock} • 42.6h • 1,284 tracks")
                                    append(" | Top 3: ")
                                    append(topThree.joinToString(" • ") { "${it.rank} ${it.title} (${it.plays} plays)" })
                                    append(" | Artist: ${artists[artistIndex].name} (${artists[artistIndex].plays} plays, ${artists[artistIndex].hours})")
                                    append(" | Playlist: ${playlists[playlistIndex].name} (${playlists[playlistIndex].hours}, ${playlists[playlistIndex].tracks})")
                                    append(" | Folder: ${activeFolder.path} (${activeFolder.clock}, ${activeFolder.hours}, ${activeFolder.metric})")
                                }
                                clipboard.setText(AnnotatedString(summary))
                                shareLabel = "Copied"
                                setFeedback("COPIED TO CLIPBOARD", true)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, tint = VdSub, modifier = Modifier.size(16.dp))
                        Text(shareLabel, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = XsSans)
                    }
                    LaunchedEffect(shareLabel) {
                        if (shareLabel != "Share") {
                            kotlinx.coroutines.delay(1800)
                            shareLabel = "Share"
                        }
                    }

                    Box(Modifier.padding(horizontal = 14.dp).height(16.dp).width(1.dp).background(VdHairline))

                    val resetSource = remember { MutableInteractionSource() }
                    val resetPressed by resetSource.collectIsPressedAsState()
                    Row(
                        Modifier
                            .scale(if (resetPressed) 0.96f else 1f)
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (resetArmed) Modifier
                                    .border(1.dp, VdHairlineHi, RoundedCornerShape(12.dp))
                                else Modifier
                            )
                            .clickable(interactionSource = resetSource, indication = null) {
                                if (!resetArmed) {
                                    resetArmed = true
                                    resetLabel = "Tap Reset"
                                    setFeedback("TAP RESET AGAIN", true)
                                } else {
                                    resetArmed = false
                                    resetLabel = "Reset"
                                    topThree[0] = TopSong("01", "SWIM", "BTS", 84)
                                    topThree[1] = TopSong("02", "Risk It All", "Bruno Mars", 69)
                                    topThree[2] = TopSong("03", "Self Aware", "Temper City", 54)
                                    selectedSong = 0
                                    artistIndex = 0
                                    playlistIndex = 0
                                    folderIndex = 0
                                    setFeedback("RESTORED DEFAULTS", true)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, tint = VdSub, modifier = Modifier.size(16.dp))
                        Text(
                            resetLabel,
                            color = if (resetArmed) Color.White else VdSub,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = XsSans
                        )
                    }
                }
            }
        }

        XvoxToastPill(
            message = toast,
            visible = toastVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
        )
    }
}

/* subtle 12px stripe + radial glow backdrop, fade-masked downward */
private fun Modifier.drawPattern(): Modifier = this.then(
    Modifier.drawBehind {
        drawRect(Color.White.copy(alpha = 0.02f))
        val stripeW = 1f
        val step = 12.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(
                Color.White.copy(alpha = 0.045f),
                Offset(x, 0f),
                Offset(x, size.height * 0.68f),
                strokeWidth = stripeW
            )
            x += step
        }
        drawRect(
            Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.09f),
                0.28f to Color.White.copy(alpha = 0.02f),
                0.56f to Color.Transparent,
                center = Offset(size.width * 0.82f, size.height * 0.24f),
                radius = size.width * 0.7f
            )
        )
        drawRect(
            Brush.verticalGradient(
                0f to Color(0x610A0A0A),
                0.78f to Color(0xE00A0A0A),
                1f to VdCard,
                startY = 0f,
                endY = size.height
            )
        )
    }
)

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(VdTile)
            .border(1.dp, VdHairline, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label.uppercase(), color = VdSub, fontSize = 10.sp, fontFamily = XsMono, letterSpacing = 0.8.sp, maxLines = 1)
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = XsMono)
    }
}

@Composable
private fun CycleCard(
    label: String,
    name: String,
    metric: String,
    slot: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.96f else 1f, tween(180), label = "cyclePress")
    Column(
        modifier
            .scale(sc)
            .clip(RoundedCornerShape(28.dp))
            .background(VdCard)
            .border(1.dp, VdHairline, RoundedCornerShape(28.dp))
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label.uppercase(),
                color = VdSub,
                fontSize = 10.sp,
                fontFamily = XsMono,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(VdTile)
                    .border(1.dp, VdHairline, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) { icon() }
        }
        Spacer(Modifier.height(28.dp))
        Text(
            name,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = XsSans,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                metric,
                color = VdSub,
                fontSize = 11.sp,
                fontFamily = XsMono,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(slot, color = VdSub, fontSize = 10.sp, fontFamily = XsMono)
        }
    }
}
