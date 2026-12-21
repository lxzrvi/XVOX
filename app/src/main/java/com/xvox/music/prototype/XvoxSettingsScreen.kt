@file:OptIn(ExperimentalLayoutApi::class)

package com.xvox.music.prototype

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.zIndex
import com.xvox.setup.R
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

private val Display = FontFamily(Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold))

private val BgPitch = Color(0xFF070707)
private val Surface1 = Color(0xFF111111)
private val Surface2 = Color(0xFF181818)
private val SurfaceHover = Color(0xFF222222)
private val Ink = Color(0xFFF4F4F4)
private val Muted = Color(0xFF8A8A8A)
private val Hairline = Color(0xFF242424)
private val AccentFallback = Color(0xFFE6E6E6)
private val Accent: Color
    @Composable get() = LocalAccent.current
private val EaseSnappy = CubicBezierEasing(0.2f, 0f, 0f, 1f)


data class XvoxSettings(
    val theme: String = "System",
    val accent: String = "Frost",
    val surface: String = "OLED Black",
    val corners: String = "Squircle",
    val density: String = "Balanced",
    val uiScale: Int = 100,
    val bodyFont: String = "sans",
    val waveTint: String = "#E6E6E6",
    val likeButton: String = "Heart",
    val nowPlaying: String = "BitChord",
    val pureDim: Boolean = true,
    val output: String = "Auto",
    val sampleRate: String = "48 kHz",
    val replayGain: String = "0 dB",
    val replayMode: String = "Off",
    val gainWindow: ClosedFloatingPointRange<Float> = -6f..6f,
    val eqMode: String = "Stereo",
    val eqLow: Float = 0f,
    val eqMidLow: Float = 0f,
    val eqMid: Float = 0f,
    val eqMidHigh: Float = 0f,
    val eqHigh: Float = 0f,
    val preamp: Float = 0f,
    val bassBoost: Boolean = false,
    val stereoWidth: Float = 1f,
    val virtualizer: Boolean = false,
    val crossfade: String = "Off",
    val gapless: String = "Smart",
    val seekStep: Int = 10,
    val scanDepth: String = "Incremental",
    val minDuration: Int = 30,
    val excludedFolders: List<String> = emptyList(),
    val rescanFormats: List<String> = listOf("FLAC", "ALAC", "WAV", "MP3", "OGG", "OPUS"),
    val tagEncoding: String = "UTF-8",
    val cacheLimit: String = "1 GB",
    val embeddedArt: Boolean = true,
    val syncedLrc: Boolean = true,
    val cacheUsed: Int = 284,
    val buffer: String = "Balanced",
    val dspThreads: Int = 4,
    val lastBackup: String = "Never"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("theme", theme)
        put("accent", accent)
        put("surface", surface)
        put("corners", corners)
        put("density", density)
        put("uiScale", uiScale)
        put("bodyFont", bodyFont)
        put("waveTint", waveTint)
        put("likeButton", likeButton)
        put("nowPlaying", nowPlaying)
        put("pureDim", pureDim)
        put("output", output)
        put("sampleRate", sampleRate)
        put("replayGain", replayGain)
        put("replayMode", replayMode)
        put("gainMin", gainWindow.start)
        put("gainMax", gainWindow.endInclusive)
        put("eqMode", eqMode)
        put("eqLow", eqLow)
        put("eqMidLow", eqMidLow)
        put("eqMid", eqMid)
        put("eqMidHigh", eqMidHigh)
        put("eqHigh", eqHigh)
        put("preamp", preamp)
        put("bassBoost", bassBoost)
        put("stereoWidth", stereoWidth)
        put("virtualizer", virtualizer)
        put("crossfade", crossfade)
        put("gapless", gapless)
        put("seekStep", seekStep)
        put("scanDepth", scanDepth)
        put("minDuration", minDuration)
        put("excludedFolders", JSONArray(excludedFolders))
        put("rescanFormats", JSONArray(rescanFormats))
        put("tagEncoding", tagEncoding)
        put("cacheLimit", cacheLimit)
        put("embeddedArt", embeddedArt)
        put("syncedLrc", syncedLrc)
        put("cacheUsed", cacheUsed)
        put("buffer", buffer)
        put("dspThreads", dspThreads)
        put("lastBackup", lastBackup)
    }

    companion object {
        fun fromJson(json: JSONObject): XvoxSettings = XvoxSettings(
            theme = json.optString("theme", "System"),
            accent = json.optString("accent", "Frost"),
            surface = json.optString("surface", "OLED Black"),
            corners = json.optString("corners", "Squircle"),
            density = json.optString("density", "Balanced"),
            uiScale = json.optInt("uiScale", 100),
            bodyFont = json.optString("bodyFont", "sans"),
            waveTint = json.optString("waveTint", "#E6E6E6"),
            likeButton = json.optString("likeButton", "Heart"),
            nowPlaying = json.optString("nowPlaying", "iOS").let { if (it == "BitChord") "iOS" else it },
            pureDim = json.optBoolean("pureDim", true),
            output = json.optString("output", "Auto"),
            sampleRate = json.optString("sampleRate", "48 kHz"),
            replayGain = json.optString("replayGain", "0 dB"),
            replayMode = json.optString("replayMode", "Off"),
            gainWindow = json.optDouble("gainMin", -6.0).toFloat()..json.optDouble("gainMax", 6.0).toFloat(),
            eqMode = json.optString("eqMode", "Stereo"),
            eqLow = json.optDouble("eqLow", 0.0).toFloat(),
            eqMidLow = json.optDouble("eqMidLow", 0.0).toFloat(),
            eqMid = json.optDouble("eqMid", 0.0).toFloat(),
            eqMidHigh = json.optDouble("eqMidHigh", 0.0).toFloat(),
            eqHigh = json.optDouble("eqHigh", 0.0).toFloat(),
            preamp = json.optDouble("preamp", 0.0).toFloat(),
            bassBoost = json.optBoolean("bassBoost", false),
            stereoWidth = json.optDouble("stereoWidth", 1.0).toFloat(),
            virtualizer = json.optBoolean("virtualizer", false),
            crossfade = json.optString("crossfade", "Off"),
            gapless = json.optString("gapless", "Smart"),
            seekStep = json.optInt("seekStep", 10),
            scanDepth = json.optString("scanDepth", "Incremental"),
            minDuration = json.optInt("minDuration", 30),
            excludedFolders = json.optJSONArray("excludedFolders").toStringList(),
            rescanFormats = json.optJSONArray("rescanFormats").toStringList()
                .ifEmpty { listOf("FLAC", "ALAC", "WAV", "MP3", "OGG", "OPUS") },
            tagEncoding = json.optString("tagEncoding", "UTF-8"),
            cacheLimit = json.optString("cacheLimit", "1 GB"),
            embeddedArt = json.optBoolean("embeddedArt", true),
            syncedLrc = json.optBoolean("syncedLrc", true),
            cacheUsed = json.optInt("cacheUsed", 284),
            buffer = json.optString("buffer", "Balanced"),
            dspThreads = json.optInt("dspThreads", 4),
            lastBackup = json.optString("lastBackup", "Never")
        )

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            return buildList {
                for (i in 0 until length()) {
                    optString(i)?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        }
    }
}

internal class XvoxSettingsStore(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("xvox_settings", android.content.Context.MODE_PRIVATE)

    fun load(): XvoxSettings {
        val raw = prefs.getString("xvox_settings_state_v3", null) ?: return XvoxSettings()
        return runCatching { XvoxSettings.fromJson(JSONObject(raw)) }.getOrDefault(XvoxSettings())
    }

    fun save(settings: XvoxSettings) {
        prefs.edit().putString("xvox_settings_state_v3", settings.toJson().toString()).apply()
    }
}

private enum class XGlyph(val data: String) {
    Moon("M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"),
    Corner("M4 20V8a4 4 0 0 1 4-4h12 M20 4v12a4 4 0 0 1-4 4H4"),
    Grid("M3 3h8v8H3z M13 3h8v8h-8z M3 13h8v8H3z M13 13h8v8h-8z"),
    Type("M4 7V4h16v3 M9 20h6 M12 4v16"),
    Palette("M12 21a9 9 0 1 1 9-9c0 2-2 3-4 3h-2a2 2 0 0 0-2 2c0 1 .5 2-1 4z"),
    Heart("M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.6l-1-1a5.5 5.5 0 0 0-7.8 7.8l1 1L12 21.2l7.8-7.8 1-1a5.5 5.5 0 0 0 0-7.8z"),
    Headphones("M3 18v-6a9 9 0 0 1 18 0v6 M3 18a2 2 0 0 0 2 2h1v-6H5a2 2 0 0 0-2 2z M21 18a2 2 0 0 1-2 2h-1v-6h1a2 2 0 0 1 2 2z"),
    Wave("M2 12h3l2-7 4 14 3-10 2 3h6"),
    Volume("M11 5L6 9H2v6h4l5 4V5z M15 9a4 4 0 0 1 0 6 M18 6a8 8 0 0 1 0 12"),
    Sliders("M4 21v-7 M4 10V3 M12 21v-9 M12 8V3 M20 21v-5 M20 12V3 M1 14h6 M9 8h6 M17 16h6"),
    ArrowUpRight("M7 17L17 7 M7 7h10v10"),
    Close("M18 6L6 18 M6 6l12 12"),
    Timer("M10 2h4 M12 14l3-3 M12 22a8 8 0 1 0 0-16 8 8 0 0 0 0 16z"),
    Repeat("M17 2l4 4-4 4 M3 11V9a4 4 0 0 1 4-4h14 M7 22l-4-4 4-4 M21 13v2a4 4 0 0 1-4 4H3"),
    Minus("M5 12h14"),
    Plus("M12 5v14 M5 12h14"),
    Folder("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7z"),
    Refresh("M21 12a9 9 0 1 1-2.6-6.4 M21 3v6h-6"),
    Tag("M20 12l-8 8-9-9V3h8l9 9z M7.5 7.5h.01"),
    Database("M12 2c4.4 0 8 1.3 8 3s-3.6 3-8 3-8-1.3-8-3 3.6-3 8-3z M4 5v14c0 1.7 3.6 3 8 3s8-1.3 8-3V5 M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3"),
    Trash("M3 6h18 M8 6V4h8v2 M6 6l1 14h10l1-14"),
    Download("M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4 M7 10l5 5 5-5 M12 15V3"),
    Upload("M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4 M17 8l-5-5-5 5 M12 3v12"),
    Cpu("M9 9h6v6H9z M4 9h2 M4 15h2 M18 9h2 M18 15h2 M9 4v2 M15 4v2 M9 18v2 M15 18v2 M4 4h16v16H4z"),
    Coffee("M17 8h1a4 4 0 1 1 0 8h-1 M3 8h14v9a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V8z M6 2v2 M10 2v2 M14 2v2"),
    Github("M9 19c-4 1.5-4-2.5-6-3m12 5v-3.5c0-1 .1-1.4-.5-2 2.8-.3 5.5-1.4 5.5-6a4.6 4.6 0 0 0-1.3-3.2 4.2 4.2 0 0 0-.1-3.2s-1.1-.3-3.5 1.3a12 12 0 0 0-6.2 0C6.5 2.8 5.4 3.1 5.4 3.1a4.2 4.2 0 0 0-.1 3.2A4.6 4.6 0 0 0 4 9.5c0 4.6 2.7 5.7 5.5 6-.6.6-.6 1.2-.5 2V21"),
    Feedback("M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v10z"),
    Chevron("M9 18L15 12L9 6"),
    CHECK("M20 6L9 17L4 12")
}

@Composable
fun XvoxSettingsScreen(onSettingsChanged: (XvoxSettings) -> Unit = {}) {
    val context = LocalContext.current
    val nav = LocalXvoxNav.current
    val store = remember { XvoxSettingsStore(context) }
    var settings by remember { mutableStateOf(store.load()) }
    var toast by remember { mutableStateOf<String?>(null) }
    var showFeedback by remember { mutableStateOf(false) }
    var showTintPicker by remember { mutableStateOf(false) }
    var showAccentPicker by remember { mutableStateOf(false) }
    var alert by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf("") }

    fun update(next: XvoxSettings) {
        settings = next
        store.save(next)
        onSettingsChanged(next)
    }

    fun notify(message: String) {
        toast = message
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(1600)
            toast = null
        }
    }

    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp
    val wide = screenWidth >= 640
    val rowPad = when (settings.density) {
        "Compact" -> 12.dp
        "Dense" -> 22.dp
        else -> 16.dp
    }
    val corners = when (settings.corners) {
        "Soft" -> 14.dp
        "Sharp" -> 6.dp
        else -> 24.dp
    }
    val bodyFont = bodyFontOf(settings.bodyFont)
    val titleSize = (screenWidth * 0.038f).coerceIn(23.2f, 29.6f).sp

    val light = when (settings.theme) {
        "Light" -> true
        "Dark" -> false
        else -> !isSystemInDarkTheme()
    }
    val appBg = appBgOf(settings.surface)

    CompositionLocalProvider(
        LocalBodyFont provides bodyFont,
        LocalCorners provides corners,
        LocalRowPad provides rowPad,
        LocalWide provides wide,
        LocalTitleSize provides titleSize,
        LocalAppLight provides light,
        LocalAppBg provides appBg,
        LocalAccent provides accentOf(settings.accent)
    ) {
        Box(Modifier.fillMaxSize().background(appBg)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = if (wide) 28.dp else 16.dp,
                        end = if (wide) 28.dp else 16.dp,
                        top = if (wide) 32.dp else 20.dp,
                        bottom = 192.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (wide) 26.dp else 20.dp)
            ) {
                AppearanceCard(settings, ::update, { showTintPicker = true }, { showAccentPicker = true })
                AudioCard(settings, ::update)
                EqualizerCard(settings, ::update, { nav.onOpenEqualizer() })
                PlaybackCard(settings, ::update)
                ScannerCard(settings, ::update, { notify("Rescan started") })
                MetadataCard(settings, ::update, { notify("Cache cleared") }, { alert = "Clear cached artwork and metadata?" })
                BackupCard(
                    settings, ::update,
                    onExport = { update(settings.copy(lastBackup = "Just now")); notify("Backup exported") },
                    onImport = { notify("Backup restored") },
                    onReset = { alert = "Reset all settings to defaults?" }
                )
                AdvancedCard(settings, ::update)
                SupportCard({ showFeedback = true }, { notify("Opening GitHub...") }, { notify("Thanks!") })
            }

            toast?.let { message ->
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 204.dp).zIndex(4f)
                ) {
                    XToast(message)
                }
            }

            if (showAccentPicker) {
                ModalLayer(onDismiss = { showAccentPicker = false }) {
                    AccentPickerSheet(
                        current = settings.accent,
                        onApply = {
                            update(settings.copy(accent = it))
                            showAccentPicker = false
                        },
                        onClose = { showAccentPicker = false },
                        wide = wide
                    )
                }
            }

            if (showTintPicker) {
                ModalLayer(onDismiss = { showTintPicker = false }) {
                    TintPickerSheet(
                        current = settings.waveTint,
                        onSelect = {
                            update(settings.copy(waveTint = it))
                            showTintPicker = false
                        },
                        onClose = { showTintPicker = false },
                        wide = wide
                    )
                }
            }

            if (showFeedback) {
                ModalLayer(onDismiss = { showFeedback = false }) {
                    FeedbackSheet(
                        value = feedback,
                        onChange = { feedback = it },
                        onSend = {
                            feedback = ""
                            showFeedback = false
                            notify("Feedback sent")
                        },
                        onClose = { showFeedback = false },
                        wide = wide
                    )
                }
            }

            alert?.let { message ->
                ModalLayer(onDismiss = { alert = null }) {
                    AlertSheet(
                        message = message,
                        onConfirm = {
                            alert = null
                            when (message) {
                                "Reset all settings to defaults?" -> {
                                    update(XvoxSettings())
                                    notify("Settings reset")
                                }

                                else -> notify("Cache cleared")
                            }
                        },
                        onCancel = { alert = null },
                        wide = wide
                    )
                }
            }
        }
    }

    BackHandler(enabled = showFeedback || showTintPicker || showAccentPicker || alert != null) {
        when {
            showFeedback -> showFeedback = false
            showTintPicker -> showTintPicker = false
            showAccentPicker -> showAccentPicker = false
            else -> alert = null
        }
    }
}

@Composable
private fun ModalLayer(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xD9000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 160.dp)
                .verticalScroll(rememberScrollState())
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            content()
        }
    }
}

@Composable
private fun XToast(message: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .padding(horizontal = 16.dp, vertical = 11.dp)
    ) {
        XText(message, 12.8.sp, FontWeight.Medium, Ink)
    }
}

@Composable
private fun XText(
    text: String,
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Ink,
    family: FontFamily? = null,
    maxLines: Int = 1,
    spacing: TextUnit = TextUnit.Unspecified,
    modifier: Modifier = Modifier
) {
    BasicText(
        text = text,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = family ?: LocalBodyFont.current,
            fontSize = size,
            fontWeight = weight,
            color = color,
            letterSpacing = spacing,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
        ),
        modifier = modifier
    )
}

@Composable
private fun Modifier.xPress(pressedScale: Float = 0.97f, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f, tween(140, easing = EaseSnappy), label = "press"
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(source, indication = null, role = Role.Button, onClick = onClick)
}

@Composable
private fun XDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Hairline))
}

@Composable
private fun XCard(
    title: String,
    icon: XGlyph,
    topAppearance: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(LocalCorners.current)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface1)
            .drawBehind {
                if (topAppearance) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.04f),
                        size = Size(size.width, 44.dp.toPx())
                    )
                }
            }
            .border(1.dp, Hairline, shape)
    ) {
        RowTop(icon, title)
        XDivider()
        Column(
            Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(LocalRowPad.current),
            content = content
        )
    }
}

@Composable
private fun RowTop(icon: XGlyph, title: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        XIcon(icon, Ink, 17.dp)
        XText(title, LocalTitleSize.current, FontWeight.ExtraBold, Ink, Display, spacing = 0.03.em)
    }
}

@Composable
private fun XRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun RowTitle(text: String, modifier: Modifier = Modifier) {
    XText(text, 13.2.sp, FontWeight.Medium, Ink, modifier = modifier)
}

@Composable
private fun RowValue(text: String) {
    XText(text, 11.4.sp, FontWeight.Medium, Muted, XvoxMono)
}

@Composable
private fun SectionLabel(text: String) {
    XText(text, 10.6.sp, FontWeight.SemiBold, Muted, XvoxMono, spacing = 0.12.em)
}

private enum class ButtonKind { Primary, Secondary, Outline, Ghost }

@Composable
private fun XButton(
    text: String,
    kind: ButtonKind = ButtonKind.Primary,
    modifier: Modifier = Modifier,
    icon: XGlyph? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(LocalCorners.current.coerceAtMost(16.dp))
    val background = when (kind) {
        ButtonKind.Primary -> Accent
        ButtonKind.Secondary -> Surface2
        ButtonKind.Outline -> Color.Transparent
        ButtonKind.Ghost -> Color.Transparent
    }
    val ink = when (kind) {
        ButtonKind.Primary -> onAccent(Accent)
        else -> Ink
    }
    Row(
        modifier
            .xPress(onClick = onClick)
            .clip(shape)
            .background(background)
            .then(
                if (kind == ButtonKind.Outline) {
                    Modifier.border(1.dp, Hairline, shape)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) XIcon(icon, ink, 15.dp)
        XText(text, 12.4.sp, FontWeight.SemiBold, ink)
    }
}

@Composable
private fun StepperBtn(icon: XGlyph, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.3f }
            .size(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Surface2)
            .xPress(onClick = { if (enabled) onClick() }),
        contentAlignment = Alignment.Center
    ) {
        XIcon(icon, Ink, 13.dp)
    }
}

@Composable
private fun Seg3(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    val index = options.indexOf(selected).coerceAtLeast(0)
    // the whole UI is drawn dark and the theme filter flips it for light mode, so these stay
    // dark-theme colours: contrast between track, pill and text survives the flip
    val trackColor = Surface2
    val pillColor = if (Accent.luminance() > 0.12f) Accent else Color(0xFF3A3A3A)
    val activeInk = onAccent(pillColor)
    val idleInk = Muted
    val fraction by animateFloatAsState(
        targetValue = index.toFloat(),
        animationSpec = tween(320, easing = EaseSnappy),
        label = "segPill"
    )
    var innerWidth by remember { mutableStateOf(0) }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(trackColor)
            .padding(3.dp)
    ) {
        Box(Modifier.matchParentSize().onSizeChanged { innerWidth = it.width })
        if (innerWidth > 0) {
            val segWidth = innerWidth / options.size
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((fraction * segWidth).roundToInt(), 0) }
                    .width(with(LocalDensity.current) { segWidth.toDp() })
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pillColor)
            )
        }
        Row(Modifier.fillMaxWidth()) {
            options.forEach { option ->
                val active = option == selected
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .xPress(onClick = { onSelect(option) })
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    XText(
                        option, 11.6.sp,
                        if (active) FontWeight.SemiBold else FontWeight.Medium,
                        if (active) activeInk else idleInk
                    )
                }
            }
        }
    }
}

@Composable
private fun Pill3(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val active = option == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (active) Accent else Surface2)
                    .xPress(onClick = { onSelect(option) })
                    .padding(horizontal = 13.dp, vertical = 8.dp)
            ) {
                XText(
                    option, 11.6.sp,
                    if (active) FontWeight.SemiBold else FontWeight.Medium,
                    if (active) onAccent(Accent) else Muted
                )
            }
        }
    }
}

@Composable
private fun AutoFit(content: @Composable (Int) -> Unit) {
    var width by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val columns = (width / with(density) { 150.dp.toPx() }).toInt().coerceIn(1, 4)
    Column(Modifier.fillMaxWidth().onSizeChanged { width = it.width }) {
        content(columns)
    }
}

@Composable
private fun XSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val knob by animateFloatAsState(if (checked) 1f else 0f, spring(0.7f, 420f), label = "knob")
    val track by animateColorAsState(if (checked) Accent else Color(0xFF2E2E2E), tween(220), label = "track")
    Box(
        Modifier
            .xPress(0.92f) { onCheckedChange(!checked) }
            .size(width = 42.dp, height = 24.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(track)
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset((knob * 18.dp.toPx()).roundToInt(), 0) }
                .padding(3.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(if (checked) onAccent(Accent) else Ink)
        )
    }
}

@Composable
private fun XRadio(selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .xPress(0.92f, onClick)
            .size(19.dp)
            .clip(CircleShape)
            .background(Color.Transparent)
            .border(1.6.dp, if (selected) Accent else Muted, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(Accent))
        }
    }
}

@Composable
private fun XCheckbox(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Box(
        Modifier
            .xPress(0.92f) { onCheckedChange(!checked) }
            .size(19.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (checked) Accent else Color.Transparent)
            .border(1.4.dp, if (checked) Accent else Muted, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            XIcon(XGlyph.CHECK, onAccent(Accent), 12.dp)
        }
    }
}

@Composable
private fun XRange(
    value: Float,
    onChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0
) {
    val accent = Accent
    val span = range.endInclusive - range.start
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: ((value - range.start) / span).coerceIn(0f, 1f)
    val latest by rememberUpdatedState(onChange)
    val latestValue by rememberUpdatedState(value)

    Box(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(range, steps) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var x = down.position.x
                    while (true) {
                        val f = (x / size.width).coerceIn(0f, 1f)
                        drag = f
                        val v = snapValue(f, range, steps)
                        if (v != latestValue) latest(v)
                        val change = awaitPointerEvent().changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        change.consume()
                        x = change.position.x
                    }
                    drag = null
                }
            }
            .drawWithCache {
                val trackY = size.height / 2f
                onDrawBehind {
                    drawRoundRect(
                        Color(0xFF2E2E2E),
                        topLeft = Offset(0f, trackY - 2.dp.toPx()),
                        size = Size(size.width, 4.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                    drawRoundRect(
                        accent,
                        topLeft = Offset(0f, trackY - 2.dp.toPx()),
                        size = Size(size.width * shown, 4.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                    drawCircle(
                        Ink,
                        radius = 8.dp.toPx(),
                        center = Offset(size.width * shown, trackY)
                    )
                }
            }
    )
}

private fun snapValue(f: Float, range: ClosedFloatingPointRange<Float>, steps: Int): Float {
    val raw = range.start + f * (range.endInclusive - range.start)
    val stepped = if (steps > 0) {
        val stepSize = (range.endInclusive - range.start) / steps
        range.start + ((raw - range.start) / stepSize).roundToInt() * stepSize
    } else raw
    return stepped.coerceIn(range.start, range.endInclusive)
}

@Composable
private fun ThreeSlider(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Pill3(options, selected, onSelect)
}

@Composable
private fun DualRange(
    value: ClosedFloatingPointRange<Float>,
    onChange: (ClosedFloatingPointRange<Float>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        XText("${value.start.roundToInt()} dB .. ${value.endInclusive.roundToInt()} dB", 11.4.sp, FontWeight.Medium, Muted, XvoxMono)
        XRange(value.start, { onChange(it..value.endInclusive) }, -12f..12f)
        XRange(value.endInclusive, { onChange(value.start..it) }, -12f..12f)
    }
}

@Composable
private fun XInput(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .padding(horizontal = 13.dp, vertical = 11.dp)
    ) {
        if (value.isEmpty()) {
            XText(hint, 12.4.sp, FontWeight.Normal, Muted)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = LocalBodyFont.current,
                fontSize = 12.4.sp,
                fontWeight = FontWeight.Medium,
                color = Ink
            ),
            cursorBrush = SolidColor(Ink),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun XSelect(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface2)
            .animateContentSize(tween(180))
    ) {
        Row(
            Modifier
                .xPress { open = !open }
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            XText(selected, 12.sp, FontWeight.Medium, Ink, modifier = Modifier.weight(1f))
            XIcon(XGlyph.Chevron, Muted, 12.dp)
        }
        if (open) {
            XDivider()
            options.forEach { option ->
                Row(
                    Modifier
                        .xPress {
                            onSelect(option)
                            open = false
                        }
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    XText(option, 12.sp, FontWeight.Medium, if (option == selected) Accent else Ink, modifier = Modifier.weight(1f))
                    if (option == selected) XIcon(XGlyph.CHECK, Accent, 12.dp)
                }
            }
        }
    }
}

@Composable
private fun Squircle(
    color: Color,
    selected: Boolean,
    modifier: Modifier = Modifier.size(38.dp),
    onClick: () -> Unit
) {
    Box(
        modifier
            .xPress(0.9f, onClick)
            .clip(RoundedCornerShape(12.dp))
            .background(color)
            .then(
                if (selected) Modifier.border(2.dp, Ink, RoundedCornerShape(12.dp))
                else Modifier.border(1.dp, Hairline, RoundedCornerShape(12.dp))
            )
    )
}

@Composable
private fun Badge(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Surface2)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        XText(text, 9.8.sp, FontWeight.SemiBold, Muted, XvoxMono, spacing = 0.06.em)
    }
}

@Composable
private fun ToggleTile(
    label: String,
    active: Boolean,
    icon: XGlyph,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .xPress(onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Accent else Surface2)
            .padding(vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        XIcon(icon, if (active) onAccent(Accent) else Muted, 17.dp)
        XText(
            label, 11.2.sp,
            if (active) FontWeight.SemiBold else FontWeight.Medium,
            if (active) onAccent(Accent) else Muted
        )
    }
}

@Composable
private fun XIcon(glyph: XGlyph, tint: Color, iconSize: Dp = 16.dp) {
    val iconPath = remember(glyph) { PathParser().parsePathString(glyph.data).toPath() }
    Canvas(Modifier.size(iconSize)) {
        scale(iconSize.toPx() / 24f, pivot = Offset.Zero) {
            drawPath(
                iconPath, tint,
                style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
private fun AppearanceCard(
    settings: XvoxSettings,
    update: (XvoxSettings) -> Unit,
    onTintPicker: () -> Unit,
    onPickAccent: () -> Unit
) {
    XCard("Appearance", XGlyph.Moon, topAppearance = true) {
        SectionLabel("Theme")
        Seg3(listOf("System", "Light", "Dark"), settings.theme) {
            update(settings.copy(theme = it))
        }
        SectionLabel("Surface")
        val lightNow = LocalAppLight.current
        Seg3(surfaceOptions(lightNow), surfaceFor(settings.surface, lightNow)) {
            update(settings.copy(surface = it))
        }
        SectionLabel("Accent")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentPresets.forEach { (name, color) ->
                Squircle(
                    color,
                    selected = settings.accent == name,
                    modifier = Modifier.weight(1f).aspectRatio(1f)
                ) { update(settings.copy(accent = name)) }
            }
            val custom = settings.accent.startsWith("#")
            val customShape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .xPress(0.9f, onPickAccent)
                    .clip(customShape)
                    .background(
                        Brush.sweepGradient(
                            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                        )
                    )
                    .border(if (custom) 2.dp else 1.dp, if (custom) Ink else Hairline, customShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .fillMaxSize(0.46f)
                        .clip(CircleShape)
                        .background(if (custom) parseHex(settings.accent) else Color(0xFF111111))
                        .border(1.5.dp, Color.White, CircleShape)
                )
            }
        }
        SectionLabel("Corners")
        Pill3(listOf("Squircle", "Soft", "Sharp"), settings.corners) {
            update(settings.copy(corners = it))
        }
        SectionLabel("Density")
        ThreeSlider(listOf("Compact", "Balanced", "Dense"), settings.density) {
            update(settings.copy(density = it))
        }
        SectionLabel("UI Scale")
        Pill3(listOf("90%", "100%", "110%"), "${settings.uiScale}%") {
            update(settings.copy(uiScale = it.removeSuffix("%").toInt()))
        }
        XSelect(listOf("sans", "mono", "serif"), settings.bodyFont) {
            update(settings.copy(bodyFont = it))
        }
        SectionLabel("Waveform Tint")
        XRow {
            Squircle(parseHex(settings.waveTint), true) {}
            RowTitle(settings.waveTint, Modifier.weight(1f))
            XButton("Reset", ButtonKind.Ghost) { update(settings.copy(waveTint = "#E6E6E6")) }
            XButton("Picker", ButtonKind.Secondary, onClick = onTintPicker)
        }
        SectionLabel("Like Button")
        Pill3(listOf("Heart", "Star", "None"), settings.likeButton) {
            update(settings.copy(likeButton = it))
        }
        SectionLabel("Now Playing")
        XSelect(listOf("iOS", "Xvox"), settings.nowPlaying) {
            update(settings.copy(nowPlaying = it))
        }
        XRow {
            RowTitle("Pure Dim", Modifier.weight(1f))
            XSwitch(settings.pureDim) { update(settings.copy(pureDim = it)) }
        }
    }
}

@Composable
private fun AudioCard(settings: XvoxSettings, update: (XvoxSettings) -> Unit) {
    XCard("Audio & DSP", XGlyph.Headphones) {
        SectionLabel("Output")
        Pill3(listOf("Auto", "Exclusive", "Direct"), settings.output) {
            update(settings.copy(output = it))
        }
        SectionLabel("Sample Rate")
        Seg3(listOf("48 kHz", "96 kHz", "192 kHz"), settings.sampleRate) {
            update(settings.copy(sampleRate = it))
        }
        SectionLabel("ReplayGain Trim")
        ThreeSlider(listOf("-6 dB", "0 dB", "+3 dB"), settings.replayGain) {
            update(settings.copy(replayGain = it))
        }
        SectionLabel("Mode")
        listOf("Off", "Track", "Album").forEach { mode ->
            XRow {
                XRadio(settings.replayMode == mode) { update(settings.copy(replayMode = mode)) }
                RowTitle(mode, Modifier.weight(1f))
            }
        }
        SectionLabel("Gain Window")
        DualRange(settings.gainWindow) { update(settings.copy(gainWindow = it)) }
    }
}

@Composable
private fun EqualizerCard(
    settings: XvoxSettings,
    update: (XvoxSettings) -> Unit,
    onOpen: () -> Unit
) {
    XCard("Equalizer", XGlyph.Sliders) {
        XRow {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RowTitle("${settings.eqMode} EQ")
                RowValue(
                    listOf(settings.eqLow, settings.eqMidLow, settings.eqMid, settings.eqMidHigh, settings.eqHigh)
                        .joinToString(" / ") { String.format("%+.1f", it) }
                )
            }
            XButton("Open", ButtonKind.Secondary, icon = XGlyph.Sliders, onClick = onOpen)
        }
    }
}

@Composable
private fun PlaybackCard(settings: XvoxSettings, update: (XvoxSettings) -> Unit) {
    XCard("Playback", XGlyph.Timer) {
        SectionLabel("Crossfade")
        Pill3(listOf("Off", "4s", "8s"), settings.crossfade) {
            update(settings.copy(crossfade = it))
        }
        SectionLabel("Gapless")
        Seg3(listOf("Strict", "Smart", "Off"), settings.gapless) {
            update(settings.copy(gapless = it))
        }
        XRow {
            Column(Modifier.weight(1f)) {
                RowTitle("Seek Step")
            }
            StepperBtn(XGlyph.Minus, settings.seekStep > 5) {
                update(settings.copy(seekStep = (settings.seekStep - 5).coerceAtLeast(5)))
            }
            RowValue("±${settings.seekStep}s")
            StepperBtn(XGlyph.Plus, settings.seekStep < 30) {
                update(settings.copy(seekStep = (settings.seekStep + 5).coerceAtMost(30)))
            }
        }
        Pill3(listOf("5s", "10s", "30s"), "${settings.seekStep}s") {
            update(settings.copy(seekStep = it.removeSuffix("s").toInt()))
        }
    }
}

@Composable
private fun ScannerCard(
    settings: XvoxSettings,
    update: (XvoxSettings) -> Unit,
    onRescan: () -> Unit
) {
    XCard("Library & Scanner", XGlyph.Folder) {
        SectionLabel("Scan Depth")
        Seg3(listOf("Quick", "Incremental", "Deep"), settings.scanDepth) {
            update(settings.copy(scanDepth = it))
        }
        SectionLabel("Min Duration")
        Pill3(listOf("15s", "30s", "60s"), "${settings.minDuration}s") {
            update(settings.copy(minDuration = it.removeSuffix("s").toInt()))
        }
        SectionLabel("Excluded Folders")
        var pending by remember { mutableStateOf("") }
        XRow {
            XInput(pending, { pending = it }, "Add folder path", Modifier.weight(1f))
            XButton("Close", ButtonKind.Secondary) {
                val normalized = pending.trim().replace('\\', '/').trim('/')
                if (normalized.isNotEmpty()) {
                    update(settings.copy(excludedFolders = settings.excludedFolders + normalized))
                    pending = ""
                }
            }
        }
        if (settings.excludedFolders.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.excludedFolders.forEach { folder ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Surface2)
                            .xPress(0.96f) {
                                update(settings.copy(excludedFolders = settings.excludedFolders - folder))
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        XText(folder, 10.8.sp, FontWeight.Medium, Muted, XvoxMono)
                        XIcon(XGlyph.Close, Muted, 10.dp)
                    }
                }
            }
        }
        XRow {
            var scanning by remember { mutableStateOf(false) }
            val progress by animateFloatAsState(
                if (scanning) 1f else 0f, tween(1400, easing = EaseSnappy), label = "scan"
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Surface2)
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(Accent))
            }
            XButton(if (scanning) "Scanning" else "Rescan", ButtonKind.Secondary, icon = XGlyph.Refresh) {
                scanning = true
                onRescan()
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("FLAC", "ALAC", "WAV", "MP3", "OGG", "OPUS").forEach { format ->
                val active = format in settings.rescanFormats
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) Accent else Surface2)
                        .xPress(0.96f) {
                            val next = if (active) {
                                settings.rescanFormats - format
                            } else {
                                settings.rescanFormats + format
                            }
                            update(settings.copy(rescanFormats = next))
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    XText(
                        format, 10.4.sp, FontWeight.SemiBold,
                        if (active) onAccent(Accent) else Muted, XvoxMono
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataCard(
    settings: XvoxSettings,
    update: (XvoxSettings) -> Unit,
    onCleared: () -> Unit,
    onConfirm: () -> Unit
) {
    XCard("Metadata & Storage", XGlyph.Database) {
        SectionLabel("Tag Encoding")
        Seg3(listOf("UTF-8", "UTF-16", "Auto"), settings.tagEncoding) {
            update(settings.copy(tagEncoding = it))
        }
        SectionLabel("Cache Limit")
        Pill3(listOf("512 MB", "1 GB", "4 GB"), settings.cacheLimit) {
            update(settings.copy(cacheLimit = it))
        }
        XRow {
            XCheckbox(settings.embeddedArt) { update(settings.copy(embeddedArt = it)) }
            RowTitle("Embedded Art", Modifier.weight(1f))
        }
        XRow {
            XCheckbox(settings.syncedLrc) { update(settings.copy(syncedLrc = it)) }
            RowTitle("Synced LRC", Modifier.weight(1f))
        }
        XRow {
            RowTitle("Cache used", Modifier.weight(1f))
            RowValue("${settings.cacheUsed} MB")
            XButton("Clear", ButtonKind.Outline, icon = XGlyph.Trash, onClick = onConfirm)
        }
    }
}

@Composable
private fun BackupCard(
    settings: XvoxSettings,
    update: (XvoxSettings) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onReset: () -> Unit
) {
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) onExport()
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) onImport()
    }

    XCard("Backup & Restore", XGlyph.Download) {
        XRow {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                RowTitle("Export / Import")
                RowValue("Last backup: ${settings.lastBackup}")
            }
        }
        XRow {
            XButton("Export", ButtonKind.Primary, Modifier.weight(1f), XGlyph.Download) {
                exportLauncher.launch("xvox-settings.json")
            }
            XButton("Import", ButtonKind.Secondary, Modifier.weight(1f), XGlyph.Upload) {
                importLauncher.launch(arrayOf("application/json"))
            }
        }
        XButton("Reset All", ButtonKind.Outline, Modifier.fillMaxWidth(), XGlyph.Trash, onClick = onReset)
    }
}

@Composable
private fun AdvancedCard(settings: XvoxSettings, update: (XvoxSettings) -> Unit) {
    XCard("Advanced", XGlyph.Cpu) {
        SectionLabel("Buffer")
        Pill3(listOf("Low", "Balanced", "Large"), settings.buffer) {
            update(settings.copy(buffer = it))
        }
        XRow {
            Column(Modifier.weight(1f)) {
                RowTitle("DSP Threads")
            }
            StepperBtn(XGlyph.Minus, settings.dspThreads > 1) {
                update(settings.copy(dspThreads = (settings.dspThreads - 1).coerceAtLeast(1)))
            }
            RowValue("${settings.dspThreads}")
            StepperBtn(XGlyph.Plus, settings.dspThreads < 16) {
                update(settings.copy(dspThreads = (settings.dspThreads + 1).coerceAtMost(16)))
            }
        }
    }
}

@Composable
private fun SupportCard(onFeedback: () -> Unit, onGithub: () -> Unit, onCoffee: () -> Unit) {
    XCard("Support", XGlyph.Coffee) {
        XRow {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                XText("xvox", 18.sp, FontWeight.ExtraBold, Ink, Display)
                RowValue("lxz rvi")
            }
        }
        XRow {
            XButton("Buy Me a Coffee", ButtonKind.Primary, Modifier.weight(1f), XGlyph.Coffee, onClick = onCoffee)
            XButton("GitHub", ButtonKind.Secondary, Modifier.weight(1f), XGlyph.Github, onClick = onGithub)
            XButton("Feedback", ButtonKind.Outline, Modifier.weight(1f), XGlyph.Feedback, onClick = onFeedback)
        }
    }
}

@Composable
private fun EqSheet(
    settings: XvoxSettings,
    onChange: (XvoxSettings) -> Unit,
    onClose: () -> Unit,
    wide: Boolean
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .then(if (wide) Modifier.widthIn(max = 480.dp) else Modifier.fillMaxWidth())
            .clip(shape)
            .background(Surface1)
            .border(1.dp, Hairline, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        XRow {
            XText("EQUALIZER", 17.sp, FontWeight.ExtraBold, Ink, Display, spacing = 0.04.em, modifier = Modifier.weight(1f))
            XIcon(XGlyph.Close, Muted, 16.dp)
        }
        Seg3(listOf("Stereo", "Left", "Right"), settings.eqMode) {
            onChange(settings.copy(eqMode = it))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Flat", "Bass Boost", "Vocal", "Treble", "Acoustic", "Custom").forEach { preset ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Surface2)
                        .xPress(0.96f) {
                            val bands = when (preset) {
                                "Bass Boost" -> floatArrayOf(8f, 5f, 1f, 0f, -1f)
                                "Vocal" -> floatArrayOf(-2f, 1f, 5f, 4f, 0f)
                                "Treble" -> floatArrayOf(-3f, -1f, 1f, 5f, 8f)
                                "Acoustic" -> floatArrayOf(3f, 2f, 1f, 2f, 3f)
                                else -> floatArrayOf(0f, 0f, 0f, 0f, 0f)
                            }
                            onChange(
                                settings.copy(
                                    eqLow = bands[0], eqMidLow = bands[1], eqMid = bands[2],
                                    eqMidHigh = bands[3], eqHigh = bands[4]
                                )
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    XText(preset, 11.sp, FontWeight.Medium, Muted)
                }
            }
        }
        val bands = listOf(
            Triple("60Hz", settings.eqLow) { v: Float -> onChange(settings.copy(eqLow = v)) },
            Triple("230Hz", settings.eqMidLow) { v: Float -> onChange(settings.copy(eqMidLow = v)) },
            Triple("910Hz", settings.eqMid) { v: Float -> onChange(settings.copy(eqMid = v)) },
            Triple("3.6kHz", settings.eqMidHigh) { v: Float -> onChange(settings.copy(eqMidHigh = v)) },
            Triple("14kHz", settings.eqHigh) { v: Float -> onChange(settings.copy(eqHigh = v)) }
        )
        bands.forEach { (label, value, setter) ->
            XRow {
                RowValue(label)
                XRange(value, setter, -12f..12f, steps = 48)
                RowValue(String.format("%+.1f", value))
            }
        }
        XRow {
            RowTitle("Preamp", Modifier.weight(1f))
            XRange(settings.preamp, { onChange(settings.copy(preamp = it)) }, -12f..12f, steps = 48)
        }
        XRow {
            RowTitle("Bass Boost", Modifier.weight(1f))
            XSwitch(settings.bassBoost) { onChange(settings.copy(bassBoost = it)) }
        }
        XRow {
            RowTitle("Stereo Width", Modifier.weight(1f))
            XRange(settings.stereoWidth, { onChange(settings.copy(stereoWidth = it)) }, 0f..2f, steps = 20)
        }
        XRow {
            RowTitle("Virtualizer", Modifier.weight(1f))
            XSwitch(settings.virtualizer) { onChange(settings.copy(virtualizer = it)) }
        }
        XRow {
            XButton("Reset", ButtonKind.Outline, Modifier.weight(1f)) {
                onChange(
                    settings.copy(
                        eqLow = 0f, eqMidLow = 0f, eqMid = 0f, eqMidHigh = 0f, eqHigh = 0f,
                        preamp = 0f, bassBoost = false, stereoWidth = 1f, virtualizer = false
                    )
                )
            }
            XButton("Done", ButtonKind.Primary, Modifier.weight(1f), onClick = onClose)
        }
    }
}

@Composable
private fun TintPickerSheet(
    current: String,
    onSelect: (String) -> Unit,
    onClose: () -> Unit,
    wide: Boolean
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .then(if (wide) Modifier.widthIn(max = 420.dp) else Modifier.fillMaxWidth())
            .clip(shape)
            .background(Surface1)
            .border(1.dp, Hairline, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        XText("WAVEFORM TINT", 17.sp, FontWeight.ExtraBold, Ink, Display, spacing = 0.04.em)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                "#E6E6E6", "#FFFFFF", "#8A8A8A", "#4ADE80", "#60A5FA",
                "#F472B6", "#FBBF24", "#A78BFA", "#F87171", "#2DD4BF"
            ).forEach { hex ->
                Box(
                    Modifier
                        .xPress(0.9f) { onSelect(hex) }
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(parseHex(hex))
                        .then(
                            if (hex == current) Modifier.border(2.dp, Ink, RoundedCornerShape(12.dp))
                            else Modifier.border(1.dp, Hairline, RoundedCornerShape(12.dp))
                        )
                )
            }
        }
        XButton("Close", ButtonKind.Outline, Modifier.fillMaxWidth(), onClick = onClose)
    }
}

@Composable
private fun AccentPickerSheet(current: String, onApply: (String) -> Unit, onClose: () -> Unit, wide: Boolean) {
    val shape = RoundedCornerShape(22.dp)
    val startHsv = remember(current) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(parseHex(current).toArgb(), it) }
    }
    var hue by remember(current) { mutableFloatStateOf(startHsv[0]) }
    var sat by remember(current) { mutableFloatStateOf(startHsv[1]) }
    var bright by remember(current) { mutableFloatStateOf(if (startHsv[2] < 0.15f) 1f else startHsv[2]) }
    var hexField by remember(current) { mutableStateOf(current.removePrefix("#").uppercase()) }
    var typing by remember { mutableStateOf(false) }

    val picked = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, bright)))
    val pickedHex = "#" + String.format("%06X", picked.toArgb() and 0xFFFFFF)
    val shownHex = if (typing) hexField else pickedHex.removePrefix("#")

    Column(
        Modifier
            .then(if (wide) Modifier.widthIn(max = 420.dp) else Modifier.fillMaxWidth())
            .clip(shape)
            .background(Surface1)
            .border(1.dp, Hairline, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        XRow {
            XText("ACCENT", 17.sp, FontWeight.ExtraBold, Ink, Display, spacing = 0.04.em, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .size(width = 64.dp, height = 28.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(picked)
                    .border(1.dp, Hairline, RoundedCornerShape(10.dp))
            )
        }
        ColorWheel(
            hue = hue,
            sat = sat,
            bright = bright,
            picked = picked,
            onChange = { h, s -> typing = false; hue = h; sat = s },
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(0.82f).aspectRatio(1f)
        )
        BrightnessBar(
            value = bright,
            full = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, 1f))),
            onChange = { typing = false; bright = it }
        )
        XInput(
            shownHex,
            {
                typing = true
                hexField = it.uppercase().filter { c -> c.isDigit() || c in 'A'..'F' }.take(6)
                if (hexField.length == 6) {
                    hexField.toLongOrNull(16)?.let { value ->
                        val hsv = FloatArray(3)
                        android.graphics.Color.colorToHSV(0xFF000000.toInt() or value.toInt(), hsv)
                        hue = hsv[0]
                        sat = hsv[1]
                        bright = hsv[2]
                    }
                }
            },
            "RRGGBB"
        )
        XRow {
            XButton("Cancel", ButtonKind.Outline, Modifier.weight(1f), onClick = onClose)
            XButton("Apply", ButtonKind.Primary, Modifier.weight(1f)) { onApply(pickedHex) }
        }
    }
}

private fun Modifier.dragPoint(onPoint: (Offset, IntSize) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            onPoint(down.position, size)
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull() ?: break
                if (!change.pressed) break
                change.consume()
                onPoint(change.position, size)
            }
        }
    }

@Composable
private fun ColorWheel(
    hue: Float,
    sat: Float,
    bright: Float,
    picked: Color,
    onChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latest by rememberUpdatedState(onChange)
    Canvas(
        modifier.dragPoint { pos, size ->
            val cx = size.width / 2f
            val cy = size.height / 2f
            val dx = pos.x - cx
            val dy = pos.y - cy
            val radius = minOf(cx, cy)
            val s = (kotlin.math.sqrt(dx * dx + dy * dy) / radius).coerceIn(0f, 1f)
            val h = ((Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()).toFloat()) + 360f) % 360f
            latest(h, s)
        }
    ) {
        val radius = size.minDimension / 2f
        val c = center
        drawCircle(
            brush = Brush.sweepGradient(
                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
                c
            ),
            radius = radius, center = c
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), c, radius),
            radius = radius, center = c
        )
        drawCircle(Color.Black.copy(alpha = 1f - bright), radius = radius, center = c)
        drawCircle(Color.White.copy(alpha = 0.18f), radius = radius, center = c, style = Stroke(1.dp.toPx()))
        val a = Math.toRadians(hue.toDouble())
        val t = Offset(c.x + (kotlin.math.cos(a) * sat * radius).toFloat(), c.y + (kotlin.math.sin(a) * sat * radius).toFloat())
        drawCircle(Color.Black.copy(alpha = 0.35f), radius = 13.dp.toPx(), center = t)
        drawCircle(Color.White, radius = 12.dp.toPx(), center = t)
        drawCircle(picked, radius = 9.dp.toPx(), center = t)
    }
}

@Composable
private fun BrightnessBar(value: Float, full: Color, onChange: (Float) -> Unit) {
    val latest by rememberUpdatedState(onChange)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .dragPoint { pos, size -> latest((pos.x / size.width).coerceIn(0f, 1f)) }
    ) {
        val h = 14.dp.toPx()
        val top = (size.height - h) / 2f
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color.Black, full)),
            topLeft = Offset(0f, top), size = Size(size.width, h),
            cornerRadius = CornerRadius(h / 2f)
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.18f), Offset(0f, top), Size(size.width, h),
            CornerRadius(h / 2f), style = Stroke(1.dp.toPx())
        )
        val x = (size.width * value).coerceIn(h / 2f, size.width - h / 2f)
        drawCircle(Color.Black.copy(alpha = 0.35f), radius = 13.dp.toPx(), center = Offset(x, size.height / 2f))
        drawCircle(Color.White, radius = 12.dp.toPx(), center = Offset(x, size.height / 2f))
        drawCircle(Color.Black.copy(alpha = value), radius = 9.dp.toPx(), center = Offset(x, size.height / 2f))
        drawCircle(full.copy(alpha = value), radius = 9.dp.toPx(), center = Offset(x, size.height / 2f))
    }
}

@Composable
private fun FeedbackSheet(
    value: String,
    onChange: (String) -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit,
    wide: Boolean
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .then(if (wide) Modifier.widthIn(max = 420.dp) else Modifier.fillMaxWidth())
            .clip(shape)
            .background(Surface1)
            .border(1.dp, Hairline, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        XText("FEEDBACK", 17.sp, FontWeight.ExtraBold, Ink, Display, spacing = 0.04.em)
        XInput(value, onChange, "Tell us what broke or what to build")
        XRow {
            XButton("Close", ButtonKind.Outline, Modifier.weight(1f), onClick = onClose)
            XButton("Send", ButtonKind.Primary, Modifier.weight(1f), onClick = onSend)
        }
    }
}

@Composable
private fun AlertSheet(
    message: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    wide: Boolean
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .then(if (wide) Modifier.widthIn(max = 380.dp) else Modifier.fillMaxWidth())
            .clip(shape)
            .background(Surface1)
            .border(1.dp, Hairline, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        XText(message, 13.4.sp, FontWeight.Medium, Ink, maxLines = 3)
        XRow {
            XButton("Cancel", ButtonKind.Outline, Modifier.weight(1f), onClick = onCancel)
            XButton("Confirm", ButtonKind.Primary, Modifier.weight(1f), onClick = onConfirm)
        }
    }
}

private fun parseHex(hex: String): Color {
    val cleaned = hex.removePrefix("#")
    val value = cleaned.toLongOrNull(16) ?: return AccentFallback
    return when (cleaned.length) {
        6 -> Color(0xFF000000 or value)
        8 -> Color(value)
        else -> AccentFallback
    }
}
