package com.xvox.music.player.nowplaying

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import androidx.compose.ui.draw.drawBehind
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.blur.xvoxGlassRim
import com.xvox.music.core.ui.effects.XvoxPlateColors
import com.xvox.music.core.ui.effects.rememberXvoxPlate
import com.xvox.music.core.ui.effects.xvoxPlateShape
import com.xvox.music.core.ui.haptics.LocalXvoxHaptics
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.features.settings.sections.describeDevice
import com.xvox.music.features.settings.sections.rememberAudioOutputs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/*
 * The two iOS Now Playing sheets, built to the references they came from.
 *
 * Both ride on the presentation the player's other option sheets already use: the player behind
 * them is blurred for real (a render effect on the player itself, the same one the settings sheets
 * use), so the card only lays a tint over live, correctly-placed pixels. Nothing samples a
 * recorded layer, so the page behind can never look like it is sliding on its own.
 *
 * The presentation itself is the reference's: the card grows out of a 66dp circle at the bottom
 * centre — scale .18 -> 1 from `50% calc(100% - 33px)` — while the scrim fades in behind it.
 * Pulling the card down scales and fades it back toward that circle, finger-linked, and letting go
 * past the threshold closes it.
 */

/** The plate every iOS song surface shares, provided by [IosSheetFrame]. */
private val LocalIosSheetPlate = compositionLocalOf<XvoxPlateColors> {
    XvoxPlateColors(dark = true, body = .38f)
}

private val SheetPlate: XvoxPlateColors @Composable get() = LocalIosSheetPlate.current
private val SheetLine: Color @Composable get() = SheetPlate.hairline
private val SheetHairline: Color @Composable get() = SheetPlate.separator
private val SheetSecondary: Color @Composable get() = SheetPlate.secondary
private val SheetInk: Color @Composable get() = SheetPlate.ink
private val SheetFill: Color @Composable get() = SheetPlate.ink.copy(alpha = .94f)

/**
 * What the iOS cards blur. Now Playing sets this to its own layer while it is on screen; with no
 * player up, the cards blur the live page like the held song menu does.
 */
object XvoxCardBackdrop {
    var haze: HazeState? = null
}

/**
 * The held song menu's page treatment, unchanged: Haze ultra-thin over the live layer, dimmed by
 * the theme's own scrim colour.
 */
@OptIn(ExperimentalHazeApi::class, ExperimentalHazeMaterialsApi::class)
@Composable
internal fun XvoxCardScrim(progress: () -> Float, modifier: Modifier = Modifier) {
    val colors = com.xvox.music.core.design.theme.XvoxTheme.colors
    val dark = !colors.isLight
    // Inside Now Playing, and on iOS pages other than Home, the page behind is only faded; the
    // card itself is what blurs (see xvoxCardLive).
    val cardBlurs = XvoxCardBackdrop.haze != null || com.xvox.music.core.ui.effects.XvoxPageBackdrop.cardOnly
    val haze = if (cardBlurs) null else com.xvox.music.core.ui.effects.XvoxPageBackdrop.haze
    val scrimColor = if (colors.isLight) colors.primaryText else colors.background
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
            .then(
                if (haze != null) {
                    Modifier.hazeEffect(state = haze, style = HazeMaterials.ultraThin(colors.background)) {
                        inputScale = HazeInputScale.Fixed(0.33f)
                    }
                } else Modifier
            )
            .drawBehind { drawRect(scrimColor, alpha = if (dark) .30f else .10f) }
    )
}

/** Live blur for a card plate: the player behind it in Now Playing, the page in card-only mode. */
@OptIn(ExperimentalHazeApi::class, ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.xvoxCardLive(): Modifier {
    val source = XvoxCardBackdrop.haze
        ?: if (com.xvox.music.core.ui.effects.XvoxPageBackdrop.cardOnly) com.xvox.music.core.ui.effects.XvoxPageBackdrop.haze else null
    if (source == null) return this
    val bg = com.xvox.music.core.design.theme.XvoxTheme.colors.background
    return this.hazeEffect(state = source, style = HazeMaterials.ultraThin(bg)) {
        inputScale = HazeInputScale.Fixed(0.33f)
    }
}

/** Shared card + scrim + drag-to-dismiss presentation for both sheets. */
@Composable
private fun IosSheetFrame(
    maxWidth: Dp = 404.dp,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    val plate = rememberXvoxPlate()
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }

    fun close(fromDrag: Boolean = false) {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, tween(if (fromDrag) 170 else 220, easing = FastOutSlowInEasing))
            onClose()
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = .78f, stiffness = 420f))
    }
    BackHandler(onBack = { close() })

    val drop = (drag / 260f).coerceIn(0f, 1f)
    val shown = (progress.value * (1f - drop * .55f)).coerceIn(0f, 1f)

    Box(Modifier.fillMaxSize()) {
        XvoxCardScrim(
            progress = { progress.value * (1f - drop * .7f) },
            modifier = Modifier.pointerInput(Unit) { detectTapGestures { close() } }
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp, start = 12.dp, end = 12.dp)
                .fillMaxWidth(.94f)
                .widthIn(max = maxWidth)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(.5f, 1f)
                    val s = .18f + .82f * shown
                    scaleX = s
                    scaleY = s
                    alpha = shown
                    translationY = drag
                }
                .clip(xvoxPlateShape)
                .xvoxCardLive()
                .background(plate.plate)
                .xvoxGlassRim(xvoxPlateShape, hairlineColor = plate.hairline)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            // Closing from a pull keeps the card where the finger left it and fades it
                            // out from there; only a short pull springs back.
                            if (drag > 90f) close(fromDrag = true) else drag = 0f
                        },
                        onDragCancel = { drag = 0f }
                    ) { change, dy ->
                        // Only a downward pull moves the card; upward drags belong to its content.
                        if (drag > 0f || dy > 0f) {
                            change.consume()
                            drag = (drag + dy * .8f).coerceIn(0f, 640f)
                        }
                    }
                }
        ) {
            androidx.compose.runtime.CompositionLocalProvider(LocalIosSheetPlate provides plate) {
                content()
            }
        }
    }
}

/* ───────────────────────── Song info ───────────────────────── */

private class InfoRow(val label: String, val value: String)

private fun iosInfoRows(
    song: Song,
    duration: Long,
    trackIndex: Int,
    trackCount: Int,
    meta: Map<String, String> = emptyMap()
): List<InfoRow> {
    val ext = song.displayName.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" }
    val kbps = if (duration > 0 && song.sizeBytes > 0) (song.sizeBytes * 8L / duration).toInt() else 0
    val mb = if (song.sizeBytes > 0) "%.2f MB".format(song.sizeBytes / 1048576f) else "Unknown"
    val location = if (song.folderPath.isBlank()) song.displayName
    else "${song.folderPath.trimEnd('/')}/${song.displayName}"
    val derived = listOf(
        InfoRow("Title", song.title),
        InfoRow("Artist", song.artist),
        InfoRow("Album", song.folderName.ifBlank { "Unknown" }),
        InfoRow("Album artist", song.artist),
        InfoRow("Duration", fmtQueueTime(duration)),
        InfoRow("Format", ext),
        InfoRow("File name", song.displayName),
        InfoRow("File size", mb),
        InfoRow("Bitrate", if (kbps > 0) "$kbps kbps" else "Unknown"),
        InfoRow("Track", if (trackCount > 0) "${trackIndex + 1} of $trackCount" else "Unknown"),
        InfoRow("Folder", song.folderName.ifBlank { "Unknown" }),
        InfoRow("Location", location)
    )
    if (meta.isEmpty()) return derived
    // The reader's values win where it has them; anything it knows that the card doesn't yet show
    // is added just above Location, so the bottom of the list stays the file path.
    val merged = derived.map { row -> InfoRow(row.label, meta[row.label]?.takeIf { it.isNotBlank() } ?: row.value) }
    val extra = meta.filterKeys { key -> derived.none { it.label == key } }.map { InfoRow(it.key, it.value) }
    val (head, tail) = merged.partition { it.label != "Location" }
    return head + extra + tail
}

/**
 * Reference 1: the Song info card. Header (Song Info / title / artist) over a hairline, the
 * metadata rows, a floating chevron while rows remain below, and a full-width Done button.
 */
@Composable
fun XvoxIosSongInfoSheet(
    song: Song,
    duration: Long,
    trackIndex: Int,
    trackCount: Int,
    meta: Map<String, String> = emptyMap(),
    onClose: () -> Unit
) {
    val rows = remember(song, duration, trackIndex, trackCount, meta) {
        iosInfoRows(song, duration, trackIndex, trackCount, meta)
    }
    val scroll = rememberScrollState()
    val more by remember { derivedStateOf { scroll.value < scroll.maxValue - 8 } }
    val chevron by animateFloatAsState(if (more) 1f else 0f, tween(180), label = "iosInfoChevron")

    IosSheetFrame(onClose = onClose) {
        Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 14.dp)) {
                Text(
                    "Song Info",
                    color = SheetInk,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    song.title,
                    color = SheetInk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    song.artist,
                    color = SheetSecondary,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(SheetHairline))

            Box(Modifier.fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(scroll)
                ) {
                    rows.forEachIndexed { index, row ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                row.label,
                                color = SheetSecondary,
                                fontSize = 15.5.sp,
                                modifier = Modifier.width(112.dp)
                            )
                            Text(
                                row.value,
                                color = SheetInk,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (index < rows.lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(SheetHairline))
                        }
                    }
                }
                Icon(
                    painterResource(R.drawable.ic_xvox_chevron_down),
                    contentDescription = null,
                    tint = SheetSecondary,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .size(16.dp)
                        .graphicsLayer { alpha = chevron }
                )
            }

            Box(Modifier.fillMaxWidth().height(1.dp).background(SheetHairline))
            Text(
                "Done",
                color = SheetInk,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )
                    .padding(top = 14.dp, bottom = 12.dp)
            )
        }
    }
}

/* ───────────────────────── Audio output ───────────────────────── */

/**
 * Reference 2: the Audio output card. Two pill sliders (app + system volume) with detached ticks
 * and a percentage readout that only exists while the finger is down, a borderless devices card
 * with a detached divider, and a standalone Bluetooth card under its own gap.
 */
@Composable
fun XvoxIosAudioOutputSheet(
    route: String,
    appVolume: Float,
    onRouteChange: (String) -> Unit,
    onAppVolume: (Float) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalXvoxHaptics.current
    val outputs = rememberAudioOutputs(context)
    val headset = outputs.connectedHeadset
    val headsetName = headset?.let { describeDevice(it) }
    val manager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var systemVolume by remember {
        mutableFloatStateOf(
            runCatching {
                val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                manager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max
            }.getOrDefault(50f)
        )
    }
    fun writeSystemVolume(percent: Float) {
        systemVolume = percent
        runCatching {
            val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            manager.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                (percent / 100f * max).roundToInt().coerceIn(0, max),
                0
            )
        }
    }

    val selected = if (route == "headset" && headset != null) "headset" else "phone"
    var btFlash by remember { mutableStateOf(false) }
    LaunchedEffect(btFlash) {
        if (btFlash) {
            delay(650)
            btFlash = false
        }
    }
    fun openBluetoothSettings() {
        runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
    }

    IosSheetFrame(onClose = onClose) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp, bottom = 16.dp)
        ) {
            Text(
                "Audio output",
                color = SheetInk,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                modifier = Modifier.padding(start = 6.dp, bottom = 16.dp)
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    IosSliderLabel("App Volume")
                    IosPillSlider(
                        value = appVolume.coerceIn(0f, 1f) * 100f,
                        onChange = { onAppVolume((it / 100f).coerceIn(0f, 1f)) },
                        onDown = { haptics.tap() }
                    )
                }
                Column(Modifier.weight(1f)) {
                    IosSliderLabel("System Volume")
                    IosPillSlider(
                        value = systemVolume,
                        onChange = { writeSystemVolume(it) },
                        onDown = { haptics.tap() }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(SheetInk.copy(alpha = .065f))
            ) {
                IosDeviceRow(
                    icon = R.drawable.ic_xvox_phone,
                    title = "This phone",
                    subtitle = if (selected == "phone") "Playing here" else "Built-in speaker",
                    selected = selected == "phone",
                    onSelect = { haptics.tap(); onRouteChange("phone") }
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 26.dp)
                        .height(1.dp)
                        .background(SheetHairline)
                )
                IosDeviceRow(
                    icon = R.drawable.ic_xvox_headset,
                    title = headsetName ?: "Headset",
                    subtitle = when {
                        selected == "headset" -> "Playing here"
                        headset != null -> "Connected"
                        else -> "No headset connected"
                    },
                    selected = selected == "headset",
                    onSelect = {
                        haptics.tap()
                        if (headset != null) onRouteChange("headset") else openBluetoothSettings()
                    }
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (btFlash) Color(0x150A84FF) else SheetInk.copy(alpha = .065f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptics.tap()
                        btFlash = true
                        openBluetoothSettings()
                    }
                    .padding(horizontal = 15.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (btFlash) Color(0x2E0A84FF) else SheetInk.copy(alpha = .11f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_xvox_bluetooth),
                        contentDescription = null,
                        tint = if (btFlash) Color(0xFF0A84FF) else SheetInk,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    "Open Bluetooth Settings",
                    color = SheetInk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painterResource(R.drawable.ic_xvox_caret_right),
                    contentDescription = null,
                    tint = SheetSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun IosSliderLabel(text: String) {
    Text(
        text,
        color = SheetSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
    )
}

/** One row of the borderless devices card. */
@Composable
private fun IosDeviceRow(
    icon: Int,
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) SheetInk.copy(alpha = .10f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect
            )
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(SheetInk.copy(alpha = if (selected) .20f else .11f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = SheetInk,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = SheetInk,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                color = SheetSecondary,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val checkAlpha by animateFloatAsState(if (selected) 1f else 0f, tween(160), label = "iosCheck")
        val checkScale by animateFloatAsState(
            if (selected) 1f else .45f,
            spring(dampingRatio = .62f, stiffness = 520f),
            label = "iosCheckS"
        )
        Box(
            Modifier
                .padding(start = 12.dp)
                .size(20.dp)
                .graphicsLayer { alpha = checkAlpha; scaleX = checkScale; scaleY = checkScale },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.ic_xvox_check),
                contentDescription = null,
                tint = SheetInk,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Pill slider: 44dp tall with an 18dp radius, filled left of the read position, three detached
 * ticks, a speaker glyph that follows the level, and a percentage readout that fades in only while
 * the finger is down.
 */
@Composable
private fun IosPillSlider(
    value: Float,
    onChange: (Float) -> Unit,
    onDown: () -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    val pct = value.coerceIn(0f, 100f)
    val stretch by animateFloatAsState(
        if (dragging) 1.06f else 1f,
        spring(dampingRatio = .7f, stiffness = 700f),
        label = "iosSliderS"
    )
    val readout by animateFloatAsState(if (dragging) 1f else 0f, tween(140), label = "iosReadout")
    val icon = when {
        pct <= 0.5f -> R.drawable.ic_xvox_mute
        pct < 35f -> R.drawable.ic_xvox_volume_low
        else -> R.drawable.ic_xvox_volume_high
    }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .graphicsLayer { scaleY = stretch }
            .clip(RoundedCornerShape(18.dp))
            .background(SheetInk.copy(alpha = .12f))
            .border(1.dp, SheetInk.copy(alpha = .10f), RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onChange((offset.x / size.width.coerceAtLeast(1) * 100f).coerceIn(0f, 100f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true; onDown() },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false }
                ) { change, _ ->
                    change.consume()
                    onChange((change.position.x / size.width.coerceAtLeast(1) * 100f).coerceIn(0f, 100f))
                }
            }
    ) {
        val track = maxWidth
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(pct / 100f)
                .background(SheetFill)
        )
        listOf(.25f, .5f, .75f).forEach { t ->
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = track * t - 0.75.dp)
                    .width(1.5.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(Color(0x8C9CA3AF))
            )
        }
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = SheetInk,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(16.dp)
        )
        Box(
            Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = readout
                    scaleX = .85f + .15f * readout
                    scaleY = .85f + .15f * readout
                }
                .clip(CircleShape)
                .background(Color(0xA314161C))
                .border(1.dp, SheetInk.copy(alpha = .2f), CircleShape)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                "${pct.roundToInt()}%",
                color = SheetInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/* ───────────────────────── Song info, from anywhere ───────────────────────── */

/** One request to show the iOS Song info card, whoever asked for it. */
class XvoxIosInfoRequest(
    val song: Song,
    val duration: Long = 0L,
    val trackIndex: Int = 0,
    val trackCount: Int = 0
) {
    /** Richer metadata once the reader has answered; keys are the card's row labels. */
    var meta by androidx.compose.runtime.mutableStateOf<Map<String, String>>(emptyMap())
}

/**
 * The same Song info card, available to the whole app: Now Playing's three-dot panel, Home's
 * long-press menu, the library — anything that shows a song can ask for it. The host sits at the
 * root, above every screen, so one card serves them all.
 */
object XvoxIosInfoSheet {
    var request by androidx.compose.runtime.mutableStateOf<XvoxIosInfoRequest?>(null)
        private set

    fun show(request: XvoxIosInfoRequest) {
        this.request = request
    }

    fun hide() {
        request = null
    }

    /** Fill in the real tags after the card is already on screen, without restarting it. */
    fun updateInfo(info: com.xvox.music.features.home.SongInfo) {
        val current = request ?: return
        val pairs = mutableListOf<Pair<String, String>>()
        fun add(label: String, value: String) {
            if (value.isNotBlank() && value != "Unknown") pairs += label to value
        }
        add("Album", info.album)
        add("Album artist", info.albumArtist)
        add("Genre", info.genre)
        add("Year", info.year)
        add("Sample rate", info.sampleRate)
        add("Format", info.format)
        add("File name", info.fileName)
        add("Bitrate", info.bitrate)
        add("File size", info.size)
        add("Track", info.trackNumber)
        add("Location", info.location)
        current.meta = pairs.toMap()
    }
}

@Composable
fun XvoxIosInfoSheetHost() {
    val request = XvoxIosInfoSheet.request ?: return
    androidx.compose.runtime.key(request) {
        Box(Modifier.fillMaxSize()) {
            XvoxIosSongInfoSheet(
                song = request.song,
                duration = request.duration,
                trackIndex = request.trackIndex,
                trackCount = request.trackCount,
                meta = request.meta,
                onClose = { XvoxIosInfoSheet.hide() }
            )
        }
    }
}
