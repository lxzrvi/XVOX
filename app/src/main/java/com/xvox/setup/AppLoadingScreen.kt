package com.xvox.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun AppLoadingScreen(onDone: () -> Unit) {
    SetupTheme.isLight.value = !isSystemInDarkTheme()
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onDone() })
            },
        contentAlignment = Alignment.Center
    ) {
        LogoLoader(size = 44.dp, color = Color(0xFFFDFDFD))
    }
    LaunchedEffect(Unit) {
        delay(7400L)
        delay(Random.nextLong(0L, 1200L))
        onDone()
    }
}
