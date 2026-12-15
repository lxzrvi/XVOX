package com.xvox.setup

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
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
import com.xvox.music.prototype.XvoxPrototypeScreen

private val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.attributes = window.attributes.apply { preferredRefreshRate = 120f }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var setupComplete by remember { mutableStateOf(false) }
                var setupState by remember { mutableStateOf<XvoxSetupState?>(null) }
                CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = InterFamily, color = Color.White)) {
                    if (setupComplete) {
                        XvoxPrototypeScreen(
                            fontFamily = InterFamily,
                            profilePhotoUri = setupState?.photoUri,
                            profileName = setupState?.name ?: ""
                        )
                    } else {
                        XvoxSetupFlow(
                            modifier = Modifier.fillMaxSize().background(Color.Black),
                            githubUrl = "https://github.com/lxzrvi/XVOX",
                            onFinished = {
                                setupState = it
                                setupComplete = true
                            }
                        )
                    }
                }
            }
        }
    }
}
