// EXACT CODE REPLACE KARO (poori file) - koi extra kaam nahi. Path: app/src/main/java/com/xvox/music/player/nowplaying/XvoxNowPlayingAltLayouts.kt
package com.xvox.music.player.nowplaying

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.shadow
import com.xvox.music.core.ui.blur.xvoxGlassRim
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.drawWithContent
import com.xvox.music.core.ui.icons.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.miniplayer.xvoxShared
import com.xvox.music.features.home.XvoxSongArtwork
import com.xvox.music.player.nowplaying.lyrics.XvoxLyrics
import com.xvox.music.player.playback.RepeatMode
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

/** Callbacks shared by the iOS and Material You layouts (one place, so both stay in sync). */
class XvoxAltNpActions(
    val onClose: () -> Unit,
    val onMore: () -> Unit,
    val onShare: () -> Unit,
    val onToggleLiked: () -> Unit,
    val onShuffle: () -> Unit,
    val onRepeat: () -> Unit,
    val onShuffleLong: () -> Unit,
    val onRepeatLong: () -> Unit,
    val onQueue: () -> Unit,
    val onOutput: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onTogglePlay: () -> Unit,
    val onSeek: (Long) -> Unit,
    val onOpenLyrics: () -> Unit,
    val onCloseLyrics: () -> Unit,
    val onLyricsSettings: () -> Unit,
    /** Opens the BitChord-style three-dot plate hosted by Now Playing itself. */
    val onOpenMenu: () -> Unit,
    /** Material's sleep-timer button, between lyrics and the three dots. */
    val onSleepTimer: () -> Unit = {}
)

/** (modifier, horizontalInset, contentPadding, pageSpacing, corner, depth) -> the shared cover pager. */
typealias XvoxAltArtwork = @Composable (Modifier, Dp, PaddingValues, Dp, Dp, Boolean) -> Unit

private val NoPad = PaddingValues(0.dp)

/** Queue timestamps for the in-player queue list. */
internal fun fmtQueueTime(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

/** The rows of the iOS / Material three-dot panel, in their groups. */
internal fun npMenuRows(
    actions: XvoxAltNpActions,
    song: Song,
    duration: Long,
    isLiked: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    onSleep: (Int?) -> Unit,
    sleepRunning: Boolean = false,
    /** iOS presents Song info as its own card; Material keeps the inline detail lines. */
    onSongInfo: (() -> Unit)? = null
): List<XvoxNpMenuRow> {
    val ext = song.displayName.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" }
    val kbps = if (duration > 0 && song.sizeBytes > 0) (song.sizeBytes * 8L / duration).toInt() else 0
    val details = listOfNotNull(
        "Format: $ext" + if (kbps > 0) " · $kbps kbps" else "",
        if (song.sizeBytes > 0) "Size: %.1f MB".format(song.sizeBytes / 1048576f) else null,
        song.folderName.takeIf { it.isNotBlank() }?.let { "Folder: $it" }
    ).map { text -> text to {} }
    return listOf(
        XvoxNpMenuRow(R.drawable.ic_xvox_share, "Share", 0) { actions.onShare() },
        XvoxNpMenuRow(
            if (isLiked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline,
            if (isLiked) "Unlike" else "Like", 1, active = isLiked
        ) { actions.onToggleLiked() },
        XvoxNpMenuRow(
            R.drawable.ic_xvox_shuffle, "Shuffle", 1, active = isShuffleEnabled,
            subtitle = if (isShuffleEnabled) "On" else "Off", onLongClick = actions.onShuffleLong
        ) { actions.onShuffle() },
        XvoxNpMenuRow(
            if (repeatMode == RepeatMode.ONE) R.drawable.ic_xvox_repeat_one else R.drawable.ic_xvox_repeat,
            "Repeat", 1, active = repeatMode != RepeatMode.OFF,
            subtitle = when (repeatMode) {
                RepeatMode.OFF -> "Off"
                RepeatMode.ONE -> "One song"
                RepeatMode.ALL -> "All songs"
            },
            onLongClick = actions.onRepeatLong
        ) { actions.onRepeat() },
        XvoxNpMenuRow(R.drawable.ic_xvox_ios_lyrics, "Lyrics", 2) { actions.onOpenLyrics() },
        XvoxNpMenuRow(R.drawable.ic_xvox_ios_list, "Queue", 2) { actions.onQueue() },
        XvoxNpMenuRow(R.drawable.ic_xvox_ios_airplay, "Audio output", 2) { actions.onOutput() },
        if (onSongInfo != null) {
            XvoxNpMenuRow(R.drawable.ic_xvox_info, "Song info", 3, subtitle = song.artist) { onSongInfo() }
        } else {
            XvoxNpMenuRow(R.drawable.ic_xvox_info, "Song info", 3, subtitle = song.artist, choices = details)
        },
        XvoxNpMenuRow(
            R.drawable.ic_xvox_timer, "Sleep timer", 3,
            subtitle = if (sleepRunning) "On" else null,
            onSleep = onSleep
        ),
        XvoxNpMenuRow(R.drawable.ic_xvox_settings, "Lyrics settings", 4) { actions.onLyricsSettings() },
        XvoxNpMenuRow(R.drawable.ic_xvox_more, "Layout & background", 4) { actions.onMore() }
    )
}

private fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

// ───────────────────────────── shared building blocks ─────────────────────────────

@Composable
private fun Modifier.xvoxBounceOn(key: Any?): Modifier {
    if (key == null) return this
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) {
            first = false
        } else {
            scale.snapTo(.9f)
            scale.animateTo(1f, spring(dampingRatio = .62f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    return this.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Icon button with a spring press-scale; optional long press (shuffle / repeat sheets). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AltIconButton(
    res: Int,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    iconSize: Dp = size * .52f,
    background: Color = Color.Transparent,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    onLongClick: (() -> Unit)? = null,
    bounceKey: Any? = null,
    onPressedChange: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    LaunchedEffect(pressed) { onPressedChange?.invoke(pressed) }
    val scale by animateFloatAsState(
        if (pressed) .88f else 1f,
        spring(dampingRatio = .7f, stiffness = Spring.StiffnessMediumLow),
        label = "altBtn"
    )
    val halo by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 90 else 320), label = "altHalo")
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(pressed) {
        if (pressed) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
    }
    Box(
        modifier = Modifier
            .size(size)
            .then(modifier)
            .xvoxBounceOn(bounceKey)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind {
                if (halo > 0f && background == Color.Transparent) {
                    drawCircle(tint.copy(alpha = .18f * halo), this.size.minDimension / 2f * (.7f + .3f * halo))
                }
            }
            .clip(shape)
            .background(background)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(res), contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/**
 * Horizontal slider/seek bar. The bar thickens while touched, follows the finger 1:1 and commits
 * on release. [thumbRadius] > 0 draws a round thumb (Material look).
 */
@Composable
private fun AltSlider(
    fraction: Float,
    onCommit: (Float) -> Unit,
    trackColor: Color,
    fillColor: Color,
    modifier: Modifier = Modifier,
    thin: Dp = 5.dp,
    thick: Dp = 10.dp,
    thumbRadius: Dp = 0.dp,
    onChange: (Float) -> Unit = {}
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = (drag ?: fraction).coerceIn(0f, 1f)
    val height by animateDpAsState(
        if (drag != null) thick else thin,
        spring(dampingRatio = .7f, stiffness = Spring.StiffnessMediumLow),
        label = "altSliderH"
    )
    val commit by rememberUpdatedState(onCommit)
    val change by rememberUpdatedState(onChange)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    var f = (down.position.x / w).coerceIn(0f, 1f)
                    drag = f
                    change(f)
                    down.consume()
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        f = (c.position.x / w).coerceIn(0f, 1f)
                        drag = f
                        change(f)
                        c.consume()
                    }
                    commit(f)
                    drag = null
                }
            }
            .drawBehind {
                val h = height.toPx()
                val top = (size.height - h) / 2f
                val r = CornerRadius(h / 2f, h / 2f)
                drawRoundRect(trackColor, Offset(0f, top), Size(size.width, h), r)
                // Rounded from the very start: at (near) zero progress the fill is a full-height
                // round cap instead of a square sliver, so the bar never looks square-edged.
                val rawWidth = size.width * shown
                val fw = if (rawWidth > 0f) rawWidth.coerceAtLeast(h).coerceAtMost(size.width) else 0f
                if (fw > 0f) drawRoundRect(fillColor, Offset(0f, top), Size(fw, h), r)
                if (thumbRadius > 0.dp) {
                    val tr = thumbRadius.toPx() * (if (drag != null) 1.2f else 1f)
                    drawCircle(fillColor, tr, Offset(fw.coerceIn(tr, size.width - tr), size.height / 2f))
                }
            }
    )
}

/** Name of the device the music is coming out of. */
@Composable
private fun rememberOutputName(): String {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    fun read(): String {
        val external = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == android.media.AudioDeviceInfo.TYPE_USB_HEADSET
        }
        return external?.productName?.toString()?.takeIf { it.isNotBlank() } ?: "This phone"
    }
    var name by remember { mutableStateOf(read()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1500)
            name = read()
        }
    }
    return name
}

/** System media volume as 0..1, kept in sync with hardware keys. */
@Composable
private fun rememberVolumeState(): Pair<Float, (Float) -> Unit> {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var level by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()) }
    LaunchedEffect(Unit) {
        while (true) {
            level = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
            delay(700)
        }
    }
    return level to { f: Float ->
        level = f
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (f * max).toInt().coerceIn(0, max), 0)
    }
}

/**
 * Lyrics list shared by both layouts. iOS: huge bold left-aligned lines, the active line sharp and
 * white, the rest dimmed and progressively blurred. Material: calm medium-weight text with the
 * active line tinted. Auto-follows the song until the user scrolls; tap a line to seek.
 */
@Composable
private fun AltLyrics(
    lyrics: XvoxLyrics?,
    loading: Boolean,
    position: Long,
    onSeek: (Long) -> Unit,
    ios: Boolean,
    followSynced: Boolean,
    activeColor: Color,
    idleColor: Color,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onUserScroll: () -> Unit = {},
    onReachedTop: () -> Unit = {}
) {
    val lines = lyrics?.lines.orEmpty()
    if (lines.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                if (loading) "Loading lyrics…" else "No lyrics for this song",
                color = idleColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }
        return
    }
    val synced = lyrics!!.synchronized && followSynced
    val active = if (lyrics.synchronized) {
        lines.indexOfLast { (it.timeMs ?: Long.MAX_VALUE) <= position }
    } else -1
    val list = rememberLazyListState()
    val dragged by list.interactionSource.collectIsDraggedAsState()
    var browsing by remember { mutableStateOf(false) }
    var userMoved by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) { if (dragged) { userMoved = true; onUserScroll() } }
    LaunchedEffect(list) {
        androidx.compose.runtime.snapshotFlow { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 }
            .collect { top -> if (top && userMoved) { userMoved = false; onReachedTop() } }
    }
    LaunchedEffect(dragged) {
        if (dragged) browsing = true
        else if (browsing) {
            delay(2800)
            browsing = false
        }
    }
    LaunchedEffect(active, browsing, synced) {
        if (synced && !browsing && active >= 0) {
            val offset = -(list.layoutInfo.viewportSize.height * if (ios) .2f else .28f).toInt()
            list.animateScrollToItem(active, offset)
        }
    }
    Box(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Transparent, .07f to Color.Black, .86f to Color.Black, 1f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) {
        LazyColumn(
            state = list,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(if (ios) 26.dp else 20.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(lines) { i, line ->
                val dist = if (synced && active >= 0) abs(i - active) else 0
                val isActive = synced && i == active
                val targetAlpha = when {
                    !synced -> if (ios) .86f else .9f
                    isActive -> 1f
                    else -> (if (ios) .5f else .6f) - .07f * min(dist, 4)
                }
                val a by animateFloatAsState(targetAlpha.coerceAtLeast(.2f), tween(380), label = "lyA")
                val blurTarget = if (ios && synced && !browsing && !isActive) min(dist, 4) * 1.5f else 0f
                val blurDp by animateDpAsState(blurTarget.dp, tween(380), label = "lyB")
                val s by animateFloatAsState(if (ios && synced && !isActive) .93f else 1f, tween(380), label = "lyS")
                val text = line.text.ifBlank { "♪" }
                Text(
                    text = text,
                    color = if (isActive && !ios) activeColor else if (isActive) activeColor else idleColor,
                    fontSize = if (ios) 32.sp else 23.sp,
                    lineHeight = if (ios) 39.sp else 31.sp,
                    fontWeight = if (ios) FontWeight.ExtraBold else if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(0f, .5f)
                        }
                        .alpha(a)
                        .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { line.timeMs?.let(onSeek) }
                )
            }
        }
    }
}

// ───────────────────────────────── iOS layout ─────────────────────────────────

private val IosEase = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, 0f, 1f)

/**
 * iOS Now Playing field: 4–6 colours lifted out of the current cover, painted as randomly placed
 * and randomly shaped gradients. The arrangement is seeded by the song, so every track gets its
 * own painting while a returning track keeps its own. The whole field is blurred as one layer and
 * the shapes are blended into each other, so it reads as light behind the player rather than as
 * separate discs.
 */
private class IosFieldShape(
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
    val rotation: Float,
    val kind: Int,
    val colorA: Int,
    val colorB: Int,
    val alpha: Float
)

private const val IosFieldShapeCount = 6

private fun iosFieldShapes(seed: Int): List<IosFieldShape> {
    val random = Random(seed)
    return List(IosFieldShapeCount) { index ->
        IosFieldShape(
            centerX = random.nextFloat(),
            centerY = random.nextFloat(),
            radius = .34f + random.nextFloat() * .46f,
            rotation = random.nextFloat() * 360f,
            kind = random.nextInt(4),
            colorA = index % IosFieldShapeCount,
            colorB = (index + 1 + random.nextInt(IosFieldShapeCount - 1)) % IosFieldShapeCount,
            alpha = .40f + random.nextFloat() * .32f
        )
    }
}

/** Each shape is its own gradient; Screen blending fuses them before the field is blurred. */
private fun DrawScope.drawIosFieldShape(shape: IosFieldShape, colors: List<Color>) {
    if (colors.isEmpty()) return
    val first = colors[shape.colorA % colors.size]
    val second = colors[shape.colorB % colors.size]
    val center = Offset(shape.centerX * size.width, shape.centerY * size.height)
    val extent = size.minDimension * shape.radius
    val brush = Brush.linearGradient(
        colors = listOf(
            first.copy(alpha = shape.alpha),
            second.copy(alpha = shape.alpha * .45f),
            Color.Transparent
        ),
        start = center - Offset(extent, extent),
        end = center + Offset(extent, extent)
    )
    rotate(shape.rotation, center) {
        when (shape.kind) {
            0 -> drawCircle(brush, extent, center, blendMode = BlendMode.Screen)
            1 -> drawRoundRect(
                brush,
                topLeft = Offset(center.x - extent, center.y - extent * .8f),
                size = Size(extent * 2f, extent * 1.6f),
                cornerRadius = CornerRadius(extent * .42f, extent * .42f),
                blendMode = BlendMode.Screen
            )
            2 -> {
                drawOval(
                    brush,
                    Offset(center.x - extent, center.y - extent * .68f),
                    Size(extent * 2f, extent * 1.36f),
                    blendMode = BlendMode.Screen
                )
                drawOval(
                    brush,
                    Offset(center.x - extent * .62f, center.y - extent),
                    Size(extent * 1.24f, extent * 2f),
                    blendMode = BlendMode.Screen
                )
            }
            else -> {
                val path = Path().apply {
                    moveTo(center.x, center.y - extent)
                    lineTo(center.x + extent, center.y + extent * .86f)
                    lineTo(center.x - extent, center.y + extent * .86f)
                    close()
                }
                drawPath(path, brush, blendMode = BlendMode.Screen)
            }
        }
    }
}

/** Themed stand-in before the cover's own swatches have landed (never an empty field). */
private fun iosTintField(tone: Color): List<Color> {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(tone.toArgb(), hsv)
    return List(IosFieldShapeCount) { index ->
        val hue = (hsv[0] + index * 47f) % 360f
        val saturation = (hsv[1] * (1f + .05f * index) + .1f).coerceIn(.2f, .92f)
        val value = (.42f + .05f * (index % 4)).coerceIn(.3f, .86f)
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)))
    }
}

/**
 * Reads the cover's multi-colour palette once per song, from the palette cache the Mini Player
 * already warmed. Never decodes on the UI thread during a swipe.
 */
@Composable
private fun rememberIosFieldColors(song: Song, tone: Color): List<Color> {
    val context = LocalContext.current
    val loader = remember(context) { XvoxArtworkPaletteLoader(context) }
    val key = remember(song.id, song.artworkUri) { song.xvoxArtworkPaletteKey() }
    var loaded by remember(key) {
        mutableStateOf(loader.cachedSwatches(song.artworkUri, key).orEmpty())
    }
    LaunchedEffect(key) {
        val fresh = loader.loadSwatches(song.artworkUri, key, IosFieldShapeCount)
        if (fresh.size >= 4) loaded = fresh
    }
    return remember(loaded, tone) {
        if (loaded.size >= 4) loaded else iosTintField(tone)
    }
}

@Composable
private fun IosColorField(tone: Color, song: Song, modifier: Modifier = Modifier, follow: Boolean = false) {
    val seed = remember(song.id, song.artworkUri) {
        (song.id.hashCode() * 31) xor (song.artworkUri?.toString()?.hashCode() ?: 0)
    }
    val shapes = remember(seed) { iosFieldShapes(seed) }
    val targets = rememberIosFieldColors(song, tone)
    // A song change morphs every colour instead of cutting to a new random painting.
    val colors = targets.mapIndexed { index, colour ->
        animateColorAsState(colour, if (follow) androidx.compose.animation.core.snap() else tween(720, easing = IosEase), label = "iosField$index").value
    }
    val base = colors.minByOrNull { it.luminance() } ?: tone
    Box(
        modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.lerp(base, Color.Black, .42f))
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .blur(78.dp)
        ) {
            drawRect(
                Brush.linearGradient(
                    listOf(
                        androidx.compose.ui.graphics.lerp(base, Color.Black, .38f),
                        androidx.compose.ui.graphics.lerp(base, Color.White, .16f)
                    )
                )
            )
            shapes.forEach { shape -> drawIosFieldShape(shape, colors) }
        }
        // Dimensional light: a soft lift at the top, a deep settle under the controls.
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = .07f),
                        .38f to Color.Transparent,
                        .74f to Color.Black.copy(alpha = .16f),
                        1f to Color.Black.copy(alpha = .44f)
                    )
                )
            }
        )
    }
}

/** Background of the new iOS player: the cover's own colours, mirrored and melted. */
@Composable
private fun IosArtworkMesh(
    song: Song, tone: Color, follow: Boolean, base: Song?, adjacent: Song?, fraction: () -> Float, lyricsOpen: Boolean
) {
    // While a cover is swiped the tone is already the pager's per-frame blend: use it as it is.
    val baseColor by animateColorAsState(
        androidx.compose.ui.graphics.lerp(tone, Color.Black, .45f),
        if (follow) androidx.compose.animation.core.snap() else tween(700, easing = IosEase), label = "meshBase"
    )
    Box(Modifier.fillMaxSize().background(baseColor)) {
        if (lyricsOpen) {
            Crossfade(targetState = song.artworkUri, animationSpec = tween(700), label = "mesh") { uri ->
                IosMeshCover(uri)
            }
        } else {
            // The outgoing cover stays at full strength and the incoming one fades in with the
            // finger, so the picture changes in the same frames as the cover, never after it.
            val shown = base ?: song
            androidx.compose.runtime.key(shown.xvoxArtworkPaletteKey()) { IosMeshCover(shown.artworkUri) }
            adjacent?.let { next ->
                androidx.compose.runtime.key(next.xvoxArtworkPaletteKey()) {
                    IosMeshCover(next.artworkUri) { fraction() }
                }
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .08f),
                    .55f to Color.Black.copy(alpha = .20f),
                    1f to Color.Black.copy(alpha = .46f)
                )
            )
        )
    }
}

@Composable
private fun IosMeshCover(uri: android.net.Uri?, alpha: () -> Float = { 1f }) {
    XvoxSongArtwork(
        artwork = uri,
        requestSize = 24,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha().coerceIn(0f, 1f) }
            .graphicsLayer { scaleX = 1.5f; scaleY = -1.5f }
            .blur(90.dp)
    )
}

/** Soft blurred copy of the cover, masked to fade out downward: the Apple "strip" under the status bar. */
@Composable
private fun IosBlurStrip(song: Song, height: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0f to Color.Black, .55f to Color.Black.copy(alpha = .85f), 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn
                )
            }
    ) {
        // Tiny decode (like BitChord's backdrop): the blur hides the low resolution, and the work is cheap.
        XvoxSongArtwork(
            artwork = song.artworkUri,
            requestSize = 96,
            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.25f; scaleY = 1.25f }.blur(26.dp)
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .12f)))
    }
}

/** Lyrics header: [cover slot] title / artist and the lyrics-settings menu (the cover itself is the shared element). */
@Composable
private fun IosHeaderRow(song: Song, actions: XvoxAltNpActions, statusTop: Dp, showThumb: Boolean, onMore: () -> Unit = actions.onLyricsSettings) {
    val white = Color.White
    Row(
        Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = statusTop + 26.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showThumb) {
            XvoxSongArtwork(artwork = song.artworkUri, requestSize = 160, modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)))
        } else Spacer(Modifier.size(58.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(song.title, color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = white.copy(alpha = .62f), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AltIconButton(R.drawable.ic_xvox_ios_ellipsis, white, 44.dp, background = white.copy(alpha = .2f), onClick = onMore)
    }
}

@Composable
private fun IosLyricsPage(
    song: Song, isPlaying: Boolean, position: Long, duration: Long,
    lyrics: XvoxLyrics?, lyricsLoading: Boolean,
    actions: XvoxAltNpActions, showThumb: Boolean, modifier: Modifier = Modifier,
    onReachedTop: () -> Unit = {}, header: Boolean = true
) {
    val white = Color.White
    Box(modifier.fillMaxSize()) {
        AltLyrics(
            lyrics = lyrics, loading = lyricsLoading, position = position, onSeek = actions.onSeek,
            ios = true, followSynced = true, activeColor = white, idleColor = white,
            contentPadding = PaddingValues(start = 26.dp, end = 26.dp, top = 170.dp, bottom = 210.dp),
            modifier = Modifier.fillMaxSize(),
            onReachedTop = onReachedTop
        )
        if (header) {
            val st = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(this).toDp() }
            IosHeaderRow(song, actions, st, showThumb)
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .55f))))
                .navigationBarsPadding()
                .padding(horizontal = 26.dp, vertical = 12.dp)
        ) {
            AltSlider(
                fraction = if (duration > 0) position / duration.toFloat() else 0f,
                onCommit = { f -> actions.onSeek((f * duration).toLong()) },
                trackColor = white.copy(alpha = .26f), fillColor = white
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                AltIconButton(R.drawable.ic_xvox_ios_rewind, white, 56.dp, iconSize = 30.dp, onClick = actions.onPrevious)
                AltIconButton(if (isPlaying) R.drawable.ic_xvox_ios_pause else R.drawable.ic_xvox_ios_play, white, 64.dp, iconSize = 38.dp, bounceKey = isPlaying, onClick = actions.onTogglePlay)
                AltIconButton(R.drawable.ic_xvox_ios_forward, white, 56.dp, iconSize = 30.dp, onClick = actions.onNext)
            }
        }
    }
}

@Composable
private fun IosControls(
    song: Song, isPlaying: Boolean, position: Long, duration: Long, isLiked: Boolean,
    isShuffleEnabled: Boolean, repeatMode: RepeatMode, playingSource: String,
    lyrics: XvoxLyrics?, accent: Color, actions: XvoxAltNpActions,
    modifier: Modifier = Modifier,
    lyricsActive: Boolean = false, rowsAlpha: Float = 1f, flow: Boolean = false, queueOpen: Boolean = false,
    onTitleTop: (Float) -> Unit = {}
) {
    val white = Color.White
    val outputName = rememberOutputName()
    Column(modifier.padding(horizontal = 26.dp)) {
        Spacer(Modifier.weight(.42f))
        Row(Modifier.onGloballyPositioned { onTitleTop(it.positionInRoot().y) }.graphicsLayer { alpha = rowsAlpha }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(song.title, color = white, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.xvoxShared("title"))
                Text(song.artist, color = white.copy(alpha = .6f), fontSize = 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.xvoxShared("artist"))
            }
            if (!flow) {
                AltIconButton(
                    if (isLiked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline,
                    if (isLiked) accent else white, 40.dp, Modifier.xvoxShared("ios_like"),
                    background = white.copy(alpha = .2f), onClick = actions.onToggleLiked
                )
                Spacer(Modifier.width(10.dp))
            }
            // Three dots open Now Playing's own BitChord-style plate.
            AltIconButton(R.drawable.ic_xvox_ios_ellipsis, white, 40.dp, background = white.copy(alpha = .2f), onClick = actions.onOpenMenu)
        }
        Spacer(Modifier.weight(.12f))
        val current = lyrics?.lines?.let { ls ->
            if (lyrics.synchronized) ls.getOrNull(ls.indexOfLast { (it.timeMs ?: Long.MAX_VALUE) <= position })?.text
            else ls.firstOrNull { it.text.isNotBlank() }?.text
        }.orEmpty()
        Row(
            Modifier.fillMaxWidth().graphicsLayer { alpha = if (queueOpen) 1f else rowsAlpha }.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = actions.onOpenLyrics),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (current.isBlank()) {
                Icon(painterResource(R.drawable.ic_xvox_music_note), null, tint = white.copy(alpha = .6f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(
                if (current.isNotBlank()) current else if (lyrics?.synchronized == true) "Setting the mood" else "Lyrics", color = white.copy(alpha = .78f), fontSize = 19.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(10.dp))
            Icon(painterResource(R.drawable.ic_xvox_caret_right), null, tint = white.copy(alpha = .6f), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(16.dp))
        AltSlider(
            fraction = if (duration > 0) position / duration.toFloat() else 0f,
            onCommit = { f -> actions.onSeek((f * duration).toLong()) },
            trackColor = white.copy(alpha = .26f), fillColor = white.copy(alpha = .92f),
            thin = 8.dp, thick = 14.dp
        )
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(fmtTime(position), color = white.copy(alpha = .6f), fontSize = 13.sp)
            // Format + bitrate, centred between the times (headphone icon in front).
            val ext = song.displayName.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" }
            val kbps = if (duration > 0 && song.sizeBytes > 0) (song.sizeBytes * 8L / duration).toInt() else 0
            if (!flow) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_xvox_headset), null, tint = white.copy(alpha = .62f), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (kbps > 0) "$ext · $kbps kbps" else ext, color = white.copy(alpha = .62f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Text("-" + fmtTime((duration - position).coerceAtLeast(0)), color = white.copy(alpha = .6f), fontSize = 13.sp)
        }
        Spacer(Modifier.weight(.4f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            AltIconButton(R.drawable.ic_xvox_ios_rewind, white, 78.dp, iconSize = 40.dp, onClick = actions.onPrevious)
            AltIconButton(if (isPlaying) R.drawable.ic_xvox_ios_pause else R.drawable.ic_xvox_ios_play, white, 88.dp, Modifier.xvoxShared("ios_play"), iconSize = 54.dp, bounceKey = isPlaying, onClick = actions.onTogglePlay)
            AltIconButton(R.drawable.ic_xvox_ios_forward, white, 78.dp, iconSize = 40.dp, onClick = actions.onNext)
        }
        // The volume bar sits up under the transport instead of being pushed to the floor.
        Spacer(Modifier.weight(.20f))
        val (volume, setVolume) = rememberVolumeState()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_xvox_volume_low), null, tint = white.copy(alpha = .7f), modifier = Modifier.size(20.dp))
            AltSlider(
                fraction = volume, onCommit = { setVolume(it) }, onChange = { setVolume(it) },
                trackColor = white.copy(alpha = .26f), fillColor = white.copy(alpha = .92f),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
            Icon(painterResource(R.drawable.ic_xvox_volume_high), null, tint = white.copy(alpha = .7f), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.weight(.10f))
        if (flow) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AltIconButton(
                        R.drawable.ic_xvox_ios_lyrics,
                        if (lyricsActive) Color.Black.copy(alpha = .78f) else white.copy(alpha = .85f),
                        48.dp, iconSize = 26.dp,
                        background = if (lyricsActive) white.copy(alpha = .82f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        onClick = if (lyricsActive) actions.onCloseLyrics else actions.onOpenLyrics
                    )
                }
                val pillT by animateFloatAsState(
                    if (queueOpen) 1f else 0f,
                    spring(dampingRatio = .84f, stiffness = Spring.StiffnessMediumLow), label = "iosPill"
                )
                // One slot for the middle button. With the queue open it grows into a long pill
                // (shuffle | repeat | favourite) over the free space, so lyrics and queue stay put.
                Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .requiredWidth(androidx.compose.ui.unit.lerp(48.dp, 178.dp, pillT.coerceIn(0f, 1f)))
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(white.copy(alpha = .12f * pillT.coerceIn(0f, 1f))),
                        contentAlignment = Alignment.Center
                    ) {
                        if (pillT < .98f) {
                            Box(Modifier.graphicsLayer { alpha = (1f - pillT * 1.6f).coerceIn(0f, 1f) }) {
                                AltIconButton(R.drawable.ic_xvox_ios_airplay, white.copy(alpha = .85f), 48.dp, iconSize = 28.dp, onClick = actions.onOutput)
                            }
                        }
                        if (pillT > .02f) {
                            Row(Modifier.requiredWidth(178.dp).graphicsLayer { alpha = ((pillT - .35f) / .65f).coerceIn(0f, 1f) }) {
                                val square = androidx.compose.ui.graphics.RectangleShape
                                fun fill(on: Boolean) = if (on) white.copy(alpha = .24f) else Color.Transparent
                                AltIconButton(
                                    R.drawable.ic_xvox_shuffle, white, 48.dp, iconSize = 20.dp, shape = square,
                                    background = fill(isShuffleEnabled), onLongClick = actions.onShuffleLong, onClick = actions.onShuffle
                                )
                                Box(Modifier.width(1.dp).height(48.dp).background(white.copy(alpha = .16f)))
                                AltIconButton(
                                    if (repeatMode == RepeatMode.ONE) R.drawable.ic_xvox_repeat_one else R.drawable.ic_xvox_repeat,
                                    white, 48.dp, iconSize = 20.dp, shape = square,
                                    background = fill(repeatMode != RepeatMode.OFF), onLongClick = actions.onRepeatLong, onClick = actions.onRepeat
                                )
                                Box(Modifier.width(1.dp).height(48.dp).background(white.copy(alpha = .16f)))
                                AltIconButton(
                                    if (isLiked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline,
                                    white, 48.dp, iconSize = 20.dp, shape = square,
                                    background = fill(isLiked), onClick = actions.onToggleLiked
                                )
                            }
                        }
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AltIconButton(
                        R.drawable.ic_xvox_ios_list,
                        if (queueOpen) Color.Black.copy(alpha = .78f) else white.copy(alpha = .85f),
                        48.dp, iconSize = 26.dp,
                        background = if (queueOpen) white.copy(alpha = .82f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp), onClick = actions.onQueue
                    )
                }
            }
            Text(
                outputName, color = white.copy(alpha = .62f), fontSize = 12.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp)
            )
            Spacer(Modifier.height(14.dp))
        } else {
        // iOS bottom options: raised off the floor and pulled into one tight cluster.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Active lyrics: light rounded-square plate with a dark glyph, like the BitChord toggle.
            AltIconButton(
                R.drawable.ic_xvox_ios_lyrics,
                if (lyricsActive) Color.Black.copy(alpha = .78f) else white.copy(alpha = .85f),
                52.dp, Modifier.width(if (lyricsActive) 56.dp else 52.dp),
                iconSize = 26.dp,
                background = if (lyricsActive) white.copy(alpha = .82f) else Color.Transparent,
                shape = RoundedCornerShape(14.dp),
                onClick = if (lyricsActive) actions.onCloseLyrics else actions.onOpenLyrics
            )
            AltIconButton(R.drawable.ic_xvox_headset, white.copy(alpha = .85f), 52.dp, iconSize = 26.dp, onClick = actions.onOutput)
            AltIconButton(R.drawable.ic_xvox_ios_list, white.copy(alpha = .85f), 52.dp, iconSize = 26.dp, onClick = actions.onQueue)
        }
        Spacer(Modifier.height(34.dp))
        }
    }
}

/**
 * Apple-Music-style player. Portrait: the cover is ONE shared element — full-bleed with a blurred
 * status-bar strip and a bottom melt on the player, shrinking into the small header cover on the
 * lyrics page while every other control drifts out/in. Landscape: cover left, controls right.
 */
@Composable
fun XvoxNowPlayingIosLayout(
    song: Song, isPlaying: Boolean, position: Long, duration: Long, isLiked: Boolean,
    isShuffleEnabled: Boolean, repeatMode: RepeatMode, playingSource: String,
    lyrics: XvoxLyrics?, lyricsLoading: Boolean, lyricsOpen: Boolean, accent: Color, tone: Color,
    landscape: Boolean, actions: XvoxAltNpActions,
    artwork: XvoxAltArtwork, queue: XvoxAltQueue, modifier: Modifier = Modifier,
    toneFollowsFinger: Boolean = false,
    swipeBase: Song? = null, swipeAdjacent: Song? = null, swipeFraction: () -> Float = { 0f }
) {
    val white = Color.White
    val queueOpen = queue.open && !lyricsOpen
    // Apple-Music lyric stages: 0 = cover, 1 = lyrics replace the cover (controls stay),
    // 2 = full-screen lyrics (reached by scrolling; scrolling back to the top returns to 1).
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(lyricsOpen) { if (!lyricsOpen) expanded = false }
    val full = lyricsOpen && expanded
    val half = lyricsOpen && !expanded
    val pSpec = spring<Float>(dampingRatio = .86f, stiffness = Spring.StiffnessLow)
    val pRaw by animateFloatAsState(if (full) 1f else 0f, pSpec, label = "iosP")
    val p = pRaw.coerceIn(0f, 1f)
    // One curve for the cover shrinking and the lyrics arriving: the two are a single motion.
    val landSpec = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessLow)
    val q by animateFloatAsState(if (half) 1f else 0f, landSpec, label = "iosQ")
    val cRaw by animateFloatAsState(if (lyricsOpen || queueOpen) 1f else 0f, landSpec, label = "iosC")
    val c = cRaw.coerceIn(0f, 1f)
    val context = LocalContext.current
    val prefs = remember(context) { com.xvox.music.data.preferences.UserPreferencesRepository(context.applicationContext) }
    val iosStyle by prefs.iosPlayerStyle.collectAsState(initial = "new")
    val flow = iosStyle != "cover"
    // Scrolling the queue works like scrolling the lyrics: the controls below blur and slide away.
    var qScrolled by remember { mutableStateOf(false) }
    LaunchedEffect(queueOpen) { if (!queueOpen) qScrolled = false }
    val qs by animateFloatAsState(if (qScrolled && queueOpen) 1f else 0f, pSpec, label = "iosQs").let { it }
    val slide = maxOf(p, qs.coerceIn(0f, 1f))
    var titleTop by remember { mutableStateOf(0f) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (flow) IosArtworkMesh(song, tone, toneFollowsFinger, swipeBase, swipeAdjacent, swipeFraction, lyricsOpen) else IosColorField(tone, song, follow = toneFollowsFinger)
        if (landscape) {
            Crossfade(targetState = lyricsOpen, animationSpec = tween(420), label = "iosLand") { showLyrics ->
                if (showLyrics) {
                    IosLyricsPage(song, isPlaying, position, duration, lyrics, lyricsLoading, actions, showThumb = true)
                } else {
                    Row(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(12.dp)) {
                        Box(Modifier.fillMaxHeight().aspectRatio(1f).clip(RoundedCornerShape(18.dp))) { artwork(Modifier.fillMaxSize(), 0.dp, NoPad, 0.dp, 0.dp, false) }
                        IosControls(song, isPlaying, position, duration, isLiked, isShuffleEnabled, repeatMode, playingSource, lyrics, accent, actions, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 18.dp, top = 6.dp).size(34.dp).clickable(onClick = actions.onClose)) {
                Icon(painterResource(R.drawable.ic_xvox_chevron_down), null, tint = white, modifier = Modifier.size(26.dp))
            }
            if (queueOpen) {
                IosQueuePanel(queue, Modifier.fillMaxSize().background(Color.Black.copy(alpha = .88f)).statusBarsPadding().navigationBarsPadding())
            }
            return@BoxWithConstraints
        }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val statusTop = with(density) { androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(density).toDp() }
        // New style: the cover is full-bleed from the very top and melts into the background.
        val coverY0 = if (flow) 16.dp else statusTop + 52.dp
        val coverSq = if (flow) minOf(maxWidth, maxHeight * .52f) else minOf(maxWidth - 52.dp, maxHeight * .40f)
        val coverX0 = (maxWidth - coverSq) / 2
        val coverH0 = coverY0 + coverSq - if (flow) 24.dp else 0.dp
        // Stage 2 (full): lyrics page with bottom transport, reached by scrolling the lyrics.
        if (p > .01f) {
            IosLyricsPage(
                song, isPlaying, position, duration, lyrics, lyricsLoading, actions, showThumb = false, header = false,
                modifier = Modifier.graphicsLayer { alpha = ((p - .2f) / .8f).coerceIn(0f, 1f) },
                onReachedTop = { expanded = false }
            )
        }
        // Player controls stay while the lyrics are only open (stage 1); they fade out in full-screen lyrics.
        if (slide < .99f) {
            IosControls(
                song, isPlaying, position, duration, isLiked, isShuffleEnabled, repeatMode, playingSource, lyrics, accent, actions,
                Modifier.fillMaxSize().navigationBarsPadding().padding(top = coverH0)
                    // Scrolling the lyrics slides the whole control block down off the screen; scrolling
                    // back to the top brings it up again.
                    .graphicsLayer {
                        alpha = (1f - slide * 1.4f).coerceIn(0f, 1f)
                        translationY = slide * 420.dp.toPx()
                        if (slide > .02f && android.os.Build.VERSION.SDK_INT >= 31) {
                            val r = slide * 22f
                            renderEffect = androidx.compose.ui.graphics.BlurEffect(r, r)
                        } else {
                            renderEffect = null
                        }
                    },
                lyricsActive = lyricsOpen, rowsAlpha = 1f - c, flow = flow, queueOpen = queueOpen,
                onTitleTop = { titleTop = it }
            )
        }
        // Stage 1: cover + title/artist moved up into the header, lyrics fill the space above the controls.
        if (q > .01f) {
            Box(
                Modifier.size(maxWidth, coverH0 + 70.dp)
                    .graphicsLayer { alpha = q }
            ) {
                AltLyrics(
                    lyrics = lyrics, loading = lyricsLoading, position = position, onSeek = actions.onSeek,
                    ios = true, followSynced = true, activeColor = white, idleColor = white,
                    contentPadding = PaddingValues(start = 26.dp, end = 26.dp, top = statusTop + 104.dp, bottom = 36.dp),
                    modifier = Modifier.fillMaxSize(),
                    onUserScroll = { expanded = true }
                )
            }
        }
        // iOS cover: the deck spans the FULL screen width and each page is inset back to the
        // square, so a swipe sends this cover out past the screen edge while the next one arrives
        // from the opposite edge. The square keeps its exact size and corner radius throughout.
        val w = androidx.compose.ui.unit.lerp(coverSq, 58.dp, c)
        val x = androidx.compose.ui.unit.lerp(coverX0, 22.dp, c)
        val y = androidx.compose.ui.unit.lerp(coverY0, statusTop + 26.dp, c)
        val corner = androidx.compose.ui.unit.lerp(if (flow) 0.dp else 14.dp, 10.dp, c)
        val breathe by animateFloatAsState(
            if (isPlaying || flow) 1f else .82f,
            spring(dampingRatio = .68f, stiffness = Spring.StiffnessLow), label = "iosBreathe"
        )
        val centredInset = ((maxWidth - w) / 2).coerceAtLeast(0.dp)
        val travelShift = x - centredInset
        Box(
            Modifier
                .fillMaxWidth()
                .height(w)
                .absoluteOffset(0.dp, y)
                .graphicsLayer {
                    translationX = travelShift.toPx()
                    val s = breathe + (1f - breathe) * c
                    scaleX = s
                    scaleY = s
                    if (flow) compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    if (flow && c < 1f) {
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Black, .62f to Color.Black, 1f to Color.Black.copy(alpha = c)
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
        ) {
            artwork(Modifier.fillMaxSize(), centredInset, NoPad, 0.dp, corner, false)
        }
        if (queueOpen) {
            IosQueuePanel(
                queue,
                Modifier
                    .padding(top = statusTop + 96.dp)
                    .fillMaxWidth()
                    .height(
                        (coverH0 + 72.dp - statusTop - 96.dp +
                            (maxHeight - coverH0 - 90.dp).coerceAtLeast(0.dp) * qs.coerceIn(0f, 1f)).coerceAtLeast(0.dp)
                    )
                    .graphicsLayer { alpha = c },
                onScrolled = { qScrolled = it }
            )
            Box(
                Modifier.absoluteOffset(22.dp, statusTop + 26.dp).size(58.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = queue.onClose)
            )
        }
        // Tapping the small cover closes the lyrics (stages 1 and 2).
        if (lyricsOpen) {
            Box(
                Modifier.absoluteOffset(22.dp, statusTop + 26.dp).size(58.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = actions.onCloseLyrics)
            )
        }

        // Header (title / artist / three dots) beside the small cover. It is composed above the
        // cover deck and only once it is actually visible, so at rest it can never swallow a cover
        // tap and with the lyrics open its three-dot button stays reachable.
        if (c > .01f) {
            // Title, artist and dots travel up from where they sit in the controls.
            Box(Modifier.graphicsLayer { alpha = (c * 1.6f).coerceIn(0f, 1f); translationY = (titleTop - (statusTop + 26.dp).toPx()) * (1f - c) }) {
                IosHeaderRow(
                    song, actions, statusTop, showThumb = false,
                    onMore = if (queueOpen) actions.onOpenMenu else actions.onLyricsSettings
                )
            }
        }
        // Grab handle + source.
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 6.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = actions.onClose),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.width(40.dp).height(5.dp).clip(CircleShape).background(white.copy(alpha = .8f)))
            Text(
                "Playing from $playingSource", color = white, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp).graphicsLayer { alpha = 1f - c }
            )
        }
    }
}

// ─────────────────────────────── Material You layout ───────────────────────────────

/** The Material player's colour set, derived from the cover tone. */
internal class XvoxMaterialColors(
    val surface: Color,
    val chip: Color,
    val light: Color,
    val tertiary: Color,
    val onLight: Color,
    val onTertiary: Color,
    val text: Color,
    val muted: Color,
    val tray: Color,
    val segment: Color
)

private fun materialColors(tone: Color): XvoxMaterialColors {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(tone.toArgb(), hsv)
    val hue = hsv[0]
    val other = (hue + 80f) % 360f
    val k = if (hsv[1] < .12f) .22f else 1f
    fun shade(h: Float, s: Float, v: Float) =
        Color(android.graphics.Color.HSVToColor(floatArrayOf(h, (s * k).coerceIn(0f, 1f), v)))
    return XvoxMaterialColors(
        surface = shade(hue, .64f, .46f),
        chip = shade(hue, .78f, .37f),
        light = shade(hue, .34f, 1f),
        tertiary = shade(other, .17f, .87f),
        onLight = shade(hue, .80f, .30f),
        onTertiary = shade(other, .62f, .20f),
        text = shade(hue, .11f, .99f),
        muted = shade(hue, .28f, .84f),
        tray = shade(hue, .55f, .20f),
        segment = shade(hue, .44f, .26f)
    )
}

private fun paddedTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

@Composable
private fun MaterialControls(
    song: Song, isPlaying: Boolean, position: Long, duration: Long, isLiked: Boolean,
    isShuffleEnabled: Boolean, repeatMode: RepeatMode, palette: XvoxMaterialColors,
    actions: XvoxAltNpActions, modifier: Modifier = Modifier
) {
    Column(modifier) {
        Spacer(Modifier.weight(.55f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(song.title, color = palette.text, fontSize = 25.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.xvoxShared("title"))
                Text(song.artist, color = palette.muted, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.xvoxShared("artist"))
            }
            // Lyrics and the full menu as one split pair, the same way output and queue sit above.
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ExpressiveButton(
                    R.drawable.ic_xvox_lyrics, palette.light, palette.chip, 46.dp, Modifier.width(50.dp),
                    ButtonPlace.FIRST, onClick = actions.onOpenLyrics
                )
                ExpressiveButton(
                    R.drawable.ic_xvox_timer, palette.light, palette.chip, 46.dp, Modifier.width(50.dp),
                    ButtonPlace.MIDDLE, onClick = actions.onSleepTimer
                )
                ExpressiveButton(
                    R.drawable.ic_xvox_more, palette.light, palette.chip, 46.dp, Modifier.width(50.dp),
                    ButtonPlace.LAST, onClick = actions.onOpenMenu
                )
            }
        }
        Spacer(Modifier.weight(.35f))
        WavySlider(
            fraction = if (duration > 0) position / duration.toFloat() else 0f,
            playing = isPlaying,
            onCommit = { f -> actions.onSeek((f * duration).toLong()) },
            color = palette.light, trackColor = palette.light.copy(alpha = .22f)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(paddedTime(position), color = palette.text, fontSize = 13.sp)
            val ext = song.displayName.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" }
            val kbps = if (duration > 0 && song.sizeBytes > 0) (song.sizeBytes * 8L / duration).toInt() else 0
            Text(
                if (kbps > 0) "$kbps kbps • $ext" else ext,
                color = palette.muted, fontSize = 12.sp,
                modifier = Modifier.clip(CircleShape).background(palette.text.copy(alpha = .10f)).padding(horizontal = 12.dp, vertical = 4.dp)
            )
            Text(paddedTime(duration), color = palette.text, fontSize = 13.sp)
        }
        Spacer(Modifier.weight(.7f))
        // The three buttons share one row by weight, and the weight follows the press: pause sits
        // wider than the skips, and pressing Next stretches it towards the left while the other two
        // give up their width. Everything settles on a spring, so the row breathes instead of
        // snapping.
        val playRadius by animateDpAsState(if (isPlaying) 24.dp else 36.dp, spring(dampingRatio = .8f, stiffness = Spring.StiffnessMediumLow), label = "playMorph")
        var holding by remember { mutableIntStateOf(0) } // 1 = previous, 2 = play, 3 = next
        val morph = spring<Float>(dampingRatio = .78f, stiffness = Spring.StiffnessMediumLow)
        fun widthFor(slot: Int): Float = when {
            holding == slot -> 1.4f
            holding != 0 -> .8f
            slot == 2 -> if (isPlaying) 1.3f else 1f
            isPlaying -> .85f
            else -> 1f
        }
        val wPrev by animateFloatAsState(widthFor(1), morph, label = "wPrev")
        val wPlay by animateFloatAsState(widthFor(2), morph, label = "wPlay")
        val wNext by animateFloatAsState(widthFor(3), morph, label = "wNext")
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(72.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AltIconButton(
                R.drawable.ic_xvox_skip_previous, palette.onLight, 72.dp, Modifier.weight(wPrev).fillMaxHeight(),
                iconSize = 26.dp, shape = CircleShape, background = palette.light,
                onPressedChange = { down -> holding = if (down) 1 else if (holding == 1) 0 else holding },
                onClick = actions.onPrevious
            )
            AltIconButton(
                if (isPlaying) R.drawable.ic_xvox_pause else R.drawable.ic_xvox_play, palette.onTertiary, 72.dp,
                Modifier.weight(wPlay).fillMaxHeight(), iconSize = 28.dp, shape = RoundedCornerShape(playRadius),
                background = palette.tertiary,
                onPressedChange = { down -> holding = if (down) 2 else if (holding == 2) 0 else holding },
                onClick = actions.onTogglePlay
            )
            AltIconButton(
                R.drawable.ic_xvox_skip_next, palette.onLight, 72.dp, Modifier.weight(wNext).fillMaxHeight(),
                iconSize = 26.dp, shape = CircleShape, background = palette.light,
                onPressedChange = { down -> holding = if (down) 3 else if (holding == 3) 0 else holding },
                onClick = actions.onNext
            )
        }
        Spacer(Modifier.weight(.35f))
        Row(
            Modifier
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth(.9f)
                .height(60.dp)
                .clip(CircleShape)
                .background(palette.tray)
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            ExpressiveButton(
                R.drawable.ic_xvox_shuffle, if (isShuffleEnabled) palette.onLight else palette.text,
                if (isShuffleEnabled) palette.light else palette.segment,
                50.dp, Modifier.weight(1f), ButtonPlace.FIRST, isShuffleEnabled, actions.onShuffleLong, actions.onShuffle
            )
            val repeating = repeatMode != RepeatMode.OFF
            ExpressiveButton(
                if (repeatMode == RepeatMode.ONE) R.drawable.ic_xvox_repeat_one else R.drawable.ic_xvox_repeat,
                if (repeating) palette.onLight else palette.text, if (repeating) palette.light else palette.segment,
                50.dp, Modifier.weight(1f), ButtonPlace.MIDDLE, repeating, actions.onRepeatLong, actions.onRepeat
            )
            ExpressiveButton(
                if (isLiked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline,
                if (isLiked) palette.onLight else palette.text, if (isLiked) palette.light else palette.segment,
                50.dp, Modifier.weight(1f), ButtonPlace.LAST, isLiked, null, actions.onToggleLiked
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MaterialLyricsPage(
    song: Song, isPlaying: Boolean, position: Long, duration: Long,
    lyrics: XvoxLyrics?, lyricsLoading: Boolean,
    surface: Color, container: Color, onSurface: Color, onMuted: Color, accent: Color, accentSoft: Color, onAccent: Color,
    actions: XvoxAltNpActions, showThumb: Boolean, modifier: Modifier = Modifier
) {
    var syncedMode by rememberSaveable { mutableStateOf(true) }
    Box(modifier.fillMaxSize()) {
        AltLyrics(
            lyrics = lyrics, loading = lyricsLoading, position = position, onSeek = actions.onSeek, ios = false,
            followSynced = syncedMode, activeColor = onSurface, idleColor = onMuted,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 120.dp, bottom = 250.dp), modifier = Modifier.fillMaxSize()
        )
        Row(
            Modifier.statusBarsPadding().padding(start = 16.dp, top = 14.dp).clip(RoundedCornerShape(50)).background(container)
                .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showThumb) XvoxSongArtwork(artwork = song.artworkUri, requestSize = 160, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
            else Spacer(Modifier.size(54.dp))
            Column(Modifier.padding(horizontal = 14.dp).widthIn(max = 180.dp)) {
                Text(song.title, color = onSurface, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = onMuted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AltIconButton(R.drawable.ic_xvox_more, onMuted, 28.dp, onClick = actions.onLyricsSettings)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, surface.copy(alpha = .94f), surface)))
                .navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AltIconButton(if (isPlaying) R.drawable.ic_xvox_pause else R.drawable.ic_xvox_play, onAccent, 84.dp, iconSize = 36.dp, background = accent, bounceKey = isPlaying, onClick = actions.onTogglePlay)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f).height(76.dp).clip(RoundedCornerShape(50)).background(container).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                    WavySlider(
                        fraction = if (duration > 0) position / duration.toFloat() else 0f,
                        playing = isPlaying,
                        onCommit = { f -> actions.onSeek((f * duration).toLong()) },
                        color = accent, trackColor = accent.copy(alpha = .28f)
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                AltIconButton(R.drawable.ic_xvox_arrow_left, onSurface, 52.dp, background = accentSoft, onClick = actions.onCloseLyrics)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentChip("Synced", syncedMode, accent, onAccent, onSurface, container, Modifier.weight(1f)) { syncedMode = true }
                    SegmentChip("Static", !syncedMode, accent, onAccent, onSurface, container, Modifier.weight(1f)) { syncedMode = false }
                }
                AltIconButton(R.drawable.ic_xvox_more, onSurface, 52.dp, background = accentSoft, onClick = actions.onLyricsSettings)
            }
        }
    }
}

/** Material You player with its "Next up" sheet. */
@Composable
internal fun XvoxNowPlayingMaterialLayout(
    song: Song, isPlaying: Boolean, position: Long, duration: Long, isLiked: Boolean,
    isShuffleEnabled: Boolean, repeatMode: RepeatMode, playingSource: String,
    lyrics: XvoxLyrics?, lyricsLoading: Boolean, lyricsOpen: Boolean, tone: Color,
    landscape: Boolean, actions: XvoxAltNpActions,
    artwork: XvoxAltArtwork, queue: XvoxAltQueue, modifier: Modifier = Modifier,
    /** True while a cover is being swiped: [tone] is then already blended per frame by the pager. */
    toneFollowsFinger: Boolean = false
) {
    // During a swipe the tone is the pager's own per-frame blend, so it is used as it is; an
    // animation chasing it would trail the finger and then jump when the swipe settles.
    val toneAnim by animateColorAsState(
        tone,
        if (toneFollowsFinger) androidx.compose.animation.core.snap() else tween(300, easing = IosEase),
        label = "matTone"
    )
    val palette = materialColors(toneAnim)
    Box(modifier.fillMaxSize()) {
        MaterialPlayer(
            song, isPlaying, position, duration, isLiked, isShuffleEnabled, repeatMode,
            lyrics, lyricsLoading, lyricsOpen, palette, landscape, actions, artwork
        )
        androidx.compose.animation.AnimatedVisibility(
            visible = queue.open,
            enter = androidx.compose.animation.slideInVertically(spring(dampingRatio = .86f, stiffness = Spring.StiffnessMediumLow)) { it },
            exit = androidx.compose.animation.slideOutVertically(tween(240)) { it }
        ) {
            MaterialQueueSheet(
                queue = queue, source = playingSource, palette = palette, dark = !XvoxTheme.colors.isLight,
                isShuffleEnabled = isShuffleEnabled, repeatMode = repeatMode,
                onShuffle = actions.onShuffle, onRepeat = actions.onRepeat, onMore = actions.onOpenMenu
            )
        }
    }
}

/** Cover-toned page: a clean rounded-square cover that becomes the header avatar of the lyrics. */
@Composable
private fun MaterialPlayer(
    song: Song, isPlaying: Boolean, position: Long, duration: Long, isLiked: Boolean,
    isShuffleEnabled: Boolean, repeatMode: RepeatMode,
    lyrics: XvoxLyrics?, lyricsLoading: Boolean, lyricsOpen: Boolean, palette: XvoxMaterialColors,
    landscape: Boolean, actions: XvoxAltNpActions, artwork: XvoxAltArtwork
) {
    val pRaw by animateFloatAsState(if (lyricsOpen) 1f else 0f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessLow), label = "matP")
    // Never let a spring overshoot reach layout: negative page spacing / padding crashes the pager.
    val p = pRaw.coerceIn(0f, 1f)
    val lyricsPage: @Composable (Boolean) -> Unit = { thumb ->
        MaterialLyricsPage(
            song, isPlaying, position, duration, lyrics, lyricsLoading, palette.surface, palette.chip,
            palette.text, palette.muted, palette.light, palette.segment, palette.onLight, actions, showThumb = thumb
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(palette.surface)) {
        if (landscape) {
            Crossfade(targetState = lyricsOpen, animationSpec = tween(380), label = "matLand") { showLyrics ->
                if (showLyrics) {
                    lyricsPage(true)
                } else {
                    Row(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Box(Modifier.fillMaxHeight().aspectRatio(1f).clip(RoundedCornerShape(16.dp))) { artwork(Modifier.fillMaxSize(), 0.dp, NoPad, 0.dp, 0.dp, false) }
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            ExpressiveButton(R.drawable.ic_xvox_chevron_down, palette.light, palette.chip, 44.dp, Modifier.width(44.dp), onClick = actions.onClose)
                            MaterialControls(song, isPlaying, position, duration, isLiked, isShuffleEnabled, repeatMode, palette, actions, Modifier.weight(1f))
                        }
                    }
                }
            }
            return@BoxWithConstraints
        }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val statusTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val size0 = minOf(maxWidth - 60.dp, maxHeight * .46f)
        val y0 = statusTop + 86.dp
        Crossfade(targetState = lyricsOpen, animationSpec = tween(380), label = "matPages") { showLyrics ->
            if (showLyrics) {
                lyricsPage(false)
            } else {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveButton(R.drawable.ic_xvox_chevron_down, palette.light, palette.chip, 44.dp, Modifier.width(44.dp), onClick = actions.onClose)
                        Text("Now Playing", color = palette.text, fontSize = 19.sp, modifier = Modifier.weight(1f).padding(start = 18.dp))
                        // Output and queue as one split pair.
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            ExpressiveButton(R.drawable.ic_xvox_ios_airplay, palette.light, palette.chip, 44.dp, Modifier.width(48.dp), ButtonPlace.FIRST, onClick = actions.onOutput)
                            ExpressiveButton(R.drawable.ic_xvox_queue, palette.light, palette.chip, 44.dp, Modifier.width(48.dp), ButtonPlace.MIDDLE, onClick = actions.onQueue)
                            // Layout and background, right of the queue.
                            ExpressiveButton(R.drawable.ic_xvox_settings, palette.light, palette.chip, 44.dp, Modifier.width(48.dp), ButtonPlace.LAST, onClick = actions.onMore)
                        }
                    }
                    Spacer(Modifier.height(30.dp + size0))
                    MaterialControls(song, isPlaying, position, duration, isLiked, isShuffleEnabled, repeatMode, palette, actions, Modifier.weight(1f))
                }
            }
        }
        // Clean rounded-square cover: nothing drawn behind or around it.
        val s = androidx.compose.ui.unit.lerp(size0, 54.dp, p)
        val cx = androidx.compose.ui.unit.lerp((maxWidth - size0) / 2, 22.dp, p)
        val cy = androidx.compose.ui.unit.lerp(y0, statusTop + 20.dp, p)
        // Travelling up to the lyrics header rounds the square into an avatar: at the end of the
        // travel the radius is half of the shrunken side, so it lands as a clean circle.
        // The pager spans the full width, so the next cover really arrives from the screen edge
        // and the previous one leaves through the other, with a gap between them. Opening the
        // lyrics closes a window around the one cover until it is the avatar.
        // Captured once: inside the Box content the BoxWithConstraints receiver is shadowed.
        val deckWidth = maxWidth
        val gapRest = ((deckWidth - size0) / 2).coerceAtLeast(18.dp)
        val gap = androidx.compose.ui.unit.lerp(gapRest, 0.dp, p).coerceAtLeast(0.dp)
        val window = remember(p, cx, s, deckWidth) { MatCoverWindow(cx, s, deckWidth, p) }
        Box(Modifier.absoluteOffset(0.dp, cy).width(deckWidth).height(s).clip(window)) {
            artwork(
                Modifier.fillMaxSize(), 0.dp,
                PaddingValues(start = cx, end = (deckWidth - cx - s).coerceAtLeast(0.dp)),
                gap, androidx.compose.ui.unit.lerp(16.dp, s / 2, p), false
            )
        }
        if (lyricsOpen) {
            Box(Modifier.absoluteOffset(16.dp, statusTop + 14.dp).size(66.dp, 66.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = actions.onCloseLyrics))
        }
    }
}

@Composable
private fun SegmentChip(
    label: String, selected: Boolean, accent: Color, onAccent: Color, onSurface: Color, soft: Color,
    modifier: Modifier, onClick: () -> Unit
) {
    val bg by androidx.compose.animation.animateColorAsState(if (selected) accent else soft, tween(220), label = "segBg")
    Box(
        modifier.height(58.dp).clip(RoundedCornerShape(if (selected) 29.dp else 18.dp)).background(bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) onAccent else onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** A window over the cover strip: the whole width at rest, shrinking to the avatar as lyrics open. */
private class MatCoverWindow(
    private val cover: Dp, private val side: Dp, private val width: Dp, private val p: Float
) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density
    ): androidx.compose.ui.graphics.Outline {
        val left = with(density) { cover.toPx() } * p
        val right = with(density) { width.toPx() } - with(density) { (width - cover - side).coerceAtLeast(0.dp).toPx() } * p
        val radius = with(density) { (side / 2).toPx() } * p
        return androidx.compose.ui.graphics.Outline.Rounded(
            androidx.compose.ui.geometry.RoundRect(left, 0f, right, size.height, CornerRadius(radius, radius))
        )
    }
}

private enum class ButtonPlace { ALONE, FIRST, MIDDLE, LAST }

/**
 * Material 3 Expressive button. Grouped buttons have round outer corners and tight inner ones;
 * touching one squares it off, and a selected one turns fully round.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpressiveButton(
    res: Int,
    tint: Color,
    fill: Color,
    height: Dp,
    modifier: Modifier = Modifier,
    place: ButtonPlace = ButtonPlace.ALONE,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(pressed) {
        if (pressed) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
    }
    val round = height / 2
    fun target(outer: Boolean): Dp = when {
        pressed -> 12.dp
        selected || outer -> round
        else -> 10.dp
    }
    val motion = spring<Dp>(dampingRatio = .82f, stiffness = Spring.StiffnessMediumLow)
    val start by animateDpAsState(target(place == ButtonPlace.ALONE || place == ButtonPlace.FIRST), motion, label = "exStart")
    val end by animateDpAsState(target(place == ButtonPlace.ALONE || place == ButtonPlace.LAST), motion, label = "exEnd")
    val colour by animateColorAsState(fill, tween(220), label = "exFill")
    val scale by animateFloatAsState(
        if (pressed) .95f else 1f,
        spring(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow),
        label = "exScale"
    )
    val startCorner = start.coerceAtLeast(0.dp)
    val endCorner = end.coerceAtLeast(0.dp)
    Box(
        modifier
            .height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(topStart = startCorner, topEnd = endCorner, bottomEnd = endCorner, bottomStart = startCorner))
            .background(colour)
            .combinedClickable(interactionSource = source, indication = null, onLongClick = onLongClick, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(res), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    }
}

/**
 * Material 3 squiggly progress: the played part is a travelling wave that flattens when paused or
 * while seeking; the rest is a straight track.
 */
@Composable
private fun WavySlider(
    fraction: Float,
    playing: Boolean,
    onCommit: (Float) -> Unit,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val commit by rememberUpdatedState(onCommit)
    val amplitude by animateFloatAsState(if (playing && drag == null) 1f else 0f, tween(350), label = "waveAmp")
    val phase = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(playing) {
        while (playing) {
            phase.snapTo(0f)
            phase.animateTo((2.0 * Math.PI).toFloat(), tween(1400, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    var f = (down.position.x / w).coerceIn(0f, 1f)
                    drag = f
                    down.consume()
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        f = (change.position.x / w).coerceIn(0f, 1f)
                        drag = f
                        change.consume()
                    }
                    commit(f)
                    drag = null
                }
            }
    ) {
        val shown = (drag ?: fraction).coerceIn(0f, 1f)
        val stroke = 5.dp.toPx()
        val gap = 7.dp.toPx()
        val mid = size.height / 2f
        val head = (size.width * shown).coerceIn(stroke / 2f, size.width - stroke / 2f)
        val wavelength = 34.dp.toPx()
        val height = 3.dp.toPx() * amplitude
        val end = head - gap
        if (end > stroke / 2f) {
            val path = Path()
            var x = stroke / 2f
            fun waveY(at: Float) =
                mid + height * kotlin.math.sin(at / wavelength * (2.0 * Math.PI).toFloat() - phase.value)
            path.moveTo(x, waveY(x))
            while (x < end) {
                x = (x + 2.dp.toPx()).coerceAtMost(end)
                path.lineTo(x, waveY(x))
            }
            drawPath(
                path, color,
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }
        if (head + gap < size.width - stroke / 2f) {
            drawLine(
                trackColor, Offset(head + gap, mid), Offset(size.width - stroke / 2f, mid),
                strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
        drawCircle(color, 2.dp.toPx(), Offset(size.width - stroke / 2f, mid))
        drawCircle(color, (if (drag != null) 10.dp else 7.5.dp).toPx(), Offset(head, mid))
    }
}
