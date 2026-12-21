package com.xvox.music.prototype

import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import kotlin.math.max
import com.xvox.music.playback.LibSong
import com.xvox.music.playback.XvoxPlayer
import com.xvox.music.playback.XvoxLibrary
import androidx.compose.ui.graphics.toArgb
import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.core.view.WindowCompat
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Black = Color(0xFF000000)
private val Subtle = Color(0xFF1F1F1F)
private val Elevated = Color(0xFF262626)
private val TextPrimary = Color.White
private val TextSecondary = Color(0xFFA1A1A1)
private val TextMuted = Color(0xFF737373)
private val Hairline = Color(0x24FFFFFF)

private val Smooth = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val TabMs = 360

private data class Swatch(val name: String, val accent: Color, val contrast: Color, val pill: Color, val tint: Color)

private val Swatches = listOf(
    Swatch("Crisp White", Color.White, Color.Black, Color(0x29FFFFFF), Color(0x03FFFFFF)),
    Swatch("Lavender Mist", Color(0xFFC4B5FD), Color(0xFF130A24), Color(0x2BC4B5FD), Color(0x068B5CF6)),
    Swatch("Sage Gray", Color(0xFFA7F3D0), Color(0xFF062116), Color(0x2BA7F3D0), Color(0x0610B981)),
    Swatch("Warm Sand", Color(0xFFFDE68A), Color(0xFF241904), Color(0x2BFDE68A), Color(0x06F59E0B)),
    Swatch("Muted Rose", Color(0xFFFECDD3), Color(0xFF260A10), Color(0x2BFECDD3), Color(0x06F43F5E)),
)
private val DefaultPalette = Swatch("Mono", Color.White, Color.Black, Color(0x24FFFFFF), Color(0x00FFFFFF))

private data class Track(val title: String, val artist: String, val seconds: Int)

private val Tracks = listOf(
    Track("Monolith Static", "xvox Studio", 200),
    Track("Subzero Echo", "Noir Signal", 228),
    Track("Graphite Line", "Kuro Tone", 184),
    Track("Void Horizon", "Mono Archive", 242),
)

private val Tabs = listOf("Home", "Library", "Settings", "Search")
private const val HomeTab = 0
private const val LibraryTab = 1
private const val SettingTab = 2
private const val SearchTab = 3

private val MiniPlayerHeight = 55.dp
private val NavBarIconSpacing = (-13).dp
private val NavBarRowOffsetY = (-2).dp
private val NavBarRowOffsetX = 0.dp

@Stable
private class PlayerState {
    var index by mutableIntStateOf(0)
    private var demoPlaying by mutableStateOf(false)
    private var demoProgress by mutableFloatStateOf(0.32f)
    var shuffle by mutableStateOf(false)
    var repeat by mutableStateOf(false)
    var direction by mutableIntStateOf(1)
    var changes by mutableIntStateOf(0)

    /** the real song when the device library is loaded, else null (demo tracks) */
    val liveSong: LibSong? get() = XvoxPlayer.current

    val track: Track
        get() = liveSong?.let { Track(it.title, it.artist, it.durationSec) }
            ?: XvoxLibrary.songs.firstOrNull()?.let { Track(it.title, it.artist, it.durationSec) }
            ?: Tracks[index]

    var playing: Boolean
        get() = if (XvoxLibrary.songs.isNotEmpty()) XvoxPlayer.isPlaying else demoPlaying
        set(value) {
            val lib = XvoxLibrary.songs
            if (lib.isEmpty()) {
                demoPlaying = value
            } else if (XvoxPlayer.queue.isEmpty()) {
                if (value) XvoxPlayer.playAll(lib, 0)
            } else if (value != XvoxPlayer.isPlaying) {
                XvoxPlayer.toggle()
            }
        }

    var progress: Float
        get() = if (liveSong != null) {
            val d = XvoxPlayer.durationMs.coerceAtLeast(1L)
            (XvoxPlayer.positionMs.toFloat() / d).coerceIn(0f, 1f)
        } else demoProgress
        set(value) {
            if (liveSong != null) XvoxPlayer.seek((value * XvoxPlayer.liveDuration()).toLong())
            else demoProgress = value
        }

    fun change(delta: Int) {
        direction = delta
        changes++
        if (XvoxLibrary.songs.isNotEmpty()) {
            if (XvoxPlayer.queue.isEmpty()) {
                XvoxPlayer.playAll(XvoxLibrary.songs, 0)
            } else if (delta > 0) XvoxPlayer.next() else XvoxPlayer.prev()
            return
        }
        index = if (shuffle) {
            Tracks.indices.filter { it != index }.random()
        } else {
            (index + delta + Tracks.size) % Tracks.size
        }
        demoProgress = 0.05f
    }
}

private fun icon(vararg paths: String, stroke: Float = 2f, filled: Boolean = false): ImageVector {
    val builder = ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    )
    paths.forEach {
        builder.addPath(
            pathData = addPathNodes(it),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = stroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}

private object Icons {
    val Home = icon(
        "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
        "M3 10a2 2 0 0 1 .709-1.528l7-5.999a2 2 0 0 1 2.582 0l7 5.999A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
    )
    val Library = icon("M16 6l4 14", "M12 6v14", "M8 8v12", "M4 4v16")
    val Settings = icon(
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
    )
    val Search = icon("M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0", "M21 21l-4.3-4.3")
    val Profile = icon("M8 8.5a4 4 0 1 0 8 0a4 4 0 1 0 -8 0", "M20 20.5a8 8 0 0 0-16 0")
    val Close = icon("M18 6L6 18", "M6 6l12 12", stroke = 2.2f)
    val Play = icon("M6 4L20 12L6 20Z", stroke = 1.8f, filled = true)
    val Pause = icon("M7 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z", "M15 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z", stroke = 1.8f, filled = true)
    val Next = icon("M5 4L15 12L5 20Z", "M19 5L19 19", stroke = 2f, filled = true)
    val Previous = icon("M19 20L9 12L19 4Z", "M5 19L5 5", stroke = 2f, filled = true)
    val ChevronDown = icon("M6 9l6 6 6-6", stroke = 2.2f)
    val Shuffle = icon("M16 3h5v5", "M4 20L21 3", "M21 16v5h-5", "M15 15l6 6", "M4 4l5 5")
    val Repeat = icon("M17 2l4 4-4 4", "M3 11v-1a4 4 0 0 1 4-4h14", "M7 22l-4-4 4-4", "M21 13v1a4 4 0 0 1-4 4H3")
}

@Composable
private fun Glyph(vector: ImageVector, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = rememberVectorPainter(vector),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size),
    )
}

@Composable
private fun PressButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    background: Color = Color.Transparent,
    border: Color = Color.Transparent,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(0.55f, 600f), label = "press")
    Box(
        modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(background)
            .border(1.dp, border, CircleShape)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

private fun smooth(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return c * c * (3 - 2 * c)
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

private fun GraphicsLayerScope.blur(radiusPx: Float) {
    renderEffect = if (radiusPx > 0.5f) BlurEffect(radiusPx, radiusPx, TileMode.Decal) else null
}

@Composable
fun XvoxApp(
    fontFamily: FontFamily = FontFamily.Default,
    profilePhotoUri: Uri? = null,
    profileName: String = "",
    revealed: Boolean = true
) {
    val appContext = LocalContext.current
    val settingsStore = remember { XvoxSettingsStore(appContext) }
    var settingsState by remember { mutableStateOf(settingsStore.load()) }
    val appLight = when (settingsState.theme) {
        "Light" -> true
        "Dark" -> false
        else -> !isSystemInDarkTheme()
    }
    val surfaceName = surfaceFor(settingsState.surface, appLight)
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(baseDensity.density, baseDensity.fontScale * settingsState.uiScale / 100f)
    val bodyFont = when (settingsState.bodyFont) {
        "mono" -> XvoxMono
        "serif" -> XvoxSerif
        else -> fontFamily
    }
    val activity = appContext as? Activity
    LaunchedEffect(appLight, surfaceName, revealed) {
        if (!revealed) return@LaunchedEffect
        val window = activity?.window ?: return@LaunchedEffect
        val barColor = surfaceColor(surfaceName, appLight).toArgb()
        window.statusBarColor = barColor
        window.navigationBarColor = barColor
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = appLight
            isAppearanceLightNavigationBars = appLight
        }
    }
    CompositionLocalProvider(
        LocalTextStyle provides TextStyle(fontFamily = bodyFont, color = TextPrimary),
        LocalAccent provides accentOf(settingsState.accent),
        LocalBodyFont provides bodyFont,
        LocalAppBg provides appBgOf(settingsState.surface),
        LocalAppLight provides appLight,
        LocalCorners provides cornersOf(settingsState.corners),
        LocalRowPad provides rowPadOf(settingsState.density),
        LocalDensity provides scaledDensity
    ) {
        XvoxScreenContent(
            profilePhotoUri = profilePhotoUri,
            profileName = profileName,
            onSettingsChanged = { settingsState = it },
            surface = surfaceName,
            nowPlaying = settingsState.nowPlaying,
            prewarm = false
        )
    }
}

private sealed class ProtoPage {
    data object AllSongs : ProtoPage()
    data object Folders : ProtoPage()
    data object Equalizer : ProtoPage()
    data object Dashboard : ProtoPage()
    data class FolderTracks(val name: String) : ProtoPage()
    data class Artist(val name: String) : ProtoPage()
    data class LibraryList(val kind: String, val title: String, val items: List<SimpleTrack>) : ProtoPage()
}

@Composable
private fun XvoxScreenContent(
    profilePhotoUri: Uri? = null,
    profileName: String = "",
    onSettingsChanged: (XvoxSettings) -> Unit = {},
    surface: String = "OLED Black",
    nowPlaying: String = "BitChord",
    prewarm: Boolean = false
) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val player = remember { PlayerState() }

    var tab by remember { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var materialYou by remember { mutableStateOf(false) }
    var swatch by remember { mutableIntStateOf(0) }
    var showExitDialog by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf<ProtoPage?>(null) }
    var npOpen by remember { mutableStateOf(false) }
    var songOptions by remember { mutableStateOf<Pair<String, String>?>(null) }
    var undoVisible by remember { mutableStateOf(false) }
    var alertMessage by remember { mutableStateOf("") }
    var alertVisible by remember { mutableStateOf(false) }

    fun select(index: Int) {
        if (index == tab) return
        direction = if (index > tab) 1 else -1
        tab = index
        if (index != SearchTab) focus.clearFocus()
    }

    val nav = XvoxNav(
        onOpenAllSongs = { page = ProtoPage.AllSongs },
        onOpenFolderTracks = { page = ProtoPage.FolderTracks(it) },
        onOpenArtist = { page = ProtoPage.Artist(it) },
        onOpenFolders = { page = ProtoPage.Folders },
        onOpenEqualizer = { page = ProtoPage.Equalizer },
        onOpenDashboard = { page = ProtoPage.Dashboard },
        onOpenLibrary = { select(LibraryTab) },
        onOpenLibraryList = { kind, title, items -> page = ProtoPage.LibraryList(kind, title, items) },
        onSongOptions = { title, sub -> songOptions = title to sub }
    )

    val palette = if (materialYou) Swatches[swatch] else DefaultPalette
    val accent by animateColorAsState(
        if (materialYou) palette.accent else LocalAccent.current, tween(260), label = "accent"
    )
    val contrast by animateColorAsState(onAccent(accent), tween(260), label = "contrast")
    val pillColor by animateColorAsState(if (materialYou) palette.pill else LocalAccent.current.copy(alpha = 0.22f), tween(260), label = "pill")
    val tint by animateColorAsState(palette.tint, tween(260), label = "tint")

    val sheetBlur by animateFloatAsState(if (songOptions != null) 1f else 0f, tween(230), label = "sheetBlur")
    val grow = remember { Animatable(0f) }
    val growTarget = if (tab == SearchTab) 1f else 0f
    val searchVisible by remember { derivedStateOf { grow.value > 0.001f } }
    LaunchedEffect(growTarget) { grow.animateTo(growTarget, tween(TabMs, easing = Smooth)) }

    val morph = remember { Animatable(0f, visibilityThreshold = 0.0008f) }
    // how far the active tab has been scrolled: the header rides up with it, then pins
    var pageScroll by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(tab) { pageScroll = 0f }
    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                pageScroll = (pageScroll - consumed.y).coerceAtLeast(0f)
                return Offset.Zero
            }
        }
    }
    val npReveal by animateFloatAsState(if (npOpen) 1f else 0f, tween(320, easing = Smooth), label = "npReveal")
    val expanded by remember { derivedStateOf { morph.value > 0.5f } }
    fun settle(target: Float, velocity: Float = 0f) {
        scope.launch { morph.animateTo(target, spring(0.8f, 265f, 0.0008f), velocity) }
    }
    LaunchedEffect(prewarm) {
        delay(500)
        for (t in listOf(LibraryTab, SettingTab, SearchTab)) {
            select(t)
            delay(350)
        }
        select(HomeTab)
    }

    BackHandler {
        when {
            expanded -> settle(0f)
            tab != HomeTab -> select(HomeTab)
            else -> showExitDialog = true
        }
    }

    CompositionLocalProvider(LocalXvoxNav provides nav) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .xvoxTheme(LocalAppLight.current, surface)
            .background(Black)
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val headerHeight = statusTop + 70.dp

        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val t = max(npReveal, smooth(morph.value))
                scaleX = 1f - 0.03f * t
                scaleY = 1f - 0.03f * t
                alpha = 1f - 0.24f * t
                transformOrigin = TransformOrigin(0.5f, 0f)
                blur(22.dp.toPx() * t + 4.dp.toPx() * sheetBlur)
            },
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = statusTop + 15.dp)
                    .height(42.dp)
                    .graphicsLayer {
                        // rides up with the page, then stays inside the safe zone
                        val k = 1f - grow.value
                        translationY = -minOf(pageScroll, 14.dp.toPx()) * k
                    },
            ) {
                val headerStyle = LocalTextStyle.current.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.96).sp,
                    lineHeight = 26.sp
                )
                // 0 at the top of the page, 1 once the page has been scrolled a little
                val collapse = { ((pageScroll / 160f) * (1f - grow.value)).coerceIn(0f, 1f) }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                    Text(
                        "xvox",
                        style = headerStyle,
                        modifier = Modifier
                            .padding(start = 20.dp)
                            .paddingFromBaseline(top = 28.dp)
                            .graphicsLayer {
                                val c = smooth(collapse())
                                alpha = 1f - c
                                translationY = -8.dp.toPx() * c
                                blur(10.dp.toPx() * c)
                            }
                    )
                    // the tab name takes xvox's place once the page scrolls
                    Text(
                        Tabs[tab].uppercase(),
                        style = headerStyle,
                        fontSize = 18.sp,
                        letterSpacing = (-0.4).sp,
                        modifier = Modifier
                            .padding(start = 20.dp)
                            .paddingFromBaseline(top = 28.dp)
                            .graphicsLayer {
                                val c = smooth(collapse())
                                alpha = c
                                translationY = 8.dp.toPx() * (1f - c)
                                blur(10.dp.toPx() * (1f - c))
                            }
                    )
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Text(
                        Tabs[tab].uppercase(),
                        style = headerStyle,
                        fontSize = 18.sp,
                        letterSpacing = (-0.4).sp,
                        modifier = Modifier
                            .paddingFromBaseline(top = 28.dp)
                            .graphicsLayer {
                                val c = smooth(collapse())
                                alpha = 1f - c
                                translationY = -8.dp.toPx() * c
                                blur(10.dp.toPx() * c)
                            }
                    )
                }
            }

            if (tab == SearchTab || searchVisible) {
                SearchPill(
                    query = query,
                    onQuery = { query = it },
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = headerHeight)
                        .graphicsLayer {
                            alpha = grow.value
                            scaleX = mix(0.96f, 1f, grow.value)
                            scaleY = mix(0.96f, 1f, grow.value)
                        },
                )
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = headerHeight)
                    .offset { IntOffset(0, (66.dp.toPx() * grow.value).roundToInt()) }
                    .offset { IntOffset(0, -(minOf(pageScroll, 14.dp.toPx()) * (1f - grow.value)).roundToInt()) }
                    .nestedScroll(scrollConnection)
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(LocalAppBg.current)
                    .drawWithContent {
                        drawRect(tint)
                        drawContent()
                        val line = 0.5.dp.toPx()
                        val inset = line / 2f
                        val r0 = 30.dp.toPx()
                        val rr = r0 - inset
                        val edge = Path().apply {
                            moveTo(inset, r0)
                            arcTo(Rect(inset, inset, inset + 2f * rr, inset + 2f * rr), 180f, 90f, true)
                            lineTo(size.width - r0, inset)
                            arcTo(
                                Rect(size.width - r0 - rr, inset, size.width - r0 + rr, inset + 2f * rr),
                                270f,
                                90f,
                                true
                            )
                        }
                        drawPath(edge, Hairline, style = Stroke(line))
                    },
            ) {
                key(tab) {
                    TabScaffold(direction = direction, lift = { 66.dp.toPx() * (growTarget - grow.value) }) {
                        when (tab) {
                            HomeTab -> MusicLibraryHome()
                            LibraryTab -> MonochromeMusicLibraryScreen()
                            SettingTab -> XvoxSettingsScreen(onSettingsChanged = onSettingsChanged)
                            SearchTab -> SearchScreen(query = query)
                        }
                    }
                }

                // ---- full-screen pages overlay the tab area —
                // header, navbar & mini player stay visible
                page?.let { p ->
                    val dismiss = { page = null }
                    Box(Modifier.fillMaxSize().background(LocalAppBg.current)) {
                        when (p) {
                            ProtoPage.AllSongs -> AllSongsScreen(
                                label = "ALL SONGS",
                                onClose = dismiss,
                                onOpenArtist = { page = ProtoPage.Artist(it) },
                                tracks = realSimpleTracks(),
                                onPlayTrack = { protoPlay(XvoxLibrary.songs, it); npOpen = true }
                            )
                            is ProtoPage.FolderTracks -> AllSongsScreen(
                                label = p.name,
                                onClose = dismiss,
                                onOpenArtist = { page = ProtoPage.Artist(it) },
                                tracks = realSimpleTracks(XvoxLibrary.songsInFolder(p.name)),
                                onPlayTrack = { protoPlay(XvoxLibrary.songsInFolder(p.name), it); npOpen = true }
                            )
                            is ProtoPage.Artist -> ArtistScreen(
                                artistName = p.name,
                                onClose = dismiss,
                                tracks = realSimpleTracks(XvoxLibrary.songsByArtist(p.name)),
                                onPlayTrack = { protoPlay(XvoxLibrary.songsByArtist(p.name), it); npOpen = true }
                            )
                            is ProtoPage.LibraryList -> AllSongsScreen(
                                label = p.title.uppercase(),
                                onClose = dismiss,
                                onOpenArtist = { page = ProtoPage.Artist(it) },
                                tracks = p.items,
                                onPlayTrack = { idx ->
                                    when (p.kind) {
                                        "artists" -> protoPlay(XvoxLibrary.songsByArtist(p.items[idx].title), 0)
                                        "folders" -> protoPlay(XvoxLibrary.songsInFolder(p.items[idx].title), 0)
                                        else -> protoPlay(
                                            XvoxLibrary.songs.filter { s -> p.items.any { it.song?.id == s.id } },
                                            idx
                                        )
                                    }
                                    npOpen = true
                                }
                            )
                            ProtoPage.Folders -> FoldersScreen(onClose = dismiss)
                            ProtoPage.Equalizer -> XvoxEqualizerScreen(onClose = dismiss)
                            ProtoPage.Dashboard -> VaultDashboardScreen(onClose = dismiss)
                        }
                    }
                    BackHandler { dismiss() }
                }
            }

            NavBar(
                selected = tab,
                pillColor = pillColor,
                onSelect = ::select,
                modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer {
                    val r = max(npReveal, morph.value)
                    translationY = size.height * 1.2f * smooth(r)
                    alpha = (1f - r * 1.65f).coerceIn(0f, 1f)
                },
            )
        }

        PlayerSheet(
            player = player,
            morph = morph,
            accent = accent,
            contrast = contrast,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            statusTop = statusTop,
            navBottom = navBottom,
            onSettle = ::settle,
            onOpenNowPlaying = { npOpen = true },
        )

        val npSlide by animateFloatAsState(
            if (npOpen) 1f else 0f, tween(320, easing = Smooth), label = "npSlide"
        )
        // finger-follow while dragging Now Playing down; releasing far enough closes it into the mini bar
        val npDrag = remember { Animatable(0f) }
        val npProgress = max(npSlide, smooth(morph.value))
        if (npProgress > 0.002f) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    translationY = size.height * (1f - npProgress) + npDrag.value
                }
            ) {
                val dragDown: (Float) -> Unit = { dy -> scope.launch { npDrag.snapTo(dy) } }
                val dragRelease: (Float, Float) -> Unit = { dy, vy ->
                    scope.launch {
                        if (dy > 140f || vy > 1200f) {
                            npOpen = false
                            npDrag.snapTo(0f)
                        } else {
                            npDrag.animateTo(0f, spring(0.85f, 380f))
                        }
                    }
                }
                if (nowPlaying == "Xvox") {
                    XvoxNowPlayingHost()
                    // top strip: drag down to close (the XVOX screen scrolls its own content)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(statusTop + 64.dp)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val vt = VelocityTracker()
                                    var dy = 0f
                                    while (true) {
                                        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) break
                                        vt.addPosition(ch.uptimeMillis, ch.position)
                                        dy = ch.position.y - down.position.y
                                        if (dy > 8.dp.toPx()) { ch.consume(); dragDown(dy) }
                                    }
                                    dragRelease(dy, vt.calculateVelocity().y)
                                }
                            }
                    )
                } else {
                    XvoxNowPlayingOverlay(
                        onClose = { npOpen = false },
                        onDragDown = dragDown,
                        onDragRelease = dragRelease
                    )
                }
            }
        }
        if (npOpen) {
            BackHandler { npOpen = false }
        }

        val profileHidden by remember { derivedStateOf { morph.value > 0.02f || npOpen || npReveal > 0.02f } }
        XvoxProfileMorphScreen(
            initialName = profileName.ifBlank { "Alex Rivera" },
            initialPhotoUri = profilePhotoUri,
            hidden = profileHidden
        )

        // ---- song options bottom sheet + undo bar / alert pill
        androidx.compose.animation.AnimatedVisibility(
            visible = songOptions != null,
            enter = androidx.compose.animation.slideInVertically(animationSpec = tween(300)) { it },
            exit = androidx.compose.animation.slideOutVertically(animationSpec = tween(300)) { it }
        ) {
        songOptions?.let { (title, sub) ->
            SongOptionsSheet(
                title = title,
                sub = sub,
                onClose = { songOptions = null },
                onDelete = {
                    songOptions = null
                    undoVisible = true
                }
            )
            BackHandler { songOptions = null }
        }
        }

        XvoxUndoBar(
            label = "Moved to trash",
            visible = undoVisible,
            onUndo = {
                undoVisible = false
                alertMessage = "Action undone"
                alertVisible = true
            },
            onExpire = { undoVisible = false },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
        )
        XvoxAlertPill(
            message = alertMessage,
            visible = alertVisible,
            onDismiss = { alertVisible = false },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 18.dp)
        )
    }
    }

    if (showExitDialog) {
        val context = LocalContext.current
        val dialogLight = LocalAppLight.current
        val dialogBg = if (dialogLight) Color(0xFFF4F4F4) else Black
        val dialogInk = if (dialogLight) Color(0xFF0A0A0A) else TextPrimary
        val dialogLine = if (dialogLight) Color(0x24000000) else Hairline
        Dialog(onDismissRequest = { showExitDialog = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(dialogBg)
                    .border(0.5.dp, dialogLine, RoundedCornerShape(30.dp))
                    .padding(horizontal = 26.dp, vertical = 28.dp)
            ) {
                Text(
                    "Leave XVOX?",
                    color = dialogInk,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.01 * 21).sp
                )
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(50))
                            .background(dialogInk)
                            .clickable { (context as? Activity)?.finish() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Leave", color = dialogBg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(50))
                            .border(0.5.dp, dialogLine, RoundedCornerShape(50))
                            .clickable { showExitDialog = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Stay", color = dialogInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabScaffold(
    direction: Int,
    lift: Density.() -> Float,
    content: @Composable BoxScope.() -> Unit,
) {
    val enter = remember { Animatable(if (direction == 0) 1f else 0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(TabMs, easing = Smooth)) }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = lift()
                translationX = direction * 22.dp.toPx() * (1f - enter.value)
                alpha = enter.value
            },
        content = content,
    )
}

@Composable
private fun SearchPill(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(46.dp)
            .background(Color.White.copy(alpha = 0.07f), CircleShape)
            .border(1.dp, Hairline, CircleShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Glyph(Icons.Search, TextSecondary, 19.dp)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    "Search tracks, albums, soundscapes...",
                    color = TextMuted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(TextPrimary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            PressButton("Clear search", onClick = { onQuery("") }, size = 24.dp, background = Hairline) {
                Glyph(Icons.Close, TextPrimary, 14.dp)
            }
        }
    }
}

@Composable
private fun NavBar(
    selected: Int,
    pillColor: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val position = remember { Animatable(selected.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    var stretch by remember { mutableFloatStateOf(0f) }
    val relax by animateFloatAsState(if (dragging) stretch else 0f, spring(1f, 700f), label = "stretch")

    var releases by remember { mutableIntStateOf(0) }
    var fling by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(selected, releases) {
        val speed = fling
        fling = 0f
        position.animateTo(selected.toFloat(), spring(0.76f, 340f), speed)
    }

    val scrimExtra = (MiniPlayerHeight - 8.dp).coerceAtLeast(12.dp)
    val scrimEndPx = with(LocalDensity.current) { scrimExtra.toPx() }
    Box(
        modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0x5C000000), Color(0xDB000000), Black),
                    startY = 0f,
                    endY = scrimEndPx,
                ),
            )
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 26.dp + scrimExtra, bottom = 12.dp),
    ) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(54.dp).pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val slot = size.width / Tabs.size.toFloat()
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var moved = false
                    var released = false
                    val start = currentSelected
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed) {
                            released = true
                            change.consume()
                            break
                        }
                        val dx = change.position.x - down.position.x
                        val dy = change.position.y - down.position.y
                        if (!moved && abs(dx) > 7.dp.toPx() && abs(dx) > abs(dy)) {
                            moved = true
                            dragging = true
                        }
                        if (moved) {
                            change.consume()
                            dragPosition = (start + dx / slot).coerceIn(0f, Tabs.lastIndex.toFloat())
                            stretch = minOf(abs(dx) * 0.12f, 10.dp.toPx())
                            val goal = dragPosition
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { position.snapTo(goal) }
                        }
                    }
                    if (moved) {
                        val destination = dragPosition.roundToInt()
                        fling = (tracker.calculateVelocity().x / slot).coerceIn(-10f, 10f)
                        dragging = false
                        stretch = 0f
                        currentOnSelect(destination)
                        releases++
                    } else if (released) {
                        currentOnSelect((down.position.x / slot).toInt().coerceIn(0, Tabs.lastIndex))
                    }
                }
            },
        ) {
            val slotWidth = maxWidth / Tabs.size
            val pillWidth = min(slotWidth - 6.dp, 70.dp)

            Box(
                Modifier
                    .padding(top = 4.dp)
                    .height(46.dp)
                    .layout { measurable, _ ->
                        val width = (pillWidth.toPx() + relax).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(width, 46.dp.roundToPx()))
                        val x = position.value * slotWidth.toPx() + (slotWidth.toPx() - width) / 2f +
                            (position.value - 1.5f) * NavBarIconSpacing.toPx()
                        layout(width, placeable.height) { placeable.placeRelative(x.roundToInt(), 0) }
                    }
                    .background(pillColor, CircleShape),
            )

            Row(
                Modifier
                    .fillMaxSize()
                    .offset { IntOffset(NavBarRowOffsetX.roundToPx(), NavBarRowOffsetY.roundToPx()) }
            ) {
                listOf(Icons.Home, Icons.Library, Icons.Settings, Icons.Search).forEachIndexed { index, vector ->
                    val target = if (dragging) smooth(1f - abs(dragPosition - index) / 0.56f) else 0f
                    val lift by animateFloatAsState(target, spring(0.83f, 210f), label = "lift")
                    val tintColor by animateColorAsState(
                        if (index == selected || lift > 0.35f) TextPrimary else TextSecondary,
                        tween(220), label = "iconTint",
                    )
                    Box(
                        Modifier.weight(1f).fillMaxHeight().semantics {
                            contentDescription = Tabs[index]
                            onClick { currentOnSelect(index); true }
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Glyph(
                            vector, tintColor, if (index == SearchTab) 19.dp else 21.dp,
                            Modifier
                                .offset { IntOffset(((index - 1.5f) * NavBarIconSpacing.toPx()).roundToInt(), 0) }
                                .graphicsLayer {
                                    val eased = smooth(lift)
                                    translationY = -4.5.dp.toPx() * eased
                                    scaleX = 1f + 0.07f * eased
                                    scaleY = 1f + 0.07f * eased
                                },
                        )
                    }
                }
            }

        }
    }
}

@Composable
private fun PlayerSheet(
    player: PlayerState,
    morph: Animatable<Float, *>,
    accent: Color,
    contrast: Color,
    screenWidth: Dp,
    screenHeight: Dp,
    statusTop: Dp,
    navBottom: Dp,
    onSettle: (Float, Float) -> Unit,
    onOpenNowPlaying: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val settle by rememberUpdatedState(onSettle)
    val swipe = remember { Animatable(0f) }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val showFull by remember { derivedStateOf { morph.value > 0.1f } }
    val showMini by remember { derivedStateOf { morph.value < 0.4f } }
    val miniEnabled by remember { derivedStateOf { morph.value < 0.15f } }
    val travel = with(LocalDensity.current) { max(240.dp, screenHeight * 0.52f).toPx() }
    // mini player takes a soft tint of the playing cover's dominant colour
    val miniArt = rememberSongArt(player.liveSong)
    val miniDom = rememberDominant(miniArt)
    val miniTint = animateColorAsState((miniDom ?: Subtle).darkened(0.7f), tween(400), label = "miniTint")

    var seenChange by remember { mutableIntStateOf(player.changes) }
    val slidePx = with(LocalDensity.current) { 24.dp.toPx() }
    LaunchedEffect(player.changes) {
        if (player.changes != seenChange) {
            seenChange = player.changes
            swipe.snapTo(if (player.direction >= 0) slidePx else -slidePx)
            swipe.animateTo(0f, tween(320, easing = Smooth))
        }
    }

    Box(
        Modifier
            .layout { measurable, constraints ->
                val t = 0f // the sheet stays a mini bar; Now Playing itself rises over it
                val fullWidth = screenWidth.toPx()
                val fullHeight = screenHeight.toPx()
                val miniHeight = MiniPlayerHeight.toPx()
                val miniTop = fullHeight - navBottom.toPx() - 84.dp.toPx() - miniHeight
                val side = mix(14.dp.toPx(), 0f, t)
                val placeable = measurable.measure(
                    Constraints.fixed(
                        (fullWidth - side * 2).roundToInt(),
                        mix(miniHeight, fullHeight, t).roundToInt(),
                    ),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(side.roundToInt(), mix(miniTop, 0f, t).roundToInt())
                }
            }
            .onGloballyPositioned { coordinates = it }
            .graphicsLayer {
                shape = RoundedCornerShape(31.dp.toPx())
                clip = true
            }
            .drawWithContent {
                val p = 0f
                val tintBase = miniTint.value
                drawRect(lerp(Subtle, tintBase, 0.42f))
                drawContent()
                val edge = 1f
                if (edge > 0f) {
                    val line = 1.dp.toPx()
                    val radius = 31.dp.toPx() - line / 2
                    drawRoundRect(
                        Hairline.copy(alpha = Hairline.alpha * edge),
                        topLeft = Offset(line / 2, line / 2),
                        size = Size(size.width - line, size.height - line),
                        cornerRadius = CornerRadius(radius.coerceAtLeast(0f)),
                        style = Stroke(line),
                    )
                }
            }
            .pointerInput(travel) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun rootOf(p: Offset) = coordinates?.localToRoot(p) ?: p
                    val start = rootOf(down.position)
                    val initial = morph.value
                    val tracker = VelocityTracker()
                    var axis = 0
                    var base = 0f
                    var delta = Offset.Zero
                    var released = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        val now = rootOf(change.position)
                        delta = now - start
                        tracker.addPosition(change.uptimeMillis, now)
                        if (!change.pressed) {
                            released = true
                            break
                        }
                        val ax = abs(delta.x)
                        val ay = abs(delta.y)
                        if (axis == 0) {
                            if (morph.value > 0.65f) {
                                if (ay > 6.dp.toPx() && ay >= ax) axis = 1
                            } else if (ay > 6.dp.toPx() && ay > ax * 1.1f) {
                                axis = 1
                            } else if (ax > 9.dp.toPx() && ax > ay * 1.2f) {
                                axis = 2
                            }
                            if (axis == 1) base = morph.value + delta.y / travel
                        }
                        if (axis == 1) {
                            change.consume()
                            val goal = (base - delta.y / travel).coerceIn(0f, 1f)
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { morph.snapTo(goal) }
                        } else if (axis == 2 && morph.value < 0.12f) {
                            change.consume()
                            val goal = delta.x.coerceIn(-95.dp.toPx(), 95.dp.toPx())
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { swipe.snapTo(goal) }
                        }
                    }
                    when {
                        axis == 2 -> if (released && abs(delta.x) > 40.dp.toPx()) {
                            player.change(if (delta.x < 0) 1 else -1)
                        } else {
                            scope.launch { swipe.animateTo(0f, tween(320, easing = Smooth)) }
                        }
                        axis == 1 -> {
                            val flickUp = delta.y < -50.dp.toPx()
                            val flickDown = delta.y > 50.dp.toPx()
                            val target = if (initial < 0.5f) {
                                if (morph.value > 0.2f || flickUp) 1f else 0f
                            } else {
                                if (morph.value < 0.8f || flickDown) 0f else 1f
                            }
                            if (target == 1f && initial < 0.5f && onOpenNowPlaying != null) {
                                // finish the rise, then hand over to the real Now Playing without a gap
                                scope.launch {
                                    morph.animateTo(1f, tween(180, easing = Smooth))
                                    onOpenNowPlaying()
                                    morph.snapTo(0f)
                                }
                            } else {
                                settle(target, (-tracker.calculateVelocity().y / travel).coerceIn(-6f, 6f))
                            }
                        }
                        released && morph.value < 0.06f && delta.getDistance() < 8.dp.toPx() -> {
                            if (onOpenNowPlaying != null) onOpenNowPlaying() else settle(1f, 0f)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (showMini) {
            MiniBar(
                player = player,
                accent = accent,
                swipe = { swipe.value },
                enabled = miniEnabled,
                modifier = Modifier.graphicsLayer {
                    val p = morph.value.coerceIn(0f, 1f)
                    val t = smooth(p)
                    alpha = (1f - p * 3.1f).coerceIn(0f, 1f)
                    translationY = -14.dp.toPx() * t
                    scaleX = mix(1f, 0.95f, t)
                    scaleY = mix(1f, 0.95f, t)
                    blur(14.dp.toPx() * (p * 2.6f).coerceIn(0f, 1f))
                },
            )
        }
        // basic morph NowPlaying removed — the settings-chosen
        // Now Playing opens on release instead (see onOpenNowPlaying)
    }
}

@Composable
private fun MiniBar(
    player: PlayerState,
    accent: Color,
    swipe: () -> Float,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().height(MiniPlayerHeight).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
            Row(
                Modifier.fillMaxSize().graphicsLayer {
                    translationX = swipe()
                    alpha = (1f - abs(swipe()) / 140.dp.toPx()).coerceIn(0.45f, 1f)
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                SmallDisc(accent, rememberSongArt(player.liveSong))
                Column(Modifier.weight(1f)) {
                    Text(
                        player.track.title, fontSize = 14.sp, lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        player.track.artist, fontSize = 12.sp, lineHeight = 14.sp, color = TextSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PressButton("Play or Pause", onClick = { player.playing = !player.playing }, enabled = enabled) {
                Glyph(if (player.playing) Icons.Pause else Icons.Play, TextPrimary, 19.dp)
            }
            PressButton("Next Track", onClick = { player.change(1) }, enabled = enabled) {
                Glyph(Icons.Next, TextPrimary, 19.dp)
            }
        }
    }
}

@Composable
private fun SmallDisc(accent: Color, art: androidx.compose.ui.graphics.ImageBitmap? = null) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        0f to Color(0xFF101010), 0.18f to Color(0xFF101010), 0.19f to Color(0xFF2E2E2E),
                        0.48f to Color(0xFF141414), 0.49f to Color(0xFF262626), 1f to Color(0xFF090909),
                        radius = size.minDimension * 0.707f,
                    ),
                )
            }
            .border(1.dp, Hairline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            androidx.compose.foundation.Image(
                bitmap = art,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize().xvoxOriginalColors()
            )
        }
        if (art == null) Box(Modifier.size(9.dp).background(accent, CircleShape).border(2.dp, Black, CircleShape))
    }
}

@Composable
private fun NowPlaying(
    player: PlayerState,
    accent: Color,
    contrast: Color,
    artworkSize: Dp,
    artworkProgress: () -> Float,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(38.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp, 4.dp).background(Color(0x3DFFFFFF), CircleShape))
            }
            PressButton("Collapse Now Playing", onClick = onCollapse, background = Subtle, border = Hairline) {
                Glyph(Icons.ChevronDown, TextPrimary, 19.dp)
            }
        }

        Box(
            Modifier.fillMaxWidth().graphicsLayer {
                val p = artworkProgress().coerceIn(0f, 1f)
                val t = smooth(p)
                translationY = 16.dp.toPx() * (1f - t)
                scaleX = mix(0.88f, 1f, t)
                scaleY = mix(0.88f, 1f, t)
                alpha = ((p - 0.14f) / 0.65f).coerceIn(0f, 1f)
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(artworkSize)
                    .drawBehind {
                        drawCircle(
                            Brush.radialGradient(
                                0f to Color(0xFF151515), 0.16f to Color(0xFF151515), 0.17f to Color(0xFF303030),
                                0.45f to Color(0xFF121212), 0.46f to Color(0xFF242424), 0.78f to Color(0xFF0C0C0C),
                                0.79f to Color(0xFF1F1F1F), 1f to Color(0xFF070707),
                                radius = size.minDimension * 0.707f,
                            ),
                        )
                    }
                    .clip(CircleShape)
                    .border(1.dp, Hairline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val bigArt = rememberSongArt(player.liveSong)
                if (bigArt != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bigArt,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().xvoxOriginalColors()
                    )
                }
                Box(
                    Modifier.size(58.dp).background(Color.Transparent).border(1.dp, Hairline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(14.dp).background(accent, CircleShape))
                }
            }
        }

        Column {
            Text(player.track.title, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
            Text(player.track.artist, fontSize = 14.sp, color = TextSecondary, modifier = Modifier.padding(top = 4.dp))

            SeekBar(player.progress, accent, { player.progress = it }, Modifier.padding(top = 20.dp))
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf((player.track.seconds * player.progress).toInt(), player.track.seconds).forEach {
                    Text(
                        "%d:%02d".format(it / 60, it % 60),
                        fontSize = 11.sp, color = TextMuted,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ToggleButton("Shuffle", Icons.Shuffle, player.shuffle, accent) { player.shuffle = !player.shuffle }
                PressButton("Previous Track", onClick = { player.change(-1) }) {
                    Glyph(Icons.Previous, TextPrimary, 20.dp)
                }
                PressButton(
                    "Play or Pause", onClick = { player.playing = !player.playing },
                    size = 62.dp, background = accent,
                ) {
                    Glyph(if (player.playing) Icons.Pause else Icons.Play, contrast, 19.dp)
                }
                PressButton("Next Track", onClick = { player.change(1) }) { Glyph(Icons.Next, TextPrimary, 19.dp) }
                ToggleButton("Repeat", Icons.Repeat, player.repeat, accent) { player.repeat = !player.repeat }
            }
        }
    }
}

@Composable
private fun ToggleButton(label: String, vector: ImageVector, on: Boolean, accent: Color, onClick: () -> Unit) {
    PressButton(label, onClick = onClick, background = if (on) Hairline else Color.Transparent) {
        Glyph(vector, if (on) accent else TextPrimary, 18.dp)
    }
}

@Composable
private fun SeekBar(value: Float, accent: Color, onValue: (Float) -> Unit, modifier: Modifier = Modifier) {
    val update by rememberUpdatedState(onValue)
    Box(
        modifier
            .fillMaxWidth()
            .height(24.dp)
            .semantics { contentDescription = "Track progress" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    update((down.position.x / size.width).coerceIn(0f, 1f))
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        update((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                }
            }
            .drawBehind {
                val y = size.height / 2
                val line = 4.dp.toPx()
                val thumb = 7.dp.toPx()
                drawLine(Color(0x2EFFFFFF), Offset(0f, y), Offset(size.width, y), line, StrokeCap.Round)
                drawCircle(accent, thumb, Offset(thumb + (size.width - 2 * thumb) * value, y))
            },
    )
}
