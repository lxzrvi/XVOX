package com.xvox.music.core.ui.launch

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.xvox.music.R
import kotlinx.coroutines.delay

/** The colour the platform splash already paints, so the hand-off never flashes. */
private val LaunchColor = Color(0xFF08080A)

/**
 * Opening sequence: the app content composes underneath while only the mark is visible, so the
 * first thing the user sees after the platform splash is the finished Home (and a prepared Now
 * Playing) instead of a half-themed frame. Colours never change mid-launch: the veil is painted in
 * the exact splash colour and simply fades away once the content is ready.
 */
@Composable
fun XvoxLaunchGate(
    onContentReady: () -> Unit,
    content: @Composable () -> Unit
) {
    var veil by remember { mutableStateOf(true) }
    var revealed by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        content()
        if (veil) {
            val fade by animateFloatAsState(if (revealed) 0f else 1f, tween(340), label = "launchVeil")
            val grow by animateFloatAsState(if (revealed) 1f else .92f, tween(340), label = "launchMark")
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade }.background(LaunchColor), contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.xvox),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(64.dp).graphicsLayer { scaleX = grow; scaleY = grow; alpha = fade }
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        // One drawn content frame means Home, chrome and Now Playing are already in place.
        withFrameNanos { }
        delay(240)
        onContentReady()
        revealed = true
        delay(360)
        veil = false
    }
}
