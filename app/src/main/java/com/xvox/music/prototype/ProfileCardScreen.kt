package com.xvox.music.prototype

import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.zIndex
import com.xvox.setup.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

private val Display = FontFamily(Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold))
private val Sans = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold)
)
private val Mono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium)
)

private val Surface1 = Color(0xFF111111)
private val Surface2 = Color(0xFF181818)
private val SurfaceHover = Color(0xFF222222)
private val Ink = Color(0xFFF4F4F4)
private val Muted = Color(0xFF8A8A8A)
private val EaseSpring = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val EaseSnappy = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private enum class ProfileGlyph(val data: String) {
    User("M16 8a4 4 0 1 1-8 0a4 4 0 1 1 8 0 M4 20a8 8 0 0 1 16 0"),
    Pencil("M12 20h9 M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4 12.5-12.5z"),
    Dashboard("M7 7h4v4H7z M13 7h4v4h-4z M7 13h4v4H7z M13 13h4v4h-4z"),
    Share("M4 12v7a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-7 M12 3v12 M8 7l4-4 4 4"),
    Feedback("M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v10z"),
    Chevron("M9 18L15 12L9 6"),
    Send("M22 2L11 13 M22 2L15 22L11 13L2 9L22 2Z")
}

private data class MenuItem(val glyph: ProfileGlyph, val label: String, val value: String)

private val MenuItems = listOf(
    MenuItem(ProfileGlyph.Dashboard, "Check dashboard", "New"),
    MenuItem(ProfileGlyph.Share, "Share", ""),
    MenuItem(ProfileGlyph.Feedback, "Feedback", "")
)

private fun avatarMatrix(): ColorMatrix {
    val saturation = ColorMatrix().apply { setToSaturation(0f) }
    val contrast = ColorMatrix(
        floatArrayOf(
            1.06f, 0f, 0f, 0f, 0f,
            0f, 1.06f, 0f, 0f, 0f,
            0f, 0f, 1.06f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    val product = ColorMatrix()
    contrast.timesAssign(saturation)
    product.timesAssign(contrast)
    return product
}

private fun Modifier.softBlur(radius: Float): Modifier =
    if (radius <= 0.05f) this else blur(radius.dp, BlurredEdgeTreatment.Unbounded)

private fun Modifier.blurIn(
    visible: Boolean,
    delayMillis: Int,
    durationMillis: Int = 320
): Modifier = composed {
    val transition = updateTransition(visible, label = "blurIn")
    val alpha by transition.animateFloat(
        transitionSpec = { tween(durationMillis, delayMillis, EaseSnappy) },
        label = "alpha"
    ) { if (it) 1f else 0f }
    val translateY by transition.animateFloat(
        transitionSpec = { tween(durationMillis, delayMillis, EaseSnappy) },
        label = "translateY"
    ) { if (it) 0f else -6f }
    val blurRadius by transition.animateFloat(
        transitionSpec = { tween(durationMillis, delayMillis, EaseSnappy) },
        label = "blur"
    ) { if (it) 0f else 8f }
    this
        .graphicsLayer {
            this.alpha = alpha
            translationY = translateY.dp.toPx()
        }
        .softBlur(blurRadius)
}

private fun notchedCardPath(width: Float, height: Float): Path = Path().apply {
    moveTo(34f, 0f)
    lineTo(width - 34f, 0f)
    arcTo(
        rect = Rect(width - 34f, 0f, width, 34f),
        startAngleDegrees = -90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(width, height - 34f)
    arcTo(
        rect = Rect(width - 34f, height - 34f, width, height),
        startAngleDegrees = 0f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(34f, height)
    arcTo(
        rect = Rect(0f, height - 34f, 34f, height),
        startAngleDegrees = 90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(0f, 24f + 31f)
    cubicTo(0f, 24f + 18f, 4f, 24f + 10f, 14f, 24f + 4f)
    arcTo(
        rect = Rect(width - 24f - 31f, 24f - 31f, width - 24f + 31f, 24f + 31f),
        startAngleDegrees = 180f,
        sweepAngleDegrees = -150f,
        forceMoveTo = false
    )
    arcTo(
        rect = Rect(width - 34f, 0f, width, 34f),
        startAngleDegrees = 180f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(width - 24f - 31f - 16f, 0f)
    arcTo(
        rect = Rect(width - 24f - 31f - 16f, 0f, width - 24f - 31f + 16f, 32f),
        startAngleDegrees = 180f,
        sweepAngleDegrees = -90f,
        forceMoveTo = false
    )
    close()
}

private suspend fun loadAvatar(context: android.content.Context, uri: Uri): ImageBitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val maxSide = max(info.size.width, info.size.height)
                val sample = max(1, maxSide / 256)
                decoder.setTargetSampleSize(sample)
                decoder.isMutableRequired = true
            }.asImageBitmap()
        } else {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, bounds)
            }
            val maxSide = max(bounds.outWidth, bounds.outHeight)
            val options = android.graphics.BitmapFactory.Options().apply {
                inSampleSize = max(1, maxSide / 256)
            }
            context.contentResolver.openInputStream(uri)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, options)
            }?.asImageBitmap()
        }
    }.getOrNull()
}

@Composable
fun ProfileCardScreen(
    initialName: String = "Alex Rivera",
    initialPhotoUri: Uri? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxCardWidth = 316.dp
    val cardWidth = minOf(maxCardWidth, screenWidth - 40.dp)

    var isOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(initialName) }
    var field by remember { mutableStateOf(TextFieldValue("")) }
    var photo by remember { mutableStateOf<ImageBitmap?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var showComposer by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }
    var measuredHeight by remember { mutableFloatStateOf(174f) }

    val focus = remember { FocusRequester() }
    val openProgress = remember { Animatable(0f) }
    val cardHeight = remember { Animatable(174f) }

    LaunchedEffect(initialPhotoUri) {
        if (photo == null && initialPhotoUri != null) {
            photo = loadAvatar(context, initialPhotoUri)
        }
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2100)
            toast = null
        }
    }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            openProgress.snapTo(0f)
            cardHeight.snapTo(174f)
            openProgress.animateTo(1f, tween(460, easing = EaseSpring))
        } else {
            editing = false
            showComposer = false
            openProgress.animateTo(0f, tween(240, easing = EaseSnappy))
        }
    }

    LaunchedEffect(isOpen, editing, showComposer, measuredHeight) {
        if (!isOpen) return@LaunchedEffect
        val target = max(174f, measuredHeight + 12f)
        if (cardHeight.value != target) {
            var last = withFrameNanos { it }
            while (true) {
                val frame = withFrameNanos { it }
                val dt = ((frame - last) / 1_000_000f).coerceAtMost(64f)
                last = frame
                val current = cardHeight.value
                val gap = target - current
                if (kotlin.math.abs(gap) < 0.5f) {
                    cardHeight.snapTo(target)
                    break
                }
                val damping = (0.76f).pow(dt / (1000f / 60f))
                val next = current + gap * (1f - damping)
                if (kotlin.math.abs(next - current) < 0.01f) {
                    cardHeight.snapTo(target)
                    break
                }
                cardHeight.snapTo(next)
            }
        }
    }

    fun requestClose() {
        if (editing) {
            editing = false
            showComposer = false
        } else {
            isOpen = false
        }
    }

    fun submitName() {
        val trimmed = field.text.trim()
        if (trimmed.isNotEmpty()) {
            name = trimmed
            toast = "Profile updated"
        }
        editing = false
    }

    BackHandler(enabled = isOpen) { requestClose() }

    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                photo = loadAvatar(context, uri)
                toast = "Profile updated"
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
    ) {
        if (isOpen || openProgress.value > 0.001f) {
            Row(
                Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { requestClose() }
            ) {}

            ProfileCard(
                name = name,
                photo = photo,
                width = cardWidth,
                height = cardHeight.value.dp,
                openProgress = openProgress.value,
                editing = editing,
                field = field,
                focus = focus,
                showComposer = showComposer,
                feedback = feedback,
                onFieldChange = { value ->
                    val clipped = value.text.take(24)
                    field = value.copy(
                        text = clipped,
                        selection = TextRange(
                            min(value.selection.start, clipped.length),
                            min(value.selection.end, clipped.length)
                        )
                    )
                },
                onNameSubmit = ::submitName,
                onEditToggle = {
                    if (editing) {
                        submitName()
                    } else {
                        field = TextFieldValue(name, selection = TextRange(name.length))
                        editing = true
                        showComposer = false
                    }
                },
                onComposerToggle = {
                    showComposer = !showComposer
                    editing = false
                },
                onFeedbackChange = { feedback = it },
                onFeedbackSend = {
                    feedback = ""
                    showComposer = false
                    toast = "Feedback sent"
                },
                onDashboard = { toast = "Opening dashboard..." },
                onShare = { toast = "Profile link copied" },
                onSize = { measuredHeight = it },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 20.dp)
                    .zIndex(2f)
            )
        }

        ProfileCircle(
            photo = photo,
            editing = editing,
            open = isOpen,
            onClick = {
                if (editing) {
                    pickPhoto.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } else {
                    isOpen = !isOpen
                }
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 16.dp, end = 20.dp)
                .zIndex(if (isOpen) 0f else 1f)
        )

        toast?.let { message ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 204.dp)
                    .zIndex(3f)
                    .graphicsLayer { alpha = openProgress.value }
            ) {
                ProfileToast(message)
            }
        }
    }
}

@Composable
private fun ProfileCircle(
    photo: ImageBitmap?,
    editing: Boolean,
    open: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val matrix = remember { avatarMatrix() }

    Box(
        modifier
            .graphicsLayer {
                val pressedScale = if (pressed) 0.94f else 1f
                scaleX = pressedScale
                scaleY = pressedScale
            }
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .size(48.dp)
            .drawBehind {
                if (editing) {
                    drawCircle(
                        color = Ink.copy(alpha = 0.55f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Surface2),
            contentAlignment = Alignment.Center
        ) {
            if (photo != null) {
                Image(
                    bitmap = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(matrix),
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ProfileIcon(ProfileGlyph.User, Ink)
            }
        }

        if (editing) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Ink),
                contentAlignment = Alignment.Center
            ) {
                ProfileIcon(ProfileGlyph.Pencil, Color.Black, iconSize = 11.dp)
            }
        }
    }
}

@Composable
private fun ProfileCard(
    name: String,
    photo: ImageBitmap?,
    width: Dp,
    height: Dp,
    openProgress: Float,
    editing: Boolean,
    field: TextFieldValue,
    focus: FocusRequester,
    showComposer: Boolean,
    feedback: String,
    onFieldChange: (TextFieldValue) -> Unit,
    onNameSubmit: () -> Unit,
    onEditToggle: () -> Unit,
    onComposerToggle: () -> Unit,
    onFeedbackChange: (String) -> Unit,
    onFeedbackSend: () -> Unit,
    onDashboard: () -> Unit,
    onShare: () -> Unit,
    onSize: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val cardWidthPx = with(density) { width.toPx() }
    val cardHeightPx = with(density) { height.toPx() }
    val matrix = remember { avatarMatrix() }

    LaunchedEffect(editing) {
        if (editing) {
            focus.requestFocus()
        }
    }

    Box(
        modifier
            .graphicsLayer {
                transformOrigin = TransformOrigin((cardWidthPx - 24f) / cardWidthPx, 24f / cardHeightPx)
                val progress = EaseSpring.transform(openProgress)
                scaleX = 0.18f + (1f - 0.18f) * progress
                scaleY = 0.22f + (1f - 0.22f) * progress
                alpha = openProgress
            }
            .size(width, height)
            .drawBehind {
                drawPath(
                    path = notchedCardPath(cardWidthPx, cardHeightPx),
                    color = Surface1
                )
                drawPath(
                    path = notchedCardPath(cardWidthPx, cardHeightPx),
                    color = Color(0xFF2C2C2C),
                    style = Stroke(width = 1.25.dp.toPx())
                )
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, top = 26.dp, end = 22.dp, bottom = 18.dp)
                .onGloballyPositioned { coordinates ->
                    onSize(coordinates.size.height.toFloat())
                }
        ) {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().height(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (editing) {
                        BasicTextField(
                            value = field,
                            onValueChange = onFieldChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = Display,
                                fontSize = 22.72.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Ink,
                                letterSpacing = 0.02.em
                            ),
                            cursorBrush = SolidColor(Ink),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onNameSubmit() }),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focus)
                        )
                    } else {
                        Label(
                            text = name.uppercase(),
                            family = Display,
                            size = 22.72.sp,
                            weight = FontWeight.ExtraBold,
                            color = Ink,
                            spacing = 0.02.em,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    ProfileTextButton(if (editing) "DONE" else "EDIT", onClick = onEditToggle)
                }

                Column(Modifier.fillMaxWidth()) {
                    MenuItems.forEachIndexed { index, item ->
                        when {
                            item.glyph == ProfileGlyph.Feedback && showComposer -> {
                                FeedbackComposer(
                                    value = feedback,
                                    onValueChange = onFeedbackChange,
                                    onSend = onFeedbackSend,
                                    visible = showComposer
                                )
                            }

                            else -> {
                                val rowDelay = listOf(55, 100, 130)[index]
                                MenuRow(
                                    item = item,
                                    onClick = when (item.glyph) {
                                        ProfileGlyph.Dashboard -> onDashboard
                                        ProfileGlyph.Share -> onShare
                                        else -> onComposerToggle
                                    },
                                    modifier = Modifier.blurIn(openProgress > 0.5f, rowDelay)
                                )
                            }
                        }
                    }
                }
            }
        }

    }
}

@Composable
private fun MenuRow(
    item: MenuItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hover = pressed

    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (hover) SurfaceHover else Color.Transparent)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 8.dp)
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        ProfileIcon(item.glyph, Muted)
        Box(Modifier.weight(1f)) {
            Label(
                text = item.label,
                family = Sans,
                size = 12.8.sp,
                weight = FontWeight.Medium,
                color = Ink
            )
        }
        if (item.value.isNotEmpty()) {
            Label(
                text = item.value,
                family = Sans,
                size = 10.88.sp,
                weight = FontWeight.Medium,
                color = Muted
            )
        }
        ProfileIcon(ProfileGlyph.Chevron, Muted, iconSize = 12.dp)
    }
}

@Composable
private fun FeedbackComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    visible: Boolean
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (visible) focus.requestFocus()
    }

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (visible) 1f else 0f }
            .clip(RoundedCornerShape(18.dp))
            .background(Surface2)
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = Sans,
                fontSize = 13.44.sp,
                fontWeight = FontWeight.Normal,
                color = Ink
            ),
            cursorBrush = SolidColor(Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier.weight(1f).focusRequester(focus)
        )

        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            ProfileIcon(ProfileGlyph.Send, Color.Black, iconSize = 15.dp)
        }
    }
}

@Composable
private fun ProfileTextButton(text: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    Box(
        Modifier
            .graphicsLayer {
                val pressedScale = if (pressed) 0.95f else 1f
                scaleX = pressedScale
                scaleY = pressedScale
            }
            .clip(RoundedCornerShape(999.dp))
            .background(if (pressed) SurfaceHover else Color.Transparent)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Label(
            text = text,
            family = Mono,
            size = 10.56.sp,
            weight = FontWeight.Medium,
            color = Muted
        )
    }
}

@Composable
private fun ProfileToast(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Label(
            text = text,
            family = Sans,
            size = 12.48.sp,
            weight = FontWeight.Medium,
            color = Ink
        )
    }
}

@Composable
private fun Label(
    text: String,
    family: FontFamily,
    size: TextUnit,
    weight: FontWeight,
    color: Color,
    spacing: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    modifier: Modifier = Modifier
) {
    BasicText(
        text = text,
        maxLines = maxLines,
        overflow = overflow,
        style = TextStyle(
            fontFamily = family,
            fontSize = size,
            fontWeight = weight,
            color = color,
            letterSpacing = spacing,
            lineHeight = lineHeight,
            lineHeightStyle = LineHeightStyle(
                LineHeightStyle.Alignment.Center,
                LineHeightStyle.Trim.None
            )
        ),
        modifier = modifier
    )
}

@Composable
private fun ProfileIcon(glyph: ProfileGlyph, color: Color, iconSize: Dp = 14.dp) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.data).toPath() }
    Canvas(Modifier.size(iconSize)) {
        scale(iconSize.toPx() / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
