// EXACT CODE REPLACE KARO (poori file) - koi extra kaam nahi. Path: app/src/main/java/com/xvox/music/features/home/HomeScreen.kt
package com.xvox.music.features.home

import com.xvox.music.core.design.theme.XvoxTheme
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import android.app.Activity
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xvox.music.R
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.components.XvoxImageCropDialog
import com.xvox.music.core.ui.navigation.LocalXvoxBottomInset
import com.xvox.music.core.ui.navigation.LocalXvoxTopInset
import com.xvox.music.core.ui.overlay.LocalXvoxOverlayController
import com.xvox.music.data.preferences.UserPreferencesRepository
import com.xvox.music.data.preferences.XvoxPlaylist
import com.xvox.music.features.artist.ArtistInfoBox
import com.xvox.music.features.artist.ArtistInfoHeaderArtwork
import com.xvox.music.features.artist.XvoxArtist
import com.xvox.music.features.artist.XvoxArtistGrid
import com.xvox.music.features.home.allsongs.XvoxMosaicPagePlan
import com.xvox.music.features.home.allsongs.allSongsGridItems
import com.xvox.music.features.home.allsongs.buildMosaicPagePlans
import com.xvox.music.features.home.recent.XvoxRecentlyPlayedSection
import com.xvox.music.features.playlist.XvoxHomeLibraryMode
import com.xvox.music.features.sourcemode.XvoxSourceMode
import com.xvox.music.player.playback.MainPlayerViewModel
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun HomeScreen(
    currentSongId: Long?,
    isPlaying: Boolean,
    homeResetKey: Long = 0L,
    scrollResetKey: Long = 0L,
    /** Incremented by the shell when an active Artists/Playlists header pill returns to its list. */
    detailExitKey: Long = 0L,
    selectedPlaylistId: String? = null,
    onSelectedPlaylistIdChange: ((String?) -> Unit)? = null,
    /** Lets the shell distinguish a lifted library pill from a detail page beneath that pill. */
    onActiveDetailModeChange: (XvoxHomeLibraryMode?) -> Unit = {},
    onQueueReady: (List<Song>) -> Unit,
    onPlay: (Song) -> Unit,
    playerViewModel: MainPlayerViewModel = viewModel(),
    viewModel: HomeViewModel = viewModel(),
    /** Reports the active list position to the one Header owned by XvoxMainShell. */
    onScrollProgress: (Int, Int) -> Unit = { _, _ -> },
    /** Reports the list that is on screen, so a host can drive scroll-linked chrome from it. */
    onActiveListState: (androidx.compose.foundation.lazy.LazyListState) -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    // Home only needs this one flag to hide its selection rail beneath Now Playing. Collecting the
    // whole fast-progress player state used to recompose every visible All Songs tile on each
    // playback tick, which made a four-column fling feel behind the finger.
    val nowPlayingVisible by playerViewModel.state
        .map { it.nowPlayingVisible }
        .distinctUntilChanged()
        .collectAsState(initial = false)
    val overlays = LocalXvoxOverlayController.current
    val context = LocalContext.current
    val materialStyle = com.xvox.music.core.design.kit.xvoxUsesExpressive()
    val iosStyle = com.xvox.music.core.design.kit.xvoxUsesGlass()
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    var internalSelectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    val effectiveSelectedPlaylistId = if (onSelectedPlaylistIdChange != null) selectedPlaylistId else internalSelectedPlaylistId

    fun setSelectedPlaylistId(value: String?) {
        if (onSelectedPlaylistIdChange != null) onSelectedPlaylistIdChange(value)
        else internalSelectedPlaylistId = value
    }

    val prefs = remember { UserPreferencesRepository(context) }
    // Without the audio permission MediaStore returns nothing, so Home can only ever be empty.
    // Ask once on arrival, then leave a card that always works.
    val audioPermission = if (android.os.Build.VERSION.SDK_INT >= 33)
        android.Manifest.permission.READ_MEDIA_AUDIO else android.Manifest.permission.READ_EXTERNAL_STORAGE
    var audioGranted by remember {
        mutableStateOf(
            androidx.core.content.ContextCompat.checkSelfPermission(context, audioPermission) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionAsked by rememberSaveable { mutableStateOf(false) }
    val audioPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioGranted = granted
        if (granted) viewModel.refresh()
    }
    LaunchedEffect(Unit) {
        if (!audioGranted && !permissionAsked) {
            permissionAsked = true
            audioPermissionLauncher.launch(audioPermission)
        }
    }
    val config by viewModel.homePresentation.collectAsState()
    // Top songs: play counts from the preferences store, resolved against the current library so a
    // deleted song cannot leave a hole in the row.
    val playCounts by prefs.playCounts.collectAsState(initial = emptyMap())
    val deckSeed = remember { System.nanoTime() }
    val topSongs = remember(state.songs, playCounts) {
        // Ten cards for the Atelier deck: most played first, then the rest of the library.
        // Drawn from the 25 most played, in an order that is new every time Home is opened.
        val rng = kotlin.random.Random(deckSeed)
        val played = state.songs
            .filter { (playCounts[it.id] ?: 0) > 0 }
            .sortedByDescending { playCounts[it.id] ?: 0 }
            .take(25)
            .shuffled(rng)
            .take(10)
        if (played.size >= 10) played
        else played + state.songs.filter { s -> played.none { it.id == s.id } }.shuffled(rng).take(10 - played.size)
    }
    val likedArtistNames by viewModel.likedArtists.collectAsState()
    val likedPlaylistIds by viewModel.likedPlaylistIds.collectAsState()

    var showArtistInfo by remember { mutableStateOf<XvoxArtist?>(null) }
    var croppingArtistPhotoFor by remember { mutableStateOf<Pair<String, Uri>?>(null) }

    val artistPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && showArtistInfo != null) {
            croppingArtistPhotoFor = showArtistInfo!!.name to uri
        }
    }

    if (croppingArtistPhotoFor != null) {
        XvoxImageCropDialog(
            sourceUri = croppingArtistPhotoFor!!.second,
            isCircle = false,
            onCropped = { croppedUri ->
                viewModel.setArtistPhoto(croppingArtistPhotoFor!!.first, croppedUri)
                croppingArtistPhotoFor = null
                showArtistInfo = null
                overlays.hideBox()
                overlays.showP("Artist photo updated")
            },
            onDismiss = { croppingArtistPhotoFor = null }
        )
    }

    val artists = remember(state.songs, state.customArtistImages, state.hiddenArtists, state.artistRenames) {
        val songsWithRenames = state.songs.map { song ->
            val renamed = state.artistRenames[song.artist]
            if (renamed != null) song.copy(artist = renamed) else song
        }
        songsWithRenames
            .filterNot { it.artist in state.hiddenArtists }
            .groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .map { (artistName, songList) ->
                val cover = songList.firstOrNull { it.artworkUri != null } ?: songList.firstOrNull()
                XvoxArtist(
                    name = artistName,
                    songs = songList,
                    coverSong = cover,
                    customImageUri = state.customArtistImages[artistName]
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    // Albums = device folders. Same grid component as Artists; opening one lists its songs in place.
    val albums = remember(state.songs) {
        state.songs
            .groupBy { it.folderName.ifBlank { "Unknown album" } }
            .map { (folder, songList) ->
                XvoxArtist(
                    name = folder,
                    songs = songList,
                    coverSong = songList.firstOrNull { it.artworkUri != null } ?: songList.firstOrNull(),
                    customImageUri = null
                )
            }
            .sortedBy { it.name.lowercase() }
    }
    var selectedAlbumName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedAlbum = remember(selectedAlbumName, albums) {
        selectedAlbumName?.let { name -> albums.firstOrNull { it.name == name } }
    }
    var selectedArtistName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedArtist = remember(selectedArtistName, artists) {
        selectedArtistName?.let { name -> artists.firstOrNull { it.name.equals(name, ignoreCase = true) } }
    }

    // Song selection is intentionally independent from outer Artist / Playlist collection
    // selection. A selected artist/playlist receives its own accent outline and actions; opening
    // its detail then begins a fresh song-only selection context.
    var selectedSongIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedArtistNames by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedPlaylistIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectionLibraryMode by remember { mutableStateOf(state.libraryMode) }
    var selectionCategoryName by remember { mutableStateOf<String?>(null) }
    val isSongSelectionMode = selectedSongIds.isNotEmpty()
    val isArtistSelectionMode = selectedArtistNames.isNotEmpty()
    val isPlaylistSelectionMode = selectedPlaylistIds.isNotEmpty()
    val isSelectionMode = isSongSelectionMode || isArtistSelectionMode || isPlaylistSelectionMode
    var pendingDeleteSongs by remember { mutableStateOf<List<Song>>(emptyList()) }

    // Artist options are deliberately hosted by the app-wide overlay, not by Home's content tree.
    // That host is composed after the mini-player and navigation shell, so a long-press sheet
    // always remains above both persistent layers.
    fun showArtistOptions(artist: XvoxArtist) {
        showArtistInfo = artist
        fun artistSongs() = artist.songs.map { it.copy(source = artist.name) }
        // Full artist sheet (grid columns, hide text, ...) stays reachable from the held menu.
        fun showArtistSettings() {
            overlays.showBox(
                title = artist.name,
                headerLeadingContent = { ArtistInfoHeaderArtwork(artist) },
                onDismiss = { showArtistInfo = null }
            ) {
                ArtistInfoBox(
                    artist = artist,
                    hideText = config.artistHideText,
                    liked = artist.name in likedArtistNames,
                    onToggleLiked = { viewModel.toggleLikedArtist(artist.name) },
                    columns = config.artistColumns,
                    onColumnsChange = { viewModel.setArtistColumns(it) },
                    onHideTextChange = { viewModel.setArtistHideText(it) },
                    onDismiss = overlays::hideBox,
                    onPlayNext = {
                        val message = playerViewModel.playNextInQueue(artistSongs())
                        overlays.showP(if (message.isNotBlank()) message else "Playing by ${artist.name}")
                    },
                    onAddToQueue = { showMultiAddToQueueOverlay(overlays, playerViewModel, artistSongs()) },
                    onSelectArtist = {
                        selectedSongIds = emptySet()
                        selectedPlaylistIds = emptySet()
                        selectedArtistNames = setOf(artist.name)
                        selectionCategoryName = "Artists"
                        selectionLibraryMode = XvoxHomeLibraryMode.ARTISTS
                    },
                    onHideArtist = {
                        viewModel.hideArtist(artist.name)
                        overlays.showP("${artist.name} hidden")
                    }
                )
            }
        }

        // Held-item menu: the artist lifts off the blurred page and its actions hang beneath it.
        overlays.showBox(
            title = artist.name,
            onDismiss = { showArtistInfo = null },
            presentation = com.xvox.music.core.ui.overlay.XvoxBoxPresentation.HELD
        ) {
            val liveLiked by viewModel.likedArtists.collectAsState()
            val liked = artist.name in liveLiked
            XvoxHeldActionsBox(
                title = artist.name,
                subtitle = "${artist.songs.size} songs",
                coverCircle = false,
                cover = { m ->
                    XvoxSongArtwork(
                        artwork = artist.customImageUri
                            ?.takeIf { it.isNotBlank() }
                            ?.let(android.net.Uri::parse)
                            ?: artist.coverSong?.artworkUri,
                        fallbackSeed = artist.coverSong?.id?.hashCode() ?: artist.name.hashCode(),
                        requestSize = 384,
                        modifier = m
                    )
                },
                actions = listOf(
                    XvoxHeldAction("Play next", R.drawable.ic_xvox_play) {
                        val message = playerViewModel.playNextInQueue(artistSongs())
                        overlays.showP(if (message.isNotBlank()) message else "Playing by ${artist.name}")
                    },
                    XvoxHeldAction("Add to queue", R.drawable.ic_xvox_queue) {
                        showMultiAddToQueueOverlay(overlays, playerViewModel, artistSongs())
                    },
                    XvoxHeldAction("Select", R.drawable.ic_xvox_check) {
                        overlays.hideBox()
                        selectedSongIds = emptySet()
                        selectedPlaylistIds = emptySet()
                        selectedArtistNames = setOf(artist.name)
                        selectionCategoryName = "Artists"
                        selectionLibraryMode = XvoxHomeLibraryMode.ARTISTS
                    },
                    XvoxHeldAction(
                        if (liked) "Unlike" else "Like",
                        if (liked) R.drawable.ic_xvox_heart else R.drawable.ic_xvox_heart_outline
                    ) { viewModel.toggleLikedArtist(artist.name) },
                    XvoxHeldAction("Artist settings", R.drawable.ic_xvox_settings) { showArtistSettings() },
                    XvoxHeldAction("Hide artist", R.drawable.ic_xvox_delete, destructive = true) {
                        viewModel.hideArtist(artist.name)
                        overlays.hideBox()
                        overlays.showP("${artist.name} hidden")
                    }
                )
            )
        }
    }

    // A selection rail is contextual to the underlying Home surface. Once Now Playing has covered
    // that surface and is subsequently closed, return Home in its normal non-selection state.
    var selectionWasCoveredByNowPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(nowPlayingVisible) {
        if (nowPlayingVisible) {
            selectionWasCoveredByNowPlaying = true
        } else if (selectionWasCoveredByNowPlaying) {
            selectedSongIds = emptySet()
            selectedArtistNames = emptySet()
            selectedPlaylistIds = emptySet()
            selectionCategoryName = null
            selectionWasCoveredByNowPlaying = false
        }
    }

    val selectedPlaylist = effectiveSelectedPlaylistId?.let { id ->
        state.playlists.firstOrNull { it.id == id }
    }

    // A header pill selected while its own detail is open returns to that list without dropping
    // the library-mode lift/accent. The shell supplies this key rather than forcing a route reset.
    LaunchedEffect(detailExitKey) {
        if (detailExitKey > 0L) {
            selectedArtistName = null
            selectedAlbumName = null
            setSelectedPlaylistId(null)
        }
    }
    val latestDetailModeChange by rememberUpdatedState(onActiveDetailModeChange)
    LaunchedEffect(selectedArtistName, selectedAlbumName, effectiveSelectedPlaylistId) {
        latestDetailModeChange(
            when {
                selectedArtistName != null -> XvoxHomeLibraryMode.ARTISTS
                selectedAlbumName != null -> XvoxHomeLibraryMode.ALBUMS
                effectiveSelectedPlaylistId != null -> XvoxHomeLibraryMode.PLAYLISTS
                else -> null
            }
        )
    }

    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingDeleteSongs.isNotEmpty()) {
            pendingDeleteSongs.forEach { playerViewModel.removeFromQueue(it.id) }
            val count = pendingDeleteSongs.size
            viewModel.refresh()
            overlays.showP("$count ${if (count == 1) "song" else "songs"} deleted from device")
        }
        pendingDeleteSongs = emptyList()
    }

    val activeAllSongsColumns = config.columnsFor(isLandscape)
    // Flowing Home pages deliberately stay viewport-sized. This prevents one tall grid item from
    // composing dozens of cover loaders during a fling; the artwork decode size remains unchanged.
    val flowingPageLimit = if (config.direction == "horizontal") null
    // Keep vertical pages deliberately shallow: only the cards around the viewport are composed
    // during a fling, while the exact same 256px/512px artwork request classes are prefetched.
    // Keep every normal vertical page on a full row boundary. In particular, six columns need
    // twelve items for two complete rows; the old ten-item cap produced a recurring 6 + 4 pattern.
    // A page must always be a whole number of rows. With 7+ columns (typical in landscape) two rows
    // exceed the old 12-item cap and the second row came out short, so those use one row per page.
    else activeAllSongsColumns * (if (activeAllSongsColumns >= 7) 1 else 2)
    val plans = remember(state.songs, config.style, config.rows, config.direction, activeAllSongsColumns, flowingPageLimit) {
        buildMosaicPagePlans(
            state.songs,
            config.rows.coerceIn(3, 10),
            config.style == "uniform",
            config.style == "mosaic1",
            cols = activeAllSongsColumns,
            maxSongsPerPage = flowingPageLimit
        )
    }
    val likedSongs = remember(state.songs, state.likedSongIds) { state.songs.filter { it.id in state.likedSongIds } }
    val songsById = remember(state.songs) { state.songs.associateBy { it.id } }
    val playlistContents = remember(songsById, state.playlists) {
        state.playlists.associate { it.id to it.songIds.mapNotNull(songsById::get) }
    }

    // Recent history is allowed to update immediately in storage, but the page currently being
    // read remains visually stable. Capture its order when entering Recent and reveal updates only
    // after navigating away, so an advancing/paused player never makes cards jump under a finger.
    var frozenRecentPageSongs by remember { mutableStateOf<List<Song>?>(null) }
    LaunchedEffect(state.libraryMode) {
        frozenRecentPageSongs = if (state.libraryMode == XvoxHomeLibraryMode.RECENT) {
            state.recentlyPlayed.toList()
        } else {
            null
        }
    }
    val visibleRecentPageSongs = if (state.libraryMode == XvoxHomeLibraryMode.RECENT) {
        frozenRecentPageSongs ?: state.recentlyPlayed
    } else {
        state.recentlyPlayed
    }

    LaunchedEffect(state.songs, artists, state.playlists) {
        selectedSongIds = selectedSongIds.intersect(state.songs.mapTo(HashSet()) { it.id })
        selectedArtistNames = selectedArtistNames.intersect(artists.mapTo(HashSet()) { it.name })
        selectedPlaylistIds = selectedPlaylistIds.intersect(state.playlists.mapTo(HashSet()) { it.id })
        if (!state.loading) onQueueReady(state.songs)
    }

    LaunchedEffect(homeResetKey) {
        if (homeResetKey > 0L) {
            selectedSongIds = emptySet()
            selectedArtistNames = emptySet()
            selectedPlaylistIds = emptySet()
            selectionCategoryName = null
            selectedArtistName = null
            setSelectedPlaylistId(null)
            viewModel.setLibraryMode(XvoxHomeLibraryMode.ALL_SONGS)
        }
    }

    LaunchedEffect(effectiveSelectedPlaylistId, state.libraryMode, selectedArtistName) {
        selectedSongIds = emptySet()
        // Navigating into a detail/page always ends the outer collection action surface. Songs
        // selected inside that detail begin a separate context with their own available actions.
        if (effectiveSelectedPlaylistId != null || selectedArtistName != null ||
            state.libraryMode != XvoxHomeLibraryMode.ARTISTS && state.libraryMode != XvoxHomeLibraryMode.PLAYLISTS
        ) {
            selectedArtistNames = emptySet()
            selectedPlaylistIds = emptySet()
        }
        // Artist details live under the Artists destination. Clearing the selected name as soon
        // as the destination recomposes made an artist's song page appear for one frame and then
        // vanish. Only another unrelated library destination closes that detail.
        if (state.libraryMode != XvoxHomeLibraryMode.ARTISTS &&
            state.libraryMode != XvoxHomeLibraryMode.ALL_SONGS
        ) {
            selectedArtistName = null
        }
    }

    var openMood by remember { mutableStateOf<XvoxMood?>(null) }
    // The cover colour a detail page is painted in behind its list (BitChord's page wash).
    var detailWash by remember { mutableStateOf<androidx.compose.ui.graphics.Color?>(null) }
    BackHandler(enabled = isSelectionMode) {
        selectedSongIds = emptySet()
        selectedArtistNames = emptySet()
        selectedPlaylistIds = emptySet()
        selectionCategoryName = null
    }
    LaunchedEffect(state.libraryMode) {
        if (state.libraryMode != XvoxHomeLibraryMode.ALBUMS) selectedAlbumName = null
    }
    BackHandler(enabled = !isSelectionMode && selectedAlbum != null) { selectedAlbumName = null }
    BackHandler(enabled = !isSelectionMode && selectedArtist != null) { selectedArtistName = null }
    BackHandler(enabled = !isSelectionMode && selectedArtist == null && selectedPlaylist != null) { setSelectedPlaylistId(null) }
    BackHandler(enabled = !isSelectionMode && selectedArtist == null && selectedPlaylist == null && state.libraryMode != XvoxHomeLibraryMode.ALL_SONGS) {
        viewModel.setLibraryMode(XvoxHomeLibraryMode.ALL_SONGS)
    }

    fun openSingleSongOptions(song: Song, playlist: XvoxPlaylist? = null, recent: Boolean = false, selectionSource: XvoxHomeLibraryMode = state.libraryMode) {
        val actualSource = when {
            recent -> "Recently Played"
            playlist != null -> playlist.name
            selectedArtist != null -> selectedArtist!!.name
            selectionSource == XvoxHomeLibraryMode.LIKED -> "Liked Songs"
            song.source.isNotBlank() -> song.source
            else -> "All Songs"
        }
        val sourcedSong = song.copy(source = actualSource)

        val settingsAction: (() -> Unit)? = when {
            // Recent song options intentionally expose a gear for the persisted history capacity,
            // not the unrelated Home-layout controls used by All Songs.
            recent -> {
                {
                    overlays.showBox(title = "Recent capacity") {
                        RecentCapacityBoxContent(
                            currentCapacity = state.recentHistoryCapacity,
                            onSelect = { capacity ->
                                viewModel.setRecentHistoryCapacity(capacity)
                                overlays.hideBox()
                                overlays.showP("Recent history: ${com.xvox.music.data.preferences.XvoxRecentHistoryCapacity.label(capacity)}")
                            }
                        )
                    }
                }
            }
            selectionSource == XvoxHomeLibraryMode.LIKED -> null
            playlist != null -> {
                {
                    showPlaylistActions(
                        overlays = overlays,
                        viewModel = viewModel,
                        playlist = playlist,
                        onSelect = {
                            val plSongs = viewModel.playlistSongs(playlist)
                            selectedSongIds = plSongs.map { it.id }.toSet()
                            selectionCategoryName = playlist.name
                            selectionLibraryMode = XvoxHomeLibraryMode.PLAYLISTS
                        },
                        onDeleted = {}
                    )
                }
            }
            selectedArtist != null -> null
            else -> {
                {
                    overlays.showBox("All Songs Layout") {
                        AllSongsLayoutBoxContent(config, viewModel)
                    }
                }
            }
        }

        showSongOptionsOverlay(
            overlays = overlays,
            context = context,
            song = sourcedSong,
            isLiked = song.id in state.likedSongIds,
            playlist = playlist,
            playlistMembership = if (playlist == null) {
                state.playlists.filter { pl -> song.id in pl.songIds }
            } else emptyList(),
            recent = recent,
            viewModel = viewModel,
            playerViewModel = playerViewModel,
            playlists = state.playlists,
            songs = state.songs,
            deleteLauncher = deleteLauncher,
            onPendingDelete = { songToDelete: Song -> pendingDeleteSongs = listOf(songToDelete) },
            onSelect = {
                selectedArtistNames = emptySet()
                selectedPlaylistIds = emptySet()
                selectionLibraryMode = selectionSource
                selectionCategoryName = actualSource
                selectedSongIds = selectedSongIds + song.id
            },
            onSectionSettings = settingsAction,
            material = materialStyle,
            ios = iosStyle
        )
    }

    fun handleSongClick(song: Song, list: List<Song>, sourceName: String) {
        if (isSelectionMode) {
            if (selectionCategoryName != null && !selectionCategoryName.equals(sourceName, ignoreCase = true)) {
                overlays.showP("You can't select from another category")
                return
            }
            selectedSongIds = if (song.id in selectedSongIds) selectedSongIds - song.id else selectedSongIds + song.id
            if (selectedSongIds.isEmpty()) {
                selectionCategoryName = null
            }
        } else {
            if (song.id == currentSongId) {
                playerViewModel.seekTo(0L)
                if (!isPlaying) playerViewModel.togglePlay()
            } else {
                viewModel.recordPlayedFromLibrary(song, currentSongId, sourceName)
                playerViewModel.playFromSource(song, list, sourceName)
            }
        }
    }

    fun handleSongLongClick(song: Song, sourceName: String) {
        if (isSelectionMode && selectionCategoryName != null && !selectionCategoryName.equals(sourceName, ignoreCase = true)) {
            overlays.showP("You can't select from another category")
            return
        }
        if (!isSelectionMode) {
            selectedArtistNames = emptySet()
            selectedPlaylistIds = emptySet()
            selectionCategoryName = sourceName
            selectedSongIds = setOf(song.id)
        } else {
            selectedSongIds = if (song.id in selectedSongIds) selectedSongIds - song.id else selectedSongIds + song.id
            if (selectedSongIds.isEmpty()) selectionCategoryName = null
        }
    }

    val selectedSongsList = remember(selectedSongIds, state.songs) {
        state.songs.filter { it.id in selectedSongIds }
    }
    val selectedArtists = remember(selectedArtistNames, artists) {
        artists.filter { it.name in selectedArtistNames }
    }
    val selectedOuterPlaylists = remember(selectedPlaylistIds, state.playlists) {
        state.playlists.filter { it.id in selectedPlaylistIds }
    }
    // The Select all rail action is deliberately source-scoped. Resolve the exact category that
    // started selection rather than falling back to the global library when a name is unfamiliar.
    val selectionScopeSongs = remember(
        selectionCategoryName,
        selectionLibraryMode,
        selectedPlaylist?.id,
        state.playlists,
        playlistContents,
        visibleRecentPageSongs,
        likedSongs,
        artists,
        state.songs
    ) {
        val category = selectionCategoryName.orEmpty()
        when {
            category.equals("All Songs", ignoreCase = true) -> state.songs
            category.equals("Recently Played", ignoreCase = true) -> visibleRecentPageSongs
            category.equals("Liked", ignoreCase = true) || category.equals("Liked Songs", ignoreCase = true) -> likedSongs
            selectedPlaylist != null && category.equals(selectedPlaylist.name, ignoreCase = true) ->
                playlistContents[selectedPlaylist.id].orEmpty()
            else -> {
                val playlist = state.playlists.firstOrNull { it.name.equals(category, ignoreCase = true) }
                when {
                    playlist != null -> playlistContents[playlist.id].orEmpty()
                    else -> {
                        val artistName = category.removePrefix("Playing by ")
                        artists.firstOrNull { it.name.equals(artistName, ignoreCase = true) }?.songs.orEmpty()
                    }
                }
            }
        }.distinctBy { it.id }
    }

    fun resolveOriginatingSongsForRecent(song: Song): Pair<List<Song>, String> {
        val src = state.recentSources[song.id]?.ifBlank { null } ?: song.source.ifBlank { "All Songs" }

        val pl = state.playlists.firstOrNull { it.name.equals(src, ignoreCase = true) }
        if (pl != null) {
            val plSongs = viewModel.playlistSongs(pl)
            if (plSongs.isNotEmpty()) return plSongs to pl.name
        }

        if (src.equals("Liked Songs", ignoreCase = true) || src.equals("Liked", ignoreCase = true)) {
            val liked = state.songs.filter { it.id in state.likedSongIds }
            if (liked.isNotEmpty()) return liked to "Liked Songs"
        }

        val art = artists.firstOrNull { it.name.equals(src, ignoreCase = true) || src.equals("Playing by ${it.name}", ignoreCase = true) }
        if (art != null && art.songs.isNotEmpty()) {
            return art.songs to "Playing by ${art.name}"
        }

        val savedQueue = playerViewModel.state.value.savedQueues.firstOrNull { it.name.equals(src, ignoreCase = true) }
        if (savedQueue != null && savedQueue.songs.isNotEmpty()) {
            return savedQueue.songs to savedQueue.name
        }

        return state.songs to (if (src.isNotBlank()) src else "All Songs")
    }

    fun androidx.compose.foundation.lazy.LazyListScope.recentSection() {
        item(key = "recent") {
            val recentSelected = if (selectionCategoryName == "Recently Played") selectedSongIds else emptySet()
            XvoxRecentlyPlayedSection(
                songs = visibleRecentPageSongs,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                transition = state.recentTransition,
                selectedSongIds = recentSelected,
                onSongClick = { song ->
                    if (isSelectionMode) handleSongLongClick(song, "Recently Played")
                    else if (song.id == currentSongId) {
                        // Recently Played is a genuine play/pause control for its active card:
                        // tap once to pause, tap again to resume. Do not rewind the track.
                        playerViewModel.togglePlay()
                    } else {
                        viewModel.recordPlayedFromRecent(song, currentSongId)
                        val (queueSongs, queueName) = resolveOriginatingSongsForRecent(song)
                        playerViewModel.playFromSource(song, queueSongs, queueName)
                    }
                },
                onSongOptions = { song ->
                    if (isSelectionMode) handleSongLongClick(song, "Recently Played")
                    else openSingleSongOptions(song, recent = true)
                },
                sources = state.recentSources
            )
        }
    }

    fun androidx.compose.foundation.lazy.LazyListScope.artistsSection(standalone: Boolean = false) {
        item(key = "artists_grid") {
            XvoxArtistGrid(
                artists = artists,
                columns = config.artistColumns,
                rows = config.artistRows,
                direction = config.artistDirection,
                gap = config.artistGap,
                hideText = config.artistHideText,
                onArtistClick = { artist ->
                    if (isArtistSelectionMode) {
                        selectedArtistNames = if (artist.name in selectedArtistNames) {
                            selectedArtistNames - artist.name
                        } else {
                            selectedArtistNames + artist.name
                        }
                        if (selectedArtistNames.isEmpty()) selectionCategoryName = null
                    } else {
                        selectedArtistName = artist.name
                    }
                },
                onArtistLongClick = { artist ->
                    if (isArtistSelectionMode) {
                        // Once the outer rail is active, long press remains a normal selection
                        // toggle; it never mixes this collection state with song selection.
                        selectedArtistNames = if (artist.name in selectedArtistNames) {
                            selectedArtistNames - artist.name
                        } else {
                            selectedArtistNames + artist.name
                        }
                        if (selectedArtistNames.isEmpty()) selectionCategoryName = null
                    } else {
                        // Its Select action enters the distinct outer artist-selection rail,
                        // instead of long press jumping straight into selection and hiding the
                        // other actions.
                        showArtistOptions(artist)
                    }
                },
                selectedArtistNames = selectedArtistNames,
                likedArtistNames = likedArtistNames,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }
    }

    fun androidx.compose.foundation.lazy.LazyListScope.albumsSection() {
        val album = selectedAlbum
        if (album != null) {
            librarySongItems(
                keyPrefix = "album_detail",
                title = album.name,
                songs = album.songs,
                currentSongId = currentSongId,
                playing = isPlaying,
                selected = selectedSongIds,
                onPlay = { handleSongClick(it, album.songs, album.name) },
                onOptions = { if (isSelectionMode) handleSongLongClick(it, album.name) else openSingleSongOptions(it) },
                avatarUri = null,
                onWashChange = { detailWash = it },
                onPlayAll = { album.songs.firstOrNull()?.let { handleSongClick(it, album.songs, album.name) } },
                onShuffleAll = { album.songs.shuffled().let { list -> list.firstOrNull()?.let { handleSongClick(it, list, album.name) } } }
            )
        } else {
            item(key = "albums_grid") {
                XvoxArtistGrid(
                    artists = albums,
                    columns = config.artistColumns,
                    rows = config.artistRows,
                    direction = config.artistDirection,
                    gap = config.artistGap,
                    hideText = config.artistHideText,
                    onArtistClick = { selectedAlbumName = it.name },
                    onArtistLongClick = { selectedAlbumName = it.name },
                    selectedArtistNames = emptySet(),
                    likedArtistNames = emptySet(),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
            }
        }
    }

    fun androidx.compose.foundation.lazy.LazyListScope.likedSection() {
        librarySongItems(
            keyPrefix = "liked",
            title = "Liked Songs",
            songs = likedSongs,
            currentSongId = currentSongId,
            playing = isPlaying,
            selected = selectedSongIds,
            columns = if (isLandscape) 2 else 1,
            onPlay = { handleSongClick(it, likedSongs, "Liked Songs") },
            onOptions = { if (isSelectionMode) handleSongLongClick(it, "Liked Songs") else openSingleSongOptions(it, selectionSource = XvoxHomeLibraryMode.LIKED) }
        )
    }

    fun androidx.compose.foundation.lazy.LazyListScope.playlistsSection(standalone: Boolean = false) {
        playlistCollectionItems(
            state.playlists,
            { playlistContents[it.id].orEmpty() },
            layoutStyle = config.playlistStyle,
            longCardHeight = config.playlistLongHeight,
            orientation = config.playlistCardOrientation,
            rows = config.playlistRows,
            columns = config.playlistColumns,
            selectedPlaylistIds = selectedPlaylistIds,
            likedPlaylistIds = likedPlaylistIds,
            onTogglePlaylistSelection = { playlist ->
                selectedSongIds = emptySet()
                selectedArtistNames = emptySet()
                selectionLibraryMode = XvoxHomeLibraryMode.PLAYLISTS
                selectionCategoryName = "Playlists"
                selectedPlaylistIds = if (playlist.id in selectedPlaylistIds) {
                    selectedPlaylistIds - playlist.id
                } else {
                    selectedPlaylistIds + playlist.id
                }
                if (selectedPlaylistIds.isEmpty()) selectionCategoryName = null
            },
            onCreate = { showCreatePlaylistOverlay(overlays, viewModel, state.songs) },
            onOpen = { setSelectedPlaylistId(it.id) },
            onOptions = { playlist ->
                // Long press selects straight away (like songs); the rail's info action opens options.
                selectedSongIds = emptySet()
                selectedArtistNames = emptySet()
                selectedPlaylistIds = if (playlist.id in selectedPlaylistIds) {
                    selectedPlaylistIds - playlist.id
                } else {
                    selectedPlaylistIds + playlist.id
                }
                if (selectedPlaylistIds.isEmpty()) {
                    selectionCategoryName = null
                } else {
                    selectionCategoryName = "Playlists"
                    selectionLibraryMode = XvoxHomeLibraryMode.PLAYLISTS
                }
            }
        )
    }

    val bottomInset = LocalXvoxBottomInset.current
    // The shell reserves this for its single shared Header; Home itself never emits a duplicate.
    val topInset = LocalXvoxTopInset.current
    val targetKey = when {
        selectedArtist != null -> "artist_${selectedArtist!!.name}"
        effectiveSelectedPlaylistId != null -> effectiveSelectedPlaylistId
        else -> state.libraryMode
    }

    fun requestDeleteSelected() {
        if (selectedSongsList.isEmpty()) return
        overlays.showBox("Delete ${selectedSongsList.size} songs?") {
            com.xvox.music.shell.XvoxConfirmBox(
                question = "Permanently delete ${selectedSongsList.size} songs?",
                detail = "The files will be removed from storage. This cannot be undone.",
                confirmLabel = "Delete",
                danger = true,
                onCancel = overlays::hideBox,
                onConfirm = {
                    overlays.hideBox()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val pending = XvoxSongActions.deleteMultiplePendingIntent(context, selectedSongsList)
                        if (pending != null) {
                            pendingDeleteSongs = selectedSongsList
                            deleteLauncher.launch(
                                IntentSenderRequest.Builder(pending.intentSender).build()
                            )
                        }
                    } else {
                        var count = 0
                        selectedSongsList.forEach { s ->
                            if (XvoxSongActions.deleteLegacy(context, s)) {
                                playerViewModel.removeFromQueue(s.id)
                                count++
                            }
                        }
                        selectedSongIds = emptySet()
                        viewModel.refresh()
                        overlays.showP("$count songs deleted from device")
                    }
                }
            )
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Empty library: either the permission was never granted, or the scan came back empty.
        if (state.songs.isEmpty() && state.startupReady) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 168.dp, start = 24.dp, end = 24.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(XvoxTheme.colors.card)
                    .clickable {
                        if (!permissionAsked) {
                            permissionAsked = true
                            audioPermissionLauncher.launch(audioPermission)
                        } else {
                            context.startActivity(
                                android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.fromParts("package", context.packageName, null)
                                )
                            )
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Text(
                    text = if (!audioGranted) "Allow access to your music"
                    else "No songs found - tap to rescan",
                    color = XvoxTheme.colors.primaryText,
                    fontSize = 14.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
            }
        }

        val homeScrollState = rememberLazyListState()
        val likedScrollState = rememberLazyListState()
        val playlistsScrollState = rememberLazyListState()
        val artistsScrollState = rememberLazyListState()
        val detailScrollState = rememberLazyListState()

            val targetArtistName = (targetKey as? String)?.takeIf { it.startsWith("artist_") }?.removePrefix("artist_")
            val targetArtist = remember(targetArtistName, artists) {
                targetArtistName?.let { name -> artists.firstOrNull { it.name.equals(name, ignoreCase = true) } }
            }

            val targetPlaylist = (targetKey as? String)?.takeIf { !it.startsWith("artist_") }?.let { id ->
                state.playlists.firstOrNull { it.id == id }
            }
            val detailTracks = remember(targetPlaylist, playlistContents) {
                targetPlaylist?.let { playlistContents[it.id].orEmpty() } ?: emptyList()
            }

            // The page colour belongs to the cover on screen: forget it when no detail page is open.
            val onDetailPage = targetArtist != null || targetPlaylist != null ||
                (selectedAlbum != null && (targetKey as? XvoxHomeLibraryMode) == XvoxHomeLibraryMode.ALBUMS)
            LaunchedEffect(onDetailPage) { if (!onDetailPage) detailWash = null }

            val listState = when {
                targetArtist != null -> detailScrollState
                targetPlaylist != null -> detailScrollState
                targetKey == XvoxHomeLibraryMode.LIKED -> likedScrollState
                targetKey == XvoxHomeLibraryMode.PLAYLISTS -> playlistsScrollState
                targetKey == XvoxHomeLibraryMode.ARTISTS -> artistsScrollState
                else -> homeScrollState
            }

            val currentOnActiveListState by androidx.compose.runtime.rememberUpdatedState(onActiveListState)
            androidx.compose.runtime.SideEffect { currentOnActiveListState(listState) }

            // Library pills and navbar returns always start their selected page at the top. The
            // same LazyColumn remains mounted, so the Header is never rebuilt/faded during this.
            LaunchedEffect(targetKey, homeResetKey, scrollResetKey) {
                listState.scrollToItem(0)
            }

            LaunchedEffect(targetArtist?.name, targetPlaylist?.id) {
                if (targetArtist != null || targetPlaylist != null) {
                    detailScrollState.scrollToItem(0)
                }
            }

            val currentOnScrollProgress by androidx.compose.runtime.rememberUpdatedState(onScrollProgress)
            LaunchedEffect(listState) {
                // Header travel matters only until its first spacer has left the viewport. Keep
                // that tiny range visually smooth at 2px precision, then collapse all deeper
                // scrolling into one terminal state. This avoids invalidating the shell for every
                // pixel of a long four-column fling without trading artwork quality for speed.
                androidx.compose.runtime.snapshotFlow {
                    val index = listState.firstVisibleItemIndex
                    if (index > 0) {
                        Pair(1, 0)
                    } else {
                        Pair(0, (listState.firstVisibleItemScrollOffset / 2) * 2)
                    }
                }
                    .distinctUntilChanged()
                    .conflate()
                    .collect { (index, offset) ->
                        currentOnScrollProgress(index, offset)
                    }
            }

            // With the card deck on top, the deck itself starts behind the header and carries the logo.
            val deckAtTop = topSongs.isNotEmpty() && targetArtist == null && targetPlaylist == null &&
                !(selectedAlbum != null && (targetKey as? XvoxHomeLibraryMode) == XvoxHomeLibraryMode.ALBUMS) &&
                state.sourceMode != XvoxSourceMode.ONLINE &&
                (targetKey as? XvoxHomeLibraryMode ?: XvoxHomeLibraryMode.ALL_SONGS) == XvoxHomeLibraryMode.ALL_SONGS &&
                HomeSections.visible(config).contains(HomeSections.ALL)
            // All Songs keeps each song's own exact-size artwork request live. The app ImageLoader
            // bounds decoding off the UI thread, so real covers replace the old default placeholder
            // without reducing their 256px/512px request quality.
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (onDetailPage && detailWash != null) Modifier.background(detailWash!!) else Modifier
                    )
                    .xvoxStatusBarFade(
                        enabled = !deckAtTop && !(targetArtist != null || targetPlaylist != null ||
                            (selectedAlbum != null && (targetKey as? XvoxHomeLibraryMode) == XvoxHomeLibraryMode.ALBUMS))
                    ),
                contentPadding = PaddingValues(bottom = bottomInset)
            ) {
                // A real first list item gives the shell Header the exact same scroll distance as
                // the page beneath it. This avoids a separately animated Header drifting away
                // from Home content or leaving a blank band during a drag.
                item(key = "shell_header_scroll_spacer") {
                    // 6dp == the gap between cards, so the first card sits exactly one card-gap below the header.
                    val heroPage = targetArtist != null || targetPlaylist != null ||
                        (selectedAlbum != null && (targetKey as? XvoxHomeLibraryMode) == XvoxHomeLibraryMode.ALBUMS)
                    // Detail pages open with a full-bleed cover hero that runs under the status bar.
                    Box(Modifier.fillMaxWidth().height(if (heroPage || deckAtTop) 0.dp else topInset + 6.dp)) {
                        // The wordmark sits left of the floating profile avatar and scrolls away with the page.
                        if (!deckAtTop && targetArtist == null && targetPlaylist == null &&
                            (targetKey as? XvoxHomeLibraryMode ?: XvoxHomeLibraryMode.ALL_SONGS) == XvoxHomeLibraryMode.ALL_SONGS
                        ) {
                            XvoxHomeLogo()
                        }
                    }
                }
                if (targetArtist != null) {
                    librarySongItems(
                        keyPrefix = "artist_detail",
                        title = targetArtist.name,
                        songs = targetArtist.songs,
                        currentSongId = currentSongId,
                        playing = isPlaying,
                        selected = selectedSongIds,
                        onPlay = { handleSongClick(it, targetArtist.songs, "Playing by " + targetArtist.name) },
                        onOptions = { if (isSelectionMode) handleSongLongClick(it, "Playing by " + targetArtist.name) else openSingleSongOptions(it) },
                        avatarUri = null,
                        onWashChange = { detailWash = it },
                        heroCover = targetArtist.customImageUri ?: targetArtist.coverSong?.artworkUri,
                        onPlayAll = { targetArtist.songs.firstOrNull()?.let { handleSongClick(it, targetArtist.songs, "Playing by " + targetArtist.name) } },
                        onShuffleAll = { targetArtist.songs.shuffled().let { list -> list.firstOrNull()?.let { handleSongClick(it, list, "Playing by " + targetArtist.name) } } }
                    )
                } else if (targetPlaylist != null) {
                    librarySongItems(
                        keyPrefix = "playlist_detail",
                        title = targetPlaylist.name,
                        songs = detailTracks,
                        currentSongId = currentSongId,
                        playing = isPlaying,
                        selected = selectedSongIds,
                        onPlay = { handleSongClick(it, detailTracks, targetPlaylist.name) },
                        onOptions = { if (isSelectionMode) handleSongLongClick(it, targetPlaylist.name) else openSingleSongOptions(it, targetPlaylist) },
                        onAdd = { showAddPlaylistSongs(overlays, viewModel, targetPlaylist) },
                        onWashChange = { detailWash = it },
                        onPlayAll = { detailTracks.firstOrNull()?.let { handleSongClick(it, detailTracks, targetPlaylist.name) } },
                        onShuffleAll = { detailTracks.shuffled().let { list -> list.firstOrNull()?.let { handleSongClick(it, list, targetPlaylist.name) } } }
                    )
                } else if (state.sourceMode == XvoxSourceMode.ONLINE) {
                    item(key = "online_provider_required") {
                        androidx.compose.material3.Text(
                            "Online mode is ready for an approved music provider. Configure its official discovery and playback API to search and play its catalogue. Device songs stay hidden in Online mode.",
                            color = com.xvox.music.core.design.theme.XvoxTheme.colors.secondaryText,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else when (targetKey as? XvoxHomeLibraryMode ?: XvoxHomeLibraryMode.ALL_SONGS) {
                    XvoxHomeLibraryMode.LIKED -> likedSection()
                    XvoxHomeLibraryMode.PLAYLISTS -> playlistsSection(standalone = true)
                    XvoxHomeLibraryMode.ARTISTS -> artistsSection(standalone = true)
                    XvoxHomeLibraryMode.ALBUMS -> albumsSection()
                    XvoxHomeLibraryMode.RECENT -> recentSection()
                    XvoxHomeLibraryMode.SPLIT -> { }
                    XvoxHomeLibraryMode.ALL_SONGS -> {
                        // Recently Played now has its own upper-header destination, never a Home-feed card.
                        val sections = HomeSections.visible(config).filterNot { it == HomeSections.RECENT }
                        sections.forEach { section ->
                            when (section) {
                                HomeSections.ALL -> {
                                    homeDiscoverItems(
                                        songs = state.songs,
                                        currentSongId = currentSongId,
                                        isPlaying = isPlaying,
                                        onPlay = { song, list, source -> handleSongClick(song, list, source) },
                                        onLongClick = { song -> if (isSelectionMode) handleSongLongClick(song, "All Songs") else openSingleSongOptions(song) },
                                        onPlayPause = { playerViewModel.togglePlay() },
                                        onMoodOpen = { openMood = it },
                                        topSongs = topSongs
                                    )
                                    val allSongsSelected = if (selectionCategoryName == "All Songs" || selectionCategoryName == null) selectedSongIds else emptySet()
                                    allSongsGridItems(
                                        state.songs, currentSongId, allSongsSelected,
                                        onSongClick = { handleSongClick(it, state.songs, "All Songs") },
                                        onSongLongClick = { if (isSelectionMode) handleSongLongClick(it, "All Songs") else openSingleSongOptions(it) }
                                    )
                                }
                                HomeSections.RECENT -> recentSection()
                                HomeSections.ARTISTS -> artistsSection()
                                HomeSections.LIKED -> likedSection()
                                HomeSections.PLAYLISTS -> playlistsSection()
                            }
                        }
                        if (sections.isEmpty()) {
                            item(key = "hidden_home") {
                                androidx.compose.material3.Text(
                                    "All Home sections are hidden. Show them in Settings → Home → Merge sections.",
                                    color = com.xvox.music.core.design.theme.XvoxTheme.colors.secondaryText,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    }
                }
            }

        openMood?.let { mood ->
            XvoxMoodPage(
                mood = mood,
                currentSongId = currentSongId,
                bottomInset = bottomInset,
                onBack = { openMood = null },
                onPlay = { song, list -> handleSongClick(song, list, mood.title) },
                onMore = { song -> openSingleSongOptions(song) }
            )
        }

        if (!nowPlayingVisible) {
            when {
                isArtistSelectionMode -> {
                    val artistSongs = selectedArtists.flatMap { it.songs }.distinctBy { it.id }
                    com.xvox.music.core.ui.overlay.XvoxTopRail { HomeCollectionMultiSelectBar(
                        title = "Artists",
                        selectedCount = selectedArtists.size,
                        allSelected = artists.isNotEmpty() && artists.all { it.name in selectedArtistNames },
                        onToggleAll = {
                            selectedArtistNames = if (artists.isNotEmpty() && artists.all { it.name in selectedArtistNames }) {
                                emptySet()
                            } else {
                                artists.mapTo(linkedSetOf()) { it.name }
                            }
                            if (selectedArtistNames.isEmpty()) selectionCategoryName = null
                            else selectionCategoryName = "Artists"
                        },
                        onClear = {
                            selectedArtistNames = emptySet()
                            selectionCategoryName = null
                        },
                        actions = buildList {
                            if (selectedArtists.size == 1) {
                                add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_info, "Artist options") {
                                    showArtistOptions(selectedArtists.first())
                                })
                            }
                            add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_play, "Play selected artists") {
                                val first = artistSongs.firstOrNull()
                                if (first != null) {
                                    playerViewModel.playFromSource(first, artistSongs, "Artists")
                                    selectedArtistNames = emptySet()
                                    selectionCategoryName = null
                                }
                            })
                            add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_queue, "Add selected artists to queue") {
                                overlays.showP(playerViewModel.addToQueue(artistSongs))
                                selectedArtistNames = emptySet()
                                selectionCategoryName = null
                            })
                            add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_playlist, "Add selected artists to playlist") {
                                showMultiAddToPlaylistOverlay(
                                    overlays = overlays,
                                    viewModel = viewModel,
                                    songs = artistSongs,
                                    onDone = {
                                        selectedArtistNames = emptySet()
                                        selectionCategoryName = null
                                    }
                                )
                            })
                            add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_delete, "Hide selected artists") {
                                selectedArtists.forEach { viewModel.hideArtist(it.name) }
                                overlays.showP("${selectedArtists.size} artists hidden")
                                selectedArtistNames = emptySet()
                                selectionCategoryName = null
                            })
                        }
                    ) }
                }
                isPlaylistSelectionMode -> {
                    val collectionSongs = selectedOuterPlaylists
                        .flatMap { playlistContents[it.id].orEmpty() }
                        .distinctBy { it.id }
                    com.xvox.music.core.ui.overlay.XvoxTopRail { HomeCollectionMultiSelectBar(
                        title = "Playlists",
                        selectedCount = selectedOuterPlaylists.size,
                        allSelected = state.playlists.isNotEmpty() && state.playlists.all { it.id in selectedPlaylistIds },
                        onToggleAll = {
                            selectedPlaylistIds = if (state.playlists.isNotEmpty() && state.playlists.all { it.id in selectedPlaylistIds }) {
                                emptySet()
                            } else {
                                state.playlists.mapTo(linkedSetOf()) { it.id }
                            }
                            if (selectedPlaylistIds.isEmpty()) selectionCategoryName = null
                            else selectionCategoryName = "Playlists"
                        },
                        onClear = {
                            selectedPlaylistIds = emptySet()
                            selectionCategoryName = null
                        },
                        actions = buildList {
                            if (selectedOuterPlaylists.size == 1) {
                                val playlist = selectedOuterPlaylists.first()
                                add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_info, "Playlist options") {
                                    showPlaylistActions(
                                        overlays = overlays,
                                        viewModel = viewModel,
                                        playlist = playlist,
                                        onSelect = null,
                                        onDeleted = {
                                            selectedPlaylistIds = selectedPlaylistIds - playlist.id
                                            if (selectedPlaylistIds.isEmpty()) selectionCategoryName = null
                                        }
                                    )
                                })
                            }
                            add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_play, "Play selected playlists") {
                                val first = collectionSongs.firstOrNull()
                                if (first != null) {
                                    val source = selectedOuterPlaylists.singleOrNull()?.name ?: "Playlists"
                                    playerViewModel.playFromSource(first, collectionSongs, source)
                                    selectedPlaylistIds = emptySet()
                                    selectionCategoryName = null
                                }
                            })
                            add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_queue, "Add selected playlists to queue") {
                                overlays.showP(playerViewModel.addToQueue(collectionSongs))
                                selectedPlaylistIds = emptySet()
                                selectionCategoryName = null
                            })
                            add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_share, "Share selected playlist songs") {
                                XvoxSongActions.shareMultiple(context, collectionSongs)
                                selectedPlaylistIds = emptySet()
                                selectionCategoryName = null
                            })
                            add(XvoxCollectionSelectionAction(R.drawable.ic_xvox_delete, "Delete selected playlists") {
                                val count = selectedOuterPlaylists.size
                                selectedOuterPlaylists.forEach { playlist ->
                                    viewModel.deletePlaylist(playlist.id) { }
                                }
                                selectedPlaylistIds = emptySet()
                                selectionCategoryName = null
                                overlays.showP("$count playlists deleted")
                            })
                        }
                    ) }
                }
                isSongSelectionMode -> {
                    // Song selection uses the same window-level right rail across All Songs,
                    // Recent, Liked, Artist details, and Playlist details.
                    com.xvox.music.core.ui.overlay.XvoxTopRail { HomeMultiSelectBar(
                        selectedSongs = selectedSongsList,
                        selectedPlaylist = selectedPlaylist,
                        libraryMode = selectionLibraryMode,
                        viewModel = viewModel,
                        playerViewModel = playerViewModel,
                        overlays = overlays,
                        context = context,
                        categoryName = selectionCategoryName,
                        allInScopeSelected = selectionScopeSongs.isNotEmpty() &&
                            selectionScopeSongs.all { it.id in selectedSongIds },
                        onToggleSelectAll = {
                            if (selectionScopeSongs.isEmpty()) {
                                overlays.showP("No songs in this category")
                            } else if (selectionScopeSongs.all { it.id in selectedSongIds }) {
                                selectedSongIds = selectedSongIds - selectionScopeSongs.map { it.id }.toSet()
                                if (selectedSongIds.isEmpty()) selectionCategoryName = null
                            } else {
                                selectedSongIds = selectionScopeSongs.mapTo(linkedSetOf()) { it.id }
                            }
                        },
                        onClearSelection = {
                            selectedSongIds = emptySet()
                            selectionCategoryName = null
                        },
                        onDeleteSelected = { requestDeleteSelected() }
                    ) }
                }
            }
        }
    }

}
