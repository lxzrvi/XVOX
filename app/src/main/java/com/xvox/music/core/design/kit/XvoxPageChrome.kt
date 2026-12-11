package com.xvox.music.core.design.kit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.delay

/**
 * The top of a page: live-blurred (the list under it is the haze source) and fading out towards
 * its bottom edge, with an optional label that arrives as the page scrolls. [shown] is 0 at rest
 * and 1 once the page has moved. Give it a height (or matchParentSize) through [modifier].
 */
@OptIn(ExperimentalHazeApi::class, ExperimentalHazeMaterialsApi::class)
@Composable
fun XvoxTopBand(
    haze: HazeState,
    tint: Color,
    shown: () -> Float,
    modifier: Modifier = Modifier,
    label: String? = null,
    labelColor: Color = Color.Unspecified,
    /** Where the 44dp label row starts, so it shares its centre line with the profile button. */
    labelTop: Dp = 0.dp,
) {
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = shown() }
                .hazeEffect(state = haze, style = HazeMaterials.ultraThin(tint)) {
                    inputScale = HazeInputScale.Fixed(.4f)
                    progressive = HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f)
                }
                .background(
                    Brush.verticalGradient(
                        0f to tint.copy(alpha = .74f),
                        .72f to tint.copy(alpha = .42f),
                        1f to Color.Transparent
                    )
                )
        )
        if (label != null) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = labelTop)
                    .height(44.dp)
                    .graphicsLayer { alpha = shown() },
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = labelColor, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * The A-Z index. At rest it is a tall live-blurred pill. Once the page scrolls it folds into a
 * circle showing the letter you are on and stays a circle; a tap or a swipe on it grows it back
 * (spring morph) and scrubbing works. After a scrub it folds again.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun XvoxAzRail(
    letters: String,
    isAvailable: (Char) -> Boolean,
    current: Char,
    scrolling: Boolean,
    onJump: (Char) -> Unit,
    haze: HazeState?,
    fill: Color,
    stroke: Color,
    ink: Color,
    /** Text colour on a highlighted letter (the page colour). */
    invert: Color,
    bubble: Color,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(true) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubLetter by remember { mutableStateOf(current) }
    var touched by remember { mutableStateOf(false) }
    val latestJump by rememberUpdatedState(onJump)
    val latestAvailable by rememberUpdatedState(isAvailable)

    LaunchedEffect(scrolling) { if (scrolling && !scrubbing) expanded = false }
    LaunchedEffect(scrubbing) {
        if (!scrubbing && touched) {
            delay(1400)
            if (!scrubbing) expanded = false
        }
    }
    val m by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(dampingRatio = .68f, stiffness = Spring.StiffnessMediumLow),
        label = "azMorph"
    )
    val circle = 38.dp
    val railW = 24.dp
    val letterH = 15.dp
    val railH = letterH * letters.length + 12.dp
    val width = lerpDp(circle, railW, m).coerceAtLeast(20.dp)
    val height = lerpDp(circle, railH, m).coerceAtLeast(30.dp)

    fun letterAt(y: Float, h: Float): Char {
        val i = ((y / h.coerceAtLeast(1f)) * letters.length).toInt().coerceIn(0, letters.length - 1)
        return letters[i]
    }

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        AnimatedVisibility(
            visible = scrubbing && expanded,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(120))
        ) {
            Box(
                Modifier
                    .padding(end = 10.dp)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(bubble)
                    .border(1.dp, stroke, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(scrubLetter.toString(), color = ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }
        Box(
            Modifier
                .width(width)
                .height(height)
                .clip(CircleShape)
                .then(
                    if (haze != null) Modifier.hazeEffect(state = haze, style = HazeMaterials.ultraThin(fill)) {
                        inputScale = HazeInputScale.Fixed(.4f)
                    } else Modifier
                )
                .background(fill)
                .border(1.dp, stroke, CircleShape)
                .pointerInput(Unit) { detectTapGestures(onTap = { if (!expanded) expanded = true }) }
                .pointerInput(letters) {
                    detectVerticalDragGestures(
                        onDragStart = { start ->
                            touched = true
                            val open = expanded && m > .8f
                            expanded = true
                            scrubbing = true
                            if (open) {
                                val c = letterAt(start.y, size.height.toFloat())
                                scrubLetter = c
                                if (latestAvailable(c)) latestJump(c)
                            }
                        },
                        onDragEnd = { scrubbing = false },
                        onDragCancel = { scrubbing = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            if (m > .8f) {
                                val c = letterAt(change.position.y, size.height.toFloat())
                                if (c != scrubLetter) {
                                    scrubLetter = c
                                    if (latestAvailable(c)) latestJump(c)
                                }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                current.toString(),
                color = ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer { alpha = (1f - m * 2.2f).coerceIn(0f, 1f) }
            )
            Column(
                Modifier
                    .requiredSize(railW, railH - 12.dp)
                    .graphicsLayer { alpha = ((m - .35f) / .65f).coerceIn(0f, 1f) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                letters.forEach { letter ->
                    val available = isAvailable(letter)
                    val active = scrubbing && scrubLetter == letter
                    Box(
                        Modifier
                            .height(letterH)
                            .width(16.dp)
                            .clip(CircleShape)
                            .background(if (active) ink else Color.Transparent)
                            .clickable(enabled = available && expanded) { onJump(letter) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            letter.toString(),
                            color = if (active) invert else if (available) ink.copy(alpha = .82f) else ink.copy(alpha = .22f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
