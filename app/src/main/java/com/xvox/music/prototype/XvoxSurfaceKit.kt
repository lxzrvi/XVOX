package com.xvox.music.prototype

import com.xvox.setup.R

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/* =====================================================================
   XVX SURFACE KIT — sheet / popup / alert pill / undo bar
   Visual + motion language ported from the UI Surfaces reference:
   ease-spring cubic-bezier(0.22, 1, 0.36, 1) · ease-exit (0.32, 0, 0.67, 0)
   Reference page is never shown in the app — only these surfaces are.
   ===================================================================== */

internal val XsSpring = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal val XsExit = CubicBezierEasing(0.32f, 0f, 0.67f, 0f)

internal val XsBg = Color(0xFF000000)
internal val XsCard = Color(0xFF0A0A0A)
internal val XsTile = Color(0xFF121212)
internal val XsTileHover = Color(0xFF171717)
internal val XsHairline = Color(0xFF242424)
internal val XsHairlineHi = Color(0xFF3A3A3A)
internal val XsInk = Color(0xFFF4F4F4)
internal val XsInkDark = Color(0xFF0A0A0A)
internal val XsSub = Color(0xFF8E8E93)
internal val XsSurfaceLight = Color(0xFFE6E6E6)

internal val XsSans = FontFamily(
    androidx.compose.ui.text.font.Font(R.font.inter_regular, FontWeight.Normal),
    androidx.compose.ui.text.font.Font(R.font.inter_medium, FontWeight.Medium),
    androidx.compose.ui.text.font.Font(R.font.inter_semibold, FontWeight.SemiBold)
)
internal val XsMono = FontFamily(
    androidx.compose.ui.text.font.Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    androidx.compose.ui.text.font.Font(R.font.jetbrains_mono_medium, FontWeight.Medium)
)
internal val XsDisplay = FontFamily(
    androidx.compose.ui.text.font.Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    androidx.compose.ui.text.font.Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold)
)

/** press-scale helper: scale(0.96) on hold, spring back on release. */
@Composable
internal fun Modifier.xsPress(
    target: Float = 0.96f,
    shape: Shape = RoundedCornerShape(14.dp),
    onClick: () -> Unit
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) target else 1f, tween(170, easing = XsSpring), label = "xsPress")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(shape)
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/* ---------------------------------------------------------------------
   MONO TOAST PILL — fixed bottom, mono 11px, slides up + fades
   Vault style by default (tile bg + hairline-hi border).
   --------------------------------------------------------------------- */
@Composable
internal fun XvoxToastPill(
    message: String,
    visible: Boolean,
    modifier: Modifier = Modifier,
    bg: Color = XsTile,
    borderColor: Color = XsHairlineHi
) {
    AnimatedVisibility(
        visible = visible && message.isNotEmpty(),
        enter = fadeIn(tween(220, easing = XsSpring)) + slideInVertically(tween(220, easing = XsSpring)) { it / 3 },
        exit = fadeOut(tween(190, easing = XsExit)) + slideOutVertically(tween(190, easing = XsExit)) { it / 3 },
        modifier = modifier
    ) {
        Box(
            Modifier
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, borderColor, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                message,
                color = XsInk,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = XsMono,
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
        }
    }
}

/* ---------------------------------------------------------------------
   ALERT PILL — top floating notification, auto-hides after 3400ms
   enter: translateY(-24px) scale(0.94) → 350ms spring
   --------------------------------------------------------------------- */
@Composable
internal fun XvoxAlertPill(
    message: String,
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(visible, message) {
        if (visible) {
            kotlinx.coroutines.delay(3400)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(280, easing = XsSpring)) +
            slideInVertically(tween(350, easing = XsSpring)) { -it } +
            scaleIn(initialScale = 0.94f, animationSpec = tween(350, easing = XsSpring)),
        exit = fadeOut(tween(190, easing = XsExit)) +
            slideOutVertically(tween(220, easing = XsExit)) { -it } +
            scaleOut(targetScale = 0.94f, animationSpec = tween(220, easing = XsExit)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .height(42.dp)
                .shadow(18.dp, CircleShape)
                .clip(CircleShape)
                .background(XsTile)
                .border(1.dp, XsHairline, CircleShape)
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(XsSurfaceLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.NotificationsNone,
                    contentDescription = null,
                    tint = XsInkDark,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                message,
                color = XsInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = XsSans,
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false)
            )
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(XsTile)
                    .border(1.dp, XsHairline, CircleShape)
                    .xsPress(0.9f, CircleShape, onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Dismiss alert",
                    tint = XsSub,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

/* ---------------------------------------------------------------------
   UNDO BAR — floating bottom action bar with live 5s countdown
   timer ring (r12 / stroke 2.5 / C=75.4) + 2px progress track
   enter: translateY(28px) scale(0.96) → 360ms spring
   --------------------------------------------------------------------- */
@Composable
internal fun XvoxUndoBar(
    label: String,
    visible: Boolean,
    onUndo: () -> Unit,
    onExpire: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(1f) }
    var seconds by remember { mutableFloatStateOf(5f) }

    LaunchedEffect(visible) {
        if (visible) {
            progress.snapTo(1f)
            seconds = 5f
            progress.animateTo(0f, tween(5000, easing = LinearEasing))
            onExpire()
        } else {
            progress.snapTo(1f)
        }
    }
    LaunchedEffect(visible) {
        if (visible) {
            while (seconds > 0f) {
                kotlinx.coroutines.delay(100)
                seconds = (progress.value * 5f)
            }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(280, easing = XsSpring)) +
            slideInVertically(tween(360, easing = XsSpring)) { it } +
            scaleIn(initialScale = 0.96f, animationSpec = tween(360, easing = XsSpring)),
        exit = fadeOut(tween(200, easing = XsExit)) +
            slideOutVertically(tween(240, easing = XsExit)) { it } +
            scaleOut(targetScale = 0.96f, animationSpec = tween(240, easing = XsExit)),
        modifier = modifier
    ) {
        Box(
            Modifier
                .widthIn(max = 432.dp)
                .fillMaxWidth()
                .shadow(22.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(XsTile)
                .border(1.dp, XsHairline, RoundedCornerShape(26.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(32.dp)) {
                        val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                        val inset = 2.5.dp.toPx()
                        drawCircle(Color(0xFF2A2A30), radius = 12.dp.toPx(), style = stroke)
                        drawArc(
                            color = XsInk,
                            startAngle = -90f,
                            sweepAngle = 360f * progress.value,
                            useCenter = false,
                            style = stroke,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
                        )
                    }
                    Text(
                        ceil(progress.value * 5f).toInt().coerceIn(0, 5).toString(),
                        color = XsInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = XsMono
                    )
                }
                Text(
                    label,
                    color = XsInk,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = XsSans,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(XsSurfaceLight)
                        .xsPress(0.94f, CircleShape, onClick = onUndo)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Undo,
                            contentDescription = null,
                            tint = XsInkDark,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            "Undo",
                            color = XsInkDark,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = XsSans
                        )
                    }
                }
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(XsTile)
                        .border(1.dp, XsHairline, CircleShape)
                        .xsPress(0.9f, CircleShape, onClick = onExpire),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Dismiss undo bar",
                        tint = XsSub,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Color(0xFF242429))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                        .height(2.dp)
                        .background(XsInk)
                )
            }
        }
    }
}

/* ---------------------------------------------------------------------
   POP UP CARD — centered monochrome modal, 32px radius
   enter: translateY(14px) scale(0.94) → 360ms spring
   --------------------------------------------------------------------- */
@Composable
internal fun XvoxPopupCard(
    title: String,
    desc: String,
    confirmLabel: String = "Confirm",
    cancelLabel: String = "Cancel",
    icon: ImageVector = Icons.Outlined.Check,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .widthIn(max = 392.dp)
                .fillMaxWidth()
                .shadow(28.dp, RoundedCornerShape(32.dp))
                .clip(RoundedCornerShape(32.dp))
                .background(XsTile)
                .border(1.dp, XsHairline, RoundedCornerShape(32.dp))
                .padding(24.dp)
        ) {
            androidx.compose.foundation.layout.Column {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(XsTile)
                            .border(1.dp, XsHairline, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = XsInk, modifier = Modifier.size(20.dp))
                    }
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(XsTile)
                            .border(1.dp, XsHairline, CircleShape)
                            .xsPress(0.9f, CircleShape, onClick = onCancel),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close pop up", tint = XsInk, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    title,
                    color = XsInk,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = XsDisplay,
                    lineHeight = 30.sp,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(top = 18.dp)
                )
                Text(
                    desc,
                    color = XsSub,
                    fontSize = 13.5.sp,
                    lineHeight = 21.sp,
                    fontFamily = XsSans,
                    modifier = Modifier.padding(top = 8.dp, bottom = 22.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(XsTile)
                            .border(1.dp, XsHairline, CircleShape)
                            .xsPress(0.96f, CircleShape, onClick = onCancel),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(cancelLabel, color = XsInk, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, fontFamily = XsSans)
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(XsSurfaceLight)
                            .xsPress(0.96f, CircleShape, onClick = onConfirm),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(confirmLabel, color = XsInkDark, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = XsSans)
                    }
                }
            }
        }
    }
}

/** Shared scrim used behind sheets / popups (reference: rgba(0,0,0,.78)). */
@Composable
internal fun XsScrim(onClick: () -> Unit, color: Color = Color(0xC7000000)) {
    Box(
        Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .background(color)
    )
}
