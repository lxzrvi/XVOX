// EXACT CODE REPLACE KARO (poori file) - koi extra kaam nahi. Path: app/src/main/java/com/xvox/music/features/home/HomeScreenOverlays.kt
package com.xvox.music.features.home

import android.content.Context
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.overlay.XvoxBoxPresentation
import com.xvox.music.core.ui.overlay.XvoxOverlayController
import com.xvox.music.features.settings.components.XvoxTransactionalFooterActions
import com.xvox.music.data.preferences.XvoxPlaylist
import com.xvox.music.features.playlist.CreatePlaylistBox
import com.xvox.music.features.playlist.PlaylistPickerBox
import com.xvox.music.player.playback.MainPlayerViewModel

fun showCreatePlaylistOverlay(
    overlays: XvoxOverlayController,
    viewModel: HomeViewModel,
    songs: List<Song>,
    initialSong: Song? = null,
    initialSongIds: Set<Long> = emptySet(),
    onCreated: (() -> Unit)? = null
) {
    overlays.showBox("Create playlist") {
        CreatePlaylistBox(
            songs = songs,
            initialSong = initialSong,
            initialSongIds = initialSongIds,
            onCreate = { name, ids ->
                viewModel.createPlaylist(name, ids) { playlist ->
                    overlays.hideBox()
                    if (playlist != null) {
                        // The preferences flow immediately feeds Home's reactive Playlist section;
                        // clear any source selection only after creation actually succeeds.
                        onCreated?.invoke()
                        overlays.showP("Playlist created")
                    }
                }
            }
        )
    }
}

fun showPlaylistPickerOverlay(
    overlays: XvoxOverlayController,
    viewModel: HomeViewModel,
    song: Song,
    playlists: List<XvoxPlaylist>,
    songs: List<Song>
) {
    overlays.showBox("Add / Remove from Playlist") {
        PlaylistPickerBox(
            song = song,
            playlists = playlists,
            onCreate = { showCreatePlaylistOverlay(overlays, viewModel, songs, song) },
            onAdd = { playlist ->
                viewModel.addToPlaylist(playlist.id, song) { updated ->
                    if (updated != null) {
                        overlays.hideBox()
                        overlays.showP("Added to ${updated.name}")
                    }
                }
            },
            onRemove = { playlist ->
                viewModel.removeFromPlaylist(playlist.id, song) { updated ->
                    if (updated != null) {
                        overlays.hideBox()
                        overlays.showP("Removed from ${updated.name}")
                    }
                }
            },
            songs = songs,
            songsFor = viewModel::playlistSongs
        )
    }
}

fun showDeleteOverlay(
    overlays: XvoxOverlayController,
    context: Context,
    song: Song,
    playerViewModel: MainPlayerViewModel,
    viewModel: HomeViewModel,
    deleteLauncher: ActivityResultLauncher<IntentSenderRequest>,
    onPendingDelete: (Song) -> Unit
) {
    overlays.showBox("Remove song") {
        DeleteSongBox(
            song = song,
            onRemoveApp = {
                // Same confirmation shape as leaving the app.
                overlays.showBox("Delete from XVOX?") {
                    com.xvox.music.shell.XvoxConfirmBox(
                        question = "Delete \"${song.title}\" from XVOX?",
                        detail = "It moves to Settings › Deleted songs. The file stays on your device.",
                        confirmLabel = "Delete",
                        onConfirm = {
                            playerViewModel.removeFromQueue(song.id)
                            viewModel.hideSong(song)
                            overlays.hideBox()
                            overlays.showP("Moved to Deleted songs")
                        },
                        onCancel = overlays::hideBox
                    )
                }
            },
            onDeleteDevice = {
                overlays.showBox("Delete from device?") {
                    com.xvox.music.shell.XvoxConfirmBox(
                        question = "Permanently delete \"${song.title}\"?",
                        detail = "The file is removed from storage. This cannot be undone.",
                        confirmLabel = "Delete",
                        danger = true,
                        onCancel = overlays::hideBox,
                        onConfirm = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val pending = XvoxSongActions.deletePendingIntent(context, song)
                                if (pending != null) {
                                    onPendingDelete(song)
                                    overlays.hideBox()
                                    deleteLauncher.launch(
                                        IntentSenderRequest.Builder(pending.intentSender).build()
                                    )
                                }
                            } else {
                                val deleted = XvoxSongActions.deleteLegacy(context, song)
                                overlays.hideBox()
                                if (deleted) {
                                    playerViewModel.removeFromQueue(song.id)
                                    viewModel.refresh()
                                    overlays.showP("Deleted from device")
                                }
                            }
                        }
                    )
                }
            }
        )
    }
}

fun showAddToQueueOverlay(
    overlays: XvoxOverlayController,
    playerViewModel: MainPlayerViewModel,
    song: Song
) {
    val liveState = playerViewModel.state.value
    overlays.showBox("Add to queue") {
        AddToQueueBox(
            activeQueueName = liveState.activeQueueName,
            savedQueues = liveState.savedQueues,
            onAddToCurrent = {
                val msg = playerViewModel.addToQueue(song)
                overlays.hideBox()
                overlays.showP(msg)
            },
            onAddToSaved = { saved ->
                val msg = playerViewModel.addToSavedQueue(saved.id, song)
                overlays.hideBox()
                overlays.showP(msg)
            },
            onAddToNew = {
                val msg = playerViewModel.addToNewQueue(song)
                overlays.hideBox()
                overlays.showP(msg)
            }
        )
    }
}

fun showMultiAddToQueueOverlay(
    overlays: XvoxOverlayController,
    playerViewModel: MainPlayerViewModel,
    songs: List<Song>,
    onDone: () -> Unit = {}
) {
    val liveState = playerViewModel.state.value
    overlays.showBox("Add to queue") {
        AddToQueueBox(
            activeQueueName = liveState.activeQueueName,
            savedQueues = liveState.savedQueues,
            songCount = songs.size,
            onAddToCurrent = {
                val msg = playerViewModel.addToQueue(songs)
                overlays.hideBox()
                overlays.showP(msg)
                onDone()
            },
            onAddToSaved = { saved ->
                val msg = playerViewModel.addToSavedQueue(saved.id, songs)
                overlays.hideBox()
                overlays.showP(msg)
                onDone()
            },
            onAddToNew = {
                val msg = playerViewModel.addToNewQueue(songs)
                overlays.hideBox()
                overlays.showP(msg)
                onDone()
            }
        )
    }
}

fun showSongFileEditOverlay(
    overlays: XvoxOverlayController,
    song: Song,
    viewModel: HomeViewModel
) {
    overlays.showBox(title = "Edit song") {
        SongFileEditBox(
            song = song,
            onCancel = overlays::hideBox,
            onSaved = { saved ->
                // The selected cover was embedded into the actual audio file before this callback.
                // Keep its local copy only as an immediate per-track preview while MediaStore's
                // album-art index catches up with the changed file.
                if (saved.artworkPreviewUri != null) {
                    viewModel.setSongArtworkOverride(saved.mediaUri, saved.artworkPreviewUri)
                }
                if (saved.titleChanged || saved.createdCopy) {
                    // The editor already re-read this exact DISPLAY_NAME and TITLE. It preserves
                    // a newly indexed tag title when confirmed, otherwise safely derives the
                    // visible title from the physical filename instead of surfacing stale metadata.
                    viewModel.setSongTitleOverride(
                        mediaUri = saved.mediaUri,
                        displayName = saved.displayName,
                        title = saved.displayTitle.ifBlank { song.title }
                    )
                }
                overlays.hideBox()
                viewModel.refresh()
                overlays.showP(saved.message)
            }
        )
    }
}

fun showSongOptionsOverlay(
    overlays: XvoxOverlayController,
    context: Context,
    song: Song,
    isLiked: Boolean,
    playlist: XvoxPlaylist? = null,
    playlistMembership: List<XvoxPlaylist> = emptyList(),
    recent: Boolean = false,
    viewModel: HomeViewModel,
    playerViewModel: MainPlayerViewModel,
    playlists: List<XvoxPlaylist>,
    songs: List<Song>,
    deleteLauncher: ActivityResultLauncher<IntentSenderRequest>,
    onPendingDelete: (Song) -> Unit,
    onSelect: (() -> Unit)? = null,
    sectionSettingsLabel: String? = null,
    onSectionSettings: (() -> Unit)? = null,
    /** Material style shows the tonal bottom sheet instead of the lifted card menu. */
    material: Boolean = false,
    /** iOS style answers Song info with the same glass card Now Playing uses. */
    ios: Boolean = false,
    onPlayOverride: (() -> Unit)? = null,
    extraActions: List<Pair<String, () -> Unit>> = emptyList()
) {
    val actualSource = when {
        recent -> "Recently Played"
        playlist != null -> playlist.name
        song.source.isNotBlank() -> song.source
        else -> "All Songs"
    }
    val sourcedSong = song.copy(source = actualSource)

    if (material) {
        // No card is lifted here, so drop the long-press snapshot.
        com.xvox.music.core.ui.effects.XvoxLongPressOrigin.consume()
        val extras = mutableListOf<Pair<String, () -> Unit>>()
        extras += extraActions
        onSelect?.let { extras += "Select" to it }
        playlist?.let { active ->
            extras += "Remove from ${active.name}" to {
                viewModel.removeFromPlaylist(active.id, sourcedSong) { updated ->
                    if (updated != null) overlays.showP("Removed from ${updated.name}")
                }
                Unit
            }
        }
        if (recent) {
            extras += "Remove from recent" to {
                viewModel.removeFromRecent(sourcedSong)
                overlays.showP("Removed from Recently Played")
            }
        }
        XvoxMaterialSongSheet.request = XvoxMaterialSongRequest(
            song = sourcedSong,
            liked = isLiked,
            onPlay = onPlayOverride ?: {
                val currentSongId = playerViewModel.state.value.currentSongId
                if (recent) {
                    viewModel.recordPlayedFromRecent(sourcedSong, currentSongId)
                } else {
                    viewModel.recordPlayedFromLibrary(sourcedSong, currentSongId, sourcedSong.source)
                }
                if (currentSongId == sourcedSong.id) playerViewModel.seekTo(0L)
                playerViewModel.play(sourcedSong, sourcedSong.source)
                Unit
            },
            onLiked = { viewModel.toggleLiked(sourcedSong) },
            onShare = { XvoxSongActions.share(context, sourcedSong) },
            onAddQueue = { overlays.showP(playerViewModel.addToQueue(sourcedSong)) },
            onPlayNext = { overlays.showP(playerViewModel.playNextInQueue(sourcedSong)) },
            onPlaylist = { showPlaylistPickerOverlay(overlays, viewModel, sourcedSong, playlists, songs) },
            onDelete = {
                showDeleteOverlay(overlays, context, sourcedSong, playerViewModel, viewModel, deleteLauncher, onPendingDelete)
            },
            onRingtone = {
                if (XvoxSongActions.canWriteSettings(context)) {
                    val success = XvoxSongActions.setRingtone(context, sourcedSong)
                    overlays.showP(if (success) "Ringtone set" else "Failed to set ringtone")
                } else {
                    XvoxSongActions.openWriteSettings(context)
                    overlays.showP("Allow modify system settings")
                }
            },
            onEdit = { showSongFileEditOverlay(overlays, sourcedSong, viewModel) },
            loadInfo = { done -> viewModel.loadInfo(sourcedSong) { done(it) } },
            extras = extras
        )
        return
    }

    overlays.showBox(
        title = "Song Options",
        // Held-item menu: the song lifts off the blurred page and its actions hang beneath it.
        presentation = XvoxBoxPresentation.HELD
    ) {
        SongOptionsBox(
            song = sourcedSong,
            liked = isLiked,
            onPlay = {
                val currentSongId = playerViewModel.state.value.currentSongId
                if (recent) {
                    viewModel.recordPlayedFromRecent(sourcedSong, currentSongId)
                } else {
                    viewModel.recordPlayedFromLibrary(sourcedSong, currentSongId, sourcedSong.source)
                }
                // The identity card is a play surface. Re-tapping its current song must replay
                // from the start rather than merely resuming at the old timestamp.
                if (currentSongId == sourcedSong.id) playerViewModel.seekTo(0L)
                playerViewModel.play(sourcedSong, sourcedSong.source)
                overlays.hideBox()
            },
            onSelect = onSelect?.let { select -> { overlays.hideBox(); select() } },
            onPlayNext = {
                val msg = playerViewModel.playNextInQueue(sourcedSong)
                overlays.hideBox()
                overlays.showP(msg)
            },
            onAddQueue = {
                val msg = playerViewModel.addToQueue(sourcedSong)
                overlays.hideBox()
                overlays.showP(msg)
            },
            onPlaylist = {
                overlays.hideBox()
                showPlaylistPickerOverlay(overlays, viewModel, sourcedSong, playlists, songs)
            },
            playlistName = playlist?.name,
            sectionSettingsLabel = sectionSettingsLabel,
            onSectionSettings = if (playlist == null) onSectionSettings?.let { act -> { overlays.hideBox(); act() } } else null,
            onEdit = {
                overlays.hideBox()
                showSongFileEditOverlay(overlays, sourcedSong, viewModel)
            },
            onRemovePlaylist = playlist?.let { activePlaylist ->
                {
                    viewModel.removeFromPlaylist(activePlaylist.id, sourcedSong) { updated ->
                        if (updated != null) {
                            overlays.hideBox()
                            overlays.showP("Removed from ${updated.name}")
                        }
                    }
                }
            },
            onLiked = {
                viewModel.toggleLiked(sourcedSong)
                overlays.hideBox()
                overlays.showP(if (isLiked) "Removed from liked" else "Added to liked")
            },
            onRemoveRecent = if (recent) {
                {
                    overlays.hideBox()
                    viewModel.removeFromRecent(sourcedSong)
                    overlays.showP("Removed from Recently Played")
                }
            } else null,
            onDelete = {
                overlays.hideBox()
                showDeleteOverlay(overlays, context, sourcedSong, playerViewModel, viewModel, deleteLauncher, onPendingDelete)
            },
            onInfo = {
                overlays.hideBox()
                if (ios) {
                    // iOS answers with its own glass card, the same one Now Playing shows.
                    com.xvox.music.player.nowplaying.XvoxIosInfoSheet.show(
                        com.xvox.music.player.nowplaying.XvoxIosInfoRequest(sourcedSong, sourcedSong.duration)
                    )
                    viewModel.loadInfo(sourcedSong) { info ->
                        com.xvox.music.player.nowplaying.XvoxIosInfoSheet.updateInfo(info)
                    }
                } else {
                    val infoState = androidx.compose.runtime.mutableStateOf(com.xvox.music.features.home.quickSongInfo(sourcedSong))
                    overlays.showBox(
                        title = "Song info",
                        bottomAction = {
                            XvoxTransactionalFooterActions(
                                onCancel = overlays::hideBox,
                                onOkay = overlays::hideBox
                            )
                        }
                    ) { SongInfoBox(info = infoState.value) }
                    viewModel.loadInfo(sourcedSong) { info -> infoState.value = info }
                }
            },
            onRingtone = {
                overlays.hideBox()
                if (XvoxSongActions.canWriteSettings(context)) {
                    val success = XvoxSongActions.setRingtone(context, sourcedSong)
                    overlays.showP(if (success) "Ringtone set" else "Failed to set ringtone")
                } else {
                    XvoxSongActions.openWriteSettings(context)
                    overlays.showP("Allow modify system settings")
                }
            },
            onShare = {
                overlays.hideBox()
                XvoxSongActions.share(context, sourcedSong)
            }
        )
    }
}
