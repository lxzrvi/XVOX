package com.xvox.music.prototype

import androidx.compose.runtime.staticCompositionLocalOf

internal class XvoxNav(
    val onOpenAllSongs: () -> Unit = {},
    val onOpenFolderTracks: (String) -> Unit = {},
    val onOpenArtist: (String) -> Unit = {},
    val onOpenFolders: () -> Unit = {},
    val onOpenEqualizer: () -> Unit = {},
    val onOpenDashboard: () -> Unit = {},
    val onSongOptions: (title: String, sub: String) -> Unit = { _, _ -> }
)

internal val LocalXvoxNav = staticCompositionLocalOf { XvoxNav() }
