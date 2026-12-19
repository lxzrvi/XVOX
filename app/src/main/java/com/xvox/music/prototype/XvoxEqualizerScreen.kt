package com.xvox.music.prototype

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.coroutines.launch

/* =====================================================================
   EQUALIZER PAGE — normal | system | xveq tri-switch
   top card: profiles + frequency curve + band faders
   normal: TONE & OUTPUT · system: SYSTEM AUDIO
   xveq: BANDS & PARAMETRIC + DYNAMICS & STEREO + GAIN STAGING
   ===================================================================== */

private val EqBg = Color(0xFF000000)
private val EqInk = Color(0xFFF4F4F4)
private val EqMuted = Color(0xFF8A8A8A)
private val EqTile = Color(0xFF121212)
private val EqTile2 = Color(0xFF181818)
private val EqCurveBg = Color(0xFF151515)
private val EqCurve = Color(0xFFD4D4D4)

private val Freq8 = listOf(25f, 63f, 160f, 400f, 1000f, 2500f, 6300f, 16000f)

private fun logBands(n: Int, f0: Float, f1: Float): List<Float> {
    val ratio = (f1 / f0).toDouble().pow(1.0 / (n - 1))
    return (0 until n).map { (f0 * ratio.pow(it.toDouble())).toFloat() }
}

private fun freqLabel(f: Float): String = when {
    f >= 1000f -> {
        val k = f / 1000f
        (if (k % 1f == 0f) k.toInt().toString() else "%.1f".format(k)) + "K"
    }
    else -> f.toInt().toString()
}

/* preset curves over the 8-band bank */
private val PRESET_CURVES: Map<String, List<Float>> = mapOf(
    "Normal" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    "Rock" to listOf(5f, 4f, 2f, 0f, -1f, 1f, 3f, 4f),
    "Pop" to listOf(-1f, 0f, 2f, 4f, 3f, 0f, -1f, -2f),
    "Jazz" to listOf(3f, 2f, 1f, 2f, 0f, 1f, 2f, 3f),
    "Classical" to listOf(-1f, 0f, 1f, 1f, 0f, 1f, 2f, 3f),
    "Vocal" to listOf(-2f, -1f, 1f, 3f, 4f, 3f, 1f, 0f),
    "Dance" to listOf(6f, 4f, 1f, -2f, -1f, 1f, 4f, 6f)
)
private val PROFILE_NAMES = listOf("CUSTOM 1") + PRESET_CURVES.keys

/* parametric band slot */
private class ProBand {
    var type by mutableStateOf("Bell")
    var freq by mutableFloatStateOf(1000f)
    var gain by mutableFloatStateOf(0f)
    var q by mutableFloatStateOf(1f)
}

/* full A/B slot — xveq */
private class ProSlot(bands: Int) {
    var bandCount by mutableIntStateOf(bands)
    val gains = mutableStateListOf<Float>().apply { repeat(31) { add(0f) } }
    val params = List(4) { ProBand() }
    var compRatio by mutableIntStateOf(2)
    var compThresh by mutableFloatStateOf(-12f)
    var compRelease by mutableFloatStateOf(120f)
    var limiterOn by mutableStateOf(true)
    var ceiling by mutableFloatStateOf(-0.3f)
    var midSide by mutableFloatStateOf(0f)
    var width by mutableFloatStateOf(100f)
    var clipProtection by mutableStateOf(true)
    var preamp by mutableFloatStateOf(0f)
    var output by mutableFloatStateOf(0f)
}

@Composable
fun XvoxEqualizerScreen(onClose: () -> Unit = {}) {
    val scroll = rememberScrollState()
    var mode by remember { mutableIntStateOf(0) } // 0 normal | 1 system | 2 xveq
    var profileIndex by remember { mutableIntStateOf(0) }
    var profileOpen by remember { mutableStateOf(false) }
    var activeSlot by remember { mutableIntStateOf(0) } // 0 proA | 1 proB

    // normal/system 8-band state
    val gains8 = remember { mutableStateListOf<Float>().apply { repeat(8) { add(0f) } } }

    val proA = remember { ProSlot(10) }
    val proB = remember { ProSlot(10) }
    val slot = if (activeSlot == 0) proA else proB

    // tone & output (normal)
    var bass by remember { mutableFloatStateOf(0f) }
    var mid by remember { mutableFloatStateOf(0f) }
    var treble by remember { mutableFloatStateOf(0f) }
    var balance by remember { mutableFloatStateOf(0f) }
    var volume by remember { mutableFloatStateOf(100f) }
    var bassBoost by remember { mutableFloatStateOf(4f) }
    var bassBoostOn by remember { mutableStateOf(false) }
    var loudness by remember { mutableFloatStateOf(55f) }
    var loudnessOn by remember { mutableStateOf(false) }

    // REAL EQ: push normal-view bands into the live biquad processor
    LaunchedEffect(gains8.toList(), bass, mid, treble) {
        val bands = ArrayList<com.xvox.music.playback.XvoxEq.Band>()
        val freqs = floatArrayOf(25f, 63f, 160f, 400f, 1000f, 2500f, 6300f, 16000f)
        for (i in gains8.indices) {
            if (i < freqs.size) {
                bands.add(com.xvox.music.playback.XvoxEq.Band(freqs[i], gains8[i], 1f, com.xvox.music.playback.XvoxEq.TYPE_BELL))
            }
        }
        bands.add(com.xvox.music.playback.XvoxEq.Band(100f, bass, 0.8f, com.xvox.music.playback.XvoxEq.TYPE_LOW_SHELF))
        bands.add(com.xvox.music.playback.XvoxEq.Band(8000f, treble, 0.8f, com.xvox.music.playback.XvoxEq.TYPE_HIGH_SHELF))
        com.xvox.music.playback.XvoxEq.update(bands)
    }

    // system audio
    var sysVol by remember { mutableFloatStateOf(75f) }
    var sysBalance by remember { mutableFloatStateOf(0f) }
    var sysBassBoost by remember { mutableFloatStateOf(4f) }
    var sysBassBoostOn by remember { mutableStateOf(true) }
    var sysLoudness by remember { mutableFloatStateOf(55f) }
    var sysLoudnessOn by remember { mutableStateOf(true) }

    var resetPulse by remember { mutableStateOf(false) }

    fun applyPreset(name: String) {
        PRESET_CURVES[name]?.let { curve ->
            curve.forEachIndexed { i, v -> if (i < gains8.size) gains8[i] = v }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(EqBg)
            .verticalScroll(scroll)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 96.dp)
    ) {
        // ---- header row: back + title
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeaderIcon(Icons.Outlined.ArrowBack, "Go back", RoundedCornerShape(20.dp, 10.dp, 10.dp, 10.dp), onClick = onClose)
            Text(
                "EQUALIZER",
                color = EqInk,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = XsDisplay,
                letterSpacing = 1.sp
            )
        }

        // ---- tri-switch: normal | system | xveq
        EqTriSwitch(
            mode = mode,
            onSelect = { mode = it },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )

        Spacer(Modifier.height(10.dp))

        // ---- EQUALIZER top card
        Column(
            Modifier
                .padding(horizontal = 14.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(44.dp, 44.dp, 24.dp, 24.dp))
                .background(EqTile)
                .padding(20.dp)
        ) {
            Text(
                "EQUALIZER",
                color = EqInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = XsDisplay,
                letterSpacing = 1.2.sp
            )

            Spacer(Modifier.height(12.dp))

            // profiles row — New + inline select
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EqTile2)
                        .xsPress(0.95f, RoundedCornerShape(12.dp)) {
                            profileIndex = 0
                            for (i in gains8.indices) gains8[i] = 0f
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = EqInk, modifier = Modifier.size(13.dp))
                    Text("New", color = EqInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = XsSans)
                }
                // inline expanding select (no popup)
                Column(Modifier.weight(1f)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(EqTile2)
                            .xsPress(0.95f, RoundedCornerShape(12.dp)) { profileOpen = !profileOpen }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            PROFILE_NAMES[profileIndex],
                            color = EqInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = XsMono,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Outlined.ArrowDropDown,
                            contentDescription = null,
                            tint = EqMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .rotate(if (profileOpen) 180f else 0f)
                        )
                    }
                    if (profileOpen) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EqTile2)
                        ) {
                            PROFILE_NAMES.forEachIndexed { i, name ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            profileIndex = i
                                            profileOpen = false
                                            if (i > 0) applyPreset(name)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        name,
                                        color = if (i == profileIndex) Color.White else EqMuted,
                                        fontSize = 12.sp,
                                        fontWeight = if (i == profileIndex) FontWeight.SemiBold else FontWeight.Normal,
                                        fontFamily = XsMono,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (i == profileIndex) {
                                        Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // frequency curve box
            val bands = if (mode == 2) slot.bandCount else 8
            val bandFreqs = when {
                mode != 2 -> Freq8
                slot.bandCount == 10 -> logBands(10, 25f, 16000f)
                slot.bandCount == 20 -> logBands(20, 25f, 16000f)
                else -> logBands(31, 25f, 16000f)
            }
            val bandGains = if (mode == 2) slot.gains else gains8

            FrequencyCurveBox(
                freqs = bandFreqs,
                gains = bandGains,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (mode == 2) 208.dp else 176.dp)
            )

            Spacer(Modifier.height(16.dp))

            // band faders bank
            BandFaders(
                freqs = bandFreqs,
                gains = bandGains,
                onGain = { i, v ->
                    bandGains[i] = v
                    if (mode != 2) profileIndex = 0
                }
            )
        }

        Spacer(Modifier.height(14.dp))

        when (mode) {
            0 -> NormalView(
                bass = bass, onBass = { bass = it },
                mid = mid, onMid = { mid = it },
                treble = treble, onTreble = { treble = it },
                balance = balance, onBalance = { balance = it },
                volume = volume, onVolume = { volume = it },
                bassBoost = bassBoost, onBassBoost = { bassBoost = it },
                bassBoostOn = bassBoostOn, onBassBoostOn = { bassBoostOn = it },
                loudness = loudness, onLoudness = { loudness = it },
                loudnessOn = loudnessOn, onLoudnessOn = { loudnessOn = it },
                onResetEq = {
                    for (i in gains8.indices) gains8[i] = 0f
                    profileIndex = 0
                    resetPulse = !resetPulse
                },
                onPreset = { name ->
                    applyPreset(name)
                    profileIndex = PROFILE_NAMES.indexOf(name).coerceAtLeast(1)
                }
            )
            1 -> SystemView(
                sysVol = sysVol, onSysVol = { sysVol = it },
                sysBalance = sysBalance, onSysBalance = { sysBalance = it },
                sysBassBoost = sysBassBoost, onSysBassBoost = { sysBassBoost = it },
                sysBassBoostOn = sysBassBoostOn, onSysBassBoostOn = { sysBassBoostOn = it },
                sysLoudness = sysLoudness, onSysLoudness = { sysLoudness = it },
                sysLoudnessOn = sysLoudnessOn, onSysLoudnessOn = { sysLoudnessOn = it }
            )
            else -> XveqView(
                slot = slot,
                activeSlot = activeSlot,
                onActiveSlot = { activeSlot = it },
                onResetEq = {
                    for (i in slot.gains.indices) slot.gains[i] = 0f
                    slot.params.forEach { it.gain = 0f }
                }
            )
        }
    }
}

/* =====================================================================
   TRI-SWITCH — #121212 r26/26/20/20, white thumb r22/18/18/16 → 24 → 18/22/16/18
   ===================================================================== */
@Composable
private fun EqTriSwitch(mode: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val labels = listOf("normal", "system", "xveq")
    val thumbShift by animateFloatAsState(mode / 2f, tween(240), label = "eqSwitch")
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(26.dp, 26.dp, 20.dp, 20.dp))
            .background(EqTile)
    ) {
        // thumb
        val tl by animateDpAsState(if (mode == 0) 22.dp else 18.dp, tween(240), label = "tl")
        val tr by animateDpAsState(if (mode == 1) 24.dp else if (mode == 2) 22.dp else 18.dp, tween(240), label = "tr")
        val br by animateDpAsState(if (mode == 1) 24.dp else if (mode == 2) 18.dp else 16.dp, tween(240), label = "br")
        val bl by animateDpAsState(if (mode == 2) 18.dp else if (mode == 1) 24.dp else 16.dp, tween(240), label = "bl")
        Box(
            Modifier
                .padding(4.dp)
                .fillMaxWidth(1f / 3f)
                .height(40.dp)
                .graphicsLayer { translationX = thumbShift * (size.width * 2f) }
                .clip(RoundedCornerShape(tl, tr, br, bl))
                .background(Color.White)
        )
        Row(Modifier.fillMaxSize()) {
            labels.forEachIndexed { i, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (i == mode) Color.Black else EqMuted,
                        fontSize = 12.5.sp,
                        fontWeight = if (i == mode) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = XsMono,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }
    }
}

/* =====================================================================
   FREQUENCY CURVE BOX — #151515 canvas, log-x 20–20k
   gridlines 100/1k, zero line, area gradient, curve #d4d4d4 2.2px,
   idle animated spectrum wave, draggable 4.2px white nodes
   ===================================================================== */
@Composable
private fun FrequencyCurveBox(
    freqs: List<Float>,
    gains: MutableList<Float>,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableIntStateOf(-1) }
    val idle = rememberInfiniteTransition(label = "spectrum")
    val wave by idle.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(2600, easing = LinearEasing), androidx.compose.animation.core.RepeatMode.Restart),
        label = "wave"
    )

    fun xOf(f: Float, w: Float) = (log10(f / 20f) / 3f) * w
    fun yOf(g: Float, h: Float) = h / 2f - (g / 12f) * (h / 2f - 10f)

    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(EqCurveBg)
            .padding(6.dp)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // gridlines at 100 / 1k
            listOf(100f, 1000f).forEach { f ->
                drawLine(
                    Color.White.copy(alpha = 0.08f),
                    Offset(xOf(f, w), 0f),
                    Offset(xOf(f, w), h),
                    strokeWidth = 1f
                )
            }
            // zero line
            drawLine(
                Color.White.copy(alpha = 0.16f),
                Offset(0f, h / 2f),
                Offset(w, h / 2f),
                strokeWidth = 1f
            )
            // idle animated spectrum wave
            if (dragging < 0) {
                val wavePath = Path().apply {
                    moveTo(0f, h / 2f)
                    var x = 0f
                    while (x <= w) {
                        val t = x / w
                        val amp = 6f + 4f * kotlin.math.sin((t * 4f + wave * 2f) * Math.PI.toFloat())
                        val y = h / 2f + amp * kotlin.math.sin((t * 7f + wave * 3f) * Math.PI.toFloat())
                        lineTo(x, y)
                        x += 6f
                    }
                }
                drawPath(wavePath, Color.White.copy(alpha = 0.07f), style = Stroke(1.5f))
            }
            // curve points
            val pts = freqs.mapIndexed { i, f ->
                Offset(xOf(f, w), yOf(gains.getOrElse(i) { 0f }, h))
            }
            // area gradient under curve
            val area = Path().apply {
                moveTo(0f, h / 2f)
                pts.forEach { lineTo(it.x, it.y) }
                lineTo(w, h / 2f)
                close()
            }
            drawPath(
                area,
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.16f),
                    1f to Color.White.copy(alpha = 0f),
                    startY = 0f,
                    endY = h
                )
            )
            // smooth curve
            val curve = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val cur = pts[i]
                    val midX = (prev.x + cur.x) / 2f
                    cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                }
            }
            drawPath(curve, EqCurve, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            // draggable 4.2px white nodes
            pts.forEachIndexed { i, p ->
                drawCircle(
                    if (i == dragging) Color.White else Color.White.copy(alpha = 0.92f),
                    radius = 4.2.dp.toPx(),
                    center = p
                )
            }
        }
        // drag layer for nodes
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(freqs.size) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            var best = -1
                            var bestD = Float.MAX_VALUE
                            freqs.forEachIndexed { i, f ->
                                val px = xOf(f, w)
                                val py = yOf(gains.getOrElse(i) { 0f }, h)
                                val d = Offset(px - pos.x, py - pos.y).getDistance()
                                if (d < bestD) {
                                    bestD = d
                                    best = i
                                }
                            }
                            if (bestD < 48f) dragging = best
                        },
                        onDragEnd = { dragging = -1 },
                        onDragCancel = { dragging = -1 },
                        onDrag = { change, amount ->
                            change.consume()
                            val i = dragging
                            if (i >= 0 && i < gains.size) {
                                val h = size.height.toFloat()
                                val cur = yOf(gains[i], h)
                                val newY = (cur + amount.y).coerceIn(10f, h - 10f)
                                val g = ((h / 2f - newY) / (h / 2f - 10f)) * 12f
                                gains[i] = g.coerceIn(-12f, 12f)
                            }
                        }
                    )
                }
        )
    }
}

/* =====================================================================
   BAND FADERS — 24×192 track, 1.5px white .16 border, guide dots at
   14/32/50/68/86%, fill from 50%, 22px white knob, +/− + freq labels
   ===================================================================== */
@Composable
private fun BandFaders(
    freqs: List<Float>,
    gains: List<Float>,
    onGain: (Int, Float) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        freqs.forEachIndexed { i, f ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // + button
                FaderStepButton("+") {
                    onGain(i, (gains.getOrElse(i) { 0f } + 1f).coerceAtMost(12f))
                }
                // track 24×192
                val gain = gains.getOrElse(i) { 0f }
                Box(
                    Modifier
                        .width(24.dp)
                        .height(192.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                        .pointerInput(i) {
                            detectVerticalDragGestures { change, amount ->
                                change.consume()
                                val h = 192.dp.toPx()
                                val cur = h / 2f - (gain / 12f) * (h / 2f - 11.dp.toPx())
                                val newY = (cur + amount).coerceIn(11.dp.toPx(), h - 11.dp.toPx())
                                val g = ((h / 2f - newY) / (h / 2f - 11.dp.toPx())) * 12f
                                onGain(i, g.coerceIn(-12f, 12f))
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        // guide dots 14/32/50/68/86%
                        listOf(0.14f, 0.32f, 0.5f, 0.68f, 0.86f).forEach { t ->
                            drawCircle(Color.White.copy(alpha = 0.14f), radius = 1.2.dp.toPx(), center = Offset(w / 2f, h * t))
                        }
                        // fill from 50% to value
                        val zero = h / 2f
                        val knobY = zero - (gain / 12f) * (zero - 11.dp.toPx())
                        drawLine(
                            Color.White.copy(alpha = 0.55f),
                            Offset(w / 2f, zero),
                            Offset(w / 2f, knobY),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        // 22px white knob
                        drawCircle(Color.White, radius = 11.dp.toPx(), center = Offset(w / 2f, knobY))
                    }
                }
                // − button
                FaderStepButton("−") {
                    onGain(i, (gains.getOrElse(i) { 0f } - 1f).coerceAtLeast(-12f))
                }
                Text(
                    freqLabel(f),
                    color = EqMuted,
                    fontSize = 9.sp,
                    fontFamily = XsMono,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FaderStepButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .width(24.dp)
            .height(22.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(EqTile2)
            .xsPress(0.9f, RoundedCornerShape(7.dp), onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = EqInk, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = XsSans)
    }
}

/* =====================================================================
   NORMAL VIEW — TONE & OUTPUT + presets
   ===================================================================== */
@Composable
private fun NormalView(
    bass: Float, onBass: (Float) -> Unit,
    mid: Float, onMid: (Float) -> Unit,
    treble: Float, onTreble: (Float) -> Unit,
    balance: Float, onBalance: (Float) -> Unit,
    volume: Float, onVolume: (Float) -> Unit,
    bassBoost: Float, onBassBoost: (Float) -> Unit,
    bassBoostOn: Boolean, onBassBoostOn: (Boolean) -> Unit,
    loudness: Float, onLoudness: (Float) -> Unit,
    loudnessOn: Boolean, onLoudnessOn: (Boolean) -> Unit,
    onResetEq: () -> Unit,
    onPreset: (String) -> Unit
) {
    Column(
        Modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(EqTile)
            .padding(20.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "TONE & OUTPUT",
                color = EqInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = XsDisplay,
                letterSpacing = 1.2.sp,
                modifier = Modifier.weight(1f)
            )
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(EqTile2)
                    .xsPress(0.95f, RoundedCornerShape(10.dp), onClick = onResetEq)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text("Reset EQ", color = EqInk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = XsMono)
            }
        }
        Spacer(Modifier.height(12.dp))

        SubCard("Bass") {
            EqSlider(bass, -12f..12f, label = "%+.0f dB".format(bass), onChange = onBass)
        }
        SubCard("Mid") {
            EqSlider(mid, -12f..12f, label = "%+.0f dB".format(mid), onChange = onMid)
        }
        SubCard("Treble") {
            EqSlider(treble, -12f..12f, label = "%+.0f dB".format(treble), onChange = onTreble)
        }
        SubCard("Balance") {
            EqSlider(
                balance, -100f..100f,
                label = when {
                    balance < -1f -> "L ${abs(balance).toInt()}%"
                    balance > 1f -> "R ${balance.toInt()}%"
                    else -> "C"
                },
                onChange = onBalance
            )
        }
        SubCard("Volume") {
            EqSlider(volume, 0f..125f, label = "${volume.toInt()}", onChange = onVolume)
        }

        Spacer(Modifier.height(10.dp))
        SubCard("Bass Boost") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    EqSlider(bassBoost, 1f..14f, label = "+${bassBoost.toInt()} dB", onChange = onBassBoost)
                }
                OnOffPill(bassBoostOn, onBassBoostOn)
            }
        }
        SubCard("Loudness") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    EqSlider(loudness, 10f..100f, label = "${loudness.toInt()}%", onChange = onLoudness)
                }
                OnOffPill(loudnessOn, onLoudnessOn)
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("PRESETS", color = EqMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, fontFamily = XsMono, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(8.dp))
        FlowPills(PRESET_CURVES.keys.toList(), onSelect = onPreset)
    }
}

/* =====================================================================
   SYSTEM VIEW — SYSTEM AUDIO
   ===================================================================== */
@Composable
private fun SystemView(
    sysVol: Float, onSysVol: (Float) -> Unit,
    sysBalance: Float, onSysBalance: (Float) -> Unit,
    sysBassBoost: Float, onSysBassBoost: (Float) -> Unit,
    sysBassBoostOn: Boolean, onSysBassBoostOn: (Boolean) -> Unit,
    sysLoudness: Float, onSysLoudness: (Float) -> Unit,
    sysLoudnessOn: Boolean, onSysLoudnessOn: (Boolean) -> Unit
) {
    Column(
        Modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(EqTile)
            .padding(20.dp)
    ) {
        Text(
            "SYSTEM AUDIO",
            color = EqInk,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = XsDisplay,
            letterSpacing = 1.2.sp
        )
        Spacer(Modifier.height(12.dp))
        SubCard("System Volume") {
            EqSlider(sysVol, 0f..100f, label = "${sysVol.toInt()}%", onChange = onSysVol)
        }
        SubCard("Balance") {
            EqSlider(
                sysBalance, -100f..100f,
                label = when {
                    sysBalance < -1f -> "L ${abs(sysBalance).toInt()}%"
                    sysBalance > 1f -> "R ${sysBalance.toInt()}%"
                    else -> "C"
                },
                onChange = onSysBalance
            )
        }
        SubCard("Bass Boost") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    EqSlider(sysBassBoost, 0f..12f, steps = 23, label = "+%.1f dB".format(sysBassBoost), onChange = onSysBassBoost)
                }
                OnOffPill(sysBassBoostOn, onSysBassBoostOn)
            }
        }
        SubCard("Loudness Comp") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    EqSlider(sysLoudness, 0f..100f, steps = 19, label = "${sysLoudness.toInt()}%", onChange = onSysLoudness)
                }
                OnOffPill(sysLoudnessOn, onSysLoudnessOn)
            }
        }
    }
}

/* =====================================================================
   XVEQ VIEW — bands & parametric + dynamics & stereo + gain staging
   ===================================================================== */
@Composable
private fun XveqView(
    slot: ProSlot,
    activeSlot: Int,
    onActiveSlot: (Int) -> Unit,
    onResetEq: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // ---- BANDS & PARAMETRIC
        Column(
            Modifier
                .padding(horizontal = 14.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(EqTile)
                .padding(20.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "BANDS & PARAMETRIC",
                    color = EqInk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = XsDisplay,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(EqTile2)
                        .xsPress(0.95f, RoundedCornerShape(10.dp), onClick = onResetEq)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("Reset EQ", color = EqInk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = XsMono)
                }
            }
            Spacer(Modifier.height(12.dp))
            // A/B pills + band-count pills
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("A", "B").forEachIndexed { i, label ->
                    PillButton(
                        label = label,
                        active = activeSlot == i,
                        onClick = { onActiveSlot(i) }
                    )
                }
                Spacer(Modifier.weight(1f))
                listOf(10, 20, 31).forEach { n ->
                    PillButton(
                        label = "$n Bands",
                        active = slot.bandCount == n,
                        r12 = true,
                        onClick = { slot.bandCount = n }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("PARAMETRIC", color = EqMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, fontFamily = XsMono, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(8.dp))

            slot.params.forEachIndexed { idx, band ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF121212))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("B${idx + 1}", color = EqInk, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = XsMono)
                        Spacer(Modifier.width(10.dp))
                        val types = listOf("Bell", "Low Shelf", "High Shelf", "HPF", "LPF")
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            types.forEach { t ->
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (band.type == t) Color.White else EqTile2)
                                        .xsPress(0.94f, RoundedCornerShape(8.dp)) { band.type = t }
                                        .padding(horizontal = 7.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        t,
                                        color = if (band.type == t) Color.Black else EqMuted,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = XsSans,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    NumSlider("Freq", band.freq, 20f..20000f, " Hz") { band.freq = it }
                    NumSlider("Gain", band.gain, -12f..12f, " dB") { band.gain = it }
                    NumSlider("Q", band.q, 0.2f..12f, "") { band.q = it }
                }
            }
        }

        // ---- DYNAMICS & STEREO
        Column(
            Modifier
                .padding(horizontal = 14.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(EqTile)
                .padding(20.dp)
        ) {
            Text(
                "DYNAMICS & STEREO",
                color = EqInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = XsDisplay,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(12.dp))
            Text("COMPRESSOR", color = EqMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, fontFamily = XsMono, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(2, 3, 4, 8).forEach { r ->
                    PillButton("${r}:1", active = slot.compRatio == r, r12 = true) { slot.compRatio = r }
                }
            }
            Spacer(Modifier.height(10.dp))
            NumSlider("Threshold", slot.compThresh, -48f..0f, " dB") { slot.compThresh = it }
            NumSlider("Release", slot.compRelease, 20f..600f, " ms") { slot.compRelease = it }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LIMITER", color = EqMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, fontFamily = XsMono, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
                OnOffPill(slot.limiterOn) { slot.limiterOn = it }
            }
            Spacer(Modifier.height(8.dp))
            NumSlider("Ceiling", slot.ceiling, -12f..0f, " dB") { slot.ceiling = it }

            Spacer(Modifier.height(12.dp))
            NumSlider("Mid / Side", slot.midSide, -12f..12f, " dB") { slot.midSide = it }
            NumSlider("Width", slot.width, 0f..200f, " %") { slot.width = it }
        }

        // ---- GAIN STAGING
        Column(
            Modifier
                .padding(horizontal = 14.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(EqTile)
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "GAIN STAGING",
                    color = EqInk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = XsDisplay,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.weight(1f)
                )
                OnOffPill(slot.clipProtection) { slot.clipProtection = it }
            }
            Spacer(Modifier.height(6.dp))
            Text("CLIP PROTECTION", color = EqMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, fontFamily = XsMono, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(10.dp))
            NumSlider("Preamp", slot.preamp, -12f..12f, " dB") { slot.preamp = it }
            NumSlider("Output", slot.output, -12f..12f, " dB") { slot.output = it }
        }
    }
}

/* ---------------- small shared eq widgets ---------------- */

@Composable
private fun SubCard(label: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(EqTile2)
            .padding(14.dp)
    ) {
        Text(label.uppercase(), color = EqMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, fontFamily = XsMono, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/** horizontal slider — 18px white thumb, drag-follow + tap */
@Composable
private fun EqSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    label: String,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier
                .weight(1f)
                .height(28.dp)
        ) {
            val maxW = maxWidth
            val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
            Box(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(fraction)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.55f))
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((fraction * maxW.toPx()).toInt() - 9.dp.toPx().toInt(), 0) }
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
            val scopeX = androidx.compose.runtime.rememberCoroutineScope()
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(range) {
                        fun setAt(x: Float) {
                            val w = size.width.toFloat()
                            var v = range.start + (x.coerceIn(0f, w) / w) * (range.endInclusive - range.start)
                            if (steps > 0) {
                                val stepSize = (range.endInclusive - range.start) / (steps + 1)
                                v = range.start + Math.round((v - range.start) / stepSize) * stepSize
                            }
                            onChange(v.coerceIn(range.start, range.endInclusive))
                        }
                        kotlinx.coroutines.coroutineScope {
                            launch {
                                detectTapGestures { pos -> setAt(pos.x) }
                            }
                            launch {
                                detectHorizontalDragGestures { change, amount ->
                                    change.consume()
                                    val cur = (value - range.start) / (range.endInclusive - range.start) * size.width
                                    setAt(cur + amount)
                                }
                            }
                        }
                    }
            )
        }
        Text(
            label,
            color = EqInk,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = XsMono,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 64.dp).padding(start = 10.dp)
        )
    }
}

/** numeric slider card (#121212 r12) used in xveq parametric rows */
@Composable
private fun NumSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, suffix: String, onChange: (Float) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF121212))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = EqMuted, fontSize = 11.sp, fontFamily = XsMono, modifier = Modifier.width(72.dp))
        Box(Modifier.weight(1f)) {
            val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
            Box(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(fraction)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.5f))
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(range) {
                        fun setAt(x: Float) {
                            val w = size.width.toFloat()
                            val v = range.start + (x.coerceIn(0f, w) / w) * (range.endInclusive - range.start)
                            onChange(v.coerceIn(range.start, range.endInclusive))
                        }
                        kotlinx.coroutines.coroutineScope {
                            launch {
                                detectTapGestures { pos -> setAt(pos.x) }
                            }
                            launch {
                                detectHorizontalDragGestures { change, amount ->
                                    change.consume()
                                    val cur = (value - range.start) / (range.endInclusive - range.start) * size.width
                                    setAt(cur + amount)
                                }
                            }
                        }
                    }
            )
        }
        Text(
            if (suffix == " Hz" && value >= 1000f) "%.1fk".format(value / 1000f) else "%.1f".format(value).removeSuffix(".0") + suffix,
            color = EqInk,
            fontSize = 11.sp,
            fontFamily = XsMono,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 62.dp).padding(start = 10.dp)
        )
    }
}

@Composable
private fun OnOffPill(on: Boolean, onToggle: (Boolean) -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(if (on) Color.White else EqTile)
            .xsPress(0.95f, RoundedCornerShape(24.dp)) { onToggle(!on) }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            if (on) "ON" else "OFF",
            color = if (on) Color.Black else EqMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = XsMono
        )
    }
}

@Composable
private fun PillButton(label: String, active: Boolean, r12: Boolean = false, onClick: () -> Unit) {
    val shape = if (r12) RoundedCornerShape(12.dp) else RoundedCornerShape(24.dp)
    Box(
        Modifier
            .clip(shape)
            .background(if (active) Color.White else EqTile2)
            .xsPress(0.95f, shape, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            color = if (active) Color.Black else EqInk,
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            fontFamily = XsMono
        )
    }
}

@Composable
private fun FlowPills(labels: List<String>, onSelect: (String) -> Unit) {
    val row1 = labels.take(4)
    val row2 = labels.drop(4)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(row1, row2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { name ->
                    PillButton(name, active = false, r12 = true) { onSelect(name) }
                }
            }
        }
    }
}
