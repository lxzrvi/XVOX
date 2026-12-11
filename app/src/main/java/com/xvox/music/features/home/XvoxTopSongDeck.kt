package com.xvox.music.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.core.model.Song
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The "top songs" area, rebuilt from the Atelier prototype: a card deck that sits in a hero band
 * above a blurred copy of the same covers, riding on critically damped springs.
 *
 * Everything the prototype did is here — the four card styles, the metric set, the pose table,
 * the aura, the two blur layers, the fade mask and the finger-linked drag — with two changes that
 * only exist inside XVOX: the cards are real songs from the library (so a tap starts playback and
 * the cover comes from XvoxSongArtwork) and the prototype's ambient AudioTrack pad is gone, because
 * the app already has a player and a second drone would fight it.
 */

/** The four ways the deck can hold its cards. */
enum class DeckStyle(val label: String) {
    SILK("Silk"),
    FAN("Fan"),
    WAVE("Wave"),
    PILL("Pill");

    fun next(): DeckStyle = entries[(ordinal + 1) % entries.size]
}

/**
 * Every size the deck needs, derived from the band it is given. The card is 220 x 390 before
 * scaling, exactly like the prototype, and the hero band is 40% of the deck's height.
 */
internal class DeckMetrics(val vw: Float, val vh: Float, val style: DeckStyle) {
    val sc: Float = min(min(1f, (vw - 24f) / 238f), vh * .56f / 390f).coerceIn(.6f, 1.04f)
    val cw: Float = 220f * sc
    val ch: Float = 390f * sc
    val hero: Float = vh * .4f
    val wc: Float = min(vw * .68f, 420f)
    val wn: Float = wc * .16f
    val gp: Float = wc * .03f
    val hc: Float = min(vh * .62f, wc * 1.12f)
    val step: Float = cw * .74f
}

/** Position springs. Two values: which card is focused, and how far the deck has travelled. */
private class DeckState {
    var pos by mutableFloatStateOf(0f)
    var target by mutableIntStateOf(0)
    var pvel by mutableFloatStateOf(0f)
    var focus by mutableFloatStateOf(0f)
    var fvel by mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)

    fun settle(dt: Float) {
        fvel += (170f * (focus - target) - 26f * fvel) * dt
        focus += fvel * dt
        pvel += (120f * (target - pos) - 22f * pvel) * dt
        pos += pvel * dt
    }
}

/** Where one card sits: dip, rotation, sideways sway and corner morph, per style. */
private class DeckPose(
    val x: Float,
    val y: Float,
    val rotation: Float,
    val scale: Float,
    val corner: Float,
    val alpha: Float
)

private fun poseOf(index: Int, m: DeckMetrics, state: DeckState): DeckPose {
    val d = index - state.pos
    val a = abs(d)
    val fade = (1f - a * .3f).coerceIn(0f, 1f)
    return when (m.style) {
        DeckStyle.SILK -> DeckPose(
            x = d * m.step * .42f,
            y = -exp(-a * 1.15f) * min(8f, m.ch * .02f) + a * 6f,
            rotation = 0f,
            scale = 1f - a * .1f,
            corner = 26f,
            alpha = fade
        )
        DeckStyle.FAN -> DeckPose(
            x = 0f,
            y = -a * 10f,
            rotation = (d * 1.15f).coerceIn(-3.6f, 3.6f),
            scale = 1f - a * .06f,
            corner = 26f,
            alpha = fade
        )
        DeckStyle.WAVE -> DeckPose(
            x = sin(d * 1.15f) * min(11f, m.ch * .028f),
            y = -a * 8f,
            rotation = (d * .8f).coerceIn(-4f, 4f),
            scale = 1f - a * .07f,
            corner = 26f,
            alpha = fade
        )
        DeckStyle.PILL -> DeckPose(
            x = 0f,
            y = -a * 12f,
            rotation = 0f,
            scale = 1f - a * .05f,
            corner = androidx.compose.ui.graphics.lerp(m.wn / 2f, m.wc / 2f, fade),
            alpha = fade
        )
    }
}

/**
 * The deck. Cards are drawn in z-order and given their pose by [poseOf]; dragging moves the whole
 * stack, releasing it snaps to the nearest card with its own momentum carried into the spring.
 */
@Composable
fun XvoxTopSongDeck(
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onPlay: (Song) -> Unit,
    onLongClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    if (songs.isEmpty()) return
    var style by remember { mutableStateOf(DeckStyle.SILK) }
    val state = remember { DeckState() }
    val accent = com.xvox.music.core.design.theme.XvoxTheme.colors.primaryAccent
    val light = com.xvox.music.core.design.theme.XvoxTheme.colors.isLight

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceIn(0f, .032f)
                last = now
                if (!state.dragging) state.settle(dt)
            }
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(392.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(if (light) Color(0xFFF1F2F5) else Color(0xFF0B0C0F))
    ) {
        val density = LocalDensity.current
        val vw = with(density) { maxWidth.toPx() }
        val vh = with(density) { 392.dp.toPx() }
        val m = remember(vw, vh, style) { DeckMetrics(vw, vh, style) }
        // Only the front of the stack is drawn; anything past six cards would be under the fold.
        val maxIndex = min(5, songs.lastIndex)
        val focused = songs.getOrNull(state.target.coerceIn(0, songs.lastIndex))

        DeckAura(accent = accent, style = style)

        // The hero: the focused cover, blurred twice and fading out from the top of the band.
        focused?.let { song ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .align(Alignment.TopCenter)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    // DstIn over this layer only: the blurred covers dissolve downward instead of
                    // ending on a hard edge.
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black,
                                .55f to Color.Black.copy(alpha = .55f),
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                XvoxSongArtwork(
                    artwork = song.artworkUri,
                    requestSize = 320,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(18.dp)
                        .graphicsLayer { alpha = .34f + .44f * state.focus.coerceIn(0f, 1f) }
                )
                XvoxSongArtwork(
                    artwork = song.artworkUri,
                    requestSize = 256,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(6.dp)
                        .graphicsLayer { alpha = .18f + .34f * state.focus.coerceIn(0f, 1f) }
                )
            }
        }

        val swipe = Modifier.pointerInput(songs.size, style, maxIndex) {
            val slop = 10.dp.toPx()
            var travelled = 0f
            detectHorizontalDragGestures(
                onDragStart = { travelled = 0f },
                onDragEnd = {
                    state.dragging = false
                    val guess = (state.pos + state.pvel * .2f).roundToInt()
                    state.target = guess.coerceIn(0, maxIndex)
                    state.pvel = state.pvel.coerceIn(-12f, 12f)
                },
                onDragCancel = {
                    state.dragging = false
                    state.target = state.pos.roundToInt().coerceIn(0, maxIndex)
                },
                onHorizontalDrag = { change, drag ->
                    travelled += abs(drag)
                    if (!state.dragging && travelled < slop) return@detectHorizontalDragGestures
                    state.dragging = true
                    val delta = -drag / m.step
                    state.pos = (state.pos + delta).coerceIn(-.4f, maxIndex + .4f)
                    state.pvel = delta * 60f
                }
            )
        }

        // The deck itself.
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxSize()
                .padding(top = 92.dp)
        ) {
            // Back to front, so the focused card is painted last.
            (0..maxIndex)
                .sortedByDescending { abs(it - state.target) }
                .forEach { index ->
                val song = songs[index]
                val pose = poseOf(index, m, state)
                val focusAmount = (1f - abs(index - state.focus)).coerceIn(0f, 1f)
                val focusedHere = index == state.target
                DeckCard(
                    song = song,
                    accent = accent,
                    current = song.id == currentSongId && isPlaying,
                    focused = focusedHere,
                    pose = pose,
                    focusAmount = focusAmount,
                    cardWidth = m.cw.dp,
                    cardHeight = m.ch.dp,
                    onClick = { onPlay(song) },
                    onLongClick = { onLongClick(song) },
                    gestures = swipe,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }

        // Style switcher and the focused song's name, pinned to the foot of the band.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        focused?.title ?: "",
                        color = if (light) Color(0xFF111114) else Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        focused?.artist?.takeIf { it.isNotBlank() } ?: "Top songs",
                        color = if (light) Color(0xFF6B6F7A) else Color(0xFF9699A5),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                DeckStyleChip(style, accent, light) { style = style.next() }
            }
        }
    }
}

/** The four small dots that pick a card style. */
@Composable
private fun DeckStyleChip(style: DeckStyle, accent: Color, light: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (light) Color(0x14000000) else Color(0x1AFFFFFF))
            .pointerInput(Unit) { detectTapGestures { onClick() } }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            style.label,
            color = if (light) Color(0xFF111114) else Color(0xFFF3F3F5),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.width(6.dp))
        DeckStyle.entries.forEach { entry ->
            Box(
                Modifier
                    .padding(end = 3.dp)
                    .size(if (entry == style) 6.dp else 4.dp, if (entry == style) 6.dp else 4.dp)
                    .clip(CircleShape)
                    .background(if (entry == style) accent else (if (light) Color(0x33000000) else Color(0x33FFFFFF)))
            )
        }
    }
}

/** One card: real cover, the prototype's plate, name and artist on the foot. */
@Composable
private fun DeckCard(
    song: Song,
    accent: Color,
    current: Boolean,
    focused: Boolean,
    pose: DeckPose,
    focusAmount: Float,
    cardWidth: androidx.compose.ui.unit.Dp,
    cardHeight: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    gestures: Modifier,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .width(cardWidth)
            .height(cardHeight)
            .graphicsLayer {
                translationX = pose.x * density
                translationY = pose.y * density
                rotationZ = pose.rotation
                val s = pose.scale + (1f - pose.scale) * focusAmount * .35f
                scaleX = s
                scaleY = s
                alpha = pose.alpha
                shadowElevation = (14f * focusAmount) * density
                shape = RoundedCornerShape(pose.corner.dp)
                clip = false
            }
            .clip(RoundedCornerShape(pose.corner.dp))
            .background(Color(0xFF14161B))
            .pointerInput(song.id) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongClick() }
                )
            }
            .then(gestures)
    ) {
        XvoxSongArtwork(
            artwork = song.artworkUri,
            requestSize = 512,
            modifier = Modifier.fillMaxSize()
        )
        // Foot plate, blurred cover behind a vertical scrim — the same treatment as the hero.
        Box(
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .align(Alignment.BottomCenter)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        .55f to Color.Black.copy(alpha = .55f),
                        1f to Color.Black.copy(alpha = .92f)
                    )
                )
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
        ) {
            Text(
                song.title,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                song.artist.ifBlank { "Unknown artist" },
                color = Color.White.copy(alpha = .62f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            if (current) {
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(4.dp).clip(CircleShape).background(accent))
                    Spacer(Modifier.width(5.dp))
                    Text("Playing", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (focused) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(pose.corner.dp))
                    .background(Color.Transparent)
                    .border(
                        1.dp,
                        accent.copy(alpha = .5f),
                        RoundedCornerShape(pose.corner.dp)
                    )
            )
        }
    }
}

/** Two soft radial blobs behind the deck; they lean with the focused card. */
@Composable
private fun DeckAura(accent: Color, style: DeckStyle) {
    val light = com.xvox.music.core.design.theme.XvoxTheme.colors.isLight
    val phase = if (style == DeckStyle.WAVE) .7f else .35f
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val first = Offset(size.width * (.3f + phase * .2f), size.height * .3f)
        val second = Offset(size.width * (.78f - phase * .12f), size.height * .72f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = if (light) .16f else .26f), Color.Transparent),
                center = first,
                radius = size.minDimension * .7f
            ),
            radius = size.minDimension * .7f,
            center = first
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    (if (light) Color(0xFF2A2C33) else Color.White).copy(alpha = if (light) .07f else .07f),
                    Color.Transparent
                ),
                center = second,
                radius = size.minDimension * .55f
            ),
            radius = size.minDimension * .55f,
            center = second
        )
    }
}
