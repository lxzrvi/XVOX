package com.xvox.music.prototype

import com.xvox.music.playback.XvoxPlayer
import com.xvox.music.playback.XvoxLibrary
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.ui.draw.clipToBounds
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

private val BgCanvas = Color(0xFF000000)
private val SurfaceDark1 = Color(0xFF121212)
private val SurfaceDark2 = Color(0xFF181818)
private val SurfaceLight = Color(0xFFE6E6E6)
private val InkLight = Color(0xFFF4F4F4)
private val InkDark = Color(0xFF0A0A0A)
private val InkMuted = Color(0xFF8A8A8A)

private val EaseSpring = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private data class LibraryItem(
    val id: String,
    val title: String,
    val sub: String,
    val duration: String,
    val songId: Long = -1L
)

private enum class LibraryCardTheme(
    val fill: Color,
    val ink: Color,
    val subInk: Color,
    val rowHover: Color,
    val squircleBg: Color,
    val squircleInk: Color,
    val squircleActiveBg: Color,
    val squircleActiveInk: Color,
    val inputBg: Color,
    val inputInk: Color,
    val inputPlaceholder: Color,
    val submitBg: Color,
    val submitInk: Color
) {
    LIGHT(
        fill = SurfaceLight,
        ink = InkDark,
        subInk = Color(0x9E0A0A0A),
        rowHover = Color(0x0C0A0A0A),
        squircleBg = Color(0x140A0A0A),
        squircleInk = InkDark,
        squircleActiveBg = InkDark,
        squircleActiveInk = InkLight,
        inputBg = Color(0x0F0A0A0A),
        inputInk = InkDark,
        inputPlaceholder = Color(0x730A0A0A),
        submitBg = InkDark,
        submitInk = Color.White
    ),
    DARK_1(
        fill = SurfaceDark1,
        ink = InkLight,
        subInk = Color(0xFF848484),
        rowHover = Color(0x09FFFFFF),
        squircleBg = Color(0xFF1C1C1C),
        squircleInk = Color(0xFFE4E4E4),
        squircleActiveBg = Color.White,
        squircleActiveInk = Color.Black,
        inputBg = Color(0xFF1A1A1A),
        inputInk = Color.White,
        inputPlaceholder = Color(0xFF6C6C6C),
        submitBg = Color.White,
        submitInk = Color.Black
    ),
    DARK_2(
        fill = SurfaceDark2,
        ink = InkLight,
        subInk = Color(0xFF8A8A8A),
        rowHover = Color(0x0AFFFFFF),
        squircleBg = Color(0xFF242424),
        squircleInk = Color(0xFFEAEAEA),
        squircleActiveBg = Color.White,
        squircleActiveInk = Color.Black,
        inputBg = Color(0xFF222222),
        inputInk = Color.White,
        inputPlaceholder = Color(0xFF737373),
        submitBg = Color.White,
        submitInk = Color.Black
    )
}

private enum class NotchVariant { TR_BL, TL_BR }

private data class LibraryCategory(
    val key: String,
    val title: String,
    val unitLabel: String,
    val addPlaceholder: String,
    val subPlaceholder: String,
    val theme: LibraryCardTheme,
    val variant: NotchVariant,
    val hasCornerAction: Boolean,
    val cornerIcon: ImageVector?,
    val cornerLabel: String,
    val rowGlyph: ImageVector
)

private class ReorderSession {
    val order = mutableStateListOf("all-tracks", "liked", "artists", "folders", "playlists")
    val heights = mutableStateMapOf<String, Int>()
    var draggedKey by mutableStateOf<String?>(null)
    var dragY by mutableFloatStateOf(0f)
}

@Composable
fun MonochromeMusicLibraryScreen() {
    val nav = LocalXvoxNav.current
    val categoriesMap = remember {
        mapOf(
            "all-tracks" to LibraryCategory(
                key = "all-tracks",
                title = "ALL TRACKS",
                unitLabel = "Tracks",
                addPlaceholder = "Track title...",
                subPlaceholder = "Artist",
                theme = LibraryCardTheme.LIGHT,
                variant = NotchVariant.TR_BL,
                hasCornerAction = true,
                cornerIcon = Icons.Outlined.Shuffle,
                cornerLabel = "Shuffle All",
                rowGlyph = Icons.Outlined.Album
            ),
            "liked" to LibraryCategory(
                key = "liked",
                title = "LIKED",
                unitLabel = "Liked",
                addPlaceholder = "New favorite track...",
                subPlaceholder = "Artist",
                theme = LibraryCardTheme.DARK_1,
                variant = NotchVariant.TL_BR,
                hasCornerAction = true,
                cornerIcon = Icons.Outlined.FavoriteBorder,
                cornerLabel = "New Fav",
                rowGlyph = Icons.Outlined.FavoriteBorder
            ),
            "artists" to LibraryCategory(
                key = "artists",
                title = "ARTISTS",
                unitLabel = "Artists",
                addPlaceholder = "Artist name...",
                subPlaceholder = "Albums",
                theme = LibraryCardTheme.DARK_2,
                variant = NotchVariant.TL_BR,
                hasCornerAction = false,
                cornerIcon = null,
                cornerLabel = "",
                rowGlyph = Icons.Outlined.Person
            ),
            "folders" to LibraryCategory(
                key = "folders",
                title = "FOLDERS",
                unitLabel = "Folders",
                addPlaceholder = "Folder path (/Name)...",
                subPlaceholder = "Size",
                theme = LibraryCardTheme.DARK_1,
                variant = NotchVariant.TR_BL,
                hasCornerAction = true,
                cornerIcon = Icons.Outlined.Folder,
                cornerLabel = "+ Folder",
                rowGlyph = Icons.Outlined.Folder
            ),
            "playlists" to LibraryCategory(
                key = "playlists",
                title = "PLAYLISTS",
                unitLabel = "Playlists",
                addPlaceholder = "Playlist title...",
                subPlaceholder = "Tracks",
                theme = LibraryCardTheme.LIGHT,
                variant = NotchVariant.TR_BL,
                hasCornerAction = true,
                cornerIcon = Icons.Outlined.PlaylistAdd,
                cornerLabel = "Create",
                rowGlyph = Icons.Outlined.QueueMusic
            )
        )
    }

    val libSongs = XvoxLibrary.songs
    val itemsMap = remember {
        mutableStateMapOf<String, List<LibraryItem>>(
            "all-tracks" to emptyList(),
            "liked" to emptyList(),
            "artists" to emptyList(),
            "folders" to emptyList(),
            "playlists" to emptyList()
        )
    }
    // real device library: tracks, artists and folders (liked / playlists are the user's own)
    LaunchedEffect(libSongs) {
        itemsMap["all-tracks"] = libSongs.map {
            LibraryItem("s${it.id}", it.title, it.artist, "%02d:%02d".format(it.durationSec / 60, it.durationSec % 60), it.id)
        }
        itemsMap["artists"] = XvoxLibrary.artists().map { (name, list) ->
            LibraryItem(
                "ar:$name", name,
                "${list.size} ${if (list.size == 1) "Song" else "Songs"}",
                fmtTotal(list.sumOf { it.durationSec }.toLong()),
                list.first().id
            )
        }
        itemsMap["folders"] = XvoxLibrary.folders().map { f ->
            LibraryItem(
                "fo:${f.name}", f.name,
                "${f.songs.size} ${if (f.songs.size == 1) "file" else "files"}",
                fmtTotal(f.songs.sumOf { it.durationSec }.toLong()),
                f.songs.first().id
            )
        }
    }

    val context = LocalContext.current
    val layoutStore = remember { XvoxLayoutStore(context) }
    val session = remember {
        ReorderSession().also {
            val saved = layoutStore.load("library", it.order.toList())
            it.order.clear()
            it.order.addAll(saved)
        }
    }
    val order = session.order
    LaunchedEffect(Unit) {
        snapshotFlow { order.toList() }.collect { layoutStore.save("library", it) }
    }

    var isShufflePlay by remember { mutableStateOf(false) }
    var isReorderMode by remember { mutableStateOf(false) }
    var grownCornerKey by remember { mutableStateOf<String?>(null) }
    var isShufflingCorner by remember { mutableStateOf(false) }
    var expandedCardKey by remember { mutableStateOf<String?>(null) }
    var openAddKey by remember { mutableStateOf<String?>(null) }
    var shareActiveKey by remember { mutableStateOf<String?>(null) }
    var activeItemId by remember { mutableStateOf("") }

    fun moveCard(index: Int, dir: Int) {
        val target = index + dir
        if (target !in order.indices) return
        val item = order.removeAt(index)
        order.add(target, item)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalAppBg.current)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (grownCornerKey != null) grownCornerKey = null
            }
    ) {
        val isWide = maxWidth >= 720.dp
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    horizontal = if (isWide) 28.dp else 16.dp,
                    vertical = if (isWide) 32.dp else 20.dp
                )
                .padding(bottom = 192.dp)
                .widthIn(max = 920.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TopButton(
                    "Shuffle Play", Glyph.Shuffle, isShufflePlay,
                    RoundedCornerShape(22.dp, 10.dp, 10.dp, 10.dp)
                ) {
                    isShufflePlay = !isShufflePlay
                    XvoxPlayer.setShuffle(isShufflePlay)
                    if (isShufflePlay) {
                        val songs = XvoxLibrary.songs
                        if (songs.isNotEmpty()) {
                            val start = Random.nextInt(songs.size)
                            XvoxPlayer.playAll(songs, start)
                            activeItemId = "s${songs[start].id}"
                        }
                    }
                }

                TopButton(
                    "Reorder", Glyph.Drag, isReorderMode,
                    RoundedCornerShape(10.dp, 22.dp, 10.dp, 10.dp)
                ) { isReorderMode = !isReorderMode }
            }

            if (isWide) {
                Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    var i = 0
                    while (i < order.size) {
                        val key = order[i]
                        if (key == "playlists") {
                            androidx.compose.runtime.key(key) {
                            LibraryCardUnit(
                                category = categoriesMap.getValue(key),
                                session = session,
                                items = itemsMap[key].orEmpty(),
                                isReorderMode = isReorderMode,
                                canMoveUp = i > 0,
                                canMoveDown = i < order.lastIndex,
                                isExpanded = expandedCardKey == key,
                                isAddOpen = openAddKey == key,
                                isCornerGrown = grownCornerKey == key,
                                isShufflingCorner = isShufflingCorner,
                                isShareMode = shareActiveKey == key,
                                activeItemId = activeItemId,
                                onMoveUp = { moveCard(i, -1) },
                                onMoveDown = { moveCard(i, 1) },
                                onCardClick = {
                                    if (!isReorderMode) {
                                        if (grownCornerKey != null) grownCornerKey = null
                                        expandedCardKey = if (expandedCardKey == key) null else key
                                        if (expandedCardKey != key) openAddKey = null
                                    }
                                },
                                onCornerClick = {
                                    if (grownCornerKey != key) {
                                        grownCornerKey = key
                                    } else {
                                        expandedCardKey = key
                                        openAddKey = key
                                    }
                                },
                                onCountPillClick = {
                                    shareActiveKey = if (shareActiveKey == key) null else key
                                },
                                onSelectItem = { activeItemId = it },
                                onAddItem = { title, sub ->
                                    val newId = "$key-${System.currentTimeMillis()}"
                                    val defDur = "00:42:10"
                                    val current = itemsMap[key].orEmpty()
                                    itemsMap[key] = listOf(LibraryItem(newId, title, sub.ifBlank { "Offline Library" }, defDur)) + current
                                    openAddKey = null
                                }
                            )
                            }
                            i++
                        } else {
                            val nextKey = if (i + 1 < order.size && order[i + 1] != "playlists") order[i + 1] else null
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                val idx1 = i
                                Box(modifier = Modifier.weight(1f)) {
                                    val k = order[idx1]
                                    androidx.compose.runtime.key(k) {
                                    LibraryCardUnit(
                                        category = categoriesMap.getValue(k),
                                        session = session,
                                        items = itemsMap[k].orEmpty(),
                                        isReorderMode = isReorderMode,
                                        canMoveUp = idx1 > 0,
                                        canMoveDown = idx1 < order.lastIndex,
                                        isExpanded = expandedCardKey == k,
                                        isAddOpen = openAddKey == k,
                                        isCornerGrown = grownCornerKey == k,
                                        isShufflingCorner = isShufflingCorner,
                                        isShareMode = shareActiveKey == k,
                                        activeItemId = activeItemId,
                                        onMoveUp = { moveCard(idx1, -1) },
                                        onMoveDown = { moveCard(idx1, 1) },
                                        onCardClick = {
                                            if (!isReorderMode) {
                                                if (grownCornerKey != null) grownCornerKey = null
                                                expandedCardKey = if (expandedCardKey == k) null else k
                                                if (expandedCardKey != k) openAddKey = null
                                            }
                                        },
                                        onCornerClick = {
                                            when (k) {
                                                "all-tracks" -> {
                                                    if (grownCornerKey != k) grownCornerKey = k
                                                    else isShufflingCorner = !isShufflingCorner
                                                }
                                                "liked", "playlists" -> {
                                                    if (grownCornerKey != k) grownCornerKey = k
                                                    else {
                                                        expandedCardKey = k
                                                        openAddKey = k
                                                    }
                                                }
                                                else -> {
                                                    if (grownCornerKey != k) grownCornerKey = k
                                                    else {
                                                        expandedCardKey = k
                                                        if (k == "folders") nav.onOpenFolders() else openAddKey = null
                                                    }
                                                }
                                            }
                                        },
                                        onCountPillClick = {
                                            shareActiveKey = if (shareActiveKey == k) null else k
                                        },
                                        onSelectItem = { activeItemId = it },
                                        onAddItem = { title, sub ->
                                            val newId = "$k-${System.currentTimeMillis()}"
                                            val defDur = when (k) {
                                                "folders" -> "01.2 GB"
                                                "playlists", "artists" -> "00:42:10"
                                                else -> "03:48"
                                            }
                                            val current = itemsMap[k].orEmpty()
                                            itemsMap[k] = listOf(LibraryItem(newId, title, sub.ifBlank { "Offline Library" }, defDur)) + current
                                            openAddKey = null
                                        }
                                    )
                                    }
                                }
                                if (nextKey != null) {
                                    val idx2 = i + 1
                                    Box(modifier = Modifier.weight(1f)) {
                                        androidx.compose.runtime.key(nextKey) {
                                        LibraryCardUnit(
                                            category = categoriesMap.getValue(nextKey),
                                            session = session,
                                            items = itemsMap[nextKey].orEmpty(),
                                            isReorderMode = isReorderMode,
                                            canMoveUp = idx2 > 0,
                                            canMoveDown = idx2 < order.lastIndex,
                                            isExpanded = expandedCardKey == nextKey,
                                            isAddOpen = openAddKey == nextKey,
                                            isCornerGrown = grownCornerKey == nextKey,
                                            isShufflingCorner = isShufflingCorner,
                                            isShareMode = shareActiveKey == nextKey,
                                            activeItemId = activeItemId,
                                            onMoveUp = { moveCard(idx2, -1) },
                                            onMoveDown = { moveCard(idx2, 1) },
                                            onCardClick = {
                                                if (!isReorderMode) {
                                                    if (grownCornerKey != null) grownCornerKey = null
                                                    expandedCardKey = if (expandedCardKey == nextKey) null else nextKey
                                                    if (expandedCardKey != nextKey) openAddKey = null
                                                }
                                            },
                                            onCornerClick = {
                                                when (nextKey) {
                                                    "all-tracks" -> {
                                                        if (grownCornerKey != nextKey) grownCornerKey = nextKey
                                                        else isShufflingCorner = !isShufflingCorner
                                                    }
                                                    "liked", "playlists" -> {
                                                        if (grownCornerKey != nextKey) grownCornerKey = nextKey
                                                        else {
                                                            expandedCardKey = nextKey
                                                            openAddKey = nextKey
                                                        }
                                                    }
                                                    else -> {
                                                        if (grownCornerKey != nextKey) grownCornerKey = nextKey
                                                        else {
                                                            expandedCardKey = nextKey
                                                            if (nextKey == "folders") nav.onOpenFolders() else openAddKey = null
                                                        }
                                                    }
                                                }
                                            },
                                            onCountPillClick = {
                                                shareActiveKey = if (shareActiveKey == nextKey) null else nextKey
                                            },
                                            onSelectItem = { activeItemId = it },
                                            onAddItem = { title, sub ->
                                                val newId = "$nextKey-${System.currentTimeMillis()}"
                                                val defDur = when (nextKey) {
                                                    "folders" -> "01.2 GB"
                                                    "playlists", "artists" -> "00:42:10"
                                                    else -> "03:48"
                                                }
                                                val current = itemsMap[nextKey].orEmpty()
                                                itemsMap[nextKey] = listOf(LibraryItem(newId, title, sub.ifBlank { "Offline Library" }, defDur)) + current
                                                openAddKey = null
                                            }
                                        )
                                        }
                                    }
                                    i += 2
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                    i++
                                }
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    order.forEachIndexed { idx, key ->
                        androidx.compose.runtime.key(key) {
                        LibraryCardUnit(
                            category = categoriesMap.getValue(key),
                            session = session,
                            items = itemsMap[key].orEmpty(),
                            isReorderMode = isReorderMode,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < order.lastIndex,
                            isExpanded = expandedCardKey == key,
                            isAddOpen = openAddKey == key,
                            isCornerGrown = grownCornerKey == key,
                            isShufflingCorner = isShufflingCorner,
                            isShareMode = shareActiveKey == key,
                            activeItemId = activeItemId,
                            onMoveUp = { moveCard(idx, -1) },
                            onMoveDown = { moveCard(idx, 1) },
                            onCardClick = {
                                if (!isReorderMode) {
                                    if (grownCornerKey != null) grownCornerKey = null
                                    expandedCardKey = if (expandedCardKey == key) null else key
                                    if (expandedCardKey != key) openAddKey = null
                                }
                            },
                            onCornerClick = {
                                when (key) {
                                    "all-tracks" -> {
                                        if (grownCornerKey != key) grownCornerKey = key
                                        else isShufflingCorner = !isShufflingCorner
                                    }
                                    "liked", "playlists" -> {
                                        if (grownCornerKey != key) grownCornerKey = key
                                        else {
                                            expandedCardKey = key
                                            openAddKey = key
                                        }
                                    }
                                    else -> {
                                        if (grownCornerKey != key) grownCornerKey = key
                                        else {
                                            expandedCardKey = key
                                            if (key == "folders") nav.onOpenFolders() else openAddKey = null
                                        }
                                    }
                                }
                            },
                            onCountPillClick = {
                                shareActiveKey = if (shareActiveKey == key) null else key
                            },
                            onSelectItem = { activeItemId = it },
                            onAddItem = { title, sub ->
                                val newId = "$key-${System.currentTimeMillis()}"
                                val defDur = when (key) {
                                    "folders" -> "01.2 GB"
                                    "playlists", "artists" -> "00:42:10"
                                    else -> "03:48"
                                }
                                val current = itemsMap[key].orEmpty()
                                itemsMap[key] = listOf(LibraryItem(newId, title, sub.ifBlank { "Offline Library" }, defDur)) + current
                                openAddKey = null
                            }
                        )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryCardUnit(
    category: LibraryCategory,
    session: ReorderSession,
    items: List<LibraryItem>,
    isReorderMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isExpanded: Boolean,
    isAddOpen: Boolean,
    isCornerGrown: Boolean,
    isShufflingCorner: Boolean,
    isShareMode: Boolean,
    activeItemId: String,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCardClick: () -> Unit,
    onCornerClick: () -> Unit,
    onCountPillClick: () -> Unit,
    onSelectItem: (String) -> Unit,
    onAddItem: (String, String) -> Unit
) {
    val context = LocalContext.current
    val nav = LocalXvoxNav.current
    val density = LocalDensity.current
    val corners = minOf(LocalCorners.current, 22.dp)
    val accent = LocalAccent.current
    val itemsVisible = isExpanded
    val buttonCorner = if (category.variant == NotchVariant.TR_BL) NotchCorner.TopEnd else NotchCorner.TopStart
    val pillCorner = if (category.variant == NotchVariant.TR_BL) NotchCorner.BottomStart else NotchCorner.BottomEnd
    var cornerBtnSize by remember { mutableStateOf(IntSize(0, 0)) }
    var countPillSize by remember { mutableStateOf(IntSize(0, 0)) }

    val isDragged = session.draggedKey == category.key
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragged) 1f else 0f)
            .graphicsLayer {
                if (isDragged) {
                    translationY = session.dragY
                    alpha = 0.5f
                    scaleX = 0.988f
                    scaleY = 0.988f
                }
            }
            .onSizeChanged { session.heights[category.key] = it.height }
    ) {
        AnimatedVisibility(
            visible = isReorderMode,
            enter = expandVertically(tween(220, easing = EaseSpring)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180, easing = EaseSpring)) + fadeOut(tween(150))
        ) {
            val dragHandle = Modifier.pointerInput(category.key) {
                fun end() {
                    session.draggedKey = null
                    session.dragY = 0f
                }
                detectDragGestures(
                    onDragStart = {
                        session.draggedKey = category.key
                        session.dragY = 0f
                    },
                    onDragEnd = { end() },
                    onDragCancel = { end() }
                ) { change, amount ->
                    change.consume()
                    session.dragY += amount.y
                    val gapPx = 20.dp.toPx()
                    val i = session.order.indexOf(category.key)
                    if (i < session.order.lastIndex) {
                        val step = (session.heights[session.order[i + 1]] ?: 0) + gapPx
                        if (session.dragY > step / 2) {
                            session.order.add(i, session.order.removeAt(i + 1))
                            session.dragY -= step
                        }
                    }
                    val j = session.order.indexOf(category.key)
                    if (j > 0) {
                        val step = (session.heights[session.order[j - 1]] ?: 0) + gapPx
                        if (session.dragY < -step / 2) {
                            session.order.add(j, session.order.removeAt(j - 1))
                            session.dragY += step
                        }
                    }
                }
            }
            ReorderBar(
                handle = dragHandle,
                canUp = canMoveUp,
                canDown = canMoveDown,
                onUp = onMoveUp,
                onDown = onMoveDown
            )
        }

        val cardInteraction = remember { MutableInteractionSource() }
        val cardPressed by cardInteraction.collectIsPressedAsState()
        val cardScale by animateFloatAsState(
            targetValue = if (cardPressed) 0.988f else 1f,
            animationSpec = tween(200, easing = EaseSpring),
            label = "cardScale"
        )

        var contentPx by remember { mutableIntStateOf(0) }
        val cardHeight = remember { Animatable(0f) }
        LaunchedEffect(contentPx) {
            if (contentPx == 0) return@LaunchedEffect
            if (cardHeight.value == 0f) cardHeight.snapTo(contentPx.toFloat())
            else cardHeight.animateTo(contentPx.toFloat(), tween(360, easing = EaseSpring))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .scale(cardScale)
                .then(
                    if (cardHeight.value > 0f) Modifier.height(with(density) { cardHeight.value.toDp() })
                    else Modifier
                )
                .clickable(interactionSource = cardInteraction, indication = null, onClick = onCardClick)
                .clipToBounds()
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val corner = corners
                val notches = buildMap {
                    put(
                        pillCorner,
                        NotchSpec(
                            Size(
                                countPillSize.width.toFloat().coerceAtLeast(86.dp.toPx()),
                                countPillSize.height.toFloat().coerceAtLeast(44.dp.toPx())
                            ),
                            roundInner = isShareMode
                        )
                    )
                    if (category.hasCornerAction) {
                        put(
                            buttonCorner,
                            NotchSpec(
                                Size(
                                    cornerBtnSize.width.toFloat().coerceAtLeast(44.dp.toPx()),
                                    cornerBtnSize.height.toFloat().coerceAtLeast(44.dp.toPx())
                                )
                            )
                        )
                    }
                }
                val path = notchedCardPath(size, corner, notches)
                drawPath(path = path, color = category.theme.fill)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .onSizeChanged { contentPx = it.height }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(164.dp)
                        .padding(start = 24.dp, end = 24.dp, top = 46.dp, bottom = 42.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = category.title,
                        color = category.theme.ink,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        maxLines = 1
                    )
                }

                AnimatedVisibility(
                    visible = isExpanded,
                    enter = fadeIn(tween(240)),
                    exit = fadeOut(tween(140))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 56.dp)
                    ) {
                        AnimatedVisibility(
                            visible = isAddOpen,
                            enter = fadeIn(tween(260)),
                            exit = fadeOut(tween(150))
                        ) {
                            InlineAddForm(
                                theme = category.theme,
                                corners = corners,
                                titlePlaceholder = category.addPlaceholder,
                                subPlaceholder = category.subPlaceholder,
                                onSave = onAddItem
                            )
                        }

                        val shownItems = items.take(if (category.key == "all-tracks") 10 else 6)
                        if (category.key == "artists") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                shownItems.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        pair.forEach { artist ->
                                            RevealItem(
                                                visible = itemsVisible,
                                                index = shownItems.indexOf(artist) + 1,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                            ) {
                                                ArtistSquareCard(
                                                    artist = artist,
                                                    isPlaying = artist.id == activeItemId,
                                                    theme = category.theme,
                                                    modifier = Modifier.fillMaxSize(),
                                                    onClick = { nav.onOpenArtist(artist.title) }
                                                )
                                            }
                                        }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.padding(top = 4.dp)) {
                                shownItems.forEachIndexed { idx, item ->
                                    RevealItem(visible = itemsVisible, index = idx + 1) {
                                        CleanLibraryRow(
                                            index = idx + 1,
                                            item = item,
                                            glyph = category.rowGlyph,
                                            isPlaying = item.id == activeItemId ||
                                                (category.key == "all-tracks" && item.songId == XvoxPlayer.current?.id),
                                            theme = category.theme,
                                            showCover = category.key == "all-tracks",
                                            onClick = {
                                                when (category.key) {
                                                    "folders" -> nav.onOpenFolderTracks(item.title)
                                                    "artists" -> nav.onOpenArtist(item.title)
                                                    "all-tracks" -> {
                                                        val songs = XvoxLibrary.songs
                                                        val at = songs.indexOfFirst { it.id == item.songId }
                                                        if (at >= 0) {
                                                            if (XvoxPlayer.current?.id == item.songId) XvoxPlayer.toggle()
                                                            else XvoxPlayer.playAll(songs, at)
                                                        }
                                                        onSelectItem(item.id)
                                                    }
                                                    else -> onSelectItem(item.id)
                                                }
                                            },
                                            onLongPress = {
                                                if (category.key == "all-tracks" || category.key == "liked") {
                                                    nav.onSongOptions(item.title, item.sub)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (category.hasCornerAction && category.cornerIcon != null) {
                val isBtnActiveWhite = isCornerGrown || (category.key == "all-tracks" && isShufflingCorner)
                val btnBg by animateColorAsState(
                    if (isBtnActiveWhite) accent else category.theme.fill,
                    tween(220, easing = EaseSpring),
                    label = "cornerBg"
                )
                val btnInk by animateColorAsState(
                    if (isBtnActiveWhite) onAccent(accent) else category.theme.ink,
                    tween(220, easing = EaseSpring),
                    label = "cornerInk"
                )
                val displayLabel = if (category.key == "all-tracks" && isShufflingCorner) "Shuffling" else category.cornerLabel

                Row(
                    modifier = Modifier
                        .align(if (category.variant == NotchVariant.TR_BL) Alignment.TopEnd else Alignment.TopStart)
                        .height(44.dp)
                        .widthIn(min = 44.dp)
                        .onSizeChanged { cornerBtnSize = it }
                        .clip(NotchButtonShape(buttonCorner, corners))
                        .background(btnBg)
                        .clickable(onClick = onCornerClick)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCornerGrown) 7.dp else 0.dp)
                ) {
                    Icon(category.cornerIcon, contentDescription = displayLabel, tint = btnInk, modifier = Modifier.size(16.dp))
                    AnimatedVisibility(visible = isCornerGrown) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = displayLabel,
                                color = btnInk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            if (category.key == "liked") {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color.Black.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            } else if (category.key == "playlists") {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Z", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(tween(240, delayMillis = 220)),
                exit = fadeOut(tween(120)),
                modifier = Modifier.align(
                    if (pillCorner == NotchCorner.BottomStart) Alignment.BottomEnd else Alignment.BottomStart
                )
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            if (category.key == "all-tracks") nav.onOpenAllSongs()
                            else nav.onOpenLibraryList(
                                category.key,
                                category.title,
                                items.map {
                                    SimpleTrack(
                                        it.id.hashCode(), it.title, it.sub, it.duration,
                                        Color(0xFF525252), Color(0xFF171717),
                                        XvoxLibrary.songs.firstOrNull { s -> s.id == it.songId }
                                    )
                                }
                            )
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("More", color = category.theme.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Outlined.ArrowForward, contentDescription = null, tint = category.theme.ink, modifier = Modifier.size(14.dp))
                }
            }

            val pillBg by animateColorAsState(
                if (isShareMode) accent else category.theme.fill,
                tween(190, easing = EaseSpring),
                label = "pillBg"
            )
            val pillInk by animateColorAsState(
                if (isShareMode) onAccent(accent) else category.theme.ink,
                tween(190, easing = EaseSpring),
                label = "pillInk"
            )

            val pillAtStart = category.variant == NotchVariant.TR_BL
            val closeBtn: @Composable () -> Unit = {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isShareMode,
                    enter = fadeIn(tween(200)) + expandHorizontally(tween(260, easing = EaseSpring)),
                    exit = fadeOut(tween(120)) + shrinkHorizontally(tween(200, easing = EaseSpring))
                ) {
                    Box(
                        modifier = Modifier.padding(
                            start = if (pillAtStart) NotchGap else 0.dp,
                            end = if (pillAtStart) 0.dp else NotchGap
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(category.theme.fill)
                                .clickable(onClick = onCountPillClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close share", tint = category.theme.ink, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .align(if (pillAtStart) Alignment.BottomStart else Alignment.BottomEnd)
                    .onSizeChanged { countPillSize = it },
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!pillAtStart) closeBtn()
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(NotchButtonShape(pillCorner, corners))
                        .background(pillBg)
                        .clickable(onClick = onCountPillClick)
                        .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (isShareMode) {
                        Icon(Icons.Outlined.Share, contentDescription = null, tint = pillInk, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Share",
                            color = pillInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        Text(
                            text = "${items.size} ${category.unitLabel}",
                            color = pillInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                if (pillAtStart) closeBtn()
            }
        }
    }
}

@Composable
private fun InlineAddForm(
    theme: LibraryCardTheme,
    corners: androidx.compose.ui.unit.Dp,
    titlePlaceholder: String,
    subPlaceholder: String,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var sub by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(120)
        focusRequester.requestFocus()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(theme.inputBg)
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (title.isEmpty()) Text(titlePlaceholder, color = theme.inputPlaceholder, fontSize = 12.5.sp)
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                textStyle = TextStyle(color = theme.inputInk, fontSize = 12.5.sp),
                cursorBrush = SolidColor(theme.inputInk),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }

        Box(
            modifier = Modifier
                .width(104.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(theme.inputBg)
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (sub.isEmpty()) Text(subPlaceholder, color = theme.inputPlaceholder, fontSize = 12.5.sp)
            BasicTextField(
                value = sub,
                onValueChange = { sub = it },
                singleLine = true,
                textStyle = TextStyle(color = theme.inputInk, fontSize = 12.5.sp),
                cursorBrush = SolidColor(theme.inputInk),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (title.isNotBlank()) onSave(title.trim(), sub.trim())
                }),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Box(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(corners))
                .background(LocalAccent.current)
                .clickable {
                    if (title.isNotBlank()) onSave(title.trim(), sub.trim())
                }
                .padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Save", color = onAccent(LocalAccent.current), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RevealItem(
    visible: Boolean,
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shown = visible
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(280, easing = EaseSpring), label = "revealAlpha")
    val blur by animateFloatAsState(if (shown) 0f else 10f, tween(320, easing = EaseSpring), label = "revealBlur")
    val shift by animateFloatAsState(if (shown) 0f else 8f, tween(300, easing = EaseSpring), label = "revealShift")
    Box(
        modifier = modifier
            .graphicsLayer {
                this.alpha = alpha
                translationY = shift
            }
            .then(if (blur > 0.1f) Modifier.blur(blur.dp, BlurredEdgeTreatment.Unbounded) else Modifier)
    ) {
        content()
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun CleanLibraryRow(
    index: Int,
    item: LibraryItem,
    glyph: ImageVector,
    isPlaying: Boolean,
    theme: LibraryCardTheme,
    showCover: Boolean = false,
    onLongPress: () -> Unit = {},
    onClick: () -> Unit
) {
    val rowSong = remember(item.songId, showCover) {
        if (showCover) XvoxLibrary.songs.firstOrNull { it.id == item.songId } else null
    }
    val rowArt = rememberSongArt(rowSong)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onLongClick = onLongPress, onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = index.toString().padStart(2, '0'),
            color = if (isPlaying) theme.ink else theme.subInk,
            fontSize = 11.sp,
            fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(22.dp)
        )

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (isPlaying) LocalAccent.current else theme.squircleBg),
            contentAlignment = Alignment.Center
        ) {
            if (rowArt != null) {
                androidx.compose.foundation.Image(
                    bitmap = rowArt,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().xvoxOriginalColors()
                )
            }
            if (isPlaying) {
                if (rowArt != null) {
                    Box(Modifier.fillMaxSize().background(LocalAccent.current.copy(alpha = 0.78f)))
                }
                EqualizerBars(color = onAccent(LocalAccent.current))
            } else if (rowArt == null) {
                Icon(glyph, contentDescription = null, tint = theme.squircleInk, modifier = Modifier.size(16.dp))
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = theme.ink,
                fontSize = 13.5.sp,
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.sub,
                color = theme.subInk,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = item.duration,
            color = if (isPlaying) theme.ink else theme.subInk,
            fontSize = 11.5.sp,
            fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Normal,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun ArtistSquareCard(
    artist: LibraryItem,
    isPlaying: Boolean,
    theme: LibraryCardTheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cover = rememberSongArt(remember(artist.songId) { XvoxLibrary.songs.firstOrNull { it.id == artist.songId } })
    val ink = if (cover != null) Color.White else theme.ink
    val subInk = if (cover != null) Color(0xCCFFFFFF) else theme.subInk
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (isPlaying) theme.rowHover else theme.squircleBg)
            .clickable(onClick = onClick)
    ) {
        if (cover != null) {
            androidx.compose.foundation.Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.matchParentSize().xvoxOriginalColors()
            )
            Box(
                Modifier.matchParentSize().background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.18f), Color.Black.copy(alpha = 0.78f))
                    )
                )
            )
        }
    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (isPlaying) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.rowHover),
                contentAlignment = Alignment.Center
            ) {
                EqualizerBars(color = theme.ink)
            }
        } else {
            Spacer(modifier = Modifier.height(1.dp))
        }

        Column {
            Text(
                text = artist.title,
                color = ink,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${artist.sub} · ${artist.duration}",
                color = subInk,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    }
}

@Composable
private fun EqualizerBars(color: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "eq")
    val h1 by infiniteTransition.animateFloat(
        initialValue = 3f, targetValue = 11f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "h1"
    )
    val h2 by infiniteTransition.animateFloat(
        initialValue = 11f, targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(680), RepeatMode.Reverse),
        label = "h2"
    )
    val h3 by infiniteTransition.animateFloat(
        initialValue = 6f, targetValue = 12f,
        animationSpec = infiniteRepeatable(tween(460), RepeatMode.Reverse),
        label = "h3"
    )

    Row(
        modifier = Modifier
            .width(11.dp)
            .height(12.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(Modifier.width(2.dp).height(h1.dp).clip(RoundedCornerShape(1.dp)).background(color))
        Box(Modifier.width(2.dp).height(h2.dp).clip(RoundedCornerShape(1.dp)).background(color))
        Box(Modifier.width(2.dp).height(h3.dp).clip(RoundedCornerShape(1.dp)).background(color))
    }
}
