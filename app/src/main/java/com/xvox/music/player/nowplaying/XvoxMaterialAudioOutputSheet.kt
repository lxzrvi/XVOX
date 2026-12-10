package com.xvox.music.player.nowplaying

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.ui.haptics.LocalXvoxHaptics
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.features.settings.sections.describeDevice
import com.xvox.music.features.settings.sections.rememberAudioOutputs
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Material You's Connect device card, built to its reference.
 *
 * Its palette is the theme accent mixed with the cover Now Playing is painting, so the card belongs
 * to the song that is playing while still reading as the same material as the rest of Material You:
 * the accent defines the hue family, the cover decides where in it the card sits.
 *
 * The olive block becomes the hero device panel (badge, name, volume row and the stationary-dot
 * slider whose dots never move, shrink or stretch — only their colour changes), then "Play on",
 * then a standalone Bluetooth settings row.
 */

private val MaterialPopEase = CubicBezierEasing(.2f, .9f, .3f, 1f)

private fun mMix(a: Color, b: Color, f: Float): Color = androidx.compose.ui.graphics.lerp(a, b, f)

@Composable
fun XvoxMaterialAudioOutputSheet(
    route: String,
    appVolume: Float,
    accent: Color,
    /** The colour Now Playing is painting for this cover. */
    tone: Color,
    isLight: Boolean,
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

    val accentInk = if (isLight) mMix(accent, Color.Black, .18f) else mMix(accent, Color.White, .24f)
    val card = mMix(if (isLight) Color(0xFFFDF9F6) else Color(0xFF17120F), tone, .10f)
    val ink = if (isLight) Color(0xFF221A16) else Color(0xFFF4EFEA)
    val secondary = if (isLight) Color(0xFF6E625C) else Color(0xFFD3C8C3)
    val hero = mMix(mMix(accentInk, tone, .38f), if (isLight) Color.Black else Color.Black, .12f)
    val heroBadge = mMix(hero, Color.White, .16f)
    val heroInk = mMix(hero, Color.White, .84f)
    val heroSub = mMix(hero, Color.White, .60f)
    val trackEmpty = mMix(hero, Color.White, .17f)
    val trackFull = mMix(hero, Color.White, .80f)
    val row = mMix(card, Color.White, if (isLight) .55f else .05f)
    val rowActive = mMix(hero, card, .55f)
    val actionCard = mMix(card, Color.Black, if (isLight) .06f else .28f)
    val badge = mMix(accentInk, card, .62f)

    var mode by remember { mutableStateOf("System") }
    var systemVolume by remember {
        mutableFloatStateOf(
            runCatching {
                val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                manager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max
            }.getOrDefault(50f)
        )
    }
    var appPct by remember { mutableFloatStateOf(appVolume.coerceIn(0f, 1f) * 100f) }
    var modeMenu by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) {
        if (toast != null) {
            kotlinx.coroutines.delay(2000)
            toast = null
        }
    }

    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(200, easing = MaterialPopEase)) }
    BackHandler(onBack = onClose)

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(Color.Black.copy(alpha = .72f))
                .pointerInput(Unit) { detectTapGestures { onClose() } }
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .fillMaxWidth(.92f)
                .widthIn(max = 420.dp)
                .graphicsLayer {
                    val v = progress.value
                    transformOrigin = TransformOrigin(.5f, 1f)
                    val s = .97f + .03f * v
                    scaleX = s
                    scaleY = s
                    translationY = (1f - v) * 48.toFloat()
                    alpha = v
                }
                .clip(RoundedCornerShape(28.dp))
                .background(card)
                .border(1.dp, Color.White.copy(alpha = .06f), RoundedCornerShape(28.dp))
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(22.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Connect device",
                    color = ink,
                    fontSize = 20.sp,
                    letterSpacing = ((-0.2).sp),
                    modifier = Modifier.weight(1f).padding(start = 2.dp)
                )
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(mMix(card, Color.White, .08f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClose
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_xvox_close),
                        contentDescription = "Close",
                        tint = ink,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(Modifier.height(18.dp))

            // Hero: the active device and its volume.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(hero)
                    .padding(18.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(50.dp).clip(CircleShape).background(heroBadge),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(
                                if (headset != null) R.drawable.ic_xvox_bluetooth else R.drawable.ic_xvox_phone
                            ),
                            contentDescription = null,
                            tint = heroInk,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            headsetName ?: "This phone",
                            color = heroInk,
                            fontSize = 20.sp,
                            lineHeight = 25.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (headset != null) "Bluetooth audio · Connected" else "Local playback · Phone speaker",
                            color = heroSub,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Row(Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(R.drawable.ic_xvox_volume_high),
                            contentDescription = null,
                            tint = mMix(hero, Color.White, .72f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Volume", color = mMix(hero, Color.White, .72f), fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Box {
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(heroBadge)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { modeMenu = !modeMenu }
                                .padding(start = 13.dp, end = 11.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(mode, color = mMix(hero, Color.White, .74f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                painterResource(R.drawable.ic_xvox_chevron_down),
                                contentDescription = null,
                                tint = mMix(hero, Color.White, .74f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (modeMenu) {
                            Column(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(y = 34.dp)
                                    .width(114.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(actionCard)
                                    .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(16.dp))
                                    .padding(4.dp)
                            ) {
                                listOf("System", "App").forEach { option ->
                                    Text(
                                        option,
                                        color = if (mode == option) mMix(accentInk, Color.White, .45f) else secondary,
                                        fontSize = 13.sp,
                                        fontWeight = if (mode == option) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(11.dp))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                mode = option
                                                modeMenu = false
                                                toast = "Volume mode: $option"
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                StationaryDotSlider(
                    value = if (mode == "System") systemVolume else appPct,
                    empty = trackEmpty,
                    full = trackFull,
                    dim = mMix(hero, Color.White, .38f),
                    onChange = { pct ->
                        if (mode == "System") {
                            systemVolume = pct
                            runCatching {
                                val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                manager.setStreamVolume(
                                    AudioManager.STREAM_MUSIC,
                                    (pct / 100f * max).roundToInt().coerceIn(0, max),
                                    0
                                )
                            }
                        } else {
                            appPct = pct
                            onAppVolume((pct / 100f).coerceIn(0f, 1f))
                        }
                    }
                )
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "Play on",
                color = secondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 2.dp, bottom = 8.dp)
            )
            val phoneActive = route != "headset" || headset == null
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))) {
                MaterialDeviceRow(
                    icon = R.drawable.ic_xvox_phone,
                    name = "This phone",
                    active = phoneActive,
                    rowBg = if (phoneActive) rowActive else row,
                    ink = ink,
                    iconActive = ink,
                    iconIdle = mMix(accentInk, Color.White, .62f),
                    onSelect = { haptics.tap(); onRouteChange("phone") }
                )
                Spacer(Modifier.height(2.dp))
                MaterialDeviceRow(
                    icon = R.drawable.ic_xvox_headset,
                    name = headsetName ?: "Headset",
                    active = !phoneActive,
                    rowBg = if (!phoneActive) rowActive else row,
                    ink = ink,
                    iconActive = ink,
                    iconIdle = mMix(accentInk, Color.White, .62f),
                    onSelect = {
                        haptics.tap()
                        if (headset != null) onRouteChange("headset")
                        else runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(actionCard)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptics.tap()
                        runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(42.dp).clip(CircleShape).background(badge),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_xvox_bluetooth),
                        contentDescription = null,
                        tint = mMix(accentInk, Color.White, .58f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Bluetooth Settings", color = ink, fontSize = 14.5.sp, lineHeight = 19.sp)
                    Text(
                        headsetName ?: "Not connected",
                        color = secondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Icon(
                    painterResource(R.drawable.ic_xvox_caret_right),
                    contentDescription = null,
                    tint = secondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        toast?.let { text ->
            Text(
                text,
                color = ink,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
                    .clip(CircleShape)
                    .background(actionCard)
                    .border(1.dp, Color.White.copy(alpha = .12f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun MaterialDeviceRow(
    icon: Int,
    name: String,
    active: Boolean,
    rowBg: Color,
    ink: Color,
    iconActive: Color,
    iconIdle: Color,
    onSelect: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(rowBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = if (active) iconActive else iconIdle,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            name,
            color = ink,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            if (active) {
                Icon(
                    painterResource(R.drawable.ic_xvox_check),
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * The reference's slider: thirteen dots sit at fixed coordinates across the track and never move,
 * shrink or stretch. The fill grows under them and each dot only changes colour, hiding while the
 * thumb passes over it.
 */
@Composable
private fun StationaryDotSlider(
    value: Float,
    empty: Color,
    full: Color,
    dim: Color,
    onChange: (Float) -> Unit
) {
    val pct = value.coerceIn(4f, 96f)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onChange((change.position.x / size.width.coerceAtLeast(1) * 100f).coerceIn(4f, 96f))
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onChange((offset.x / size.width.coerceAtLeast(1) * 100f).coerceIn(4f, 96f))
                }
            }
    ) {
        val w = maxWidth
        // Unfilled base track after the thumb, then the filled one before it, both 4dp inset.
        Box(
            Modifier
                .offset(x = w * (pct / 100f) + 6.dp, y = 4.dp)
                .width((w * ((100f - pct) / 100f) - 6.dp).coerceAtLeast(0.dp))
                .height(32.dp)
                .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 999.dp, bottomEnd = 999.dp))
                .background(empty)
        )
        Box(
            Modifier
                .padding(top = 4.dp)
                .width((w * (pct / 100f) - 6.dp).coerceAtLeast(0.dp))
                .height(32.dp)
                .clip(RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp, topEnd = 4.dp, bottomEnd = 4.dp))
                .background(full)
        )
        // The dots: fixed positions, colour only.
        repeat(13) { index ->
            val pos = 5.5f + index * (89f / 12f)
            val near = abs(pos - pct) < 2.2f
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = w * (pos / 100f) - 2.dp)
                    .size(4.dp)
                    .graphicsLayer { alpha = if (near) 0f else 1f }
                    .clip(CircleShape)
                    .background(if (pos < pct) dim else mMix(empty, Color.White, .34f))
            )
        }
        // Thumb.
        Box(
            Modifier
                .offset(x = w * (pct / 100f) - 2.dp)
                .width(4.dp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(full)
        )
    }
}
