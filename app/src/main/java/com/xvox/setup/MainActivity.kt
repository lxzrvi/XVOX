package com.xvox.setup

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.xvox.music.prototype.XvoxPrototypeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var setupComplete by remember { mutableStateOf(false) }
                if (setupComplete) {
                    XvoxPrototypeScreen()
                } else {
                    XvoxSetupFlow(
                        modifier = Modifier.fillMaxSize().background(Color.Black),
                        githubUrl = "https://github.com/lxzrvi/XVOX",
                        onFinished = { setupComplete = true }
                    )
                }
            }
        }
    }
}
