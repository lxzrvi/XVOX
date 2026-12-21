package com.lxzrvi.xvox.nowplaying

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Slider whose rail gets thicker while it is held. Reads its value only in the draw phase. */
@Composable
internal fun XvoxSliderBar(
    value: () -> Float,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalXvoxColors.current
    var held by remember { mutableStateOf(false) }
    val rail by animateDpAsState(if (held) 16.dp else 12.dp, tween(180, easing = XvoxEase), label = "rail")
    val onChangeNow by rememberUpdatedState(onChange)
    val onFinishedNow by rememberUpdatedState(onFinished)
    Box(
        modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    held = true
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    onChangeNow((down.position.x / w).coerceIn(0f, 1f))
                    drag(down.id) { change ->
                        onChangeNow((change.position.x / w).coerceIn(0f, 1f))
                        change.consume()
                    }
                    held = false
                    onFinishedNow()
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(rail)
                .clip(CircleShape)
                .background(colors.textMuted.copy(alpha = 0.4f))
                .drawBehind {
                    val frac = value().coerceIn(0f, 1f)
                    val w = size.width * frac
                    // filled part — bold
                    drawRect(colors.textPrimary, size = Size(w, size.height))
                    // bold rounded thumb at the progress point
                    val r = size.height * 0.9f
                    val cx = w.coerceIn(r, size.width - r)
                    drawCircle(colors.textPrimary, radius = r, center = Offset(cx, size.height / 2f))
                }
        )
    }
}

@Composable
internal fun XvoxControlsStack(
    state: XvoxPlayerState,
    actions: XvoxPlayerActions,
    deviceLabel: String,
    onDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalXvoxColors.current
    val dur = state.current?.durationMs ?: 0L
    var scrub by remember { mutableStateOf<Float?>(null) }
    var prevVolume by remember { mutableFloatStateOf(0.6f) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // ---- progress + time (normal, not italic)
        Column {
            XvoxSliderBar(
                value = { scrub ?: if (dur > 0) state.positionMs.toFloat() / dur else 0f },
                onChange = { scrub = it },
                onFinished = {
                    scrub?.let {
                        val ms = (it * dur).toLong()
                        state.positionMs = ms
                        actions.seekTo(ms)
                    }
                    scrub = null
                }
            )
            val shownMs = scrub?.let { (it * dur).toLong() } ?: state.positionMs
            val timeStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colors.textSecondary, fontFeatureSettings = "tnum")
            Row(Modifier.fillMaxWidth().padding(top = 0.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(shownMs), style = timeStyle)
                Text(if (dur > 0) "-" + formatMs(dur - shownMs) else "--:--", style = timeStyle)
            }
        }

        // ---- transport
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundIconButton(Icons.Rounded.SkipPrevious, "Previous", 44.dp, 24.dp) { actions.previous() }
            val icons = listOf<ImageVector>(Icons.Rounded.Pause, Icons.Rounded.PlayArrow, Icons.Rounded.Stop)
            val order = listOf(XvoxPlayback.Pause, XvoxPlayback.Play, XvoxPlayback.Stop)
            XvoxSegmented(
                count = 3,
                selected = order.indexOf(state.playback).coerceAtLeast(0),
                onSelect = { actions.setPlayback(order[it]) },
                indicatorColor = colors.transportActive,
                modifier = Modifier.weight(1f).height(54.dp),
                containerColor = colors.transportBg,
                containerShape = RoundedCornerShape(22.dp),
                indicatorShape = RoundedCornerShape(17.dp),
                padding = 4.dp
            ) { i, active ->
                Icon(icons[i], null, tint = if (active) Color.White else colors.transportActive, modifier = Modifier.size(22.dp))
            }
            RoundIconButton(Icons.Rounded.SkipNext, "Next", 44.dp, 24.dp) { actions.next() }
        }

        // ---- volume (a little more breathing room above it)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                Icons.Rounded.VolumeOff, "Mute", tint = colors.textPrimary,
                modifier = Modifier.size(22.dp).clip(CircleShape).clickable {
                    if (state.volume > 0f) { prevVolume = state.volume; state.volume = 0f } else state.volume = prevVolume
                    actions.setVolume(state.volume)
                }.padding(2.dp)
            )
            XvoxSliderBar(
                value = { state.volume },
                onChange = { state.volume = it; if (it > 0f) prevVolume = it },
                onFinished = { actions.setVolume(state.volume) },
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Rounded.VolumeUp, "Max volume", tint = colors.textPrimary,
                modifier = Modifier.size(22.dp).clip(CircleShape).clickable { state.volume = 1f; actions.setVolume(1f) }.padding(2.dp)
            )
        }

        // ---- output device
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Row(
                Modifier.clip(CircleShape).clickable { onDevices() }.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.PhoneAndroid, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                Text("  $deviceLabel", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, desc: String, size: androidx.compose.ui.unit.Dp, iconSize: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val colors = LocalXvoxColors.current
    Box(Modifier.size(size).clip(CircleShape).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = colors.textPrimary, modifier = Modifier.size(iconSize))
    }
}
