package com.xvox.music.features.home

import android.app.Application
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xvox.music.core.model.Song
import com.xvox.music.data.preferences.UserPreferencesRepository
import com.xvox.music.data.preferences.XvoxLibraryPreferences
import com.xvox.music.data.preferences.XvoxPlaylist
import com.xvox.music.data.preferences.XvoxSongTitleOverride
import com.xvox.music.features.home.recent.RecentTransitionMode
import com.xvox.music.features.home.recent.RecentTransitionRequest
import com.xvox.music.features.playlist.XvoxHomeLibraryMode
import com.xvox.music.features.sourcemode.XvoxSourceMode
import com.xvox.music.features.playlist.XvoxPlaylistCoverStorage
import com.xvox.music.media.MediaStoreSongRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class FolderInfo(
    val name: String,
    val songCount: Int,
    val songs: List<Song>,
    val path: String = name
)

class HomeViewModel(
    application: Application
) : AndroidViewModel(application) {
    private val songRepository = MediaStoreSongRepository(application)
    // Persisted library: read before MediaStore so a warm start never shows an empty Home.
    private val songCache = com.xvox.music.data.cache.XvoxSongCache(application)
    private val preferencesRepository = UserPreferencesRepository(application)
    private val libraryPreferences = XvoxLibraryPreferences(application)
    private val coverStorage = XvoxPlaylistCoverStorage(application)
    private val infoReader = SongInfoReader(application)
    // Artist/playlist likes are lightweight collection preferences, independent from track likes
    // stored by XvoxLibraryPreferences. Keeping copies in StateFlow makes ordering/badges update
    // immediately while the small StringSet write persists in the background.
    private val favoritesPrefs = application.getSharedPreferences("xvox_favorites", Context.MODE_PRIVATE)
    private val _likedArtists = MutableStateFlow(
        favoritesPrefs.getStringSet("artists", emptySet()).orEmpty().toSet()
    )
    val likedArtists: StateFlow<Set<String>> = _likedArtists.asStateFlow()
    private val _likedPlaylistIds = MutableStateFlow(
        favoritesPrefs.getStringSet("playlists", emptySet()).orEmpty().toSet()
    )
    val likedPlaylistIds: StateFlow<Set<String>> = _likedPlaylistIds.asStateFlow()

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    val homePresentation: StateFlow<HomePresentation> = preferencesRepository.homePresentation
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, HomePresentation())

    private val _folders = MutableStateFlow<List<FolderInfo>>(emptyList())
    val folders: StateFlow<List<FolderInfo>> = _folders.asStateFlow()

    private var rawReady = false
    private var filterReady = false
    private var hiddenReady = false
    private var splitHidden = false
    // This build has no approved online gateway. Never quietly substitute the local library when
    // Online is selected; a future official provider populates its own source explicitly.
    private var sourceMode = XvoxSourceMode.OFFLINE
    private var publishJob: Job? = null
    private var allRawSongs: List<Song> = emptyList()
    /** File-backed image previews keyed by the exact MediaStore URI of an edited song. */
    private var songArtworkOverrides: Map<String, String> = emptyMap()
    /** Verified filename -> displayed title bridge for providers that retain an old tag TITLE. */
    private var songTitleOverrides: Map<String, XvoxSongTitleOverride> = emptyMap()
    private var mediaStoreRefreshJob: Job? = null
    private var refreshAgainAfterCurrent = false
    private val mediaStoreObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleMediaStoreRefresh()
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            scheduleMediaStoreRefresh()
        }
    }
    private var recentIds: List<Long> = emptyList()
    private var recentHistoryCapacity = 20
    private var transitionId = 0L

    private var filterConfig = LibraryFilterConfig("A-Z", 0, 0, emptySet())
    private val randomSeed = System.currentTimeMillis()

    init {
        viewModelScope.launch { preferencesRepository.splitHideCollection.collect { splitHidden = it; if (it && _state.value.libraryMode == XvoxHomeLibraryMode.SPLIT) setLibraryMode(XvoxHomeLibraryMode.ALL_SONGS) } }
        observeSourceMode()
        observeProfile()
        observeRecent()
        observeLibraryPreferences()
        observeFilterPreferences()
        observeMediaStoreChanges()
        loadLibrary()
    }

    /**
     * A full scanner refresh follows device-indexed changes (including file-manager renames), not
     * just edits initiated from this screen. Events are coalesced so a provider's multi-column
     * update yields one re-query instead of several competing scans.
     */
    private fun observeMediaStoreChanges() {
        runCatching {
            getApplication<Application>().contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaStoreObserver
            )
        }
    }

    private fun scheduleMediaStoreRefresh() {
        if (!rawReady) return
        if (_state.value.refreshing) {
            refreshAgainAfterCurrent = true
            return
        }
        mediaStoreRefreshJob?.cancel()
        mediaStoreRefreshJob = viewModelScope.launch {
            delay(300)
            if (_state.value.refreshing) refreshAgainAfterCurrent = true else refresh()
        }
    }

    private fun refreshQueuedMediaStoreChange() {
        if (refreshAgainAfterCurrent) {
            refreshAgainAfterCurrent = false
            scheduleMediaStoreRefresh()
        }
    }

    private fun observeSourceMode() {
        viewModelScope.launch {
            preferencesRepository.sourceMode.collect { stored ->
                sourceMode = XvoxSourceMode.fromStorage(stored)
                _state.update { it.copy(sourceMode = sourceMode) }
                publishFilteredSongs()
            }
        }
    }

    private fun observeProfile() {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { profile ->
                _state.update { it.copy(profile = profile) }
            }
        }
    }

    private fun observeRecent() {
        viewModelScope.launch {
            preferencesRepository.recentSongIds.collect { ids ->
                recentIds = ids
                // Mapping recents can touch a large library after MediaStore reload. Resolve it
                // off the main dispatcher, then publish one compact UI-state change.
                val songs = _state.value.songs
                val resolved = withContext(Dispatchers.Default) { resolveRecent(songs, ids) }
                _state.update { current -> current.copy(recentlyPlayed = resolved) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.recentSongSources.collect { sources ->
                _state.update { it.copy(recentSources = sources) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.recentHistoryCapacity.collect { capacity ->
                recentHistoryCapacity = capacity
                _state.update { current ->
                    val kept = com.xvox.music.data.preferences.XvoxRecentHistoryCapacity.apply(
                        current.recentlyPlayed,
                        capacity
                    )
                    current.copy(
                        recentHistoryCapacity = capacity,
                        recentlyPlayed = kept,
                        recentSources = current.recentSources.filterKeys { id -> kept.any { it.id == id } }
                    )
                }
            }
        }
    }

    private fun observeLibraryPreferences() {
        viewModelScope.launch {
            libraryPreferences.likedSongIds.collect { ids ->
                _state.update { it.copy(likedSongIds = ids) }
            }
        }

        viewModelScope.launch {
            libraryPreferences.hiddenSongIds.collect { ids ->
                hiddenReady = true
                _state.update { it.copy(hiddenSongIds = ids) }
                publishFilteredSongs()
            }
        }

        viewModelScope.launch {
            libraryPreferences.playlists.collect { playlists ->
                _state.update { it.copy(playlists = playlists) }
            }
        }

        viewModelScope.launch {
            libraryPreferences.songArtworkOverrides.collect { overrides ->
                songArtworkOverrides = overrides
                publishSongOverrideChanges()
            }
        }

        viewModelScope.launch {
            libraryPreferences.songTitleOverrides.collect { overrides ->
                songTitleOverrides = overrides
                publishSongOverrideChanges()
            }
        }

        viewModelScope.launch {
            preferencesRepository.hiddenArtists.collect { artists ->
                _state.update { it.copy(hiddenArtists = artists) }
            }
        }

        viewModelScope.launch {
            preferencesRepository.customArtistImages.collect { images ->
                _state.update { it.copy(customArtistImages = images) }
            }
        }

        viewModelScope.launch {
            preferencesRepository.artistRenames.collect { renames ->
                _state.update { it.copy(artistRenames = renames) }
            }
        }

        viewModelScope.launch {
            preferencesRepository.hiddenSearchArtists.collect { hidden ->
                _state.update { it.copy(hiddenSearchArtists = hidden) }
            }
        }

        viewModelScope.launch {
            preferencesRepository.hiddenSearchPlaylists.collect { hidden ->
                _state.update { it.copy(hiddenSearchPlaylists = hidden) }
            }
        }
    }

    private fun observeFilterPreferences() {
        viewModelScope.launch {
            combine(
                preferencesRepository.sortOrder,
                preferencesRepository.ignoreBelowSec,
                preferencesRepository.ignoreBelowKb,
                preferencesRepository.ignoredFolders
            ) { sort, sec, kb, ignored ->
                LibraryFilterConfig(sort, sec, kb, ignored)
            }.collect { config ->
                filterConfig = config
                filterReady = true
                publishFilteredSongs()
            }
        }
    }

    /**
     * MediaStore exposes album artwork rather than a guaranteed per-file image. A completed edit
     * still writes artwork into the audio file; this app-owned local copy bridges MediaStore's
     * asynchronous album-art re-index so the chosen track image updates immediately everywhere.
     *
     * A confirmed filename/title override is intentionally stricter: it applies only while the
     * freshly scanned physical DISPLAY_NAME remains the exact filename confirmed by the editor.
     * That makes provider-stale TITLE columns visible as the real renamed file without ever
     * masking a later external rename or provider failure.
     */
    private fun applySongLocalOverrides(songs: List<Song>): List<Song> {
        if (songArtworkOverrides.isEmpty() && songTitleOverrides.isEmpty()) return songs
        return songs.map { song ->
            var updated = song
            songArtworkOverrides[song.contentUri.toString()]
                ?.takeIf { it.isNotBlank() }
                ?.let { updated = updated.copy(artworkUri = Uri.parse(it)) }
            songTitleOverrides[song.contentUri.toString()]
                ?.takeIf { override ->
                    song.displayName.isNotBlank() && song.displayName == override.displayName
                }
                ?.let { updated = updated.copy(title = it.title) }
            updated
        }
    }

    private suspend fun publishSongOverrideChanges() {
        val decorated = applySongLocalOverrides(allRawSongs)
        _folders.value = withContext(Dispatchers.Default) {
            HomeLibraryFilterHelper.groupFolders(decorated)
        }
        publishFilteredSongs()
    }

    /**
     * If an indexed file's physical name changed while its MediaStore TITLE stayed exactly as the
     * last scan, surface the confirmed filename base as its title. This catches provider/file
     * manager renames in the same truthful way as the editor path, while retaining tag titles when
     * the provider actually refreshed them.
     */
    private fun reconcileIndexedFilenameChanges(previous: List<Song>, refreshed: List<Song>) {
        val oldByUri = previous.associateBy { it.contentUri.toString() }
        val additions = buildMap {
            refreshed.forEach { song ->
                val old = oldByUri[song.contentUri.toString()] ?: return@forEach
                if (
                    old.displayName.isNotBlank() &&
                    song.displayName.isNotBlank() &&
                    old.displayName != song.displayName &&
                    old.title == song.title
                ) {
                    val visibleTitle = song.displayName
                        .substringBeforeLast('.', song.displayName)
                        .trim()
                    if (visibleTitle.isNotBlank()) {
                        put(song.contentUri.toString(), XvoxSongTitleOverride(song.displayName, visibleTitle))
                    }
                }
            }
        }
        if (additions.isEmpty()) return
        songTitleOverrides = songTitleOverrides + additions
        viewModelScope.launch {
            additions.forEach { (uri, override) ->
                libraryPreferences.setSongTitleOverride(uri, override.displayName, override.title)
            }
        }
    }

    private fun publishFilteredSongs() {
        if (!rawReady || !filterReady || !hiddenReady) return
        // Online must never expose or search device-indexed tracks as a silent fallback. Until an
        // approved provider gateway is configured, expose an intentionally empty provider surface.
        if (sourceMode == XvoxSourceMode.ONLINE) {
            publishJob?.cancel()
            _state.update {
                it.copy(
                    songs = emptyList(),
                    hiddenSongs = emptyList(),
                    recentlyPlayed = emptyList(),
                    loading = false,
                    startupReady = true
                )
            }
            return
        }
        val raw = applySongLocalOverrides(allRawSongs)
        val hidden = _state.value.hiddenSongIds
        val config = filterConfig
        val recent = recentIds
        publishJob?.cancel()
        publishJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val sorted = HomeLibraryFilterHelper.filterAndSort(raw, hidden, config, randomSeed)
                Triple(sorted, raw.filter { it.id in hidden }, resolveRecent(sorted, recent))
            }
            _state.update {
                it.copy(
                    songs = result.first,
                    hiddenSongs = result.second,
                    recentlyPlayed = result.third,
                    loading = false,
                    startupReady = true
                )
            }
        }
    }

    /**
     * Warm start: the persisted library is published first, straight from Room, so Home (and the
     * splash hand-off) never waits for MediaStore or for a single cover to decode. The provider scan
     * then runs on IO and silently replaces the list when it finishes.
     *
     * A first install has nothing cached, so the scan is simply the first publisher. A failed or
     * revoked scan never clears what is already on screen.
     */
    private fun loadLibrary() {
        viewModelScope.launch {
            val cached = songCache.read()
            if (cached.isNotEmpty()) publishLibrary(cached, scan = null)

            val scan = try {
                withContext(Dispatchers.IO) { songRepository.scanSongs() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Permission revoked, provider unavailable, or a mid-scan failure: the cached
                // library stays exactly as it was, flagged as unverified.
                null
            }

            if (scan == null) {
                if (cached.isEmpty()) {
                    // First install with no provider access: show the honest empty state rather
                    // than keeping a skeleton up forever.
                    publishLibrary(emptyList(), scan = null)
                }
                _state.update { it.copy(lastLibraryScanFailed = true, loading = false, startupReady = true) }
                return@launch
            }

            // Publish the fresh library first, then persist it: the UI never waits on SQLite.
            publishLibrary(scan.songs, scan = scan)
            songCache.write(scan.songs)
        }
    }

    /** One publish path for cached and freshly scanned libraries. */
    private suspend fun publishLibrary(
        songs: List<com.xvox.music.core.model.Song>,
        scan: com.xvox.music.media.MediaStoreSongScan?
    ) {
        allRawSongs = songs
        rawReady = true
        _folders.value = withContext(Dispatchers.Default) {
            HomeLibraryFilterHelper.groupFolders(applySongLocalOverrides(songs))
        }
        _state.update {
            it.copy(
                verifiedDeviceSongCount = songs.size,
                unavailableMediaStoreRows = scan?.unavailableRowsSkipped ?: it.unavailableMediaStoreRows,
                duplicateMediaStoreRows = scan?.duplicateRowsSkipped ?: it.duplicateMediaStoreRows,
                lastLibraryScanFailed = scan == null && songs.isEmpty()
            )
        }
        publishFilteredSongs()
    }

    fun refresh(onDone: (LibraryRefreshResult) -> Unit = {}) {
        if (_state.value.refreshing) return
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true, lastLibraryScanFailed = false) }
            val previousSongs = allRawSongs
            val before = previousSongs.asSequence().map { it.contentUri.toString() }.toSet()
            val scan = try {
                withContext(Dispatchers.IO) { songRepository.scanSongs() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }

            if (scan == null) {
                // Never replace a known-good library with an invented empty result when the provider
                // is unavailable, permission was revoked, or its query failed mid-refresh.
                _state.update { it.copy(refreshing = false, loading = false, lastLibraryScanFailed = true) }
                onDone(
                    LibraryRefreshResult(
                        totalSongs = allRawSongs.size,
                        addedSongs = 0,
                        removedSongs = 0,
                        scanFailed = true
                    )
                )
                refreshQueuedMediaStoreChange()
                return@launch
            }

            val refreshed = scan.songs
            val after = refreshed.asSequence().map { it.contentUri.toString() }.toSet()
            val result = LibraryRefreshResult(
                totalSongs = refreshed.size,
                addedSongs = (after - before).size,
                removedSongs = (before - after).size,
                unavailableRowsSkipped = scan.unavailableRowsSkipped,
                duplicateRowsSkipped = scan.duplicateRowsSkipped
            )

            allRawSongs = refreshed
            reconcileIndexedFilenameChanges(previousSongs, refreshed)
            _folders.value = withContext(Dispatchers.Default) {
                HomeLibraryFilterHelper.groupFolders(applySongLocalOverrides(refreshed))
            }
            _state.update {
                it.copy(
                    refreshing = false,
                    loading = false,
                    verifiedDeviceSongCount = refreshed.size,
                    unavailableMediaStoreRows = scan.unavailableRowsSkipped,
                    duplicateMediaStoreRows = scan.duplicateRowsSkipped,
                    lastLibraryScanFailed = false
                )
            }
            publishFilteredSongs()
            // Keep the persisted library in step with the scan so the *next* launch is instant.
            songCache.write(refreshed)
            onDone(result)
            refreshQueuedMediaStoreChange()
        }
    }

    /** Persists the immediately displayable copy only after the audio-file edit has succeeded. */
    fun setSongArtworkOverride(mediaUri: Uri, artworkUri: Uri?) {
        viewModelScope.launch {
            libraryPreferences.setSongArtworkOverride(mediaUri.toString(), artworkUri?.toString())
        }
    }

    /**
     * Surface a real MediaStore rename immediately, including containers whose scanner keeps an
     * embedded legacy TITLE. The editor provides a post-write-confirmed DISPLAY_NAME; scans only
     * honor this bridge while that same physical filename is still present.
     */
    fun setSongTitleOverride(mediaUri: Uri, displayName: String, title: String) {
        if (displayName.isBlank() || title.isBlank()) return
        songTitleOverrides = songTitleOverrides + (
            mediaUri.toString() to XvoxSongTitleOverride(displayName, title)
        )
        viewModelScope.launch {
            publishSongOverrideChanges()
            libraryPreferences.setSongTitleOverride(mediaUri.toString(), displayName, title)
        }
    }

    fun saveProfile(username: String, selectedPfp: String, customPfpUri: String?, onDone: () -> Unit = {}) {
        if (username.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.saveProfile(username, selectedPfp, customPfpUri)
            onDone()
        }
    }

    fun setRecentHistoryCapacity(value: Int) {
        val capacity = com.xvox.music.data.preferences.XvoxRecentHistoryCapacity.normalize(value)
        recentHistoryCapacity = capacity
        _state.update { current ->
            val kept = com.xvox.music.data.preferences.XvoxRecentHistoryCapacity.apply(current.recentlyPlayed, capacity)
            current.copy(
                recentHistoryCapacity = capacity,
                recentlyPlayed = kept,
                recentSources = current.recentSources.filterKeys { id -> kept.any { it.id == id } }
            )
        }
        viewModelScope.launch { preferencesRepository.setRecentHistoryCapacity(capacity) }
    }

    fun removeFromRecent(song: Song) {
        _state.update { it.copy(recentlyPlayed = it.recentlyPlayed.filterNot { s -> s.id == song.id }) }
        viewModelScope.launch { preferencesRepository.removeRecentSong(song.id) }
    }

    fun removeMultipleFromRecent(songs: List<Song>) {
        val ids = songs.map { it.id }.toSet()
        _state.update { it.copy(recentlyPlayed = it.recentlyPlayed.filterNot { s -> s.id in ids }) }
        viewModelScope.launch {
            ids.forEach { preferencesRepository.removeRecentSong(it) }
        }
    }

    fun toggleLikedMode() {
        _state.update {
            it.copy(libraryMode = when (it.libraryMode) {
                XvoxHomeLibraryMode.LIKED, XvoxHomeLibraryMode.SPLIT -> XvoxHomeLibraryMode.ALL_SONGS
                else -> XvoxHomeLibraryMode.LIKED
            })
        }
    }

    fun togglePlaylistMode() {
        _state.update {
            it.copy(libraryMode = if (it.libraryMode == XvoxHomeLibraryMode.PLAYLISTS) XvoxHomeLibraryMode.ALL_SONGS else XvoxHomeLibraryMode.PLAYLISTS)
        }
    }

    fun toggleArtistMode() {
        _state.update {
            it.copy(libraryMode = if (it.libraryMode == XvoxHomeLibraryMode.ARTISTS) XvoxHomeLibraryMode.ALL_SONGS else XvoxHomeLibraryMode.ARTISTS)
        }
    }

    fun toggleRecentMode() {
        _state.update {
            it.copy(libraryMode = if (it.libraryMode == XvoxHomeLibraryMode.RECENT) XvoxHomeLibraryMode.ALL_SONGS else XvoxHomeLibraryMode.RECENT)
        }
    }

    fun setLibraryMode(mode: XvoxHomeLibraryMode) {
        _state.update { it.copy(libraryMode = mode) }
    }

    fun toggleLiked(song: Song) {
        val liked = song.id in _state.value.likedSongIds
        viewModelScope.launch { libraryPreferences.setLiked(song.id, !liked) }
    }

    fun toggleLikedArtist(name: String) {
        val next = _likedArtists.value.let { current ->
            if (name in current) current - name else current + name
        }
        _likedArtists.value = next
        favoritesPrefs.edit().putStringSet("artists", HashSet(next)).apply()
    }

    fun toggleLikedPlaylist(id: String) {
        val next = _likedPlaylistIds.value.let { current ->
            if (id in current) current - id else current + id
        }
        _likedPlaylistIds.value = next
        favoritesPrefs.edit().putStringSet("playlists", HashSet(next)).apply()
    }

    fun addMultipleToLiked(songs: List<Song>) {
        viewModelScope.launch {
            val current = _state.value.likedSongIds.toMutableSet()
            current.addAll(songs.map { it.id })
            libraryPreferences.setAllLiked(current)
        }
    }

    fun removeMultipleFromLiked(songs: List<Song>) {
        viewModelScope.launch {
            val current = _state.value.likedSongIds.toMutableSet()
            current.removeAll(songs.map { it.id }.toSet())
            libraryPreferences.setAllLiked(current)
        }
    }

    fun addMultipleToPlaylist(playlistId: String, songs: List<Song>, onDone: (XvoxPlaylist?) -> Unit) {
        viewModelScope.launch {
            val pl = _state.value.playlists.firstOrNull { it.id == playlistId } ?: return@launch
            val updated = pl.copy(songIds = (pl.songIds + songs.map { it.id }).distinct())
            val saved = libraryPreferences.savePlaylist(updated)
            onDone(saved)
        }
    }

    fun removeMultipleFromPlaylist(playlistId: String, songs: List<Song>, onDone: (XvoxPlaylist?) -> Unit) {
        viewModelScope.launch {
            val pl = _state.value.playlists.firstOrNull { it.id == playlistId } ?: return@launch
            val removeSet = songs.map { it.id }.toSet()
            val updated = pl.copy(songIds = pl.songIds.filterNot { it in removeSet })
            val saved = libraryPreferences.savePlaylist(updated)
            onDone(saved)
        }
    }

    fun restoreSong(id: Long) = viewModelScope.launch { libraryPreferences.restoreSong(id) }
    fun restoreAllHiddenSongs() = viewModelScope.launch {
        // Snapshot both sides of the logical recycle bin before either DataStore flow can emit.
        // Artist-owned song IDs are restored once by restoreAllSongs; removing each artist flag
        // then reveals the same collection without a duplicate/partially-restored state.
        val artists = state.value.hiddenArtists.toList()
        libraryPreferences.restoreAllSongs()
        artists.forEach { preferencesRepository.removeHiddenArtist(it) }
    }
    fun hideSong(song: Song) = viewModelScope.launch { libraryPreferences.hideSong(song.id) }

    /** Removes a Deleted-items/bin record after Android has permanently removed its media file. */
    fun discardHiddenSong(id: Long) = viewModelScope.launch {
        libraryPreferences.discardHiddenSong(id)
        refresh()
    }

    fun setArtistPhoto(artist: String, uri: Uri?) = viewModelScope.launch {
        val persistedUri = if (uri != null) {
            preferencesRepository.persistArtistImage(uri.toString())
        } else null
        preferencesRepository.setArtistImage(artist, persistedUri)
    }

    fun hideArtist(artist: String) = viewModelScope.launch {
        val artistSongs = allRawSongs.filter { it.artist.equals(artist, ignoreCase = true) }
        artistSongs.forEach { libraryPreferences.hideSong(it.id) }
        preferencesRepository.addHiddenArtist(artist)
    }

    fun restoreArtist(artist: String) = viewModelScope.launch {
        val artistSongs = allRawSongs.filter { it.artist.equals(artist, ignoreCase = true) }
        artistSongs.forEach { libraryPreferences.restoreSong(it.id) }
        preferencesRepository.removeHiddenArtist(artist)
    }

    fun createPlaylist(name: String, songIds: Set<Long>, onDone: (XvoxPlaylist?) -> Unit) =
        viewModelScope.launch { onDone(libraryPreferences.createPlaylist(name, songIds)) }

    fun addToPlaylist(playlistId: String, song: Song, onDone: (XvoxPlaylist?) -> Unit) =
        viewModelScope.launch { onDone(libraryPreferences.addSongToPlaylist(playlistId, song.id)) }

    fun removeFromPlaylist(playlistId: String, song: Song, onDone: (XvoxPlaylist?) -> Unit) =
        viewModelScope.launch { onDone(libraryPreferences.removeSongFromPlaylist(playlistId, song.id)) }

    fun renamePlaylist(playlistId: String, name: String, onDone: (XvoxPlaylist?) -> Unit) =
        viewModelScope.launch { onDone(libraryPreferences.renamePlaylist(playlistId, name)) }

    fun savePlaylistCover(playlistId: String, songIds: List<Long>, customUri: Uri?, onDone: (XvoxPlaylist?) -> Unit) {
        viewModelScope.launch {
            val persistedUri = if (customUri != null) coverStorage.persist(playlistId, customUri)
            else { coverStorage.delete(playlistId); null }
            val updated = libraryPreferences.setPlaylistCover(playlistId, songIds, persistedUri)
            onDone(updated)
        }
    }

    fun deletePlaylist(playlistId: String, onDone: () -> Unit) = viewModelScope.launch {
        libraryPreferences.deletePlaylist(playlistId)
        coverStorage.delete(playlistId)
        if (playlistId in _likedPlaylistIds.value) toggleLikedPlaylist(playlistId)
        onDone()
    }

    fun playlistSongs(playlist: XvoxPlaylist): List<Song> {
        val byId = _state.value.songs.associateBy { it.id }
        return playlist.songIds.mapNotNull { byId[it] }
    }

    fun likedSongs(): List<Song> {
        val liked = _state.value.likedSongIds
        return _state.value.songs.filter { it.id in liked }
    }

    fun loadInfo(song: Song, onLoaded: (SongInfo) -> Unit) = viewModelScope.launch {
        val info = withContext(Dispatchers.IO) { infoReader.read(song) }
        onLoaded(info)
    }

    /** [source] is the collection the song was started from; it is what the badge reports later. */
    fun recordPlayedFromLibrary(song: Song, currentSongId: Long?, source: String? = null) {
        // Counted before the early return so a replay of the current song still counts.
        viewModelScope.launch { preferencesRepository.recordPlayCount(song.id) }
        if (song.id == currentSongId) return
        transitionId++
        promote(song, RecentTransitionRequest(id = transitionId, songId = song.id, mode = RecentTransitionMode.LIBRARY), source)
    }

    fun recordPlayedFromRecent(song: Song, currentSongId: Long?) {
        if (song.id == currentSongId) return
        promote(song, RecentTransitionRequest(id = _state.value.recentTransition.id, songId = null, mode = RecentTransitionMode.NONE),
            _state.value.recentSources[song.id])
    }

    private fun promote(song: Song, transition: RecentTransitionRequest, source: String?) {
        _state.update { current ->
            val kept = com.xvox.music.data.preferences.XvoxRecentHistoryCapacity.apply(
                buildList {
                    add(song)
                    addAll(current.recentlyPlayed.filterNot { it.id == song.id })
                },
                recentHistoryCapacity
            )
            val sources = if (source.isNullOrBlank()) current.recentSources else current.recentSources + (song.id to source)
            current.copy(
                recentlyPlayed = kept,
                recentSources = sources.filterKeys { id -> kept.any { it.id == id } },
                recentTransition = transition
            )
        }
        viewModelScope.launch { preferencesRepository.recordRecentSong(song.id, source) }
    }

    /**
     * Recents stack from every source, not just All Songs: a track that has been filtered out of
     * the main library is still resolved here.
     */
    private fun resolveRecent(songs: List<Song>, ids: List<Long>): List<Song> {
        if (ids.isEmpty()) return emptyList()
        val byId = HashMap<Long, Song>(songs.size + 16)
        songs.forEach { byId[it.id] = it }
        allRawSongs.forEach { byId.putIfAbsent(it.id, it) }
        return ids.mapNotNull { byId[it] }
    }

    fun renameArtist(oldName: String, newName: String, mergeDuplicates: Boolean = false) = viewModelScope.launch {
        preferencesRepository.renameArtist(oldName, newName, mergeDuplicates)
        if (oldName in _likedArtists.value) {
            // Renaming into an already-liked artist must retain one liked entry rather than
            // toggling the destination back off.
            val updatedLikes = (_likedArtists.value - oldName) + newName
            _likedArtists.value = updatedLikes
            favoritesPrefs.edit().putStringSet("artists", HashSet(updatedLikes)).apply()
        }
        val existingPhoto = state.value.customArtistImages[oldName]
        if (existingPhoto != null) {
            preferencesRepository.setArtistImage(newName, existingPhoto)
            preferencesRepository.setArtistImage(oldName, null)
        }
        refresh()
    }

    fun unmergeArtist(artistName: String) = viewModelScope.launch {
        preferencesRepository.unmergeArtist(artistName)
        refresh()
    }

    fun revertArtist(artistName: String) = viewModelScope.launch {
        preferencesRepository.revertArtist(artistName)
        refresh()
    }

    fun setHomeSectionMerged(id: String, merged: Boolean) = viewModelScope.launch {
        preferencesRepository.setHomeSectionMerged(id, merged)
    }

    fun addHiddenSearchArtist(artist: String) = viewModelScope.launch {
        preferencesRepository.addHiddenSearchArtist(artist)
    }

    fun addHiddenSearchPlaylist(playlistId: String) = viewModelScope.launch {
        preferencesRepository.addHiddenSearchPlaylist(playlistId)
    }

    val recentSearches: StateFlow<List<String>> = preferencesRepository.recentSearches
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun addRecentSearch(query: String) = viewModelScope.launch {
        if (query.isNotBlank()) preferencesRepository.addRecentSearch(query.trim())
    }

    fun removeRecentSearch(query: String) = viewModelScope.launch {
        preferencesRepository.removeRecentSearch(query)
    }

    fun clearRecentSearches() = viewModelScope.launch {
        preferencesRepository.clearRecentSearches()
    }

    fun setArtistColumns(value: Int) = viewModelScope.launch { preferencesRepository.setArtistColumns(value) }
    fun setArtistGap(value: Int) = viewModelScope.launch { preferencesRepository.setArtistGap(value) }
    fun setArtistRows(value: Int) = viewModelScope.launch { preferencesRepository.setArtistRows(value) }
    fun setArtistHideText(hide: Boolean) = viewModelScope.launch { preferencesRepository.setArtistHideText(hide) }
    fun setArtistDirection(direction: String) = viewModelScope.launch { preferencesRepository.setArtistDirection(direction) }
    fun setPlaylistRows(rows: Int) = viewModelScope.launch { preferencesRepository.setPlaylistRows(rows) }
    fun setHomeMerge(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setHomeMerge(enabled) }
    fun setHomeSectionOrder(order: List<String>) = viewModelScope.launch { preferencesRepository.setHomeSectionOrder(order) }
    fun setHomeSectionVisible(id: String, visible: Boolean) = viewModelScope.launch { preferencesRepository.setHomeSectionVisible(id, visible) }
    fun setPlaylistStyle(style: String) = viewModelScope.launch { preferencesRepository.setPlaylistStyle(style) }
    fun setPlaylistLongHeight(height: Int) = viewModelScope.launch { preferencesRepository.setPlaylistLongHeight(height) }
    fun setHomeLayoutStyle(style: String) = viewModelScope.launch { preferencesRepository.setHomeLayoutStyle(style) }
    fun setHomeScrollDirection(direction: String) = viewModelScope.launch { preferencesRepository.setHomeScrollDirection(direction) }
    /** Legacy callers affect portrait only; landscape has its own persisted range. */
    fun setHomeColumns(columns: Int) = setHomePortraitColumns(columns)
    fun setHomePortraitColumns(columns: Int) = viewModelScope.launch { preferencesRepository.setHomePortraitColumns(columns) }
    fun setHomeLandscapeColumns(columns: Int) = viewModelScope.launch { preferencesRepository.setHomeLandscapeColumns(columns) }
    fun setHomeHorizontalRows(rows: Int) = viewModelScope.launch { preferencesRepository.setHomeHorizontalRows(rows) }
    fun setRecentsPlacement(placement: String) = viewModelScope.launch { preferencesRepository.setRecentsPlacement(placement) }

    override fun onCleared() {
        mediaStoreRefreshJob?.cancel()
        runCatching { getApplication<Application>().contentResolver.unregisterContentObserver(mediaStoreObserver) }
        super.onCleared()
    }
}
