@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
// EXACT CODE REPLACE KARO (poori file) - koi extra kaam nahi. Path: app/src/main/java/com/xvox/music/XvoxMainShell.kt

package com.xvox.music

import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import com.xvox.music.core.ui.miniplayer.XvoxDockPieces
import com.xvox.music.core.ui.miniplayer.XvoxDockGeometry

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.blur.LocalXvoxShellContentSky
import com.xvox.music.core.ui.blur.rememberXvoxContentSky
import com.xvox.music.core.ui.blur.xvoxBlurSource
import com.xvox.music.core.ui.miniplayer.XvoxMiniPlayer
import com.xvox.music.core.ui.miniplayer.XvoxMiniPlayerPlacement
import com.xvox.music.core.ui.navigation.LocalXvoxBottomInset
import com.xvox.music.core.ui.navigation.LocalXvoxTopInset
import com.xvox.music.core.ui.navigation.XvoxBottomBar
import com.xvox.music.core.ui.navigation.XvoxDestination
import com.xvox.music.core.ui.overlay.LocalXvoxOverlayController
import com.xvox.music.features.settings.components.XvoxTransactionalFooterActions
import com.xvox.music.features.home.HomeScreen
import com.xvox.music.features.home.HomeViewModel
import com.xvox.music.features.home.ProfileEditorBox
import com.xvox.music.features.home.ProfileEditorDraft
import com.xvox.music.features.home.SongInfoBox
import com.xvox.music.features.home.XvoxSongActions
import com.xvox.music.features.home.showCreatePlaylistOverlay
import com.xvox.music.features.home.showLibraryRefresh
import com.xvox.music.features.search.SearchScreen
import com.xvox.music.features.settings.SettingsScreen
import com.xvox.music.player.nowplaying.XvoxArtworkPaletteLoader
import com.xvox.music.player.nowplaying.xvoxArtworkPaletteKey
import com.xvox.music.player.nowplaying.XvoxNowPlaying
import com.xvox.music.player.playback.MainPlayerViewModel
import com.xvox.music.shell.XvoxConfirmBox
import com.xvox.music.shell.XvoxPlaylistPickerBoxContent
import com.xvox.music.shell.XvoxQueueBoxContent
import com.xvox.music.shell.XvoxShellMiniPlayerHost
import com.xvox.music.shell.XvoxShellTopHeader
import com.xvox.music.shell.XvoxShellTopHeaderBodyHeight
import com.xvox.music.shell.XvoxTimerBoxContent
import com.xvox.music.shell.XvoxTimerDraft
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun XvoxMainShell(
    homeViewModel: HomeViewModel = viewModel(),
    playerViewModel: MainPlayerViewModel = viewModel(),
    settingsViewModel: com.xvox.music.features.settings.SettingsViewModel = viewModel()
) {
    // Editors operate on the durable chrome values used by the default UI.
    val chrome = com.xvox.music.core.ui.chrome.LocalXvoxChromeStyle.current
    val baseChrome = com.xvox.music.core.ui.chrome.LocalXvoxBaseChromeStyle.current
    val navigationBarHeight = chrome.navigationBarHeight.coerceIn(52f, 88f).dp
    val homeState by homeViewModel.state.collectAsState()
    val player by playerViewModel.state.collectAsState()
    val shellSettings by settingsViewModel.state.collectAsState()
    androidx.compose.runtime.SideEffect {
        com.xvox.music.core.ui.miniplayer.XvoxMiniBounds.iosGrow = true // every layout opens as a reveal from the mini player shape
    }
    val homePreferences = remember { com.xvox.music.data.preferences.UserPreferencesRepository(homeViewModel.getApplication<android.app.Application>()) }
    val overlays = LocalXvoxOverlayController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // "Close full app" is intentionally different from pausing/clearing player UI. When its
    // sleep timer expires, remove this Activity's task from Recents as well, so returning through
    // the task switcher cannot revive a half-closed player surface.
    LaunchedEffect(player.sleepTimerShouldCloseApp) {
        if (player.sleepTimerShouldCloseApp) {
            playerViewModel.consumeCloseApp()
            (context as? android.app.Activity)?.finishAndRemoveTask()
        }
    }

    LaunchedEffect(overlays) {
        var popup: Long? = null
        com.xvox.music.player.playback.XvoxBlendMonitor.state.map { it.enabled && it.active }.distinctUntilChanged().collect { active ->
            if (active) popup = overlays.showPersistentP("Crossfading")
            else { popup?.let(overlays::dismissP); popup = null }
        }
    }
    LaunchedEffect(homeState.songs, homeState.loading) {
        // A library refresh can expose an empty intermediate list. Never treat that UI-loading
        // frame as a command to stop the currently audible player/close Now Playing; a completed
        // non-empty library still reconciles real removals through setQueue as before.
        if (!homeState.loading && homeState.songs.isNotEmpty()) {
            playerViewModel.setQueue(homeState.songs)
        }
    }

    var destination by rememberSaveable { mutableStateOf(XvoxDestination.HOME) }
    // Settings is a forward route from either page; system Back returns to the page that opened it.
    var settingsReturnDestination by rememberSaveable { mutableStateOf(XvoxDestination.HOME) }
    // Sleep-timer input remains locally editable while typing, but every valid selection starts
    // or updates the timer immediately; the footer only closes the ordinary sheet.
    var timerDraft by remember { mutableStateOf<XvoxTimerDraft?>(null) }
    var nowPlayingDisplayMode by rememberSaveable { mutableIntStateOf(0) }
    // Survives closing/reopening Now Playing, unlike an action-page remember inside its subtree.
    var nowPlayingActionsPage by rememberSaveable { mutableIntStateOf(0) }
    var homeResetKey by rememberSaveable { mutableLongStateOf(0L) }
    // Raised only when an already-active Artists/Playlists header pill should leave its detail
    // and reveal that retained list page, rather than toggling the pill all the way to All Songs.
    var homeDetailExitKey by rememberSaveable { mutableLongStateOf(0L) }
    var activeHomeDetailMode by remember { mutableStateOf<com.xvox.music.features.playlist.XvoxHomeLibraryMode?>(null) }
    // Every explicit navbar tap returns its destination to its own root. System Back remains a
    // reverse route and therefore restores the retained page/position instead of acting as a tab tap.
    var homeScrollResetKey by rememberSaveable { mutableLongStateOf(0L) }
    // Search and Settings get a top reset for arrival and a base reset for an explicit tab tap;
    // Settings Back restoring Search deliberately touches neither key.
    var searchTopResetKey by rememberSaveable { mutableLongStateOf(0L) }
    var searchBaseResetKey by rememberSaveable { mutableLongStateOf(0L) }
    var settingsTopResetKey by rememberSaveable { mutableLongStateOf(0L) }
    var settingsBaseResetKey by rememberSaveable { mutableLongStateOf(0L) }
    // A single shell Header owns the profile/artwork surface for all routes. Pages only report
    // scroll progress; they never recreate a page-local Header while route content changes.
    var homeHeaderScrollPx by rememberSaveable { mutableIntStateOf(0) }
    var searchHeaderScrollPx by rememberSaveable { mutableIntStateOf(0) }
    // Now Playing is an overlay, not a route: never reset an underlying page's exact scroll or
    // Header translation when the player is closed. The shell remains composed below it.
    var hoistedSelectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var profileDraft by remember { mutableStateOf(ProfileEditorDraft.from(homeState.profile, baseChrome)) }
    // A saved Profile draft keeps its Header preview alive through the async preference round-trip
    // so saving never flashes back to the old image or dimness for a frame.
    var profileHeaderPreviewAwaitingPersistence by remember { mutableStateOf(false) }
    val liveHeaderPreview = com.xvox.music.core.ui.chrome.XvoxHeaderPreview.value
    LaunchedEffect(
        liveHeaderPreview,
        homeState.profile.headerImageUri,
        baseChrome.headerDimEnabled,
        baseChrome.headerDimAmount
    ) {
        if (liveHeaderPreview != null) {
            com.xvox.music.core.ui.chrome.XvoxHeaderPreview.clearWhenPersisted(
                imageUri = homeState.profile.headerImageUri,
                dimEnabled = baseChrome.headerDimEnabled,
                dimAmount = baseChrome.headerDimAmount
            )
            if (
                liveHeaderPreview.imageUri == homeState.profile.headerImageUri &&
                liveHeaderPreview.dimEnabled == baseChrome.headerDimEnabled &&
                kotlin.math.abs(liveHeaderPreview.dimAmount - baseChrome.headerDimAmount) < .001f
            ) {
                profileHeaderPreviewAwaitingPersistence = false
            }
        }
    }
    // Live mirror for the compact chrome sheet. It makes slider drags coherent even before the
    // asynchronous persistence flow emits its matching composition-local value.
    var miniPlayerNavLive by remember { mutableStateOf(baseChrome) }
    // Always the CURRENT stored chrome, even when an old lambda opens the sheet later.
    val latestBaseChrome by androidx.compose.runtime.rememberUpdatedState(baseChrome)
    // The Header below is one shell overlay that receives scroll state from its active route.

    fun publishProfileHeaderPreview(draft: ProfileEditorDraft) {
        com.xvox.music.core.ui.chrome.XvoxHeaderPreview.publish(
            com.xvox.music.core.ui.chrome.XvoxHeaderPresentationPreview(
                imageUri = draft.headerImageUri,
                dimEnabled = draft.headerDimEnabled,
                dimAmount = draft.headerDimAmount.coerceIn(0f, 1f)
            )
        )
    }

    fun showProfileEditor() {
        val baseline = ProfileEditorDraft.from(homeState.profile, baseChrome)
        profileHeaderPreviewAwaitingPersistence = false
        // A previous completed save may still be propagating; the new transaction begins from
        // persisted state and never inherits a stale overlay presentation.
        com.xvox.music.core.ui.chrome.XvoxHeaderPreview.clear()
        profileDraft = baseline
        overlays.showBox(
            title = "Profile",
            presentation = com.xvox.music.core.ui.overlay.XvoxBoxPresentation.PROFILE,
            // Cancel/scrim/back roll the transient preview away; a completed Save leaves it until
            // the real profile/chrome flows have caught up.
            onDismiss = {
                profileDraft = baseline
                com.xvox.music.core.ui.chrome.XvoxHeaderAlphaPreview.clear()
                if (!profileHeaderPreviewAwaitingPersistence) {
                    com.xvox.music.core.ui.chrome.XvoxHeaderPreview.clear()
                }
            },
            bottomAction = {
                val canSave = profileDraft.username.isNotBlank() &&
                    (profileDraft.selectedPfp != com.xvox.music.features.setup.PfpType.CUSTOM.name ||
                        profileDraft.customPfpUri != null)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ProfileSheetFooterButton(
                        text = "Cancel",
                        primary = false,
                        rectangular = true,
                        modifier = Modifier.weight(1f),
                        onClick = overlays::hideBox
                    )
                    ProfileSheetFooterButton(
                        text = "Reset",
                        primary = false,
                        rectangular = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            profileDraft = baseline
                            publishProfileHeaderPreview(baseline)
                        }
                    )
                    ProfileSheetFooterButton(
                        text = "Okay",
                        primary = true,
                        rectangular = true,
                        enabled = canSave,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val saved = profileDraft
                            profileHeaderPreviewAwaitingPersistence = true
                            publishProfileHeaderPreview(saved)
                            // The whole profile/header edit is committed only from this fixed
                            // footer.  Cancel and Reset never need to roll a persisted value back.
                            scope.launch {
                                homePreferences.setHeaderImageUri(saved.headerImageUri)
                                homePreferences.setShowProfileLines(saved.showProfileLines)
                                settingsViewModel.setChromeStyle {
                                    it.copy(
                                        // Commit the transparency chosen with the slider, whatever
                                        // happened to the slider's own finish callback.
                                        headerBgAlpha = com.xvox.music.core.ui.chrome.XvoxHeaderAlphaPreview.value ?: it.headerBgAlpha,
                                        headerDimEnabled = saved.headerDimEnabled,
                                        headerDimAmount = saved.headerDimAmount.coerceIn(0f, 1f)
                                    )
                                }
                                homeViewModel.saveProfile(saved.username.trim(), saved.selectedPfp, saved.customPfpUri) {
                                    com.xvox.music.core.ui.chrome.XvoxHeaderAlphaPreview.clear()
                                    overlays.hideBox()
                                    overlays.showP("Profile updated")
                                }
                            }
                        }
                    )
                }
            }
        ) {
            ProfileEditorBox(
                profile = homeState.profile,
                draft = profileDraft,
                onDraftChange = { updated ->
                    profileDraft = updated
                    publishProfileHeaderPreview(updated)
                }
            )
        }
    }

    fun showRefreshOverlay() {
        showLibraryRefresh(overlays, homeViewModel)
    }

    fun showMiniPlayerSettings() {
        miniPlayerNavLive = com.xvox.music.core.ui.chrome.XvoxChromePreview.value ?: latestBaseChrome
        overlays.showBox(
            title = "Mini Player / Navbar Settings",
            bottomAction = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ProfileSheetFooterButton(
                        text = "Cancel",
                        primary = false,
                        modifier = Modifier.weight(1f),
                        // This is a live editor: Cancel only dismisses; it never rolls back.
                        onClick = overlays::hideBox
                    )
                    ProfileSheetFooterButton(
                        text = "Reset",
                        primary = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            // Restore every control exposed by this sheet without touching the
                            // wider Chrome editor.  Auto pill colour retains theme-aware light /
                            // dark behaviour instead of hard-coding the fresh-install red accent.
                            val reset = miniPlayerNavLive.copy(
                                miniCoverStyle = "default",
                                miniCoverBlur = 26.25f,
                                miniBgAlpha = .94f,
                                navBgAlpha = .94f,
                                miniPlayerTransitionStyle = com.xvox.music.core.ui.miniplayer.XvoxPlayerTransitionMotion.DefaultStyle,
                                pillColor = "",
                                pillAlpha = 1f
                            )
                            miniPlayerNavLive = reset
                            settingsViewModel.setChromeStyle { cur -> reset.keepingGlobalsFrom(cur) }
                        }
                    )
                    ProfileSheetFooterButton(
                        text = "Okay",
                        primary = true,
                        modifier = Modifier.weight(1f),
                        // Okay acknowledges the already-live values and closes the sheet.
                        onClick = overlays::hideBox
                    )
                }
            }
        ) {
            com.xvox.music.features.settings.components.MiniPlayerSettingsBoxContent(
                chrome = miniPlayerNavLive,
                onChromeChange = { updated ->
                    miniPlayerNavLive = updated
                    settingsViewModel.setChromeStyle { cur -> updated.keepingGlobalsFrom(cur) }
                }
            )
        }
    }

    fun showAddCurrentSongToPlaylist(song: Song) {
        overlays.showBox("Add to playlist") {
            XvoxPlaylistPickerBoxContent(
                song = song,
                playlists = homeState.playlists,
                onAddToPlaylist = { playlistId ->
                    homeViewModel.addToPlaylist(playlistId, song) { updated ->
                        if (updated != null) {
                            overlays.hideBox()
                            overlays.showP("Added to ${updated.name}")
                        }
                    }
                },
                onCreatePlaylist = {
                    overlays.hideBox()
                    showCreatePlaylistOverlay(overlays, homeViewModel, homeState.songs, song)
                },
                onRemoveFromPlaylist = { playlistId ->
                    homeViewModel.removeFromPlaylist(playlistId, song) { updated ->
                        if (updated != null) overlays.showP("Removed from ${updated.name}")
                    }
                },
                onCancel = overlays::hideBox
            )
        }
    }

    fun showQueueBox() {
        val initialActiveId = playerViewModel.state.value.activeQueueId
        var viewingQueueId by mutableStateOf(initialActiveId)

        overlays.showBox(
            title = playerViewModel.state.value.activeQueueName,
            headerTitleContent = {
                val liveState by playerViewModel.state.collectAsState()
                val currentViewingQueue = liveState.savedQueues.firstOrNull { it.id == viewingQueueId }
                val viewingName = when {
                    viewingQueueId == liveState.activeQueueId -> liveState.activeQueueName
                    currentViewingQueue != null -> currentViewingQueue.name
                    else -> "Queue 1"
                }

                com.xvox.music.shell.QueueHeaderDropdown(
                    activeQueueName = viewingName,
                    savedQueues = liveState.savedQueues,
                    currentQueueSize = if (viewingQueueId == liveState.activeQueueId) liveState.queue.size else (currentViewingQueue?.songs?.size ?: 0),
                    onSwitchQueue = { queueId ->
                        viewingQueueId = queueId
                    }
                )
            }
        ) {
            val liveState by playerViewModel.state.collectAsState()
            val isViewingActiveQueue = viewingQueueId == liveState.activeQueueId
            val viewingSaved = liveState.savedQueues.firstOrNull { it.id == viewingQueueId }
            val currentList = if (isViewingActiveQueue) liveState.queue else (viewingSaved?.songs ?: emptyList())
            val viewingName = when {
                isViewingActiveQueue -> liveState.activeQueueName
                viewingSaved != null -> viewingSaved.name
                else -> "Queue 1"
            }

            XvoxQueueBoxContent(
                queue = currentList,
                currentSongId = liveState.currentSongId,
                currentIndex = if (isViewingActiveQueue) liveState.currentIndex else -1,
                isPlaying = liveState.isPlaying,
                queueOccurrenceIds = if (isViewingActiveQueue) liveState.queueOccurrenceIds else emptyList(),
                savedQueues = liveState.savedQueues,
                activeQueueName = viewingName,
                isPlaybackActiveInThisQueue = isViewingActiveQueue,
                onSwitchQueue = { queueId ->
                    viewingQueueId = queueId
                },
                onPlayIndex = { index ->
                    if (!isViewingActiveQueue) {
                        playerViewModel.switchToQueue(viewingQueueId)
                    }
                    playerViewModel.playQueueIndex(index, keepPlayingState = true)
                    overlays.hideBox()
                },
                onMoveItem = { from, to ->
                    if (isViewingActiveQueue) {
                        playerViewModel.moveQueueItem(from, to)
                    } else if (viewingSaved != null) {
                        val mutable = viewingSaved.songs.toMutableList()
                        if (from in mutable.indices && to in mutable.indices) {
                            val item = mutable.removeAt(from)
                            mutable.add(to, item)
                            playerViewModel.updateSavedQueue(viewingQueueId, mutable)
                        }
                    }
                },
                onReorderQueue = { reordered ->
                    // This is a startup/fallback path before controller occurrence IDs arrive.
                    // Once they are present, the token callback below is always preferred.
                    if (isViewingActiveQueue) {
                        playerViewModel.setQueueOrder(reordered)
                    } else if (viewingSaved != null) {
                        playerViewModel.updateSavedQueue(viewingQueueId, reordered)
                    }
                },
                onReorderOccurrences = if (isViewingActiveQueue) {
                    { orderedOccurrences: List<String> ->
                        playerViewModel.setQueueOrderByOccurrenceIds(orderedOccurrences)
                    }
                } else {
                    null
                },
                onRemoveIndex = { index ->
                    if (isViewingActiveQueue) {
                        playerViewModel.removeFromQueueAt(index)
                    } else if (viewingSaved != null) {
                        val mutable = viewingSaved.songs.toMutableList()
                        if (index in mutable.indices) {
                            mutable.removeAt(index)
                            playerViewModel.updateSavedQueue(viewingQueueId, mutable)
                        }
                    }
                }
            )
        }
    }

    fun showTimerBox() {
        val initiallyActive = player.sleepTimerMinutes != null
        timerDraft = player.sleepTimerMinutes?.let { XvoxTimerDraft(minutes = it) }

        fun applyLiveTimer(draft: XvoxTimerDraft?) {
            val value = draft ?: return
            when {
                // Close full app must retain its action even for an exact whole-minute custom
                // time; the ordinary preset path only represents the pause/stop timer.
                value.closeApp || value.seconds > 0 -> playerViewModel.setCustomSleepTimer(
                    value.minutes,
                    value.seconds,
                    value.pauseMusic,
                    value.closeApp
                )
                value.minutes > 0 -> playerViewModel.setSleepTimer(value.minutes)
                // An incomplete custom field must not unexpectedly cancel a running timer.
            }
        }

        overlays.showBox(
            title = "Sleep timer",
            bottomAction = {
                XvoxTransactionalFooterActions(
                    onCancel = { overlays.hideBox() },
                    onReset = if (initiallyActive) {
                        {
                            playerViewModel.cancelSleepTimer()
                            overlays.hideBox()
                            overlays.showP("Timer off")
                        }
                    } else null,
                    resetLabel = "Off",
                    // Values have already applied as soon as the user selected or edited them.
                    onOkay = overlays::hideBox
                )
            },
            onDismiss = { timerDraft = null }
        ) {
            XvoxTimerBoxContent(
                currentMinutes = player.sleepTimerMinutes,
                draft = timerDraft,
                onDraftChange = { draft ->
                    timerDraft = draft
                    applyLiveTimer(draft)
                }
            )
        }
    }

    val currentSong = remember(player.queue, player.currentSongId, player.currentIndex, homeState.songs) {
        // Queue position is authoritative for a repeated occurrence; an ID lookup alone would
        // always reopen the first copy in Now Playing.
        player.queue.getOrNull(player.currentIndex)?.takeIf { it.id == player.currentSongId }
            ?: player.queue.firstOrNull { it.id == player.currentSongId }
            ?: homeState.songs.firstOrNull { it.id == player.currentSongId }
    }
    // Start palette work while the Mini Player is on screen. This shared cache is then ready when
    // the sequential 50ms handoff mounts Now Playing, avoiding an unrelated fallback flash.
    val nowPlayingPaletteLoader = remember(context) { XvoxArtworkPaletteLoader(context) }
    LaunchedEffect(currentSong?.xvoxArtworkPaletteKey()) {
        currentSong?.let { selected ->
            nowPlayingPaletteLoader.load(selected.artworkUri, selected.xvoxArtworkPaletteKey())
        }
    }

    val isInPlaylist = remember(homeState.playlists, player.currentSongId) {
        val currentId = player.currentSongId ?: return@remember false
        homeState.playlists.any { playlist ->
            playlist.songIds.contains(currentId)
        }
    }

    fun returnToHome(resetScroll: Boolean = true) {
        // The Header shares Home's first spacer item; reset both in the same route action so a
        // returning page can never briefly inherit a stale off-screen Header position.
        homeHeaderScrollPx = 0
        if (destination != XvoxDestination.HOME) destination = XvoxDestination.HOME
        if (resetScroll) homeScrollResetKey++
    }

    // Status pill is shown ONLY when the user changes the page from the Header, never when Home is
    // merely re-entered from another tab.
    var pillRequestMode by remember { mutableStateOf<com.xvox.music.features.playlist.XvoxHomeLibraryMode?>(null) }
    var pillRequestKey by remember { mutableStateOf(0) }

    fun resetHomeNavigationRoot() {
        // An explicit Home-tab tap is never a resume operation: clear every Home-owned detail and
        // land on All Songs at the top, whether Home was already visible or retained off-screen.
        hoistedSelectedPlaylistId = null
        activeHomeDetailMode = null
        homeDetailExitKey++
        homeHeaderScrollPx = 0
        homeViewModel.setLibraryMode(com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALL_SONGS)
        homeResetKey++
        homeScrollResetKey++
    }

    fun resetSearchNavigationRoot() {
        // Search-owned artist/playlist drill-down is local to Search. An explicit Search tab tap
        // always returns its main Search screen rather than reviving a hidden detail page.
        searchBaseResetKey++
        searchTopResetKey++
    }

    fun resetSettingsNavigationRoot() {
        // The Settings tab is a direct route to its landing page; close Widget Studio and any
        // Settings-owned sheet whenever the user explicitly taps Settings in the navbar.
        settingsBaseResetKey++
        settingsTopResetKey++
    }

    fun selectNavigationDestination(next: XvoxDestination) {
        when (next) {
            XvoxDestination.HOME -> {
                resetHomeNavigationRoot()
                destination = XvoxDestination.HOME
            }
            XvoxDestination.SEARCH -> {
                resetSearchNavigationRoot()
                destination = XvoxDestination.SEARCH
            }
            XvoxDestination.SETTINGS -> {
                if (destination != XvoxDestination.SETTINGS) {
                    settingsReturnDestination = destination
                }
                resetSettingsNavigationRoot()
                destination = XvoxDestination.SETTINGS
            }
        }
    }

    fun openHomeLibrary(mode: com.xvox.music.features.playlist.XvoxHomeLibraryMode) {
        val detailBelongsToRequestedPill = destination == XvoxDestination.HOME && (
            activeHomeDetailMode == mode ||
                mode == com.xvox.music.features.playlist.XvoxHomeLibraryMode.PLAYLISTS &&
                hoistedSelectedPlaylistId != null
            )
        if (detailBelongsToRequestedPill) {
            // First tap while an Artist/Playlist detail is open: keep the selected library mode
            // (and therefore its lifted/accented header state), but exit only the detail.
            hoistedSelectedPlaylistId = null
            activeHomeDetailMode = null
            homeDetailExitKey++
            homeViewModel.setLibraryMode(mode)
            homeScrollResetKey++
            return
        }

        val isAlreadyOpen = destination == XvoxDestination.HOME && homeState.libraryMode == mode
        if (activeHomeDetailMode != null) {
            activeHomeDetailMode = null
            homeDetailExitKey++
        }
        hoistedSelectedPlaylistId = null
        if (destination != XvoxDestination.HOME) destination = XvoxDestination.HOME
        // Header library pills are toggles: the second tap on the plain list closes it back to
        // All Songs, while a first tap from a detail above already returned to that retained list.
        val target = if (isAlreadyOpen) com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALL_SONGS else mode
        homeViewModel.setLibraryMode(target)
        pillRequestMode = target
        pillRequestKey++
        homeScrollResetKey++
    }

    fun openLikedFromNavigation() =
        openHomeLibrary(com.xvox.music.features.playlist.XvoxHomeLibraryMode.LIKED)

    fun openPlaylistsFromNavigation() =
        openHomeLibrary(com.xvox.music.features.playlist.XvoxHomeLibraryMode.PLAYLISTS)

    fun openRecentFromHeader() =
        openHomeLibrary(com.xvox.music.features.playlist.XvoxHomeLibraryMode.RECENT)

    fun openAllSongsFromHeader() {
        // All Songs is the base page, never a toggle: tapping it while already there is a no-op.
        if (destination == XvoxDestination.HOME && homeState.libraryMode == com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALL_SONGS &&
            activeHomeDetailMode == null && hoistedSelectedPlaylistId == null) return
        if (activeHomeDetailMode != null) { activeHomeDetailMode = null; homeDetailExitKey++ }
        hoistedSelectedPlaylistId = null
        if (destination != XvoxDestination.HOME) destination = XvoxDestination.HOME
        homeViewModel.setLibraryMode(com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALL_SONGS)
        pillRequestMode = com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALL_SONGS
        pillRequestKey++
        homeScrollResetKey++
    }

    fun openArtistsFromHeader() =
        openHomeLibrary(com.xvox.music.features.playlist.XvoxHomeLibraryMode.ARTISTS)

    // Exactly one Header is composed by the shell. It remains mounted as Home, Search, and
    // Settings route bodies slide beneath it; only Home's action cluster animates in/out.
    // Page-change status pill: "All songs : 54 songs" etc. replaces the removed in-page headers.
    val pillLibraryMode = homeState.libraryMode
    val pillSongCount = homeState.songs.size
    val pillLikedCount = homeState.songs.count { it.id in homeState.likedSongIds }
    val pillArtistCount = remember(homeState.songs) { homeState.songs.map { it.artist }.distinct().size }
    LaunchedEffect(pillRequestKey) {
        val requested = pillRequestMode ?: return@LaunchedEffect
        if (pillRequestKey == 0) return@LaunchedEffect
        val text = when (requested) {
            com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALL_SONGS, com.xvox.music.features.playlist.XvoxHomeLibraryMode.SPLIT -> "All songs : $pillSongCount songs"
            com.xvox.music.features.playlist.XvoxHomeLibraryMode.RECENT -> "Recently played : ${homeState.recentlyPlayed.size} songs"
            com.xvox.music.features.playlist.XvoxHomeLibraryMode.LIKED -> "Liked songs : $pillLikedCount songs"
            com.xvox.music.features.playlist.XvoxHomeLibraryMode.PLAYLISTS -> "Playlists : ${homeState.playlists.size} playlists"
            com.xvox.music.features.playlist.XvoxHomeLibraryMode.ARTISTS -> "Artists : $pillArtistCount artists"
            com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALBUMS -> "Albums : ${homeState.songs.map { it.folderName }.distinct().size} albums"
        }
        overlays.showP(text)
    }

    // Navbar tabs are derived from the page: Home = All songs, Artist = artists, Album = Recent / Liked / Playlists.
    val libraryModeNow = homeState.libraryMode
    val navTabForState: com.xvox.music.core.ui.navigation.XvoxNavTab? = when {
        destination != XvoxDestination.HOME -> null
        libraryModeNow == com.xvox.music.features.playlist.XvoxHomeLibraryMode.ARTISTS -> com.xvox.music.core.ui.navigation.XvoxNavTab.ARTIST
        libraryModeNow == com.xvox.music.features.playlist.XvoxHomeLibraryMode.PLAYLISTS -> com.xvox.music.core.ui.navigation.XvoxNavTab.PLAYLIST
        libraryModeNow == com.xvox.music.features.playlist.XvoxHomeLibraryMode.LIKED ||
            libraryModeNow == com.xvox.music.features.playlist.XvoxHomeLibraryMode.RECENT ||
            libraryModeNow == com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALBUMS -> com.xvox.music.core.ui.navigation.XvoxNavTab.ALBUM
        else -> com.xvox.music.core.ui.navigation.XvoxNavTab.HOME
    }
    var lastNavTab by remember { mutableStateOf(com.xvox.music.core.ui.navigation.XvoxNavTab.HOME) }
    var albumLastMode by remember { mutableStateOf(com.xvox.music.features.playlist.XvoxHomeLibraryMode.RECENT) }
    LaunchedEffect(navTabForState) { navTabForState?.let { lastNavTab = it } }
    LaunchedEffect(libraryModeNow) {
        if (navTabForState == com.xvox.music.core.ui.navigation.XvoxNavTab.ALBUM) albumLastMode = libraryModeNow
    }
    val selectedNavTab = navTabForState ?: lastNavTab

    // Tab taps never toggle back to All Songs (that is what the Home tab is for).
    fun openLibraryTab(mode: com.xvox.music.features.playlist.XvoxHomeLibraryMode) {
        val alreadyThere = destination == XvoxDestination.HOME && homeState.libraryMode == mode &&
            activeHomeDetailMode == null && hoistedSelectedPlaylistId == null
        if (!alreadyThere) openHomeLibrary(mode)
    }

    fun selectNavTab(tab: com.xvox.music.core.ui.navigation.XvoxNavTab) {
        when (tab) {
            com.xvox.music.core.ui.navigation.XvoxNavTab.HOME -> selectNavigationDestination(XvoxDestination.HOME)
            com.xvox.music.core.ui.navigation.XvoxNavTab.ARTIST ->
                openLibraryTab(com.xvox.music.features.playlist.XvoxHomeLibraryMode.ARTISTS)
            com.xvox.music.core.ui.navigation.XvoxNavTab.ALBUM -> openLibraryTab(albumLastMode)
            com.xvox.music.core.ui.navigation.XvoxNavTab.PLAYLIST -> openLibraryTab(com.xvox.music.features.playlist.XvoxHomeLibraryMode.PLAYLISTS)
        }
    }

    // The header is now only a spacer: the profile button and album options float above the pages.
    val sharedShellHeader: @Composable () -> Unit = {
        XvoxShellTopHeader(useSystemInsets = true)
    }

    BackHandler(enabled = destination != XvoxDestination.HOME) {
        if (destination == XvoxDestination.SETTINGS) {
            val returnDestination = settingsReturnDestination
                .takeIf { it != XvoxDestination.SETTINGS }
                ?: XvoxDestination.HOME
            if (returnDestination == XvoxDestination.HOME) {
                // Back is a reverse route, not a fresh Home selection: restore Home's retained
                // list and shared Header position exactly as it was before Settings.
                returnToHome(resetScroll = false)
            } else {
                // Settings → Search is the exact reverse route. The one shell Header remains
                // mounted and returns to Search's stored visual scroll position.
                destination = returnDestination
            }
        } else {
            // Search → Home reverses the forward swipe and restores Home's scroll/header rather
            // than treating Back like a second Home-tab tap.
            returnToHome(resetScroll = false)
        }
    }
    BackHandler(enabled = destination == XvoxDestination.HOME && !overlays.isBoxVisible) {
        when {
            hoistedSelectedPlaylistId != null -> {
                // A selected playlist is a Home detail route, not an app-exit state.
                hoistedSelectedPlaylistId = null
                homeScrollResetKey++
            }
            homeState.libraryMode != com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALL_SONGS -> {
                // Only All Songs is the terminal Home destination. Other library pages Back to it.
                homeViewModel.setLibraryMode(com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALL_SONGS)
                homeScrollResetKey++
            }
            else -> overlays.showBox(title = "Want to close app soon :(") {
                XvoxConfirmBox(
                    question = "Want to close app soon :(",
                    confirmLabel = "Okay",
                    cancelLabel = "Cancel",
                    onConfirm = {
                        overlays.hideBox()
                        (context as? android.app.Activity)?.finish()
                    },
                    onCancel = overlays::hideBox
                )
            }
        }
    }

    // The persistent Mini Player/navbar are siblings of this source. They therefore blur the
    // actual moving tab/header content beneath them instead of the static global wallpaper.
    val shellContentSky = rememberXvoxContentSky()
    // One glass backdrop for the persistent chrome: Prismal refracts the real page beneath the bar,
    // the search field, the profile button and the mini player.
    val prismalBackdrop = rememberPrismalGlassLayer()
    // Dock: scrolling content up docks the mini player between the navbar pieces; down restores.
    var dockCompact by remember { mutableStateOf(false) }
    val dockScrollConnection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                com.xvox.music.core.ui.blur.XvoxScrollActivity.mark()
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) {
                    if (available.y < -6f) dockCompact = true else if (available.y > 6f) dockCompact = false
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    LaunchedEffect(homeHeaderScrollPx, searchHeaderScrollPx, destination) {
        // Cloudy captures scrolling source layers on demand. Route/scroll updates keep the chrome
        // honest without coupling the source to playback-progress recompositions.
        shellContentSky.invalidate()
    }
    CompositionLocalProvider(
        LocalXvoxShellContentSky provides shellContentSky,
        com.xvox.music.core.ui.glass.LocalXvoxPrismalBackdrop provides prismalBackdrop
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
        val density = LocalDensity.current
        val bottomInset = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() } +
            if (isLandscape) navigationBarHeight + 20.dp
            // Settings does not reserve the resting Mini Player lane: its card leaves only
            // after the Settings route has visibly started arriving, then descends with it.
            else if (player.miniPlayerVisible && destination != XvoxDestination.SETTINGS) navigationBarHeight + 116.dp
            else navigationBarHeight + 40.dp

        // One shell-owned Header spans every tab. Its background begins behind the status bar,
        // while page content receives the same measured inset instead of composing its own copy.
        val sharedHeaderHeight = with(density) {
            WindowInsets.statusBars.getTop(this).toDp()
        } + XvoxShellTopHeaderBodyHeight
        val sharedHeaderHeightPx = with(density) { sharedHeaderHeight.toPx() }
        // Now Playing never owns route/header state. Its close frame uses the active page's
        // existing scroll-derived translation without a reset or compensating motion.
        val activeHeaderScrollPx = when (destination) {
            XvoxDestination.HOME -> homeHeaderScrollPx
            XvoxDestination.SEARCH -> searchHeaderScrollPx
            XvoxDestination.SETTINGS -> 0
        }.coerceAtLeast(0)
        // Header and page content travel together for the full Header height on both Home and
        // Search. The field/pane owns its own status-safe clamp once this shared chrome leaves.
        val targetHeaderTranslationY = when (destination) {
            XvoxDestination.SETTINGS -> -sharedHeaderHeightPx
            XvoxDestination.HOME,
            XvoxDestination.SEARCH -> -min(activeHeaderScrollPx.toFloat(), sharedHeaderHeightPx)
        }
        // Scroll itself is frame-synchronous with the page list. Only a route change receives a
        // short motion, which prevents the Header from visually lagging behind content as a user
        // drags while still giving Settings its requested upward exit and Back its reverse.
        val sharedHeaderTranslation = remember { Animatable(0f) }
        var settledHeaderRoute by remember { mutableStateOf<XvoxDestination?>(null) }
        LaunchedEffect(destination) {
            if (settledHeaderRoute == null) {
                sharedHeaderTranslation.snapTo(targetHeaderTranslationY)
            } else {
                sharedHeaderTranslation.animateTo(targetHeaderTranslationY, tween(340, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
            }
            settledHeaderRoute = destination
        }
        LaunchedEffect(activeHeaderScrollPx, sharedHeaderHeightPx, destination, settledHeaderRoute) {
            if (destination != XvoxDestination.SETTINGS && settledHeaderRoute == destination) {
                sharedHeaderTranslation.snapTo(targetHeaderTranslationY)
            }
        }
        val sharedHeaderTranslationY = when {
            // While a page is settled, use its scroll-derived translation in the very same
            // composition frame. The Header therefore travels with Home/Search content rather
            // than visibly easing a beat behind it.
            destination != XvoxDestination.SETTINGS && settledHeaderRoute == destination -> targetHeaderTranslationY
            else -> sharedHeaderTranslation.value
        }
        LaunchedEffect(sharedHeaderTranslationY) {
            // Route/header animation is another real movement behind fixed chrome.
            shellContentSky.invalidate()
        }
        // Keep Home's callback identities stable while the fast playback state drives other
        // shell surfaces. Without this boundary a position-tick could recompose every visible
        // four-column card through freshly captured lambdas, even though artwork quality and the
        // Home player props themselves had not changed.
        val latestHomeDestination by rememberUpdatedState(destination)
        val latestHomeHeaderHeightPx by rememberUpdatedState(sharedHeaderHeightPx)
        val homeScrollProgressCallback = remember {
            { index: Int, offset: Int ->
                if (latestHomeDestination == XvoxDestination.HOME) {
                    // Continue refreshing the source after Header translation has clamped, but do
                    // it directly instead of invalidating the full shell composition each frame.
                    // This keeps Mini Player/navbar glass live without making scroll feel heavy.
                    shellContentSky.invalidate()
                    val headerHeight = latestHomeHeaderHeightPx.roundToInt()
                    val nextHeaderScrollPx = if (index > 0) headerHeight
                    else offset.coerceIn(0, headerHeight)
                    if (homeHeaderScrollPx != nextHeaderScrollPx) {
                        homeHeaderScrollPx = nextHeaderScrollPx
                    }
                }
            }
        }
        val homePlaylistSelectionCallback = remember {
            { playlistId: String? -> hoistedSelectedPlaylistId = playlistId }
        }
        val queueReadyCallback = remember(playerViewModel) {
            { songs: List<Song> ->
                // Home may mount before MediaStore emits its first list. Ignore that empty UI
                // placeholder so it cannot collapse an already-open Now Playing surface.
                if (songs.isNotEmpty()) playerViewModel.setQueue(songs)
            }
        }
        val homePlayCallback = remember(playerViewModel) { { nextSong: Song -> playerViewModel.play(nextSong) } }

        val tabState = rememberSaveableStateHolder()
        // This source holds only the true moving page and Header. Persistent chrome is painted
        // later as a sibling, so its blur cannot recursively sample itself.
        Box(
            Modifier
                .fillMaxSize()
                .nestedScroll(dockScrollConnection)
                .xvoxBlurSource(shellContentSky)
                .prismalGlassLayer(prismalBackdrop)
        ) {
            // Keep the shell inset stable through AnimatedContent so the outgoing page and Header
            // remain locked together during a route motion. Settings itself intentionally consumes
            // only the status-bar inset and therefore never reserves a duplicate Header.
            CompositionLocalProvider(
                LocalXvoxTopInset provides sharedHeaderHeight,
                LocalXvoxBottomInset provides bottomInset
            ) {
            AnimatedContent(
                targetState = destination,
                transitionSpec = {
                    val forward = (initialState == XvoxDestination.HOME && targetState == XvoxDestination.SEARCH) ||
                        targetState == XvoxDestination.SETTINGS
                    val dir = if (forward) 1 else -1
                    // Both pages travel one full width on the same spec, so they push together
                    // without exposing a gap between the opaque tab surfaces.
                    val spec = tween<IntOffset>(340, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                    (slideInHorizontally(spec) { fullWidth -> fullWidth * dir } togetherWith
                        slideOutHorizontally(spec) { fullWidth -> -fullWidth * dir })
                        .using(null)
                },
                label = "sharedHeaderRouteBodies",
                modifier = Modifier.fillMaxSize()
            ) { targetDestination ->
                tabState.SaveableStateProvider(targetDestination.name) {
                    TabSurface {
                        when (targetDestination) {
                            XvoxDestination.HOME -> {
                                HomeScreen(
                                    currentSongId = player.currentSongId,
                                    isPlaying = player.isPlaying,
                                    homeResetKey = homeResetKey,
                                    scrollResetKey = homeScrollResetKey,
                                    detailExitKey = homeDetailExitKey,
                                    selectedPlaylistId = hoistedSelectedPlaylistId,
                                    onSelectedPlaylistIdChange = homePlaylistSelectionCallback,
                                    onActiveDetailModeChange = { activeHomeDetailMode = it },
                                    onQueueReady = queueReadyCallback,
                                    onPlay = homePlayCallback,
                                    playerViewModel = playerViewModel,
                                    onScrollProgress = homeScrollProgressCallback
                                )
                            }
                            XvoxDestination.SEARCH -> {
                                SearchScreen(
                                    homeViewModel = homeViewModel,
                                    playerViewModel = playerViewModel,
                                    topResetKey = searchTopResetKey,
                                    baseResetKey = searchBaseResetKey,
                                    onPlaylistSelected = { playlistId ->
                                        hoistedSelectedPlaylistId = playlistId
                                        returnToHome(resetScroll = true)
                                    },
                                    onScrollProgress = { _, travelledPx ->
                                        if (destination == XvoxDestination.SEARCH) {
                                            // Refresh the shared capture directly with Search's
                                            // scrolling list; no extra shell state is needed.
                                            shellContentSky.invalidate()
                                            searchHeaderScrollPx = travelledPx
                                        }
                                    }
                                )
                            }
                            XvoxDestination.SETTINGS -> {
                                SettingsScreen(
                                    homeViewModel = homeViewModel,
                                    settingsViewModel = settingsViewModel,
                                    topResetKey = settingsTopResetKey,
                                    baseResetKey = settingsBaseResetKey
                                )
                            }
                        }
                    }
                }
            }
        }

        // Keep this one shell Header mounted through a Now Playing round-trip. The full player is
        // drawn later and covers it while open, but retaining the composed Header means closing
        // the player reveals the same live surface immediately instead of remounting a blank or
        // stale off-screen header for a frame.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .graphicsLayer { translationY = sharedHeaderTranslationY }
                .zIndex(8f)
        ) {
            sharedShellHeader()
        }
        }

        val currentSongId = player.currentSongId
        // Keep both player surfaces measured below the bottom boundary during a handoff. Their
        // entry gates remain closed until the preceding surface reaches its terminal frame, so
        // there is no visual overlap and no composition-sized blank gap between them.
        val miniVisibleBase = player.miniPlayerVisible && currentSongId != null && player.queue.isNotEmpty()
        val miniSurfacePrepared = currentSongId != null && player.queue.isNotEmpty() &&
            (player.miniPlayerVisible || player.nowPlayingPrepared || player.nowPlayingVisible)
        // Keep the navigation host mounted at its ordinary shell/root position through both
        // directions of the player handoff. Now Playing is always painted above it, so the bar is
        // physically underneath the moving player instead of becoming foreground chrome.
        // Settings uses an intentional route handoff: the card stays visible through the first
        // part of the incoming Settings motion, then descends above that page rather than leaving
        // before it appears or remaining mounted after it settles.
        val settingsMiniExit = destination == XvoxDestination.SETTINGS && miniVisibleBase
        val miniVisible = miniVisibleBase && destination != XvoxDestination.SETTINGS
        // Pre-mount Now Playing below the viewport once the mini player has been idle for a moment.
        // The heavy first composition then never competes with the mini player's own travel, so
        // tap / swipe-up open is pure animation (this was the stutter on every open).
        LaunchedEffect(miniVisible, player.nowPlayingPrepared) {
            if (miniVisible && !player.nowPlayingPrepared) {
                kotlinx.coroutines.delay(900)
                playerViewModel.prepareNowPlaying()
            }
        }
        val dockTarget = dockCompact && miniVisible && !isLandscape &&
            destination != XvoxDestination.SETTINGS && !player.nowPlayingVisible
        val dockProgress = androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (dockTarget) 1f else 0f,
            animationSpec = tween(420, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, 0f, 1f)),
            label = "navDock"
        )
        val dockVisible by remember { derivedStateOf { dockProgress.value > .01f } }
        val barVisible by remember { derivedStateOf { dockProgress.value < .5f } }
        LaunchedEffect(destination) { dockCompact = false }
        var landscapeQuickActionsVisible by remember(currentSongId) { mutableStateOf(false) }
        LaunchedEffect(miniVisible) {
            if (!miniVisible) landscapeQuickActionsVisible = false
        }

        if (isLandscape) {
            // In landscape the compact shell owns the Mini Player directly rather than through the
            // portrait host. Preserve the same fixed keyboard-only −12dp lift here.
            val landscapeImeAboveNav = (
                WindowInsets.ime.getBottom(density) - WindowInsets.navigationBars.getBottom(density)
            ).coerceAtLeast(0)
            // Ignore the tiny residual IME inset during keyboard close, so landscape returns
            // directly to its normal lane rather than lingering a few pixels too high.
            val landscapeImeVisible = WindowInsets.isImeVisible &&
                landscapeImeAboveNav > with(density) { 48.dp.roundToPx() }
            val landscapeKeyboardOffset = if (landscapeImeVisible) (-12).dp else 0.dp
            if (landscapeQuickActionsVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { landscapeQuickActionsVisible = false } }
                )
            }
            // Landscape Mode: Miniplayer and Navbar in one single balanced bottom row
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 9.dp)
                    .zIndex(10f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) row@ {
                if (miniSurfacePrepared && currentSongId != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(122.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Settings begins its route arrival before this card moves. Its delayed
                        // shell exit then slides the visible card below the lane in parallel with
                        // the page, instead of leaving an already-open Settings surface empty.
                        this@row.AnimatedVisibility(
                            visible = miniSurfacePrepared && destination != XvoxDestination.SETTINGS,
                            enter = androidx.compose.animation.EnterTransition.None,
                            exit = if (settingsMiniExit) {
                                slideOutVertically(
                                    targetOffsetY = { it + with(density) { 18.dp.roundToPx() } },
                                    animationSpec = tween(260, delayMillis = 72)
                                ) + fadeOut(tween(150, delayMillis = 72))
                            } else {
                                androidx.compose.animation.ExitTransition.None
                            }
                        ) {
                            XvoxMiniPlayer(
                                queue = player.queue,
                                currentSongId = currentSongId,
                                currentIndex = player.currentIndex,
                                repeatMode = player.repeatMode,
                                isPlaying = player.isPlaying,
                                position = player.position,
                                duration = player.duration,
                                riseKey = player.miniPlayerRiseKey,
                                // The enclosing Settings route owns its delayed descent; do not
                                // start an independent child exit before that route is visible.
                                entranceEnabled = miniVisible || settingsMiniExit,
                                togglePlay = { playerViewModel.togglePlay() },
                                playQueueIndex = { playerViewModel.playQueueIndex(it) },
                                stopAndDismiss = { playerViewModel.stopPlayback() },
                                prepareNowPlaying = playerViewModel::prepareNowPlaying,
                                openPlayer = { playerViewModel.openNowPlaying() },
                                isLiked = currentSong?.id in homeState.likedSongIds,
                                onLike = {
                                    currentSong?.let { song ->
                                        val wasLiked = song.id in homeState.likedSongIds
                                        homeViewModel.toggleLiked(song)
                                        overlays.showP(if (wasLiked) "Removed from liked" else "Added to liked")
                                    }
                                },
                                onAddToPlaylist = { currentSong?.let(::showAddCurrentSongToPlaylist) },
                                onOpenMiniPlayerSettings = ::showMiniPlayerSettings,
                                quickActionsVisible = landscapeQuickActionsVisible,
                                onQuickActionsVisibleChange = { landscapeQuickActionsVisible = it },
                                keyboardOffsetY = landscapeKeyboardOffset,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    // Reserve the Mini Player lane even while its exit handoff is in progress.
                    // Without this 122dp placeholder the same navbar is remeasured in a shorter
                    // Row and visibly jumps downward as landscape Now Playing closes.
                    Spacer(Modifier.weight(1f).height(122.dp))
                }

                Box(
                    modifier = Modifier
                        .height(navigationBarHeight)
                        .zIndex(10f),
                    contentAlignment = Alignment.Center
                ) {
                    XvoxBottomBar(
                        selected = selectedNavTab,
                        onSelected = ::selectNavTab,
                        onSearch = { selectNavigationDestination(XvoxDestination.SEARCH) },
                        searchSelected = destination == XvoxDestination.SEARCH,
                        pillActive = destination != XvoxDestination.SEARCH
                    )
                }
            }
        } else {
            // Portrait Mode: Stacked layout
            val miniBackdrop = top.yukonga.miuix.kmp.blur.rememberLayerBackdrop()
            androidx.compose.runtime.CompositionLocalProvider(
                com.xvox.music.core.ui.blur.LocalXvoxMiniBackdrop provides miniBackdrop
            ) {
            XvoxShellMiniPlayerHost(
                // Now Playing retains a prepared below-screen surface. Settings instead keeps
                // this card visible for the first route frames, then lets its host descend above
                // the arriving Settings surface.
                visible = miniSurfacePrepared && destination != XvoxDestination.SETTINGS,
                settingsExit = settingsMiniExit,
                currentSongId = if (miniSurfacePrepared) currentSongId else null,
                queue = player.queue,
                currentIndex = player.currentIndex,
                repeatMode = player.repeatMode,
                isPlaying = player.isPlaying,
                position = player.position,
                duration = player.duration,
                riseKey = player.miniPlayerRiseKey,
                entranceEnabled = miniVisible || settingsMiniExit,
                onTogglePlay = { playerViewModel.togglePlay() },
                onPlayQueueIndex = { playerViewModel.playQueueIndex(it) },
                onStopAndDismiss = { playerViewModel.stopPlayback() },
                onPrepareNowPlaying = playerViewModel::prepareNowPlaying,
                onOpenPlayer = { playerViewModel.openNowPlaying() },
                isLiked = currentSong?.id in homeState.likedSongIds,
                onLike = {
                    currentSong?.let { song ->
                        val wasLiked = song.id in homeState.likedSongIds
                        homeViewModel.toggleLiked(song)
                        overlays.showP(if (wasLiked) "Removed from liked" else "Added to liked")
                    }
                },
                onAddToPlaylist = { currentSong?.let(::showAddCurrentSongToPlaylist) },
                onOpenMiniPlayerSettings = ::showMiniPlayerSettings,
                navigationBarHeight = navigationBarHeight,
                // Glass navbar is see-through: keep the card above it so it visibly slides down
                // past the navbar exactly like the default (blur off) handoff.
                aboveNavbar = com.xvox.music.core.ui.chrome.LocalXvoxChromeStyle.current.let {
                    it.glassBlurEnabled && it.glassBlurIntensity > .001f
                },
                dock = { dockProgress.value },
                dockLaneBottom = XvoxDockGeometry.laneBottomFor(chrome.navigationBarOffsetY),
                dockLane = navigationBarHeight
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = XvoxMiniPlayerPlacement.navigationHostBottom)
                    .zIndex(10f)
            ) {
                if (barVisible) {
                    XvoxBottomBar(
                        selected = selectedNavTab,
                        onSelected = ::selectNavTab,
                        onSearch = { selectNavigationDestination(XvoxDestination.SEARCH) },
                        searchSelected = destination == XvoxDestination.SEARCH,
                        pillActive = destination != XvoxDestination.SEARCH,
                        modifier = Modifier.graphicsLayer { alpha = (1f - dockProgress.value * 2f).coerceIn(0f, 1f) }
                    )
                }
            }
            if (dockVisible) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().zIndex(10f)) {
                    XvoxDockPieces(
                        progress = { dockProgress.value },
                        homeSelected = destination != XvoxDestination.SEARCH,
                        leftIconRes = selectedNavTab.icon,
                        searchSelected = destination == XvoxDestination.SEARCH,
                        onHome = { selectNavTab(selectedNavTab) },
                        onSearch = { selectNavigationDestination(XvoxDestination.SEARCH) },
                        laneHeight = navigationBarHeight,
                        laneBottom = XvoxDockGeometry.laneBottomFor(chrome.navigationBarOffsetY)
                    )
                }
            }
            }
        }

        // Fixed floating controls: profile button (top right) and Album options (top left). No header background.
        if (destination != XvoxDestination.SETTINGS) {
            Box(Modifier.align(Alignment.TopCenter).zIndex(9f)) {
                com.xvox.music.shell.XvoxShellFloatingControls(
                    profile = homeState.profile,
                    libraryMode = homeState.libraryMode,
                    albumOptionsVisible = destination == XvoxDestination.HOME &&
                        navTabForState == com.xvox.music.core.ui.navigation.XvoxNavTab.ALBUM,
                    onRecentClick = { openLibraryTab(com.xvox.music.features.playlist.XvoxHomeLibraryMode.RECENT) },
                    onLikedClick = { openLibraryTab(com.xvox.music.features.playlist.XvoxHomeLibraryMode.LIKED) },
                    onPlaylistClick = { openLibraryTab(com.xvox.music.features.playlist.XvoxHomeLibraryMode.PLAYLISTS) },
                    onAlbumsClick = { openLibraryTab(com.xvox.music.features.playlist.XvoxHomeLibraryMode.ALBUMS) },
                    onOpenSettings = { selectNavigationDestination(XvoxDestination.SETTINGS) },
                    onEditProfile = ::showProfileEditor,
                    onRefresh = ::showRefreshOverlay
                )
            }
        }

        // Selection rail: above the mini player, navbar and every page, outside the blur source.
        overlays.railContent?.let { rail ->
            Box(Modifier.fillMaxSize().zIndex(30f)) {
                CompositionLocalProvider(LocalXvoxShellContentSky provides shellContentSky) {
                    if (!player.nowPlayingVisible) rail()
                }
            }
        }

        AnimatedVisibility(
            // Prepare it below the screen as the Mini Player starts moving down. Its own entry
            // gate opens only after that Mini Player reaches the terminal bottom frame.
            visible = player.nowPlayingPrepared && currentSong != null,
            enter = androidx.compose.animation.EnterTransition.None,
            exit = androidx.compose.animation.ExitTransition.None,
            // Keep the Header and normal-position navbar composed underneath for a clean return.
            // The player surface remains above them during both travel directions; once full-screen
            // it may naturally cover them, but neither shell surface is removed for the handoff.
            modifier = Modifier.fillMaxSize().zIndex(20f)
        ) {
            val playingSong = currentSong ?: return@AnimatedVisibility

            // Queue page: scrolling the player up (or any Queue button) slides the whole player off the
            // top of the screen and the queue page rises in behind it.
            var queuePageOpen by remember { mutableStateOf(false) }
            val queueP by androidx.compose.animation.core.animateFloatAsState(
                if (queuePageOpen) 1f else 0f,
                androidx.compose.animation.core.tween(380, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, 0f, 1f)),
                label = "queuePageP"
            )
            LaunchedEffect(player.nowPlayingVisible) { if (!player.nowPlayingVisible) queuePageOpen = false }
            Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationY = -queueP * size.height }) {
            com.xvox.music.core.design.theme.ProvideXvoxNowPlayingChrome {
                XvoxNowPlaying(
                    song = playingSong,
                    queue = player.queue,
                    queueOccurrenceIds = player.queueOccurrenceIds,
                    currentIndex = player.currentIndex,
                    isPlaying = player.isPlaying,
                    position = player.position,
                    duration = player.duration,
                    entranceEnabled = player.nowPlayingVisible,
                    onClose = { playerViewModel.closeNowPlaying() },
                    onDismissStart = { playerViewModel.beginNowPlayingDismissal() },
                    displayMode = nowPlayingDisplayMode,
                    onDisplayModeChange = { nowPlayingDisplayMode = it },
                    onTogglePlay = { playerViewModel.togglePlay() },
                    // Now Playing commits the cover selected on button release.
                    onPlayQueueIndex = { playerViewModel.playQueueIndex(it, keepPlayingState = true) },
                    onSeek = { playerViewModel.seekTo(it) },
                    isLiked = playingSong.id in homeState.likedSongIds,
                    onToggleLiked = {
                        val wasLiked = playingSong.id in homeState.likedSongIds
                        homeViewModel.toggleLiked(playingSong)
                        overlays.showP(if (wasLiked) "Removed from liked" else "Added to liked")
                    },
                    onTimer = ::showTimerBox,
                    onQueue = { queuePageOpen = true },
                    onInfo = {
                        overlays.hideBox()
                        val infoState = androidx.compose.runtime.mutableStateOf(com.xvox.music.features.home.quickSongInfo(playingSong))
                        overlays.showBox(
                            title = "Song info",
                            bottomAction = {
                                XvoxTransactionalFooterActions(
                                    onCancel = overlays::hideBox,
                                    onOkay = overlays::hideBox
                                )
                            }
                        ) { SongInfoBox(info = infoState.value) }
                        homeViewModel.loadInfo(playingSong) { info -> infoState.value = info }
                    },
                    onShare = {
                        XvoxSongActions.share(context, playingSong)
                    },
                    onMore = {
                        showAddCurrentSongToPlaylist(playingSong)
                    },
                    onStarPlaylist = {
                        showAddCurrentSongToPlaylist(playingSong)
                    },
                    isShuffleEnabled = player.isShuffleEnabled,
                    repeatMode = player.repeatMode,
                    onToggleShuffle = { playerViewModel.toggleShuffle() },
                    onToggleRepeat = { playerViewModel.toggleRepeat() },
                    shuffleMethod = player.shuffleMethod,
                    repeatTimesLeft = player.repeatTimesLeft,
                    abLoopStartMs = player.abLoopStartMs,
                    abLoopEndMs = player.abLoopEndMs,
                    onApplyShuffleMethod = { playerViewModel.applyShuffleMethod(it) },
                    onSetRepeatSong = { playerViewModel.setRepeatSong(it) },
                    onSetRepeatPlain = { playerViewModel.setRepeatPlain(it) },
                    onSetAbLoop = { a, b -> playerViewModel.setAbLoop(a, b) },
                    playerStyle = player.playerStyle,
                    sleepTimerProgress = player.sleepTimerProgress,
                    playingSource = player.playingSource,
                    isInPlaylist = isInPlaylist,
                    actionPageIndex = nowPlayingActionsPage,
                    onActionPageChange = { nowPlayingActionsPage = it },
                    settingsViewModel = settingsViewModel
                )
            }
            }
            // The queue page rises from the bottom while the player leaves through the top.
            if (queueP > .001f) {
                Box(Modifier.fillMaxSize().graphicsLayer { translationY = (1f - queueP) * size.height }) {
                    com.xvox.music.shell.XvoxQueuePage(
                        playerViewModel = playerViewModel,
                        onClose = { queuePageOpen = false }
                    )
                }
            }
            }
        }
    }
    }
}


/** Shared fixed-footer button language used by transactional profile and chrome editors. */
@Composable
private fun ProfileSheetFooterButton(
    text: String,
    primary: Boolean,
    /** Retained for source-compatible call sites; all transactional footer actions are rounded. */
    @Suppress("UNUSED_PARAMETER") rectangular: Boolean = false,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = XvoxTheme.colors
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .requiredHeight(40.dp)
            // Sheet/footer actions remain ordinary material buttons. They deliberately never
            // sample a live Sky, even when the surrounding box is glass.
            .clip(shape)
            .background(
                when {
                    primary && enabled -> colors.primaryAccent
                    else -> colors.cardElevated
                }
            )
            .border(
                width = .8.dp,
                color = if (primary && enabled) Color.Transparent else colors.cardBorder.copy(alpha = .80f),
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Text(
            text = text,
            color = when {
                primary && enabled -> colors.background
                enabled -> colors.primaryText
                else -> colors.mutedText
            },
            fontSize = 12.sp,
            fontWeight = if (primary) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold
        )
    }
}

@Composable
private fun TabSurface(content: @Composable () -> Unit) {
    // The root source paints the one true visible app backdrop. Keeping tab bodies transparent
    // avoids drawing/decoding a second wallpaper, keeps page cards tied to the real background,
    // and lets the shell-content Sky see the same moving surface the user sees.
    Box(Modifier.fillMaxSize()) { content() }
}


/** Mini/navbar editors hold a local copy; never let it overwrite header or background settings. */
private fun com.xvox.music.core.ui.chrome.XvoxChromeStyle.keepingGlobalsFrom(
    cur: com.xvox.music.core.ui.chrome.XvoxChromeStyle
) = copy(
    headerBgAlpha = cur.headerBgAlpha,
    headerBorder = cur.headerBorder,
    headerBorderAlpha = cur.headerBorderAlpha,
    headerDimEnabled = cur.headerDimEnabled,
    headerDimAmount = cur.headerDimAmount,
    bgBlur = cur.bgBlur,
    bgStyle = cur.bgStyle,
    bgColors = cur.bgColors,
    bgImageBlur = cur.bgImageBlur,
    bgGradStyle = cur.bgGradStyle,
    bgGradAngle = cur.bgGradAngle,
    bgGradSpread = cur.bgGradSpread
)
