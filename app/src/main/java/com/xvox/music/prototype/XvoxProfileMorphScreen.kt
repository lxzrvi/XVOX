package com.xvox.music.prototype

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.sqrt

private val BgCanvas = Color(0xFF000000)
private val SurfaceDark1 = Color(0xFF111111)
private val SurfaceDark2 = Color(0xFF181818)
private val SurfaceDarkHover = Color(0xFF222222)
private val InkLight = Color(0xFFF4F4F4)
private val InkMuted = Color(0xFF8A8A8A)
private val CardStroke = Color(0xFF2C2C2C)

private val EaseSpring = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val EaseSnappy = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@Composable
fun XvoxProfileMorphScreen(
    initialName: String = "Alex Rivera",
    initialPhotoUri: Uri? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val focusManager = LocalFocusManager.current

    var isOpen by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var isFeedbackOpen by remember { mutableStateOf(false) }
    var userName by remember { mutableStateOf(initialName) }
    var nameFieldValue by remember { mutableStateOf(TextFieldValue(initialName)) }
    var feedbackText by remember { mutableStateOf("") }
    var avatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    var toastMessage by remember { mutableStateOf("") }
    var isToastVisible by remember { mutableStateOf(false) }
    var toastTrigger by remember { mutableStateOf(0) }

    LaunchedEffect(initialPhotoUri) {
        if (avatarBitmap == null && initialPhotoUri != null) {
            runCatching {
                context.contentResolver.openInputStream(initialPhotoUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()?.let { avatarBitmap = it }
        }
    }

    LaunchedEffect(toastTrigger) {
        if (toastTrigger > 0) {
            isToastVisible = true
            delay(2100)
            isToastVisible = false
        }
    }

    fun showToast(msg: String) {
        toastMessage = msg
        toastTrigger++
    }

    val baseCardHeight = 174.dp
    var innerContentHeightPx by remember { mutableStateOf(0) }
    val targetCardHeight = if (isFeedbackOpen && innerContentHeightPx > 0) {
        maxOf(baseCardHeight, with(density) { innerContentHeightPx.toDp() } + 12.dp)
    } else {
        baseCardHeight
    }
    val animatedCardHeight by animateDpAsState(
        targetValue = targetCardHeight,
        animationSpec = tween(durationMillis = 280, easing = EaseSpring),
        label = "cardHeight"
    )

    val anchorTop = 15.dp
    val anchorRight = 20.dp
    val circleSize = 42.dp
    val screenWidthDp = configuration.screenWidthDp.dp
    val cardWidth = minOf(316.dp, screenWidthDp - 40.dp)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        avatarBitmap = bmp.asImageBitmap()
                        showToast("Profile photo updated")
                    }
                }
            } catch (e: Exception) {
            }
        }
    }

    fun finishEditing(save: Boolean) {
        if (!isEditing) return
        isEditing = false
        focusManager.clearFocus()
        if (save) {
            val trimmed = nameFieldValue.text.trim()
            if (trimmed.isNotEmpty()) {
                val changed = trimmed != userName
                userName = trimmed
                nameFieldValue = TextFieldValue(trimmed)
                if (changed) showToast("Profile updated")
            } else {
                nameFieldValue = TextFieldValue(userName)
            }
        } else {
            nameFieldValue = TextFieldValue(userName)
        }
    }

    fun setCardOpenState(open: Boolean) {
        if (isOpen == open) return
        isOpen = open
        if (!open) {
            if (isEditing) finishEditing(true)
            if (isFeedbackOpen) {
                isFeedbackOpen = false
                feedbackText = ""
            }
            focusManager.clearFocus()
        }
    }

    val cardScaleX by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0.18f,
        animationSpec = tween(460, easing = EaseSpring),
        label = "cardScaleX"
    )
    val cardScaleY by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0.22f,
        animationSpec = tween(460, easing = EaseSpring),
        label = "cardScaleY"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = tween(280, easing = EaseSpring),
        label = "cardAlpha"
    )

    val badgeScale by animateFloatAsState(
        targetValue = if (isEditing) 1f else 0.45f,
        animationSpec = tween(300, easing = EaseSpring),
        label = "badgeScale"
    )
    val badgeAlpha by animateFloatAsState(
        targetValue = if (isEditing) 1f else 0f,
        animationSpec = tween(240, easing = EaseSpring),
        label = "badgeAlpha"
    )
    val badgeBlur by animateDpAsState(
        targetValue = if (isEditing) 0.dp else 4.dp,
        animationSpec = tween(240, easing = EaseSpring),
        label = "badgeBlur"
    )

    val nameFocusRequester = remember { FocusRequester() }
    val feedbackFocusRequester = remember { FocusRequester() }
    val avatarFilter = if (LocalAppLight.current) {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.2126f, -0.7152f, -0.0722f, 0f, 1f,
                    -0.2126f, -0.7152f, -0.0722f, 0f, 1f,
                    -0.2126f, -0.7152f, -0.0722f, 0f, 1f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    } else {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    LaunchedEffect(isEditing) {
        if (isEditing) {
            nameFieldValue = TextFieldValue(
                text = userName,
                selection = TextRange(0, userName.length)
            )
            delay(40)
            nameFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(isFeedbackOpen) {
        if (isFeedbackOpen) {
            delay(60)
            feedbackFocusRequester.requestFocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
    ) {
        if (isOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        setCardOpenState(false)
                    }
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = anchorTop, end = anchorRight)
                .width(cardWidth)
                .height(animatedCardHeight)
                .graphicsLayer {
                    val widthPx = size.width
                    val circleHalfPx = (circleSize / 2).toPx()
                    val pivotX = if (widthPx > 0f) (widthPx - circleHalfPx) / widthPx else 0.9f
                    val pivotY = if (size.height > 0f) circleHalfPx / size.height else 0.1f
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                    scaleX = cardScaleX
                    scaleY = cardScaleY
                    alpha = cardAlpha
                }
                .then(
                    if (isOpen) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                    } else Modifier
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val path = buildNotchedCardPath(
                    width = size.width,
                    height = size.height,
                    density = density.density,
                    circleHalf = (circleSize / 2).toPx(),
                    gap = 4.dp.toPx()
                )
                drawPath(path = path, color = SurfaceDark1)
                drawPath(
                    path = path,
                    color = CardStroke,
                    style = Stroke(width = 1.25.dp.toPx(), join = StrokeJoin.Round)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .requiredHeightIn(max = Dp.Unspecified)
                    .padding(start = 14.dp, end = 14.dp, top = 15.dp, bottom = 12.dp)
                    .onSizeChanged { innerContentHeightPx = it.height },
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BlurStaggerItem(isOpen = isOpen, delayMillis = 55) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 76.dp, start = 6.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        if (!isEditing) {
                            Text(
                                text = userName.uppercase(),
                                color = InkLight,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.SansSerif,
                                letterSpacing = 0.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 23.sp
                            )
                        } else {
                            BasicTextField(
                                value = nameFieldValue,
                                onValueChange = {
                                    if (it.text.length <= 24) nameFieldValue = it
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = InkLight,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = androidx.compose.material3.LocalTextStyle.current.fontFamily
                                ),
                                cursorBrush = SolidColor(InkLight),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { finishEditing(true) }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(nameFocusRequester)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(SurfaceDark2)
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(9.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = if (isEditing) "DONE" else "EDIT",
                            color = if (isEditing) Color.White else InkMuted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.6.sp,
                            modifier = Modifier
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (!isEditing) isEditing = true else finishEditing(true)
                                }
                                .padding(vertical = 2.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    BlurStaggerItem(isOpen = isOpen, delayMillis = 100) {
                        ProfileMenuItem(
                            icon = Icons.Outlined.Dashboard,
                            label = "Check dashboard",
                            isSelected = false,
                            onClick = {
                                if (isEditing) finishEditing(true)
                                showToast("Opening dashboard…")
                                setCardOpenState(false)
                            }
                        )
                    }

                    BlurStaggerItem(isOpen = isOpen, delayMillis = 130) {
                        ProfileMenuItem(
                            icon = Icons.Outlined.Share,
                            label = "Share",
                            isSelected = false,
                            onClick = {
                                if (isEditing) finishEditing(true)
                                showToast("Profile link copied")
                                setCardOpenState(false)
                            }
                        )
                    }

                    BlurStaggerItem(isOpen = isOpen, delayMillis = 160) {
                        ProfileMenuItem(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            label = "Feedback",
                            isSelected = isFeedbackOpen,
                            onClick = {
                                if (isEditing) finishEditing(true)
                                isFeedbackOpen = !isFeedbackOpen
                                if (!isFeedbackOpen) feedbackText = ""
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = isFeedbackOpen,
                        enter = fadeIn(tween(240, easing = EaseSpring)),
                        exit = fadeOut(tween(180, easing = FastOutSlowInEasing))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 36.dp, max = 300.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(SurfaceDark2)
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (feedbackText.isEmpty()) {
                                    Text(
                                        text = "Write feedback...",
                                        color = InkMuted,
                                        fontSize = 13.sp
                                    )
                                }
                                BasicTextField(
                                    value = feedbackText,
                                    onValueChange = { feedbackText = it },
                                    textStyle = TextStyle(
                                        color = InkLight,
                                        fontSize = 13.sp,
                                        lineHeight = 17.sp
                                    ),
                                    cursorBrush = SolidColor(InkLight),
                                    maxLines = 16,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (feedbackText.trim().isNotEmpty()) {
                                                showToast("Feedback sent")
                                                isFeedbackOpen = false
                                                feedbackText = ""
                                                setCardOpenState(false)
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(feedbackFocusRequester)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable {
                                        if (feedbackText.trim().isEmpty()) {
                                            feedbackFocusRequester.requestFocus()
                                        } else {
                                            showToast("Feedback sent")
                                            isFeedbackOpen = false
                                            feedbackText = ""
                                            setCardOpenState(false)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = "Send feedback",
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = anchorTop, end = anchorRight)
                .size(circleSize)
        ) {
            val borderColor = if (isEditing) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f)
            val bgColor = if (isEditing) SurfaceDarkHover else SurfaceDark2

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(1.dp, borderColor, CircleShape)
                    .clickable {
                        if (isOpen && isEditing) {
                            photoPickerLauncher.launch("image/*")
                        } else {
                            setCardOpenState(!isOpen)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap!!,
                        contentDescription = "Profile",
                        contentScale = ContentScale.Crop,
                        colorFilter = avatarFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = "Toggle Profile Menu",
                        tint = InkLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(18.dp)
                    .scale(badgeScale)
                    .alpha(badgeAlpha)
                    .blur(badgeBlur)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.5.dp, BgCanvas, CircleShape)
                    .then(
                        if (isEditing) {
                            Modifier.clickable { photoPickerLauncher.launch("image/*") }
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit Profile Photo",
                    tint = Color.Black,
                    modifier = Modifier.size(10.dp)
                )
            }
        }

        val toastOffsetY by animateDpAsState(
            targetValue = if (isToastVisible) 0.dp else 14.dp,
            animationSpec = tween(320, easing = EaseSpring),
            label = "toastOffset"
        )
        val toastAlpha by animateFloatAsState(
            targetValue = if (isToastVisible) 1f else 0f,
            animationSpec = tween(280, easing = EaseSpring),
            label = "toastAlpha"
        )
        val toastBlur by animateDpAsState(
            targetValue = if (isToastVisible) 0.dp else 6.dp,
            animationSpec = tween(280, easing = EaseSpring),
            label = "toastBlur"
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 152.dp)
                .offset(y = toastOffsetY)
                .alpha(toastAlpha)
                .blur(toastBlur)
                .clip(CircleShape)
                .background(SurfaceDark2)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = toastMessage,
                color = InkLight,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.2.sp
            )
        }
    }
}

@Composable
private fun BlurStaggerItem(
    isOpen: Boolean,
    delayMillis: Int,
    content: @Composable () -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isOpen) 380 else 180,
            delayMillis = if (isOpen) delayMillis else 0,
            easing = EaseSpring
        ),
        label = "itemAlpha"
    )
    val offsetY by animateDpAsState(
        targetValue = if (isOpen) 0.dp else (-6).dp,
        animationSpec = tween(
            durationMillis = if (isOpen) 380 else 180,
            delayMillis = if (isOpen) delayMillis else 0,
            easing = EaseSpring
        ),
        label = "itemOffsetY"
    )
    val blurRadius by animateDpAsState(
        targetValue = if (isOpen) 0.dp else 8.dp,
        animationSpec = tween(
            durationMillis = if (isOpen) 380 else 180,
            delayMillis = if (isOpen) delayMillis else 0,
            easing = EaseSpring
        ),
        label = "itemBlur"
    )

    Box(
        modifier = Modifier
            .offset(y = offsetY)
            .alpha(alpha)
            .blur(blurRadius)
    ) {
        content()
    }
}

@Composable
private fun ProfileMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (isSelected) 90f else 0f,
        animationSpec = tween(200, easing = EaseSpring),
        label = "chevronRotation"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) SurfaceDark2 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) Color.White else InkMuted,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                color = if (isSelected) Color.White else InkLight.copy(alpha = 0.88f),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.1).sp
            )
        }

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (isSelected) 0.85f else 0.28f),
            modifier = Modifier
                .size(16.dp)
                .rotate(chevronRotation)
        )
    }
}

private fun buildNotchedCardPath(width: Float, height: Float, density: Float, circleHalf: Float, gap: Float): Path {
    val w = maxOf(180f * density, width)
    val h = maxOf(140f * density, height)

    val r = 34f * density
    val cx = w - circleHalf
    val cy = circleHalf
    val R = circleHalf + gap
    val lip = 16f * density

    val dyTop = cy - lip
    val dxTop = sqrt((R + lip).pow(2) - dyTop.pow(2))
    val xLipTop = cx - dxTop

    val t1 = R / (R + lip)
    val p1x = cx + t1 * (xLipTop - cx)
    val p1y = cy + t1 * (lip - cy)

    val dxRight = (w - lip) - cx
    val dyRight = sqrt((R + lip).pow(2) - dxRight.pow(2))
    val yLipRight = cy + dyRight

    val p2x = cx + t1 * ((w - lip) - cx)
    val p2y = cy + t1 * (yLipRight - cy)

    fun angleDeg(centerX: Float, centerY: Float, px: Float, py: Float): Float {
        return (atan2(py - centerY, px - centerX) * 180.0 / PI).toFloat()
    }

    fun sweepDeg(from: Float, to: Float, clockwise: Boolean): Float {
        var diff = to - from
        if (clockwise) {
            while (diff < 0f) diff += 360f
        } else {
            while (diff > 0f) diff -= 360f
        }
        return diff
    }

    val lip1Cx = xLipTop
    val lip1Cy = lip
    val lip1Start = angleDeg(lip1Cx, lip1Cy, xLipTop, 0f)
    val lip1End = angleDeg(lip1Cx, lip1Cy, p1x, p1y)

    val notchStart = angleDeg(cx, cy, p1x, p1y)
    val notchEnd = angleDeg(cx, cy, p2x, p2y)

    val lip2Cx = w - lip
    val lip2Cy = yLipRight
    val lip2Start = angleDeg(lip2Cx, lip2Cy, p2x, p2y)
    val lip2End = angleDeg(lip2Cx, lip2Cy, w, yLipRight)

    return Path().apply {
        moveTo(r, 0f)
        lineTo(xLipTop, 0f)

        arcTo(
            rect = Rect(lip1Cx - lip, lip1Cy - lip, lip1Cx + lip, lip1Cy + lip),
            startAngleDegrees = lip1Start,
            sweepAngleDegrees = sweepDeg(lip1Start, lip1End, clockwise = true),
            forceMoveTo = false
        )

        arcTo(
            rect = Rect(cx - R, cy - R, cx + R, cy + R),
            startAngleDegrees = notchStart,
            sweepAngleDegrees = sweepDeg(notchStart, notchEnd, clockwise = false),
            forceMoveTo = false
        )

        arcTo(
            rect = Rect(lip2Cx - lip, lip2Cy - lip, lip2Cx + lip, lip2Cy + lip),
            startAngleDegrees = lip2Start,
            sweepAngleDegrees = sweepDeg(lip2Start, lip2End, clockwise = true),
            forceMoveTo = false
        )

        lineTo(w, h - r)
        arcTo(Rect(w - 2 * r, h - 2 * r, w, h), 0f, 90f, false)
        lineTo(r, h)
        arcTo(Rect(0f, h - 2 * r, 2 * r, h), 90f, 90f, false)
        lineTo(0f, r)
        arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
        close()
    }
}
