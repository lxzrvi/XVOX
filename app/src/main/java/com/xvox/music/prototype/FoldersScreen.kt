package com.xvox.music.prototype

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* =====================================================================
   FOLDERS page — folder picker with breadcrumb navigation,
   tri-state checkboxes (selected / partial), Select all / Clear,
   Add (n) header action. Opens from Library "+ Folder".
   ===================================================================== */

private val FoBg = Color(0xFF000000)
private val FoInk = Color(0xFFF4F4F4)
private val FoMuted = Color(0xFF8A8A8A)
private val FoTile = Color(0xFF181818)

private class FolderNode(val id: String, val name: String, val children: List<FolderNode>)

private val FolderTree = FolderNode(
    "root", "Root", listOf(
        FolderNode("music", "Music", listOf(
            FolderNode("music-hindi", "Hindi", emptyList()),
            FolderNode("music-lofi", "Lo-Fi", emptyList()),
            FolderNode("music-retro", "Retro", emptyList()),
            FolderNode("music-workouts", "Workouts", listOf(
                FolderNode("music-workouts-gym", "Gym Bass", emptyList()),
                FolderNode("music-workouts-running", "Running", emptyList())
            ))
        )),
        FolderNode("downloads", "Downloads", listOf(
            FolderNode("downloads-telegram", "Telegram Audio", emptyList()),
            FolderNode("downloads-podcasts", "Podcasts", emptyList()),
            FolderNode("downloads-ringtones", "Ringtones", emptyList())
        )),
        FolderNode("recordings", "Recordings", listOf(
            FolderNode("recordings-voice", "Voice Notes", emptyList()),
            FolderNode("recordings-studio", "Studio", emptyList())
        )),
        FolderNode("podcasts", "Podcasts", emptyList()),
        FolderNode("albums", "Albums", listOf(
            FolderNode("albums-unreleased", "Unreleased", emptyList()),
            FolderNode("albums-live", "Live Sessions", emptyList())
        ))
    )
)

@Composable
fun FoldersScreen(onClose: () -> Unit = {}) {
    val libFolders = com.xvox.music.playback.XvoxLibrary.folders()
    val tree = remember(libFolders) {
        if (libFolders.isEmpty()) FolderTree
        else FolderNode("root", "Root", libFolders.map { FolderNode("lib-" + it.path, it.name, emptyList()) })
    }
    val nameIndex = remember(tree) {
        val map = mutableMapOf<String, FolderNode>()
        fun walk(n: FolderNode) {
            map[n.id] = n
            n.children.forEach(::walk)
        }
        walk(tree)
        map
    }
    var navStack by remember(tree) { mutableStateOf(listOf(tree)) }
    val selected = remember { mutableSetOf<String>() }
    var toast by remember { mutableStateOf("") }
    var toastVisible by remember { mutableStateOf(false) }
    val crumbScroll = rememberScrollState()

    fun fire(message: String) {
        toast = message
        toastVisible = true
    }

    LaunchedEffect(toastVisible) {
        if (toastVisible) {
            kotlinx.coroutines.delay(2100)
            toastVisible = false
        }
    }
    LaunchedEffect(navStack.size) {
        crumbScroll.animateScrollTo(crumbScroll.maxValue)
    }

    fun descendants(node: FolderNode): List<String> = node.children.flatMap { listOf(it.id) + descendants(it) }
    fun stateOf(node: FolderNode): String = when {
        selected.contains(node.id) -> "selected"
        descendants(node).any { selected.contains(it) } -> "partial"
        else -> "none"
    }

    val current = navStack.last()
    val hereSelected = current.children.count { selected.contains(it.id) }

    Box(Modifier.fillMaxSize().background(FoBg)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ---- top header
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeaderIcon(Icons.Outlined.ArrowBack, "Go back", RoundedCornerShape(20.dp, 10.dp, 10.dp, 10.dp)) {
                    if (navStack.size > 1) navStack = navStack.dropLast(1) else {
                        fire("At root folders")
                    }
                }
                val config = androidx.compose.ui.platform.LocalConfiguration.current
                Text(
                    if (current.id == "root") "FOLDERS" else current.name.uppercase(),
                    color = FoInk,
                    fontSize = (config.screenWidthDp * 0.038f).coerceIn(24f, 31.2f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = XsDisplay,
                    letterSpacing = 0.7.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                // Add button
                Row(
                    Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp, 20.dp, 10.dp, 10.dp))
                        .background(Color.White)
                        .xsPress(0.95f, RoundedCornerShape(10.dp, 20.dp, 10.dp, 10.dp)) {
                            if (selected.isEmpty()) {
                                fire("Select at least one folder")
                            } else {
                                val names = selected.mapNotNull { nameIndex[it]?.name }
                                val summary = if (names.size <= 2) ": ${names.joinToString(", ")}" else ""
                                fire("Added ${selected.size} ${if (selected.size == 1) "folder" else "folders"}$summary")
                            }
                        }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                    Text(
                        if (selected.isNotEmpty()) "Add (${selected.size})" else "Add",
                        color = Color.Black,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = XsMono,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            // ---- breadcrumb bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(crumbScroll)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navStack.forEachIndexed { idx, node ->
                    val isCurrent = idx == navStack.lastIndex
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isCurrent) Color(0xFF121212) else Color.Transparent)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (!isCurrent) navStack = navStack.take(idx + 1)
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                if (node.id == "root") "ROOT" else node.name.uppercase(),
                                color = if (isCurrent) FoInk else FoMuted,
                                fontSize = 11.2.sp,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                fontFamily = XsMono,
                                letterSpacing = 0.9.sp
                            )
                        }
                        if (!isCurrent) {
                            Text(
                                "/",
                                color = Color(0x47F4F4F4),
                                fontSize = 11.2.sp,
                                fontFamily = XsMono,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                        }
                    }
                }
            }

            // ---- status row
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "$hereSelected / ${current.children.size} HERE · ${selected.size} TOTAL",
                    color = if (selected.isNotEmpty()) FoInk else FoMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = XsMono,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                StatusAction(
                    "Select all",
                    enabled = current.children.isNotEmpty() && hereSelected != current.children.size
                ) {
                    current.children.forEach { selected.add(it.id) }
                    fire("Selected ${current.children.size} ${if (current.children.size == 1) "folder" else "folders"}")
                }
                Spacer(Modifier.width(4.dp))
                StatusAction("Clear", enabled = hereSelected > 0) {
                    current.children.forEach { selected.remove(it.id) }
                    fire("Cleared selection here")
                }
            }

            // ---- folder list
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                current.children.forEach { folder ->
                    val state = stateOf(folder)
                    val hasChildren = folder.children.isNotEmpty()
                    FolderRow(
                        node = folder,
                        state = state,
                        info = if (hasChildren) "${folder.children.size} ${if (folder.children.size == 1) "folder" else "folders"}" else "Folder",
                        onRow = {
                            if (hasChildren) navStack = navStack + folder
                            else {
                                if (selected.contains(folder.id)) selected.remove(folder.id) else selected.add(folder.id)
                            }
                        },
                        onCheck = {
                            if (selected.contains(folder.id)) selected.remove(folder.id) else selected.add(folder.id)
                        },
                        onEnter = { if (hasChildren) navStack = navStack + folder }
                    )
                }
            }
        }

        XvoxToastPill(
            message = toast,
            visible = toastVisible,
            bg = FoTile,
            borderColor = Color.Transparent,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )
    }
}

@Composable
private fun FolderRow(
    node: FolderNode,
    state: String,
    info: String,
    onRow: () -> Unit,
    onCheck: () -> Unit,
    onEnter: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.99f else 1f, tween(180), label = "folderPress")
    Row(
        Modifier
            .fillMaxWidth()
            .scale(pressScale)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    state == "selected" -> Color.White.copy(alpha = 0.075f)
                    state == "partial" -> Color.White.copy(alpha = 0.035f)
                    pressed -> Color.White.copy(alpha = 0.045f)
                    else -> Color.Transparent
                }
            )
            .clickable(interactionSource = source, indication = null, onClick = onRow)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 44px squircle folder icon
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    when (state) {
                        "selected" -> Color(0xFF222222)
                        "partial" -> Color(0xFF121212)
                        else -> FoTile
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Folder,
                contentDescription = null,
                tint = when (state) {
                    "selected" -> Color.White
                    "partial" -> Color(0xFFD4D4D4)
                    else -> FoMuted
                },
                modifier = Modifier.size(19.dp)
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                node.name,
                color = if (state == "selected") Color.White else FoInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = XsSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                info.uppercase(),
                color = FoMuted,
                fontSize = 11.5.sp,
                fontFamily = XsMono,
                letterSpacing = 0.35.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // checkbox button
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCheck
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        when (state) {
                            "selected" -> Color.White
                            "partial" -> FoTile
                            else -> Color.Transparent
                        }
                    )
                    .border(
                        1.5.dp,
                        when (state) {
                            "selected" -> Color.White
                            "partial" -> Color.White.copy(alpha = 0.72f)
                            else -> Color.White.copy(alpha = 0.28f)
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (state == "selected") {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(13.dp).scale(1.04f)
                    )
                } else if (state == "partial") {
                    Icon(Icons.Outlined.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
        // chevron for folders with children
        if (node.children.isNotEmpty()) {
            Box(
                Modifier
                    .width(30.dp)
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onEnter
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = "Open ${node.name}",
                    tint = Color(0x73F4F4F4),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed && enabled) FoTile else Color.Transparent)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            label.uppercase(),
            color = if (enabled) FoMuted else FoMuted.copy(alpha = 0.35f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = XsMono,
            letterSpacing = 0.6.sp
        )
    }
}
