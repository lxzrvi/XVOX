package com.xvox.setup

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.rememberLauncherForActivityResult
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.xvox.music.playback.XvoxLibrary
import com.xvox.music.playback.XvoxPlayer
import com.xvox.music.prototype.XvoxApp

val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold)
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.attributes = window.attributes.apply {
            preferredRefreshRate = 120f
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val appCtx = applicationContext
                LaunchedEffect(Unit) { XvoxPlayer.connect(appCtx) }
                val prefs = remember { getSharedPreferences("xvox_launch", MODE_PRIVATE) }
                var loadingDone by remember { mutableStateOf(false) }
                var setupComplete by remember { mutableStateOf(prefs.getBoolean("setup_done", false)) }
                // scan the device on start and again once setup has granted the audio permission
                val scanScope = rememberCoroutineScope()
                val audioPermission = if (android.os.Build.VERSION.SDK_INT >= 33)
                    android.Manifest.permission.READ_MEDIA_AUDIO
                else android.Manifest.permission.READ_EXTERNAL_STORAGE
                val permLauncher = rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) scanScope.launch { runCatching { XvoxLibrary.scan(appCtx) } }
                }
                LaunchedEffect(setupComplete) {
                    if (XvoxLibrary.hasPermission(appCtx)) {
                        runCatching { XvoxLibrary.scan(appCtx) }
                    } else if (setupComplete) {
                        permLauncher.launch(audioPermission)
                    }
                }
                var savedName by remember { mutableStateOf(prefs.getString("profile_name", "") ?: "") }
                var savedPhoto by remember { mutableStateOf(prefs.getString("profile_photo", null)) }

                CompositionLocalProvider(
                    LocalTextStyle provides TextStyle(
                        fontFamily = InterFamily,
                        color = Color.White
                    )
                ) {
                    Box(Modifier.fillMaxSize()) {
                        if (setupComplete) {
                            XvoxApp(
                                fontFamily = InterFamily,
                                profilePhotoUri = savedPhoto?.let { Uri.parse(it) },
                                profileName = savedName,
                                revealed = loadingDone
                            )
                        } else if (loadingDone) {
                            XvoxSetupFlow(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black),
                                githubUrl = "https://github.com/lxzrvi/XVOX",
                                onFinished = {
                                    prefs.edit()
                                        .putBoolean("setup_done", true)
                                        .putString("profile_name", it.name)
                                        .putString("profile_photo", it.photoUri?.toString())
                                        .apply()
                                    savedName = it.name
                                    savedPhoto = it.photoUri?.toString()
                                    setupComplete = true
                                }
                            )
                        }

                        AnimatedVisibility(
                            visible = !loadingDone,
                            exit = fadeOut(tween(420))
                        ) {
                            AppLoadingScreen(onDone = { loadingDone = true })
                        }
                    }
                }
            }
        }
    }
}
