package com.xvox.music.prototype

import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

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
private val CircleBorder = Color(0x24FFFFFF)
private val CircleBorderEditing = Color(0x8CFFFFFF)
private val InputBorder = Color(0x14FFFFFF)
private val CardStroke = Color(0xFF2C2C2C)
private val EaseSpring = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val EaseSnappy = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private enum class ProfileGlyph(val data: String) {
    User("M16 8a4 4 0 1 1-8 0a4 4 0 1 1 8 0 M4 20a8 8 0 0 1 16 0"),
    Pencil("M12 20h9 M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4 12.5-12.5z"),
    Dashboard(
        "M7 7h4v4H7z M13 7h4v4h-4z M7 13h4v4H7z M13 13h4v4h-4z"
    ),
    Share("M4 12v7a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-7 M16 6l-4-4-4 4 M12 2v13"),
    Feedback("M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v10z"),
    Chevron("M9 18L15 12L9 6"),
    Send("M22 2L11 13 M22 2L15 22L11 13L2 9L22 2Z")
}

private data class MenuItem(val glyph: ProfileGlyph, val label: String)

private val MenuItems = listOf(
    MenuItem(ProfileGlyph.Dashboard, "Check dashboard"),
    MenuItem(ProfileGlyph.Share, "Share"),
    MenuItem(ProfileGlyph.Feedback, "Feedback")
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

private fun Modifier.blurIn(visible: Boolean, delayMillis: Int): Modifier = composed {
    val transition = updateTransition(visible, label = "blurIn")
    val spec: (Boolean) -> FiniteAnimationSpec<Float> = {
        tween(
            durationMillis = if (it) 380 else 180,
            delayMillis = if (it) delayMillis else 0,
            easing = EaseSpring
        )
    }
    val alpha by transition.animateFloat(transitionSpec = { spec(targetState) }, label = "alpha") {
        if (it) 1f else 0f
    }
    val translateY by transition.animateFloat(transitionSpec = { spec(targetState) }, label = "ty") {
        if (it) 0f else -6f
    }
    val blurRadius by transition.animateFloat(transitionSpec = { spec(targetState) }, label = "blur") {
        if (it) 0f else 8f
    }
    this
        .graphicsLayer {
            this.alpha = alpha
            translationY = translateY.dp.toPx()
        }
        .softBlur(blurRadius)
}

private fun angleDeg(centerX: Float, centerY: Float, x: Float, y: Float): Float =
    Math.toDegrees(atan2((y - centerY).toDouble(), (x - centerX).toDouble())).toFloat()

private fun clockwiseSweep(start: Float, end: Float): Float {
    val delta = (end - start) % 360f
    return if (delta < 0f) delta + 360f else delta
}

private fun notchedCardPath(width: Float, height: Float): Path {
    val w = max(180f, width)
    val h = max(140f, height)
    val r = 34f
    val cx = w - 24f
    val cy = 24f
    val bigR = 31f
    val lip = 16f

    val dyTop = cy - lip
    val dxTop = sqrt((bigR + lip) * (bigR + lip) - dyTop * dyTop)
    val xLipTop = cx - dxTop

    val t1 = bigR / (bigR + lip)
    val p1x = cx + t1 * (xLipTop - cx)
    val p1y = cy + t1 * (lip - cy)

    val dxRight = (w - lip) - cx
    val dyRight = sqrt((bigR + lip) * (bigR + lip) - dxRight * dxRight)
    val yLipRight = cy + dyRight

    val p2x = cx + t1 * ((w - lip) - cx)
    val p2y = cy + t1 * (yLipRight - cy)

    return Path().apply {
        moveTo(r, 0f)
        lineTo(xLipTop, 0f)

        val lipTopStart = angleDeg(xLipTop, lip, xLipTop, 0f)
        val lipTopEnd = angleDeg(xLipTop, lip, p1x, p1y)
        arcTo(
            Rect(xLipTop - lip, 0f, xLipTop + lip, 2f * lip),
            lipTopStart,
            clockwiseSweep(lipTopStart, lipTopEnd),
            false
        )

        val cutStart = angleDeg(cx, cy, p1x, p1y)
        val cutEnd = angleDeg(cx, cy, p2x, p2y)
        arcTo(
            Rect(cx - bigR, cy - bigR, cx + bigR, cy + bigR),
            cutStart,
            clockwiseSweep(cutStart, cutEnd) - 360f,
            false
        )

        val lipRightStart = angleDeg(w - lip, yLipRight, p2x, p2y)
        val lipRightEnd = angleDeg(w - lip, yLipRight, w, yLipRight)
        arcTo(
            Rect(w - 2f * lip, yLipRight - lip, w, yLipRight + lip),
            lipRightStart,
            clockwiseSweep(lipRightStart, lipRightEnd),
            false
        )

        lineTo(w, h - r)
        arcTo(Rect(w - 2f * r, h - 2f * r, w, h), 0f, 90f, false)
        lineTo(r, h)
        arcTo(Rect(0f, h - 2f * r, 2f * r, h), 90f, 90f, false)
        lineTo(0f, r)
        arcTo(Rect(0f, 0f, 2f * r, 2f * r), 180f, 90f, false)
        close()
    }
}

private suspend fun loadAvatar(context: android.content.Context, uri: Uri): ImageBitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val maxSide = max(info.size.width, info.size.height)
                decoder.setTargetSampleSize(max(1, maxSide / 256))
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
    val cardWidth = minOf(316.dp, screenWidth - 40.dp)

    var isOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(initialName) }
    var field by remember { mutableStateOf(TextFieldValue("")) }
    var photo by remember { mutableStateOf<ImageBitmap?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var composerOpen by remember { mutableStateOf(false) }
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

    var itemsVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            openProgress.snapTo(0f)
            cardHeight.snapTo(174f)
            itemsVisible = true
            openProgress.animateTo(1f, tween(460, easing = EaseSpring))
        } else {
            editing = false
            composerOpen = false
            itemsVisible = false
            openProgress.animateTo(0f, tween(280, easing = EaseSpring))
        }
    }

    LaunchedEffect(isOpen, editing, composerOpen, measuredHeight) {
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
                if (abs(gap) < 0.35f) {
                    cardHeight.snapTo(target)
                    break
                }
                val damping = (0.76f).pow(dt / (1000f / 60f))
                val next = current + gap * (1f - damping)
                if (abs(next - current) < 0.01f) {
                    cardHeight.snapTo(target)
                    break
                }
                cardHeight.snapTo(next)
            }
        }
    }

    fun finishEditing(save: Boolean) {
        if (!editing) return
        editing = false
        if (save) {
            val trimmed = field.text.trim()
            if (trimmed.isNotEmpty()) {
                val changed = trimmed != name
                name = trimmed
                if (changed) toast = "Profile updated"
            }
        }
    }

    fun requestClose() {
        if (editing) {
            finishEditing(false)
        } else {
            isOpen = false
        }
    }

    BackHandler(enabled = isOpen) { requestClose() }

    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                photo = loadAvatar(context, uri)
                toast = "Profile photo updated"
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
                    ) {
                        if (editing) finishEditing(true)
                        composerOpen = false
                        isOpen = false
                    }
            ) {}

            ProfileCard(
                name = name,
                width = cardWidth,
                itemsVisible = itemsVisible,
                height = cardHeight.value.dp,
                openProgress = openProgress.value,
                editing = editing,
                field = field,
                focus = focus,
                composerOpen = composerOpen,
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
                onNameSubmit = { finishEditing(true) },
                onEditToggle = {
                    if (editing) {
                        finishEditing(true)
                    } else {
                        field = TextFieldValue(name, selection = TextRange(0, name.length))
                        editing = true
                        composerOpen = false
                    }
                },
                onComposerToggle = {
                    if (editing) finishEditing(true)
                    composerOpen = !composerOpen
                },
                onFeedbackChange = { feedback = it },
                onFeedbackSend = {
                    val msg = feedback.trim()
                    if (msg.isNotEmpty()) {
                        feedback = ""
                        composerOpen = false
                        isOpen = false
                        toast = "Feedback sent"
                    }
                },
                onDashboard = {
                    if (editing) finishEditing(true)
                    isOpen = false
                    toast = "Opening dashboard…"
                },
                onShare = {
                    if (editing) finishEditing(true)
                    isOpen = false
                    toast = "Profile link copied"
                },
                onSize = { measuredHeight = it },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 20.dp, end = 20.dp)
                    .zIndex(2f)
            )
        }

        ProfileCircle(
            photo = photo,
            editing = editing,
            onClick = {
                if (editing) {
                    pickPhoto.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } else {
                    isOpen = !isOpen
                }
            },
            onBadgeClick = {
                pickPhoto.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 20.dp, end = 20.dp)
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
    onClick: () -> Unit,
    onBadgeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val matrix = remember { avatarMatrix() }
    val border by animateColorAsState(
        if (editing) CircleBorderEditing else CircleBorder, tween(240, easing = EaseSpring),
        label = "border"
    )
    val bg by animateColorAsState(
        if (editing) SurfaceHover else Surface2, tween(200, easing = EaseSnappy),
        label = "bg"
    )

    Box(modifier.size(48.dp)) {
        Box(
            Modifier
                .graphicsLayer {
                    val s = if (pressed) 0.94f else 1f
                    scaleX = s
                    scaleY = s
                }
                .clickable(
                    interactionSource = source,
                    indication = null,
                    onClick = onClick
                )
                .fillMaxSize()
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, border, CircleShape),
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
                ProfileIcon(ProfileGlyph.User, Ink, iconSize = 21.dp)
            }
        }

        val badgeSource = remember { MutableInteractionSource() }
        val badgePressed by badgeSource.collectIsPressedAsState()
        if (editing) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset { IntOffset(2.dp.toPx().roundToInt(), 2.dp.toPx().roundToInt()) }
                    .graphicsLayer {
                        val s = if (badgePressed) 0.88f else 1f
                        scaleX = s
                        scaleY = s
                    }
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.5.dp, Color.Black, CircleShape)
                    .clickable(
                        interactionSource = badgeSource,
                        indication = null,
                        onClick = onBadgeClick
                    ),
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
    width: Dp,
    height: Dp,
    itemsVisible: Boolean,
    openProgress: Float,
    editing: Boolean,
    field: TextFieldValue,
    focus: FocusRequester,
    composerOpen: Boolean,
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
                alpha = if (openProgress < 1f) {
                    (openProgress / 0.6f).coerceIn(0f, 1f)
                } else {
                    1f
                }
            }
            .size(width, height)
            .drawBehind {
                val path = notchedCardPath(cardWidthPx, cardHeightPx)
                drawPath(path, Surface1)
                drawPath(path, CardStroke, style = Stroke(1.25.dp.toPx()))
            }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 15.dp, end = 14.dp, bottom = 12.dp)
                .onGloballyPositioned { coordinates ->
                    onSize(coordinates.size.height.toFloat())
                },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .blurIn(itemsVisible, 55)
                    .padding(horizontal = 6.dp)
                    .widthIn(max = width - 104.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (editing) {
                    BasicTextField(
                        value = field,
                        onValueChange = onFieldChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = Sans,
                            fontSize = 13.76.sp,
                            fontWeight = FontWeight.Medium,
                            color = Ink
                        ),
                        cursorBrush = SolidColor(Ink),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onNameSubmit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focus)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Surface2)
                            .border(1.dp, InputBorder, RoundedCornerShape(9.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                } else {
                    Label(
                        text = name.uppercase(),
                        family = Display,
                        size = 22.72.sp,
                        weight = FontWeight.ExtraBold,
                        color = Ink,
                        spacing = 0.02.em,
                        lineHeight = 23.17.sp,
                        maxLines = 1
                    )
                }
                ProfileTextButton(if (editing) "DONE" else "EDIT", editing, onClick = onEditToggle)
            }

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                MenuItems.forEachIndexed { index, item ->
                    val selected = item.glyph == ProfileGlyph.Feedback && composerOpen
                    MenuRow(
                        item = item,
                        selected = selected,
                        onClick = when (item.glyph) {
                            ProfileGlyph.Dashboard -> onDashboard
                            ProfileGlyph.Share -> onShare
                            else -> onComposerToggle
                        },
                        modifier = Modifier.blurIn(itemsVisible, 100 + index * 30)
                    )
                }

                if (composerOpen) {
                    FeedbackComposer(
                        value = feedback,
                        onValueChange = onFeedbackChange,
                        onSend = onFeedbackSend
                    )
                }
            }

        }
    }
}

@Composable
private fun MenuRow(
    item: MenuItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(
        when {
            pressed -> SurfaceHover
            selected -> Surface2
            else -> Color.Transparent
        },
        tween(160, easing = EaseSnappy), label = "rowBg"
    )
    val rotation by animateFloatAsState(if (selected) 90f else 0f, tween(200, easing = EaseSpring), label = "rot")
    val chevronShift by animateFloatAsState(if (pressed) 2f else 0f, tween(200, easing = EaseSpring), label = "shift")
    val chevronInk by animateColorAsState(
        if (pressed || selected) Color(0xD9FFFFFF) else Color(0x47FFFFFF),
        tween(160, easing = EaseSnappy), label = "chev"
    )

    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(source, indication = null, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp)
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ProfileIcon(item.glyph, if (pressed || selected) Ink else Muted, iconSize = 17.dp)
            Label(
                text = item.label,
                family = Sans,
                size = 13.44.sp,
                weight = FontWeight.Medium,
                color = if (pressed || selected) Ink else Color(0xE0F4F4F4),
                spacing = (-0.13).sp
            )
        }
        ProfileIcon(
            ProfileGlyph.Chevron,
            chevronInk,
            iconSize = 14.dp,
            modifier = Modifier.graphicsLayer {
                rotationZ = rotation
                translationX = chevronShift.dp.toPx()
            }
        )
    }
}

@Composable
private fun FeedbackComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    val focus = remember { FocusRequester() }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    LaunchedEffect(Unit) {
        delay(40)
        focus.requestFocus()
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, start = 2.dp, end = 2.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(
                fontFamily = Sans,
                fontSize = 12.8.sp,
                fontWeight = FontWeight.Normal,
                color = Ink,
                lineHeight = 17.28.sp
            ),
            cursorBrush = SolidColor(Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 36.dp, max = 112.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Surface2)
                .border(1.dp, InputBorder, RoundedCornerShape(18.dp))
                .focusRequester(focus)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )

        Box(
            Modifier
                .graphicsLayer {
                    val s = if (pressed) 0.9f else 1f
                    scaleX = s
                    scaleY = s
                }
                .size(36.dp)
                .clip(CircleShape)
                .background(if (pressed) Color(0xFFE5E5E5) else Color.White)
                .clickable(source, indication = null, role = androidx.compose.ui.semantics.Role.Button, onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            ProfileIcon(ProfileGlyph.Send, Color.Black, iconSize = 15.dp)
        }
    }
}

@Composable
private fun ProfileTextButton(text: String, editing: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink by animateColorAsState(
        when {
            editing -> Color.White
            pressed -> Ink
            else -> Muted
        },
        tween(160, easing = EaseSnappy), label = "editInk"
    )

    Box(
        Modifier
            .clickable(source, indication = null, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(vertical = 2.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Label(
            text = text,
            family = Mono,
            size = 10.56.sp,
            weight = FontWeight.Medium,
            color = ink,
            spacing = 0.42.sp
        )
    }
}

@Composable
private fun ProfileToast(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Surface2)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Label(
            text = text,
            family = Mono,
            size = 11.52.sp,
            weight = FontWeight.Medium,
            color = Ink,
            spacing = 0.23.sp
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
private fun ProfileIcon(
    glyph: ProfileGlyph,
    color: Color,
    iconSize: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.data).toPath() }
    Canvas(modifier.size(iconSize)) {
        scale(iconSize.toPx() / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
