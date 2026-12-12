package com.xvox.music.features.home

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.core.ui.overlay.LocalXvoxOverlayController
import com.xvox.music.player.playback.MainPlayerViewModel
import kotlinx.coroutines.launch

/** Everything one opening of the Material song sheet can do. */
class XvoxMaterialSongRequest(
    val song: Song,
    val liked: Boolean,
    val onPlay: () -> Unit,
    val onLiked: () -> Unit,
    val onShare: () -> Unit,
    val onAddQueue: () -> Unit,
    val onPlayNext: () -> Unit,
    val onPlaylist: () -> Unit,
    val onDelete: () -> Unit,
    val onRingtone: () -> Unit,
    val onEdit: () -> Unit,
    val loadInfo: ((SongInfo) -> Unit) -> Unit,
    /** Entry-point specific actions: select, remove from playlist / recent / queue… */
    val extras: List<Pair<String, () -> Unit>> = emptyList()
)

/** Set [request] from anywhere; [XvoxMaterialSongSheetHost] draws it above the whole app. */
object XvoxMaterialSongSheet {
    var request by mutableStateOf<XvoxMaterialSongRequest?>(null)
}

/**
 * Opens the sheet for a song from places that have no menu plumbing of their own (Material home,
 * player queue). Arguments: the song, an optional replacement for "Play", extra actions.
 */
@Composable
fun rememberMaterialSongOptions(
    playerViewModel: MainPlayerViewModel,
    viewModel: HomeViewModel
): (Song, (() -> Unit)?, List<Pair<String, () -> Unit>>) -> Unit {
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
    return { song, onPlay, extras ->
        val library = viewModel.state.value
        showSongOptionsOverlay(
            overlays = overlays,
            context = context,
            song = song,
            isLiked = song.id in library.likedSongIds,
            viewModel = viewModel,
            playerViewModel = playerViewModel,
            playlists = library.playlists,
            songs = library.songs,
            deleteLauncher = deleteLauncher,
            onPendingDelete = { pendingDelete = it },
            material = true,
            onPlayOverride = onPlay,
            extraActions = extras
        )
    }
}

private class SheetColors(
    val sheet: Color, val text: Color, val muted: Color,
    val container: Color, val onContainer: Color,
    val neutral: Color, val onNeutral: Color,
    val soft: Color, val onSoft: Color,
    val strong: Color, val onStrong: Color,
    val error: Color, val onError: Color,
    val track: Color, val primary: Color, val onPrimary: Color
)

/** Tonal palette from the theme accent; a grey accent gives the monochrome version. */
private fun sheetColors(accent: Color, light: Boolean): SheetColors {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    val h = hsv[0]
    val t = (h + 80f) % 360f
    val k = if (hsv[1] < .12f) 0f else 1f
    fun tone(hue: Float, s: Float, v: Float) =
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, s * k, v)))
    return if (light) {
        SheetColors(
            sheet = tone(h, .03f, .98f), text = tone(h, .12f, .11f), muted = tone(h, .12f, .36f),
            container = tone(h, .14f, .98f), onContainer = tone(h, .62f, .45f),
            neutral = tone(h, .05f, .91f), onNeutral = tone(h, .28f, .34f),
            soft = tone(t, .14f, .98f), onSoft = tone(t, .30f, .36f),
            strong = tone(t, .25f, .45f), onStrong = Color.White,
            error = Color(0xFFFFDAD6), onError = Color(0xFF93000A),
            track = tone(h, .03f, .90f), primary = tone(h, .55f, .57f), onPrimary = Color.White
        )
    } else {
        SheetColors(
            sheet = tone(h, .12f, .11f), text = tone(h, .03f, .95f), muted = tone(h, .08f, .72f),
            container = tone(h, .45f, .33f), onContainer = tone(h, .14f, 1f),
            neutral = tone(h, .14f, .22f), onNeutral = tone(h, .08f, .92f),
            soft = tone(t, .30f, .32f), onSoft = tone(t, .14f, .98f),
            strong = tone(t, .20f, .86f), onStrong = tone(t, .55f, .22f),
            error = Color(0xFF5C1D1B), onError = Color(0xFFFFDAD6),
            track = tone(h, .12f, .18f), primary = tone(h, .32f, 1f), onPrimary = tone(h, .70f, .24f)
        )
    }
}

/** A big tonal button whose corners tighten while it is held. */
@Composable
private fun SheetButton(
    fill: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    radius: Dp = 28.dp,
    icon: Int? = null,
    label: String? = null,
    iconSize: Dp = 20.dp,
    textSize: Int = 14,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        if (pressed) 14.dp else radius,
        spring(dampingRatio = .65f, stiffness = Spring.StiffnessMedium),
        label = "sheetCorner"
    )
    val colour by animateColorAsState(fill, label = "sheetFill")
    Row(
        modifier
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(colour)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.let { Icon(painterResource(it), contentDescription = label, tint = ink, modifier = Modifier.size(iconSize)) }
        if (label != null) {
            if (icon != null) Spacer(Modifier.width(9.dp))
            Text(label, color = ink, fontSize = textSize.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun XvoxMaterialSongSheetHost() {
    val request = XvoxMaterialSongSheet.request ?: return
    key(request) { SongSheet(request) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongSheet(request: XvoxMaterialSongRequest) {
    val theme = XvoxTheme.colors
    val c = sheetColors(theme.primaryAccent, theme.isLight)
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var liked by remember { mutableStateOf(request.liked) }
    var infoTab by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(quickSongInfo(request.song)) }
    LaunchedEffect(Unit) { request.loadInfo { info = it } }

    fun close() {
        if (XvoxMaterialSongSheet.request === request) XvoxMaterialSongSheet.request = null
    }

    // Slide the sheet away first, then run the action.
    fun act(action: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion {
            close()
            action()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { close() },
        sheetState = state,
        // Material 3 Expressive sheet: the larger expressive corner shape and its own handle.
        shape = androidx.compose.material3.BottomSheetDefaults.ExpandedShape,
        containerColor = c.sheet,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 18.dp, bottom = 18.dp)
                    .size(32.dp, 4.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                    .background(c.text.copy(alpha = .8f))
            )
        }
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                XvoxSongArtwork(
                    artwork = request.song.artworkUri,
                    requestSize = 256,
                    modifier = Modifier.size(66.dp).clip(RoundedCornerShape(22.dp))
                )
                val short = request.song.title.length <= 34
                Text(
                    request.song.title, color = c.text,
                    fontSize = if (short) 25.sp else 16.sp, lineHeight = if (short) 31.sp else 22.sp,
                    maxLines = if (short) 2 else 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                )
                SheetButton(
                    c.neutral.copy(alpha = .55f), c.text, Modifier.size(34.dp, 56.dp),
                    icon = R.drawable.ic_xvox_edit, iconSize = 18.dp
                ) { act(request.onEdit) }
            }
            Spacer(Modifier.height(14.dp))

            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!infoTab) {
                    Row(Modifier.fillMaxWidth().height(66.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetButton(
                            c.container, c.onContainer, Modifier.weight(2f).fillMaxHeight(), radius = 22.dp,
                            icon = R.drawable.ic_xvox_play, label = "Play", textSize = 18
                        ) { act(request.onPlay) }
                        SheetButton(
                            if (liked) c.primary else c.neutral, if (liked) c.onPrimary else c.onNeutral,
                            Modifier.weight(1f).fillMaxHeight(), radius = 33.dp,
                            icon = if (liked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline,
                            iconSize = 26.dp
                        ) { liked = !liked; request.onLiked() }
                        SheetButton(
                            c.container, c.onNeutral, Modifier.weight(1f).fillMaxHeight(), radius = 33.dp,
                            icon = R.drawable.ic_xvox_share, iconSize = 24.dp
                        ) { act(request.onShare) }
                    }
                    Row(Modifier.fillMaxWidth().height(54.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetButton(
                            c.soft, c.onSoft, Modifier.weight(1.5f).fillMaxHeight(),
                            icon = R.drawable.ic_xvox_queue, label = "Add to queue"
                        ) { act(request.onAddQueue) }
                        SheetButton(
                            c.strong, c.onStrong, Modifier.weight(1f).fillMaxHeight(),
                            icon = R.drawable.ic_xvox_queue, label = "Next"
                        ) { act(request.onPlayNext) }
                    }
                    Row(Modifier.fillMaxWidth().height(54.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetButton(
                            c.container, c.onNeutral, Modifier.weight(1f).fillMaxHeight(),
                            icon = R.drawable.ic_xvox_playlist, label = "Playlist"
                        ) { act(request.onPlaylist) }
                        SheetButton(
                            c.error, c.onError, Modifier.weight(1f).fillMaxHeight(),
                            icon = R.drawable.ic_xvox_delete, label = "Delete"
                        ) { act(request.onDelete) }
                    }
                    SheetButton(
                        c.container, c.onNeutral, Modifier.fillMaxWidth().height(54.dp),
                        icon = R.drawable.ic_xvox_music_note, label = "Set as sound"
                    ) { act(request.onRingtone) }
                    request.extras.forEach { (label, action) ->
                        SheetButton(c.neutral, c.onNeutral, Modifier.fillMaxWidth().height(48.dp), label = label) { act(action) }
                    }
                } else {
                    listOf(
                        "Title" to info.title, "Artist" to info.artist, "Album" to info.album,
                        "Album artist" to info.albumArtist, "Genre" to info.genre, "Year" to info.year,
                        "Duration" to info.duration, "Format" to info.format, "Bitrate" to info.bitrate,
                        "Sample rate" to info.sampleRate, "Track" to info.trackNumber,
                        "File name" to info.fileName, "File size" to info.size, "Location" to info.location
                    ).forEach { (name, value) ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.neutral)
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text(name, color = c.muted, fontSize = 12.sp)
                            Text(value, color = c.text, fontSize = 15.sp)
                        }
                    }
                }
            }

            // OPTIONS | INFO
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(c.track).padding(4.dp)
            ) {
                @Composable
                fun RowTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
                    SheetButton(
                        if (selected) c.primary else Color.Transparent,
                        if (selected) c.onPrimary else c.text,
                        modifier, radius = 24.dp,
                        icon = if (label == "INFO") R.drawable.ic_xvox_info else R.drawable.ic_xvox_queue,
                        label = label, onClick = onClick
                    )
                }
                RowTab("OPTIONS", !infoTab, Modifier.weight(1f).fillMaxHeight()) { infoTab = false }
                RowTab("INFO", infoTab, Modifier.weight(1f).fillMaxHeight()) { infoTab = true }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
