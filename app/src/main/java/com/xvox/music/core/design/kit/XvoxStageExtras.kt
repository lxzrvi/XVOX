package com.xvox.music.core.design.kit

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.xvox.music.R
import com.xvox.music.core.design.theme.ProvideXvoxNowPlayingChrome
import com.xvox.music.core.design.theme.XvoxContinuousShape
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.blur.xvoxGlassRim
import com.xvox.music.core.ui.glass.xvoxClearGlassBackdrop
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.features.home.HomeViewModel
import com.xvox.music.features.home.XvoxSongActions
import com.xvox.music.features.home.XvoxSongArtwork
import com.xvox.music.player.nowplaying.XvoxNowPlaying
import com.xvox.music.player.playback.MainPlayerViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * PrismalAGSL search: large title, a liquid-glass capsule field with leading magnifier, trailing
 * clear, and a Cancel button beside it — then a RESULTS caption over BitChord-styled glass rows.
 */
@Composable
fun StageSearchPage(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onDismiss: () -> Unit,
    songs: List<Song>,
    playlists: List<com.xvox.music.data.preferences.XvoxPlaylist> = emptyList(),
    currentSongId: Long?,
    topPadding: Dp,
    bottomPadding: Dp,
    onPlay: (Song, List<Song>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = XvoxTheme.colors
    val backdrop = xvoxClearGlassBackdrop()
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val needle = query.text.trim()
    val results = remember(needle, songs) {
        if (needle.isEmpty()) emptyList()
        else songs.filter {
            it.title.contains(needle, true) || it.artist.contains(needle, true) ||
                it.displayName.contains(needle, true) || it.folderName.contains(needle, true)
        }
    }
    val playlistHits = remember(needle, playlists) {
        if (needle.isEmpty()) emptyList()
        else playlists.filter { it.name.contains(needle, true) }
    }
    val artistHits = remember(needle, songs) {
        if (needle.isEmpty()) emptyList()
        else songs.filter { it.artist.contains(needle, true) }
            .groupBy { it.artist }
            .map { (name, list) -> name to list }
            .sortedBy { it.first.lowercase() }
    }
    // Session history: tapping a result remembers the words that found it.
    val history = XvoxSearchHistory.items
    val suggestions = remember(songs) { songs.shuffled(kotlin.random.Random(7)).take(8) }
    val isSearchActive = isFocused || query.text.isNotEmpty()
    val searchAnimationSpec = spring<Float>(dampingRatio = 0.84f, stiffness = 420f)
    val cancelWidth = 72.dp
    val cancelGap = 10.dp
    val cancelSpace by animateDpAsState(
        targetValue = if (isSearchActive) cancelWidth + cancelGap else 0.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
        label = "searchCancelSpace"
    )
    val cancelAlpha by animateFloatAsState(
        targetValue = if (isSearchActive) 1f else 0f,
        animationSpec = searchAnimationSpec,
        label = "searchCancelAlpha"
    )
    val fieldScale by animateFloatAsState(
        targetValue = if (isSearchActive) 0.985f else 1f,
        animationSpec = searchAnimationSpec,
        label = "searchFieldScale"
    )
    // Keep cancelSpace referenced so the lane animates with focus even when width is weight-based.
    @Suppress("UNUSED_EXPRESSION")
    cancelSpace

    // Translucent, so the page underneath shows through its blur: the search page sits on the
    // app rather than replacing it.
    Box(
        modifier
            .fillMaxSize()
            .background(colors.background.copy(alpha = .66f))
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding)
        ) {
            item(key = "search_head") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(
                        "Search",
                        color = colors.primaryText, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(48.dp)
                                .graphicsLayer {
                                    scaleX = fieldScale
                                    scaleY = fieldScale
                                }
                        ) {
                            PrismalGlassSurface(
                                modifier = Modifier.fillMaxSize().xvoxGlassRim(RoundedCornerShape(50)),
                                backdrop = backdrop,
                                shape = { PrismalCapsule() },
                                blurRadius = 8.dp,
                                tintAlpha = .40f
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_xvox_search),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = colors.secondaryText
                                    )
                                    Box(Modifier.weight(1f)) {
                                        if (query.text.isEmpty()) {
                                            Text(
                                                "Search",
                                                color = colors.secondaryText,
                                                fontSize = 17.sp,
                                                letterSpacing = (-0.3).sp
                                            )
                                        }
                                        BasicTextField(
                                            value = query,
                                            onValueChange = onQueryChange,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { isFocused = it.isFocused },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                color = colors.primaryText,
                                                fontSize = 17.sp,
                                                letterSpacing = (-0.3).sp
                                            ),
                                            cursorBrush = SolidColor(colors.primaryAccent)
                                        )
                                    }
                                    if (query.text.isNotEmpty()) {
                                        Icon(
                                            painterResource(R.drawable.ic_xvox_close),
                                            contentDescription = "Clear",
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    onQueryChange(TextFieldValue())
                                                    focusManager.clearFocus()
                                                },
                                            tint = colors.secondaryText
                                        )
                                    }
                                }
                            }
                        }
                        Box(
                            Modifier
                                .width(if (isSearchActive) cancelWidth else 0.dp)
                                .height(48.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                "Cancel",
                                color = colors.primaryAccent,
                                fontSize = 17.sp,
                                letterSpacing = (-0.3).sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Visible,
                                modifier = Modifier
                                    .padding(start = cancelGap)
                                    .graphicsLayer {
                                        alpha = cancelAlpha
                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        onDismiss()
                                        focusManager.clearFocus()
                                    }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (needle.isNotEmpty()) {
                        Text(
                            when {
                                results.isEmpty() -> "No Results"
                                else -> "${results.size} match${if (results.size == 1) "" else "es"}"
                            },
                            color = colors.secondaryText, fontSize = 13.sp
                        )
                    }
                }
            }
            if (playlistHits.isNotEmpty()) {
                item(key = "pl_header") {
                    Text(
                        "PLAYLISTS",
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 6.dp)
                    )
                }
                items(playlistHits, key = { "search_pl_${it.id}" }) { playlist ->
                    val list = remember(playlist.id, songs) {
                        playlist.songIds.mapNotNull { id -> songs.firstOrNull { it.id == id } }
                    }
                    SearchRow(
                        title = playlist.name,
                        subtitle = "${list.size} songs",
                        artwork = list.firstOrNull()?.artworkUri,
                        accent = colors.primaryAccent,
                        secondary = colors.secondaryText,
                        primary = colors.primaryText,
                        onClick = {
                            XvoxSearchHistory.remember(needle)
                            list.firstOrNull()?.let { onPlay(it, list) }
                        }
                    )
                }
            }
            if (artistHits.isNotEmpty()) {
                item(key = "art_header") {
                    Text(
                        "ARTISTS",
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 6.dp)
                    )
                }
                items(artistHits, key = { "search_art_${it.first}" }) { (name, list) ->
                    SearchRow(
                        title = name,
                        subtitle = "${list.size} songs",
                        artwork = list.firstOrNull()?.artworkUri,
                        accent = colors.primaryAccent,
                        secondary = colors.secondaryText,
                        primary = colors.primaryText,
                        round = true,
                        onClick = {
                            XvoxSearchHistory.remember(needle)
                            list.firstOrNull()?.let { onPlay(it, list) }
                        }
                    )
                }
            }
            if (needle.isNotEmpty() && results.isNotEmpty()) {
                item(key = "results_header") {
                    Text(
                        "RESULTS",
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 6.dp)
                    )
                }
            }
            items(results, key = { "search_${it.id}" }) { song ->
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val pressedFill = if (colors.isLight) Color.Black.copy(alpha = .07f)
                else Color.White.copy(alpha = .10f)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(XvoxContinuousShape(14.dp))
                        .background(if (pressed) pressedFill else Color.Transparent)
                        .clickable(interactionSource = interaction, indication = null) {
                            XvoxSearchHistory.remember(needle)
                            onPlay(song, results)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    XvoxSongArtwork(
                        artwork = song.artworkUri,
                        requestSize = 128,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(7.dp))
                    )
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            song.title,
                            color = if (song.id == currentSongId) colors.primaryAccent else colors.primaryText,
                            fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                            letterSpacing = (-0.3).sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            song.artist.ifBlank { "Unknown artist" },
                            color = colors.secondaryText, fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        painterResource(R.drawable.ic_xvox_caret_right),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = colors.secondaryText.copy(alpha = .55f)
                    )
                }
            }
            if (needle.isEmpty()) {
                if (history.isNotEmpty()) {
                    item(key = "recent_header") {
                        Text(
                            "RECENT SEARCHES",
                            color = colors.secondaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                            modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp)
                        )
                    }
                    item(key = "recent_chips") {
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(history.toList(), key = { "hist_${it}" }) { term ->
                                // A small card, not a chip: the words plus the mark that found them.
                                Row(
                                    Modifier
                                        .width(126.dp)
                                        .height(62.dp)
                                        .clip(XvoxContinuousShape(15.dp))
                                        .background(colors.card)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            onQueryChange(
                                                TextFieldValue(
                                                    term,
                                                    selection = androidx.compose.ui.text.TextRange(term.length)
                                                )
                                            )
                                        }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_xvox_search),
                                        contentDescription = null,
                                        tint = colors.secondaryText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        term,
                                        color = colors.primaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = (-0.2).sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "suggest_header") {
                    Text(
                        "MADE FOR YOU",
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 6.dp)
                    )
                }
                items(suggestions, key = { "sugg_${it.id}" }) { song ->
                    SearchRow(
                        title = song.title,
                        subtitle = song.artist.ifBlank { "Unknown artist" },
                        artwork = song.artworkUri,
                        accent = colors.primaryAccent,
                        secondary = colors.secondaryText,
                        primary = if (song.id == currentSongId) colors.primaryAccent else colors.primaryText,
                        onClick = { onPlay(song, suggestions) }
                    )
                }
            }
            if (needle.isNotEmpty() && results.isEmpty() && playlistHits.isEmpty() && artistHits.isEmpty()) {
                item(key = "no_results") {
                    Text(
                        "Nothing matches “$needle”.",
                        color = colors.secondaryText,
                        fontSize = 17.sp,
                        letterSpacing = (-0.3).sp,
                        modifier = Modifier.padding(start = 20.dp, top = 24.dp)
                    )
                }
            }
        }
    }
}

/**
 * The full Now Playing screen, opened by tapping the mini player. It is the same screen the app
 * has always had (its iOS layout follows the "UI style" setting), hosted here because the stage
 * replaced the shell that used to host it.
 */
@Composable
fun StageNowPlayingHost(
    playerVm: MainPlayerViewModel,
    homeVm: HomeViewModel,
    modifier: Modifier = Modifier
) {
    val prepared by remember(playerVm) {
        playerVm.state.map { it.nowPlayingPrepared }.distinctUntilChanged()
    }.collectAsState(initial = false)
    if (!prepared) return
    StageNowPlayingContent(playerVm, homeVm, modifier)
}

@Composable
private fun StageNowPlayingContent(
    playerVm: MainPlayerViewModel,
    homeVm: HomeViewModel,
    modifier: Modifier
) {
    val context = LocalContext.current
    val player by playerVm.state.collectAsStateWithLifecycle()
    val home by homeVm.state.collectAsStateWithLifecycle()
    val song = player.queue.firstOrNull { it.id == player.currentSongId }
        ?: home.songs.firstOrNull { it.id == player.currentSongId }
        ?: return
    BackHandler(enabled = player.nowPlayingVisible) { playerVm.closeNowPlaying() }
    // Chrome keeper. The Mini Player and the tab bar are drawn from one shared sheet link, so a
    // link that gets stranded takes both of them away and only a restart brings them back. Two
    // things strand it: a drag that outlived its gesture, and a full player that was prepared but
    // never became visible (mounted just below the viewport, so the page is visible but the chrome
    // believes the player is up). Both are repaired here, from the player's own state.
    val npVisibleNow by androidx.compose.runtime.rememberUpdatedState(player.nowPlayingVisible)
    val npPreparedNow by androidx.compose.runtime.rememberUpdatedState(player.nowPlayingPrepared)
    LaunchedEffect(Unit) {
        val link = com.lxzrvi.xvox.ui.XvoxSheetLink
        var stranded = 0
        var ghost = 0
        while (true) {
            kotlinx.coroutines.delay(400)
            if (link.holding()) {
                stranded = 0
                ghost = 0
                continue
            }
            val visible = npVisibleNow
            val prepared = npPreparedNow
            val wrong = if (visible) link.progress < .02f else link.progress > .02f
            stranded = if (wrong) stranded + 1 else 0
            if (stranded >= 2) {
                stranded = 0
                link.active = false
                link.progress = if (visible) 1f else 0f
            }
            // Prepared without being visible is not a resting state: no finger is down, so the
            // handoff it was prepared for never happened. Release it.
            ghost = if (prepared && !visible) ghost + 1 else 0
            if (ghost >= 3) {
                ghost = 0
                playerVm.closeNowPlaying()
            }
        }
    }
    val queueShown = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val songOptions = com.xvox.music.features.home.rememberMaterialSongOptions(playerVm, homeVm)
    AnimatedVisibility(
        visible = player.nowPlayingPrepared,
        enter = EnterTransition.None,
        exit = ExitTransition.None,
        modifier = modifier
            .fillMaxSize()
    ) {
        ProvideXvoxNowPlayingChrome {
            XvoxNowPlaying(
                song = song,
                queue = player.queue,
                queueOccurrenceIds = player.queueOccurrenceIds,
                currentIndex = player.currentIndex,
                isPlaying = player.isPlaying,
                position = player.position,
                duration = player.duration,
                entranceEnabled = player.nowPlayingVisible,
                dragLink = com.lxzrvi.xvox.ui.XvoxSheetLink,
                onClose = { playerVm.closeNowPlaying() },
                onDismissStart = { playerVm.beginNowPlayingDismissal() },
                onTogglePlay = { playerVm.togglePlay() },
                onPlayQueueIndex = { playerVm.playQueueIndex(it, keepPlayingState = true) },
                onSeek = { playerVm.seekTo(it) },
                isLiked = song.id in home.likedSongIds,
                onToggleLiked = { homeVm.toggleLiked(song) },
                onShare = { XvoxSongActions.share(context, song) },
                isShuffleEnabled = player.isShuffleEnabled,
                repeatMode = player.repeatMode,
                onToggleShuffle = { playerVm.toggleShuffle() },
                onToggleRepeat = { playerVm.toggleRepeat() },
                shuffleMethod = player.shuffleMethod,
                repeatTimesLeft = player.repeatTimesLeft,
                playerStyle = player.playerStyle,
                playingSource = player.playingSource,
                onSleepTimer = { playerVm.setSleepTimer(it) },
                onMoveQueue = { from, to -> playerVm.moveQueueItem(from, to) },
                onRemoveQueue = { playerVm.removeFromQueueAt(it) },
                onQueueVisibility = { queueShown.set(it) },
                onSongOptions = { target, index ->
                    val extras = mutableListOf<Pair<String, () -> Unit>>()
                    if (index != player.currentIndex) {
                        extras += "Remove from queue" to { playerVm.removeFromQueueAt(index) }
                    }
                    songOptions(target, { playerVm.playQueueIndex(index, keepPlayingState = true) }, extras)
                }
            )
        }
    }
}

/** Session-level search history, so the search page can offer what was looked for before. */
internal object XvoxSearchHistory {
    val items = androidx.compose.runtime.mutableStateListOf<String>()

    fun remember(term: String) {
        val clean = term.trim()
        if (clean.length < 2) return
        items.remove(clean)
        items.add(0, clean)
        while (items.size > 8) items.removeAt(items.lastIndex)
    }
}

/** One result row: artwork, title over subtitle, chevron. Shared by every search section. */
@Composable
private fun SearchRow(
    title: String,
    subtitle: String,
    artwork: Any?,
    accent: Color,
    primary: Color,
    secondary: Color,
    round: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(XvoxContinuousShape(14.dp))
            .background(if (pressed) secondary.copy(alpha = .10f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        XvoxSongArtwork(
            artwork = artwork,
            requestSize = 128,
            modifier = Modifier
                .size(44.dp)
                .clip(if (round) CircleShape else RoundedCornerShape(7.dp))
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                title, color = primary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle, color = secondary, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            painterResource(R.drawable.ic_xvox_caret_right),
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = accent.copy(alpha = .55f)
        )
    }
}
