package com.xvox.music.prototype

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Queue
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.launch

/* =====================================================================
   SONG OPTIONS — floating bottom sheet with filleted concave cutout
   Opens on song long-press or three-dot. Backdrop rgba(0,0,0,.56),
   drag-to-dismiss (down only, 110px / 0.65 velocity), 54×54 circular
   close button nested into the card's top-right notch.
   ===================================================================== */

private val SheetInk = Color(0xFFF4F4F4)
private val SheetMuted = Color(0xFF8A8A8A)
private val SheetTile = Color(0xFF181818)
private val SheetTileAlt = Color(0xFF1C1C1C)
private val SheetTileHover = Color(0xFF222222)
private val SheetDelete = Color(0xFF1B1414)

@Composable
fun SongOptionsSheet(
    title: String,
    sub: String,
    onClose: () -> Unit,
    onDelete: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val dragY = remember { Animatable(0f) }
    var toast by remember { mutableStateOf("") }
    var toastVisible by remember { mutableStateOf(false) }
    var liked by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(false) }

    fun fire(message: String) {
        toast = message
        toastVisible = true
    }
    fun settle(target: Float, velocity: Float = 0f) {
        scope.launch { dragY.animateTo(target, spring(0.9f, 240f), velocity) }
    }

    val dragDensity = androidx.compose.ui.platform.LocalDensity.current
    val backdropAlpha = (1f - dragY.value / with(dragDensity) { 260.dp.toPx() }).coerceIn(0f, 1f)

    Box(Modifier.fillMaxSize()) {
        // Backdrop: rgba(0,0,0,.56) — page blur is applied by the host
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = backdropAlpha }
                .background(Color(0x8F000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { settle(0f); onClose() }
                )
        )

        val velocityTracker = remember { VelocityTracker() }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = dragY.value
                    val t = (dragY.value / 900f).coerceIn(0f, 0.35f)
                    alpha = 1f - t
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { velocityTracker.resetTracking() },
                        onDragEnd = {
                            val v = velocityTracker.calculateVelocity().y
                            val dy = dragY.value
                            when {
                                dy > 110.dp.toPx() || v > 650f * density -> {
                                    settle(2000f, v); onClose()
                                }
                                else -> settle(0f, v)
                            }
                        },
                        onDragCancel = { settle(0f) },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val next = dragY.value + amount
                            scope.launch {
                                dragY.snapTo(
                                    if (next >= 0f) next else next * 0.25f // up-drag rubber-band
                                )
                            }
                        }
                    )
                }
        ) {
            // Card body with concave filleted cutout at top-right
            Box(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawPath(
                            notchedCardPath(
                                size,
                                34.dp,
                                mapOf(NotchCorner.TopEnd to NotchSpec(Size(54.dp.toPx(), 54.dp.toPx()), roundInner = true))
                            ),
                            Color(0xFF121212)
                        )
                    }
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 22.dp)
                ) {
                    // drag handle pill 36×4
                    Box(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF36363C))
                    )

                    Spacer(Modifier.height(14.dp))

                    // Header: 52px art box r16 + title + artist
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF525252), Color(0xFF171717)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = Color(0xCCFFFFFF), modifier = Modifier.size(22.dp))
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(start = 13.dp, end = 64.dp)
                        ) {
                            Text(
                                title.uppercase(),
                                color = SheetInk,
                                fontSize = 23.2.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = XsDisplay,
                                lineHeight = 24.sp,
                                letterSpacing = 0.4.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                sub,
                                color = SheetMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                fontFamily = XsSans,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    SectionLabel("Quick Actions")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Like — spring heart, inverted white active
                        TileButton(
                            label = if (liked) "Liked" else "Like",
                            icon = if (liked) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            modifier = Modifier.weight(1f),
                            height = 62.dp,
                            shape = RoundedCornerShape(24.dp, 10.dp, 24.dp, 10.dp),
                            active = liked,
                            onClick = {
                                liked = !liked
                                fire(if (liked) "Liked" else "Like removed")
                            }
                        )
                        TileButton(
                            label = "Share",
                            icon = Icons.Outlined.Share,
                            modifier = Modifier.weight(1f),
                            height = 62.dp,
                            shape = RoundedCornerShape(10.dp, 24.dp, 10.dp, 24.dp),
                            onClick = { fire("Link copied") }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    TileButton(
                        label = "Delete",
                        icon = Icons.Outlined.Delete,
                        modifier = Modifier.fillMaxWidth(),
                        height = 62.dp,
                        shape = RoundedCornerShape(10.dp, 10.dp, 24.dp, 10.dp),
                        bg = SheetDelete,
                        onClick = {
                            onClose()
                            onDelete()
                        }
                    )

                    Spacer(Modifier.height(18.dp))

                    SectionLabel("Playback")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TileButton(
                            label = "Play Now",
                            icon = Icons.Outlined.PlayArrow,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(22.dp, 10.dp, 22.dp, 10.dp),
                            onClick = { fire("Playing $title") }
                        )
                        TileButton(
                            label = "Play Next",
                            icon = Icons.Outlined.PlaylistAdd,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp, 22.dp, 10.dp, 22.dp),
                            bg = SheetTileAlt,
                            onClick = { fire("Play next set") }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TileButton(
                            label = "Add to Queue",
                            icon = Icons.Outlined.Queue,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            bg = SheetTileAlt,
                            onClick = { fire("Added to queue") }
                        )
                        TileButton(
                            label = "Add to Playlist",
                            icon = Icons.Outlined.LibraryAdd,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            onClick = { fire("Added to playlist") }
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    SectionLabel("Selection")
                    TileButton(
                        label = if (selected) "Selected" else "Select",
                        icon = if (selected) Icons.Outlined.Check else Icons.Outlined.TouchApp,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        active = selected,
                        onClick = {
                            selected = !selected
                            fire(if (selected) "Selected" else "Deselected")
                        }
                    )

                    Spacer(Modifier.height(18.dp))

                    SectionLabel("Set As")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TileButton(
                            label = "Ringtone",
                            icon = Icons.Outlined.MusicNote,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(22.dp, 22.dp, 10.dp, 10.dp),
                            onClick = { fire("Set as ringtone") }
                        )
                        TileButton(
                            label = "Notification",
                            icon = Icons.Outlined.Notifications,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            bg = SheetTileAlt,
                            onClick = { fire("Set as notification") }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    TileButton(
                        label = "Alarm",
                        icon = Icons.Outlined.Alarm,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp, 10.dp, 22.dp, 22.dp),
                        onClick = { fire("Set as alarm") }
                    )

                    Spacer(Modifier.height(18.dp))

                    SectionLabel("Info & Files")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TileButton(
                            label = "Details",
                            icon = Icons.Outlined.Info,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(22.dp, 10.dp, 22.dp, 10.dp),
                            onClick = { fire("Details") }
                        )
                        TileButton(
                            label = "Edit Info",
                            icon = Icons.Outlined.Edit,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            bg = SheetTileAlt,
                            onClick = { fire("Edit info") }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    TileButton(
                        label = "File Location",
                        icon = Icons.Outlined.FolderOpen,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp, 22.dp, 10.dp, 22.dp),
                        onClick = { fire("File location") }
                    )
                }
            }

            // 54×54 circular close / drag button nested in the concave cutout
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF181818))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { settle(0f); onClose() }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(54.dp)) {
                    drawCircle(Color(0x14FFFFFF), radius = size.minDimension / 2f)
                }
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Close",
                    tint = SheetInk,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Bottom toast pill with 7px dot
        AnimatedVisibility(
            visible = toastVisible,
            enter = fadeIn(tween(260, easing = XsSpring)) + slideInVertically(tween(300, easing = XsSpring)) { it / 3 },
            exit = fadeOut(tween(260, easing = XsExit)) + slideOutVertically(tween(300, easing = XsExit)) { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 30.dp)
        ) {
            LaunchedToast(toast) { toastVisible = false }
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(SheetTile)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(SheetInk)
                )
                Text(
                    toast,
                    color = SheetInk,
                    fontSize = 11.2.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = XsMono,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LaunchedToast(message: String, onDone: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(message) {
        kotlinx.coroutines.delay(2100)
        onDone()
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = SheetMuted,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = XsMono,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun TileButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 56.dp,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
    bg: Color = SheetTile,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(180, easing = XsSpring), label = "tileScale")
    val fill = when {
        active -> Color.White
        else -> bg
    }
    val ink = if (active) Color.Black else SheetInk
    Row(
        modifier = modifier
            .height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fill)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(17.dp)
        )
        Text(
            label,
            color = ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = XsSans,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
