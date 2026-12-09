// EXACT CODE REPLACE KARO (poori file) - koi extra kaam nahi. Path: app/src/main/java/com/xvox/music/MainActivity.kt
package com.xvox.music

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.collect

class MainActivity : ComponentActivity() {

    /** Set on the first composed content frame; the platform splash waits for it. */
    private val contentReady = androidx.compose.runtime.mutableStateOf(false)

    /**
     * Prefer a 120 Hz presentation pipeline on capable Android 13+ displays. This is a request,
     * not a hardware bypass: panels limited to 60/90 Hz, battery saver, thermal policy, and the
     * user's display setting remain authoritative. Re-applying at focus/resume prevents an OEM
     * compositor from silently restoring a lower mode after a dialog or a background return.
     */
    private fun requestHighRefreshPresentation() {
        val display = window.decorView.display ?: return
        val highRefreshModes = display.supportedModes.filter { it.refreshRate >= 119f }
        val bestMode = highRefreshModes
            .minByOrNull { kotlin.math.abs(it.refreshRate - 120f) }
            ?: display.supportedModes.maxByOrNull { it.refreshRate }
            ?: return
        // A preferred Display.Mode is an advisory WindowManager request. The compositor can still
        // choose a lower rate under battery/thermal/user policy, which is correct: an app must
        // never claim to override a physical or system-imposed limit. The mode ID intentionally
        // takes precedence over preferredRefreshRate per the platform contract.
        window.attributes = window.attributes.apply {
            preferredDisplayModeId = bestMode.modeId
            preferredRefreshRate = 0f
        }
    }

    /** Reassert immersive landscape whenever focus returns from a system or app surface. */
    private fun keepLandscapeStatusBarHidden() {
        if (resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE) return
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onStart() {
        super.onStart()
        com.xvox.music.core.ui.blur.XvoxGpuGuard.markForeground(this)
        requestHighRefreshPresentation()
        keepLandscapeStatusBarHidden()
        isAppInForeground = true
    }

    override fun onResume() {
        super.onResume()
        requestHighRefreshPresentation()
        keepLandscapeStatusBarHidden()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            requestHighRefreshPresentation()
            keepLandscapeStatusBarHidden()
        }
    }

    override fun onStop() {
        super.onStop()
        com.xvox.music.core.ui.blur.XvoxGpuGuard.markBackground(this)
        isAppInForeground = false
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        com.xvox.music.core.ui.blur.XvoxGpuGuard.onProcessStart(this)
        val splash = installSplashScreen()
        // The mark stays up until the app has really composed (Home, chrome, Now Playing), so the
        // opening never shows a half-built or half-themed frame.
        splash.setKeepOnScreenCondition { !contentReady.value }
        super.onCreate(savedInstanceState)
        // Safety net: a stalled frame callback must never trap the user on the splash.
        window.decorView.postDelayed({ contentReady.value = true }, 2500)
        if (savedInstanceState == null) com.xvox.music.features.home.allsongs.XvoxMosaicSession.begin()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        requestHighRefreshPresentation()
        val orientationPrefs = UserPreferencesRepository(applicationContext)
        setContent {
            // Portrait and Landscape remain explicit locks. Auto deliberately returns ownership
            // to Android so the current system auto-rotate policy and sensor decide the layout.
            LaunchedEffect(orientationPrefs) {
                orientationPrefs.appOrientation.collect { choice ->
                    val requested = when (choice.lowercase()) {
                        "landscape" -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        "portrait" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                    if (requestedOrientation != requested) requestedOrientation = requested
                }
            }
            XvoxTheme {
                com.xvox.music.core.ui.launch.XvoxLaunchGate(
                    onContentReady = { contentReady.value = true }
                ) {
                    XvoxAppRoot()
                }
            }
        }
    }

    companion object {
        @Volatile
        var isAppInForeground: Boolean = false
    }
}
