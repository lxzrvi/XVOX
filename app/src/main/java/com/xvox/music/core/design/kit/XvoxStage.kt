package com.xvox.music.core.design.kit

import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.sources.prismalGlassLayer
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import com.xvox.music.core.ui.effects.XvoxGlassLevel
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import androidx.compose.ui.zIndex
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.SizeTransform
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xvox.music.R
import com.xvox.music.core.design.kit.icons.XvoxSfIcons
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.blur.xvoxGlassRim
import dev.chrisbanes.haze.hazeSource
import com.xvox.music.core.ui.chrome.xvoxHeaderWash
import com.xvox.music.core.ui.effects.xvoxSongPress
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.core.ui.navigation.LocalXvoxBottomInset
import com.xvox.music.core.ui.navigation.LocalXvoxTopInset
import com.xvox.music.data.preferences.UserPreferencesRepository
import com.xvox.music.features.home.HomeScreen
import com.xvox.music.features.home.HomeViewModel
import com.xvox.music.features.home.XvoxSongArtwork
import com.xvox.music.features.playlist.XvoxHomeLibraryMode
import com.xvox.music.player.nowplaying.xvoxArtworkPaletteKey
import com.xvox.music.player.playback.MainPlayerViewModel
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlassSurfaceStyle
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.icons.GlasmioIconProvider
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioNavigationScrollState
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val SearchKey = 9
private const val HomeIndex = 0
private const val LibraryIndex = 1
private const val ArtistsIndex = 2
private const val SettingsIndex = 3

/** Expanded navigation bar width: centred and narrower than the screen. */
private val StageBarMaxWidth = 368.dp

/** Glasmio's navigation surface height; the compact circles and the mini player match it. */
private val StageControlHeight = 62.dp
private val StageSideMargin = 16.dp
private val StageControlGap = 8.dp

/** Library filters, in the order they appear on the Library page. */
private val LibraryModes = listOf(
    XvoxHomeLibraryMode.RECENT to "Recent",
    XvoxHomeLibraryMode.ARTISTS to "Artists",
    XvoxHomeLibraryMode.PLAYLISTS to "Playlists",
    XvoxHomeLibraryMode.LIKED to "Liked",
    XvoxHomeLibraryMode.ALBUMS to "Albums"
)

@Composable
fun XvoxStageScaffold(modifier: Modifier = Modifier) {
    val colors = XvoxTheme.colors
    val glass = LocalGlassColors.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = remember { UserPreferencesRepository(context.applicationContext) }
    val homeVm: HomeViewModel = viewModel()
    val playerVm: MainPlayerViewModel = viewModel()

    // The bar's selection moves at once so its pill animates; the (much heavier) page switch
    // follows once that release animation has had time to finish, so the pill never competes with
    // composing a whole screen on the same frames.
    var selectedIndex by remember { mutableIntStateOf(HomeIndex) }
    var pageIndex by remember { mutableIntStateOf(HomeIndex) }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex != pageIndex) pageIndex = selectedIndex
    }
    var libraryMode by rememberSaveable { mutableStateOf(XvoxHomeLibraryMode.RECENT) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    // The page under Search blurs live and clears again when it closes.
    val searchBlur by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (searchActive) 1f else 0f,
        animationSpec = tween(240),
        label = "searchPageBlur"
    )
    var query by remember { mutableStateOf(TextFieldValue()) }
    // Artist / playlist / album detail pages open inside Home's list; this exits them.
    var detailMode by remember { mutableStateOf<XvoxHomeLibraryMode?>(null) }
    var detailExitKey by remember { mutableLongStateOf(0L) }

    // The list that is on screen drives the navigation bar: Home and Library report theirs, and
    // Settings owns its own.
    val settingsList = rememberLazyListState()
    val fallbackList = rememberLazyListState()
    var activeList by remember { mutableStateOf<LazyListState?>(null) }
    val navigationScroll = rememberGlasmioNavigationScrollState(
        listState = if (pageIndex == SettingsIndex) settingsList else activeList ?: fallbackList,
        enabled = !searchActive
    )
    // The stage owns no background: it samples the application's real backdrop layer, which the
    // root registered from the solid theme fill.
    val engineBackdrop = LocalXvoxGlassBackdrop.current
    val ownBackdrop = rememberLayerBackdrop()
    val backdrop = engineBackdrop ?: ownBackdrop
    // Floating glass (bar, search, profile, mini player) samples the app backdrop AND the page
    // content that scrolls beneath it, not just the wallpaper.
    val pageBackdrop = rememberLayerBackdrop()
    // Prismal refracts the real page, so the Stage owns one glass layer for the bar, the search,
    // the profile button and the mini player. Published immediately: it is created before the
    // chrome composes, so those surfaces can bind to it on their very first frame.
    val prismalBackdrop = com.styropyr0.prismal.sources.rememberPrismalGlassLayer()
    com.xvox.music.core.ui.glass.XvoxPrismalHolder.layer = prismalBackdrop
    // Safe mode: no full-screen capture layer for the page, so floating glass samples only the app
    // backdrop. That keeps one whole layer out of the render tree.
    val capturePage = !com.xvox.music.core.XvoxGraphicsGuard.safe.value
    val floatingBackdrop = if (capturePage) rememberCombinedBackdrop(backdrop, pageBackdrop) else backdrop
    // Preferences are read here, once, so Settings opens with every control already in place.
    val settings = rememberXvoxStageSettings(prefs)
    // The blur level chosen in Settings is shared with the mini player and the long-press plates.
    val glassLevel by prefs.glassMaterial.collectAsState(initial = "clear")
    SideEffect { XvoxGlassLevel.key = glassLevel }
    // The bar style chosen in Settings: XVOX text pill, iOS Prismal droplet, or Material.
    // One UI style drives the tokens, the bar, the mini player and Now Playing. "Custom" lets each
    // of the three pick its own language.
    val designKey by prefs.designLanguage.collectAsState(initial = "xvox")
    val customNavKey by prefs.customNavStyle.collectAsState(initial = "ios")
    val customMiniKey by prefs.customMiniStyle.collectAsState(initial = "ios")
    val customLook = designKey == "custom"
    val navStyleKey = if (customLook) customNavKey else designKey
    val miniStyleKey = if (customLook) customMiniKey else designKey
    // Now Playing has no separate picker: it follows the same UI style as the chrome.
    val playingStyleKey = designKey
    // One scroll state drives the whole bottom chrome: bar, mini player and their hide/stack rules.
    val bottomScroll = remember { com.lxzrvi.xvox.ui.BottomBarScroll() }
    // Material UI style gets the M3 Expressive home (floating "Your Mix" shapes); the other
    // styles keep the existing home. "custom" follows whatever the nav bar was set to.
    val materialHome = navStyleKey == "material"
    // iOS UI style gets its own home (cover cards, Recent Played, inset song rows).
    val iosHome = navStyleKey == "ios"
    // The Material home's shuffle button drives the real player shuffle, so nothing moves there.
    val shuffleOn by remember(playerVm) {
        playerVm.state.map { it.isShuffleEnabled }.distinctUntilChanged()
    }.collectAsState(initial = false)
    val chromeStyle = com.lxzrvi.xvox.ui.NavStyle.of(navStyleKey)
    val miniStyle = com.lxzrvi.xvox.ui.NavStyle.of(miniStyleKey)
    val playerProgress by remember(playerVm) {
        playerVm.state.map { it.position to it.duration }.distinctUntilChanged()
    }.collectAsState(initial = 0L to 0L)
    val pageHaze = remember { dev.chrisbanes.haze.HazeState() }
    androidx.compose.runtime.DisposableEffect(capturePage, pageHaze) {
        com.xvox.music.core.ui.effects.XvoxPageBackdrop.haze = if (capturePage) pageHaze else null
        onDispose { com.xvox.music.core.ui.effects.XvoxPageBackdrop.haze = null }
    }
    androidx.compose.runtime.DisposableEffect(iosHome, pageIndex) {
        com.xvox.music.core.ui.effects.XvoxPageBackdrop.cardOnly = iosHome && pageIndex != HomeIndex
        onDispose { com.xvox.music.core.ui.effects.XvoxPageBackdrop.cardOnly = false }
    }
    var exitDialog by remember { mutableStateOf(false) }
    // Home tab tapped again: the iOS home drops whatever page it had opened and shows the feed.
    var homeReset by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // Back on Home asks before closing the app. Composed before the pages, so any page or detail
    // that handles Back itself (they are composed later) wins over it.
    BackHandler(enabled = pageIndex == HomeIndex && !searchActive) { exitDialog = true }
    if (exitDialog) {
        AlertDialog(
            onDismissRequest = { exitDialog = false },
            title = { Text("Close XVOX?") },
            text = { Text("The app will close. Playback stops unless it is running in the background.") },
            confirmButton = {
                TextButton(onClick = {
                    exitDialog = false
                    (context as? android.app.Activity)?.finish()
                }) { Text("Close") }
            },
            dismissButton = { TextButton(onClick = { exitDialog = false }) { Text("Stay") } }
        )
    }
    // Library and Artists are their own prototype pages: full screens that carry their own
    // headers, detail pages and sheets. While one is up the shell retires its own header and
    // floating profile button, because those pages own the top-right corner.
    val prototypePageUp = detailMode == null &&
        (pageIndex == LibraryIndex || pageIndex == ArtistsIndex)
    val onExpand = remember(navigationScroll) { { navigationScroll.expand() } }
    // Chrome retires while search is open; no Glasmio morph — the field lives on StageSearchPage.
    val chromeAlpha by animateFloatAsState(
        targetValue = if (searchActive) 0f else 1f,
        animationSpec = tween(280),
        label = "stageChromeAlpha"
    )

    // Only the two fields the stage needs are collected, so playback ticks never recompose it.
    val currentId by remember(playerVm) {
        playerVm.state.map { it.currentSongId }.distinctUntilChanged()
    }.collectAsState(initial = null)
    val isPlaying by remember(playerVm) {
        playerVm.state.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsState(initial = false)
    val homeSongs by remember(homeVm) { homeVm.state.map { it.songs }.distinctUntilChanged() }.collectAsState(initial = emptyList())
    val homeRecent by remember(homeVm) {
        homeVm.state.map { it.recentlyPlayed }.distinctUntilChanged()
    }.collectAsState(initial = emptyList())
    // The prototype Library / Artists pages read the same catalogue the rest of the app shows.
    val homePlaylists by remember(homeVm) {
        homeVm.state.map { it.playlists }.distinctUntilChanged()
    }.collectAsState(initial = emptyList())
    val homeLikedSongIds by remember(homeVm) {
        homeVm.state.map { it.likedSongIds }.distinctUntilChanged()
    }.collectAsState(initial = emptySet())
    val homeLikedPlaylistIds by homeVm.likedPlaylistIds.collectAsState()
    val homeLikedArtists by homeVm.likedArtists.collectAsState()
    // Artist entries for the Artists pages: the same grouping, renames and hidden artists that
    // Home uses, so both surfaces can never disagree about who exists.
    val homeArtists by remember(homeVm) {
        homeVm.state.map { st ->
            val renamed = st.songs.map { song ->
                val name = st.artistRenames[song.artist]
                if (name != null) song.copy(artist = name) else song
            }
            renamed.filterNot { it.artist in st.hiddenArtists }
                .groupBy { it.artist.ifBlank { "Unknown Artist" } }
                .map { (name, list) ->
                    com.xvox.music.features.artist.XvoxArtist(
                        name = name,
                        songs = list,
                        coverSong = list.firstOrNull { it.artworkUri != null } ?: list.firstOrNull(),
                        customImageUri = st.customArtistImages[name]
                    )
                }
                .sortedBy { it.name.lowercase() }
        }.distinctUntilChanged()
    }.collectAsState(initial = emptyList())
    val currentSong: Song? = remember(currentId) {
        currentId?.let { id ->
            playerVm.state.value.queue.firstOrNull { it.id == id }
                ?: homeVm.state.value.songs.firstOrNull { it.id == id }
        }
    }

    LaunchedEffect(pageIndex, libraryMode) {
        when (pageIndex) {
            HomeIndex -> homeVm.setLibraryMode(XvoxHomeLibraryMode.ALL_SONGS)
            LibraryIndex -> homeVm.setLibraryMode(libraryMode)
            ArtistsIndex -> homeVm.setLibraryMode(XvoxHomeLibraryMode.ARTISTS)
        }
    }

    val navEntries = remember {
        listOf(
            StageNavEntry(HomeIndex, "Home", SfSymbol.HouseFilled),
            StageNavEntry(LibraryIndex, "Library", SfSymbol.MusicNoteSquareStackFilled),
            StageNavEntry(ArtistsIndex, "Artists", SfSymbol.Microphone),
            StageNavEntry(SettingsIndex, "Settings", SfSymbol.Gearshape)
        )
    }

    // The bottom chrome's own items, in the same order as the stage tabs.
    val chromeItems = remember(navEntries) {
        navEntries.map { entry ->
            com.lxzrvi.xvox.ui.NavItem(entry.label) { tint, _ ->
                SfIcon(entry.symbol, entry.label, tint = tint, size = 24.dp)
            }
        }
    }
    val chromeAccent = colors.primaryAccent
    val chromeOnAccent = if (chromeAccent.luminance() > .55f) Color.Black else Color.White
    // Only the song's own length is read here, so playback ticks never recompose the stage.
    val chromeMini = currentSong?.let { song ->
        val seconds = song.duration / 1000
        com.lxzrvi.xvox.ui.XvoxMini(
            title = song.title,
            artist = song.artist,
            isPlaying = isPlaying,
            timeText = "%d:%02d".format(seconds / 60, seconds % 60),
            progress = {
                val (position, duration) = playerProgress
                if (duration <= 0L) 0f else (position.toFloat() / duration).coerceIn(0f, 1f)
            },
            onToggle = { playerVm.togglePlay() },
            onNext = { playerVm.playNext() },
            onPrevious = { playerVm.playPrevious() },
            onClick = { playerVm.openNowPlaying() },
            onDismiss = { playerVm.closeNowPlaying() },
            cover = { m -> XvoxSongArtwork(song, m) }
        )
    }

    // The bar wears the playing song's own colour and must switch on the same frame as the
    // song does - so it is read here, from the artwork, instead of waiting for Now Playing
    // to repaint its canvas behind it.
    val tintLoader = remember(context) {
        com.xvox.music.player.nowplaying.XvoxArtworkPaletteLoader(context)
    }
    LaunchedEffect(currentSong?.xvoxArtworkPaletteKey()) {
        val song = currentSong ?: return@LaunchedEffect
        // The loader returns exactly the dominant colour Now Playing paints its canvas with,
        // so both surfaces resolve the same value without one waiting for the other.
        com.lxzrvi.xvox.ui.XvoxPlayerTint.color =
            tintLoader.load(song.artworkUri, song.xvoxArtworkPaletteKey())
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInset = statusTop + if (pageIndex == LibraryIndex || pageIndex == ArtistsIndex) 60.dp else 62.dp
    val bottomInset = navBottom + 176.dp

    XvoxGlassEnvironment(backdrop = backdrop) {
        GlasmioIconProvider(resolver = XvoxSfIcons.Resolver) {
            Box(modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize()
                        .nestedScroll(navigationScroll.nestedScrollConnection)
                        .nestedScroll(bottomScroll.connection)
                ) {
                        // The page is its own recorded layer: every floating glass element samples
                        // it together with the wallpaper. The bar below is a sibling, never inside.
                        Box(
                            Modifier
                                .fillMaxSize()
                                // The page itself blurs as the sheet is pulled up, and clears
                                // again as it goes back down - the blur follows the finger.
                                .graphicsLayer {
                                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                                        val p = com.lxzrvi.xvox.ui.XvoxSheetLink.progress
                                        // Two reasons to blur: the sheet being pulled up, and Search
                                        // being open over this page. They add, never fight.
                                        val b = (if (p > .002f && p < .998f) 9f * p else 0f) + 13f * searchBlur
                                        renderEffect = if (b > .25f) {
                                            androidx.compose.ui.graphics.BlurEffect(
                                                b, b, androidx.compose.ui.graphics.TileMode.Clamp
                                            )
                                        } else null
                                    }
                                }
                                .then(if (capturePage) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                                .then(if (capturePage) Modifier.hazeSource(pageHaze) else Modifier)
                                .then(
                                    Modifier.prismalGlassLayer(prismalBackdrop)
                                )
                        ) {
                            if (pageIndex == HomeIndex && detailMode == null && (iosHome || materialHome)) {
                                // Attached to Home: it rides up with the list and is never dimmed.
                                Box(
                                    Modifier.fillMaxSize().xvoxHeaderWash(
                                        accent = colors.primaryAccent,
                                        isLight = colors.isLight,
                                        scroll = {
                                            val l = activeList
                                            if (l == null) 0
                                            else if (l.firstVisibleItemIndex == 0) l.firstVisibleItemScrollOffset
                                            else Int.MAX_VALUE / 2
                                        }
                                    )
                                )
                            }
                            if (pageIndex != SettingsIndex && !(pageIndex == HomeIndex && detailMode == null && !iosHome && !materialHome)) {
                                StageAmbientGlow(
                                    accent = colors.primaryAccent,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            // Home / Library stay composed for the whole session. Switching tabs
                            // used to rebuild the entire (heavy) HomeScreen, which stalled the
                            // frame that was animating the navigation pill and left it frozen.
                            val prototypeIos = navStyleKey == "ios"
                            CompositionLocalProvider(
                                LocalXvoxTopInset provides topInset,
                                LocalXvoxBottomInset provides bottomInset
                            ) {
                                Box(Modifier.fillMaxSize()) {
                                    HomeScreen(
                                        currentSongId = currentId,
                                        isPlaying = isPlaying,
                                        detailExitKey = detailExitKey,
                                        onActiveDetailModeChange = { detailMode = it },
                                        onQueueReady = { songs ->
                                            if (songs.isNotEmpty()) playerVm.setQueue(songs)
                                        },
                                        onPlay = { song -> playerVm.play(song) },
                                        playerViewModel = playerVm,
                                        viewModel = homeVm,
                                        onActiveListState = {
                                            // The prototype Library / Artists pages report their own
                                            // list while they hold those tabs; Home must not steal the
                                            // navigation bar back from them.
                                            if (pageIndex != LibraryIndex && pageIndex != ArtistsIndex) {
                                                activeList = it
                                            }
                                        }
                                    )
                                    if ((pageIndex == LibraryIndex || (pageIndex == ArtistsIndex && detailMode != null)) &&
                                        !prototypePageUp
                                    ) {
                                        LibraryHeader(
                                            mode = libraryMode,
                                            detailOpen = detailMode != null,
                                            onMode = { mode ->
                                                libraryMode = mode
                                                homeVm.setLibraryMode(mode)
                                            },
                                            onBack = { detailExitKey += 1 }
                                        )
                                    }
                                }
                            }
                            // Material home rides above HomeScreen: it is fully opaque when the
                            // Home tab is up, and parked off-screen (so it takes no touches) while
                            // Library / Artists are open underneath. Kept composed so the rolled
                            // mix and its shapes survive a tab switch.
                            if (materialHome) {
                                val songOptions = com.xvox.music.features.home.rememberMaterialSongOptions(playerVm, homeVm)
                                val homeShown = pageIndex == HomeIndex && detailMode == null
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            alpha = if (homeShown) 1f else 0f
                                            translationY = if (homeShown) 0f else size.height
                                        }
                                ) {
                                    com.xvox.music.features.home.XvoxMaterialHome(
                                        songs = homeSongs,
                                        currentSongId = currentId,
                                        isPlaying = isPlaying,
                                        isShuffleEnabled = shuffleOn,
                                        onShuffleChange = { on ->
                                            if (on != shuffleOn) {
                                                playerVm.toggleShuffle()
                                                // Turning shuffle on starts the mix instead of
                                                // only reordering a queue that may be paused.
                                                if (on && !playerVm.state.value.isPlaying &&
                                                    playerVm.state.value.currentSongId != null
                                                ) {
                                                    playerVm.togglePlay()
                                                }
                                            }
                                        },
                                        onPlay = { mix, song ->
                                            if (mix.isNotEmpty()) playerVm.setQueue(mix)
                                            playerVm.play(song)
                                        },
                                        onTogglePlay = { playerVm.togglePlay() },
                                        onActiveListState = { activeList = it },
                                        onSongOptions = { song, showInAll ->
                                            songOptions(song, null, listOfNotNull(showInAll?.let { "Show in All Songs" to it }))
                                        },
                                        active = homeShown
                                    )
                                }
                            }
                            // iOS home rides above HomeScreen the same way: opaque while Home is
                            // up, parked off-screen for Library / Artists.
                            if (iosHome) {
                                val songOptions = com.xvox.music.features.home.rememberIosSongOptions(playerVm, homeVm)
                                val homeShown = pageIndex == HomeIndex && detailMode == null
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            alpha = if (homeShown) 1f else 0f
                                            translationY = if (homeShown) 0f else size.height
                                        }
                                ) {
                                    com.xvox.music.features.home.XvoxIosHome(
                                        songs = homeSongs,
                                        recent = homeRecent,
                                        currentSongId = currentId,
                                        isPlaying = isPlaying,
                                        onPlay = { list, song ->
                                            if (list.isNotEmpty()) playerVm.setQueue(list)
                                            playerVm.play(song)
                                        },
                                        onTogglePlay = { playerVm.togglePlay() },
                                        onSongOptions = { song -> songOptions(song) },
                                        active = homeShown,
                                        resetKey = homeReset
                                    )
                                }
                            }
                            // Library / Artists / Settings go back to Home. Pages inside them (details,
                            // Settings sub-pages) are composed later and take Back first.
                            BackHandler(enabled = pageIndex != HomeIndex && detailMode == null && !searchActive) {
                                selectedIndex = HomeIndex
                                pageIndex = HomeIndex
                            }

                            // ── Library / Artists prototype pages ───────────────────────────
                            // Composed after the shell's Back handler on purpose: a playlist page or an
                            // artist page inside these screens takes Back before the tab returns Home.
                            if (prototypePageUp) {
                                val libraryData = com.xvox.music.features.library.XvoxLibraryData(
                                    songs = homeSongs,
                                    recent = homeRecent,
                                    playlists = homePlaylists,
                                    likedSongIds = homeLikedSongIds,
                                    likedPlaylistIds = homeLikedPlaylistIds,
                                    likedArtistNames = homeLikedArtists,
                                    currentSongId = currentId,
                                    isPlaying = isPlaying
                                )
                                val playMix: (List<Song>, Song) -> Unit = { mix, song ->
                                    if (mix.isNotEmpty()) playerVm.setQueue(mix)
                                    playerVm.play(song)
                                }
                                val addQueue: (List<Song>) -> Unit = { mix ->
                                    if (mix.isNotEmpty()) playerVm.addToQueue(mix)
                                }
                                val iosOptions = if (prototypeIos) {
                                    com.xvox.music.features.home.rememberIosSongOptions(playerVm, homeVm)
                                } else null
                                val materialOptions = if (!prototypeIos) {
                                    com.xvox.music.features.home.rememberMaterialSongOptions(playerVm, homeVm)
                                } else null
                                val songOptions: (Song) -> Unit = { song ->
                                    if (prototypeIos) {
                                        iosOptions?.invoke(song)
                                    } else {
                                        materialOptions?.invoke(song, null, emptyList())
                                    }
                                }
                                val stageScope = androidx.compose.runtime.rememberCoroutineScope()

                                // The pages pad for the floating bar and mini player they sit under.
                                CompositionLocalProvider(LocalXvoxBottomInset provides bottomInset) {
                                Box(Modifier.fillMaxSize().background(colors.background)) {
                                    if (pageIndex == LibraryIndex) {
                                        if (prototypeIos) {
                                            com.xvox.music.features.library.XvoxIosLibrary(
                                                data = libraryData,
                                                isLight = colors.isLight,
                                                onToggleTheme = {
                                                    stageScope.launch {
                                                        prefs.setTheme(if (colors.isLight) "Dark" else "Light")
                                                    }
                                                },
                                                onPlay = playMix,
                                                onTogglePlay = { playerVm.togglePlay() },
                                                onSongOptions = songOptions,
                                                onToggleLike = { homeVm.toggleLiked(it) },
                                                onToggleLikedPlaylist = { homeVm.toggleLikedPlaylist(it) },
                                                onOpenArtists = { selectedIndex = ArtistsIndex },
                                                onActiveListState = { activeList = it }
                                            )
                                        } else {
                                            com.xvox.music.features.library.XvoxMaterialLibrary(
                                                data = libraryData,
                                                isLight = colors.isLight,
                                                accent = colors.primaryAccent,
                                                onPlay = playMix,
                                                onTogglePlay = { playerVm.togglePlay() },
                                                onSongOptions = songOptions,
                                                onToggleLike = { homeVm.toggleLiked(it) },
                                                onToggleLikedPlaylist = { homeVm.toggleLikedPlaylist(it) },
                                                onCreatePlaylist = { name, ids ->
                                                    homeVm.createPlaylist(name, ids) {}
                                                },
                                                onAddToPlaylist = { playlistId, song ->
                                                    homeVm.addToPlaylist(playlistId, song) {}
                                                },
                                                onActiveListState = { activeList = it }
                                            )
                                        }
                                    } else {
                                        if (prototypeIos) {
                                            com.xvox.music.features.artist.XvoxIosArtists(
                                                artists = homeArtists,
                                                data = libraryData,
                                                isLight = colors.isLight,
                                                onPlay = playMix,
                                                onTogglePlay = { playerVm.togglePlay() },
                                                onSongOptions = songOptions,
                                                onToggleLikedArtist = { homeVm.toggleLikedArtist(it) },
                                                onQueue = addQueue,
                                                onActiveListState = { activeList = it }
                                            )
                                        } else {
                                            com.xvox.music.features.artist.XvoxMaterialArtists(
                                                artists = homeArtists,
                                                data = libraryData,
                                                isLight = colors.isLight,
                                                onPlay = playMix,
                                                onTogglePlay = { playerVm.togglePlay() },
                                                onSongOptions = songOptions,
                                                onToggleLikedArtist = { homeVm.toggleLikedArtist(it) },
                                                onQueue = addQueue,
                                                onActiveListState = { activeList = it }
                                            )
                                        }
                                    }
                                }
                                }
                            }
                            // Settings is built when it is opened, never during launch. The old pre-warm
                            // frame composed the whole tree 1.2s after start and that frame is what took
                            // the renderer down, so the cost now lands on the first open instead.
                            val settingsShown = pageIndex == SettingsIndex
                            val settingsAlpha by animateFloatAsState(
                                if (settingsShown) 1f else 0f, tween(if (settingsShown) 220 else 180), label = "settingsAlpha"
                            )
                            if (settingsShown) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            alpha = settingsAlpha
                                            // Off-screen when hidden: hit-testing follows the layer, so it
                                            // can never swallow touches meant for Home.
                                            translationY = if (settingsAlpha <= 0.001f && !settingsShown) size.height else 0f
                                        }
                                        .background(colors.background)
                                        .pointerInput(Unit) { }
                                ) {
                                    val settingsHaze = remember { dev.chrisbanes.haze.HazeState() }
                                    Box(Modifier.fillMaxSize().hazeSource(settingsHaze)) {
                                    XvoxStageSettingsPage(
                                        prefs = prefs,
                                        values = settings,
                                        backdrop = backdrop,
                                        onBack = {
                                            selectedIndex = HomeIndex
                                            pageIndex = HomeIndex
                                        },
                                        listState = settingsList,
                                        chromeBackdrop = backdrop,
                                        songs = homeSongs,
                                        playlistCount = homePlaylists.size
                                    )
                                    }
                                    // The hub paints its own sticky header, so no band is drawn over it.
                                }
                            }
                        }

                        // Search is its own page, over Home / Library.
                        if (searchActive) {
                            BackHandler {
                                searchActive = false
                                query = TextFieldValue()
                            }
                            StageSearchPage(
                                modifier = Modifier,
                                query = query,
                                onQueryChange = { query = it },
                                onDismiss = {
                                    searchActive = false
                                    query = TextFieldValue()
                                },
                                songs = homeSongs,
                                playlists = homePlaylists,
                                currentSongId = currentId,
                                topPadding = statusTop + 16.dp,
                                bottomPadding = navBottom + 24.dp,
                                onPlay = { song, list ->
                                    playerVm.setQueue(list)
                                    playerVm.play(song)
                                }
                            )
                        }

                    }

                        // The bar and the mini player retire while search is open. One chrome
                        // owns both: the styles, the sliding pill and the scroll hide rules.
                        if (chromeAlpha > .001f) {
                            com.lxzrvi.xvox.ui.XvoxBottomChrome(
                                style = chromeStyle,
                                miniStyle = miniStyle,
                                dark = !colors.isLight,
                                items = chromeItems,
                                selected = selectedIndex,
                                onSelect = { index ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (index == selectedIndex && index == HomeIndex) homeReset++
                                    selectedIndex = index
                                    bottomScroll.show()
                                },
                                scroll = bottomScroll,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .graphicsLayer {
                                        // ModulateAlpha fades each draw call instead of rendering
                                        // into an offscreen layer, which would crop the shadows.
                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                        alpha = chromeAlpha
                                    },
                                iosAccent = glass.accent,
                                materialAccent = chromeAccent,
                                sheetColor = com.lxzrvi.xvox.ui.XvoxPlayerTint.color,
                                blurState = pageHaze,
                                onSearch = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    searchActive = true
                                },
                                searchIcon = { tint ->
                                    SfIcon(SfSymbol.Search, "Search", tint = tint, size = 24.dp)
                                },
                                mini = chromeMini
                            )
                        }

                // Profile button: its centre lines up with the XVOX wordmark on the left. The
                // prototype Library / Artists pages draw their own top-right controls instead.
                XvoxProfileMenu(
                    prefs = prefs,
                    backdrop = floatingBackdrop,
                    onOpenSettings = { selectedIndex = SettingsIndex },
                    onSearch = { searchActive = true },
                    flatAnchor = if (materialHome && (pageIndex == HomeIndex || prototypePageUp) && detailMode == null) {
                        { open -> com.xvox.music.features.home.XvoxMaterialProfileAnchor(open) }
                    } else null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 11.dp, end = 16.dp)
                        // Fade with the rest of the chrome while search is open.
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            alpha = chromeAlpha
                        }
                )
                androidx.compose.runtime.CompositionLocalProvider(
                    com.xvox.music.core.design.theme.LocalXvoxDesign provides remember(playingStyleKey) {
                        com.xvox.music.core.design.theme.xvoxDesignTokens(
                            com.xvox.music.core.design.theme.XvoxDesignLanguage.from(playingStyleKey)
                        )
                    }
                ) {
                    StageNowPlayingHost(playerVm = playerVm, homeVm = homeVm, modifier = Modifier.zIndex(20f))
                }
            }
        }
    }
}

/**
 * A very slow, soft accent glow that drifts out of the top-left corner of Home and Library. It is
 * part of the recorded page layer, so the bar, search and mini player blend with it too.
 */
@Composable
private fun StageAmbientGlow(accent: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "stageGlow")
    val a = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glowA"
    )
    val b = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(37_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glowB"
    )
    Box(
        modifier.drawBehind {
            val w = size.width
            val h = size.height
            val pa = a.value
            val pb = b.value
            drawRect(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = .20f), accent.copy(alpha = .07f), Color.Transparent),
                    center = Offset(w * (.50f + .20f * (pa - .5f)), h * (-.04f + .10f * pb)),
                    radius = w * (.95f + .15f * pb)
                )
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = .10f), Color.Transparent),
                    center = Offset(w * (.50f - .22f * (pb - .5f)), h * (.10f + .08f * pa)),
                    radius = w * .70f
                )
            )
            // Under the floating bar: something for the glass to refract at rest.
            drawRect(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = .22f), accent.copy(alpha = .06f), Color.Transparent),
                    center = Offset(w * (.50f + .25f * (pb - .5f)), h * 1.02f),
                    radius = w * .85f
                )
            )
        }
    )
}

/** Library filter chips (or a back button while an artist / playlist / album is open). */
@Composable
private fun BoxScope.LibraryHeader(
    mode: XvoxHomeLibraryMode,
    detailOpen: Boolean,
    onMode: (XvoxHomeLibraryMode) -> Unit,
    onBack: () -> Unit
) {
    val colors = XvoxTheme.colors
    Row(
        modifier = Modifier
            .align(Alignment.TopStart)
            .statusBarsPadding()
            .padding(top = 11.dp, start = 16.dp, end = 72.dp)
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (detailOpen) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(colors.card)
                    .xvoxGlassRim(CircleShape)
                    .xvoxSongPress(onClick = onBack, pressedScale = .9f),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = XvoxSfIcons.ChevronLeft,
                    contentDescription = "Back",
                    tint = colors.primaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            // Plain capsules (no Glasmio component inside the scroller), so there is nothing that
            // needs a bounded width and nothing that can crash while measuring.
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LibraryModes.forEach { (value, label) ->
                    val on = value == mode
                    Box(
                        Modifier.height(40.dp).clip(CircleShape)
                            .background(if (on) colors.primaryAccent else colors.card)
                            .xvoxGlassRim(CircleShape)
                            .xvoxSongPress(onClick = { onMode(value) }, pressedScale = .94f)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (on) Color.White else colors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/**
 * Mini player, wired to the real player. Expanded it floats above the navigation bar at full
 * width; as the bar compacts it slides down and narrows into the gap between the two remaining
 * circles, growing to the same height. Play/pause and next sit on its right.
 */
@Composable
private fun BoxScope.StageMiniPlayer(
    compactProgress: State<Float>,
    song: Song?,
    playing: Boolean,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onOpen: () -> Unit
) {
    var direction by remember { mutableIntStateOf(1) }
    val glass = LocalGlassColors.current
    var drag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    // While a finger is down the card sits exactly under it; on release it springs back.
    val shift by animateFloatAsState(
        targetValue = drag,
        animationSpec = if (dragging) snap() else spring(dampingRatio = .72f, stiffness = Spring.StiffnessMedium),
        label = "miniSwipe"
    )
    // Tap or swipe up: the bar itself lifts, grows and hands over to Now Playing.
    var opening by remember { mutableStateOf(false) }
    val openLift by animateFloatAsState(
        targetValue = if (opening) 1f else 0f,
        animationSpec = spring(dampingRatio = .78f, stiffness = Spring.StiffnessMediumLow),
        label = "miniOpenLift"
    )
    LaunchedEffect(opening) {
        if (opening) {
            kotlinx.coroutines.delay(190)
            onOpen()
            opening = false
        }
    }
    val miniBackdrop = com.xvox.music.core.ui.glass.xvoxClearGlassBackdrop()
    val miniShape = { com.styropyr0.prismal.shapes.PrismalCapsule() }
    val miniDensity = androidx.compose.ui.platform.LocalDensity.current
    val miniSurface = xvoxPrismalSurface()
    PrismalGlassSurface(
        backdrop = miniBackdrop,
        shape = miniShape,
        blurRadius = com.xvox.music.core.design.kit.xvoxNavBlurRadius(),
        surfaceColor = miniSurface,
        refractionHeightPx = with(miniDensity) { 16.dp.toPx() },
        refractionAmountPx = with(miniDensity) { 28.dp.toPx() },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .layout { measurable, c ->
                val p = compactProgress.value.coerceIn(0f, 1f)
                val margin = StageSideMargin.roundToPx() * 2
                val full = (c.maxWidth - margin).coerceAtLeast(0)
                // Compact: the row minus the two circles and the gap on each side.
                val compactWidth = (full - 2 * (StageControlHeight + StageControlGap).roundToPx()).coerceAtLeast(0)
                val w = lerp(full, compactWidth, p)
                val h = lerp(62.dp.roundToPx(), StageControlHeight.roundToPx(), p)
                val rise = ((StageControlHeight + 10.dp).roundToPx() * (1f - p)).toInt()
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(c.maxWidth, StageControlHeight.roundToPx() + rise) {
                    placeable.place((c.maxWidth - w) / 2, StageControlHeight.roundToPx() - h)
                }
            }
            // Sits outside the moving layer, so its coordinates never shift under the finger: the
            // card follows the finger one-to-one and the swipe is measured from the real touch.
            .pointerInput(Unit) {
                var totalX = 0f
                var totalY = 0f
                detectDragGestures(
                    onDragStart = { totalX = 0f; totalY = 0f; dragging = true },
                    onDragEnd = {
                        dragging = false
                        if (totalY < -46f && kotlin.math.abs(totalY) > kotlin.math.abs(totalX)) {
                            opening = true
                        } else if (totalX > 80f) {
                            direction = -1; onPrevious()
                        } else if (totalX < -80f) {
                            direction = 1; onNext()
                        }
                        totalX = 0f; totalY = 0f; drag = 0f
                    },
                    onDragCancel = { dragging = false; totalX = 0f; totalY = 0f; drag = 0f },
                    onDrag = { change, amount ->
                        change.consume()
                        totalX += amount.x
                        totalY += amount.y
                        drag = (totalX * .92f).coerceIn(-120f, 120f)
                    }
                )
            }
            .graphicsLayer {
                val l = openLift
                // A very light sideways stretch, so the card reads as being pulled before the
                // track changes under it.
                val pull = kotlin.math.abs(shift) / 120f
                translationX = shift
                scaleX = (1f + .06f * l) * (1f + .018f * pull)
                scaleY = (1f + .06f * l) * (1f - .012f * pull)
                alpha = 1f - .85f * l
                translationY = -18.dp.toPx() * l
            }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val showText = maxWidth > 250.dp
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    // One detector: horizontal swipes change track, an upward swipe hands over.
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { opening = true }
                    )
                    .padding(start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cover and text change together. Next slides the new song in from the right,
                // Previous is the exact reverse; both fade so the swap never pops.
                AnimatedContent(
                    targetState = song,
                    contentKey = { it?.id },
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        val d = direction
                        (slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { d * (it / 2) } +
                            fadeIn(tween(260)) + scaleIn(tween(340), initialScale = .94f)) togetherWith
                            (slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -d * (it / 2) } +
                                fadeOut(tween(180)) + scaleOut(tween(300), targetScale = .94f)) using
                            SizeTransform(clip = true)
                    },
                    label = "miniSong"
                ) { shown ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        XvoxSongArtwork(
                            artwork = shown?.artworkUri,
                            requestSize = 160,
                            modifier = Modifier.size(48.dp).clip(CircleShape)
                        )
                        if (showText) {
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(
                                    shown?.title ?: "Not playing",
                                    color = glass.content,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    shown?.artist?.ifBlank { "Unknown artist" } ?: "Pick a song",
                                    color = glass.secondaryContent,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                MiniControl(onClick = onToggle) {
                    // Play and pause swap with a quick scale-fade, like Apple Music's.
                    AnimatedContent(
                        targetState = playing,
                        transitionSpec = {
                            (fadeIn(tween(160)) + scaleIn(tween(200), initialScale = .6f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(tween(160), targetScale = .6f))
                        },
                        label = "miniPlayPause"
                    ) { isPlaying ->
                        Icon(
                            painter = painterResource(if (isPlaying) R.drawable.ic_xvox_pause else R.drawable.ic_xvox_play),
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = glass.content,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                MiniControl(onClick = { direction = 1; onNext() }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_xvox_skip_next),
                        contentDescription = "Next",
                        tint = glass.content,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniControl(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .xvoxSongPress(onClick = onClick, pressedScale = .82f),
        contentAlignment = Alignment.Center
    ) { content() }
}
