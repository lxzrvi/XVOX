package com.xvox.music.prototype

import androidx.compose.ui.geometry.Size
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.ui.text.font.Font
import com.xvox.setup.R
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
private val CardFill = Color(0xFF161616)
private val Display = FontFamily(Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold))

private val EaseSpring = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val EaseSnappy = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@Composable
fun XvoxProfileMorphScreen(
    initialName: String = "Alex Rivera",
    initialPhotoUri: Uri? = null,
    hidden: Boolean = false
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
    val cardRadius = LocalCorners.current
    val hideAlpha by animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = tween(180),
        label = "profileHide"
    )
    val bodyFont = LocalBodyFont.current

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
                    -0.2126f, -0.7152f, -0.0722f, 0f, 255f,
                    -0.2126f, -0.7152f, -0.0722f, 0f, 255f,
                    -0.2126f, -0.7152f, -0.0722f, 0f, 255f,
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

    LaunchedEffect(hidden) {
        if (hidden) setCardOpenState(false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .graphicsLayer { alpha = hideAlpha }
            .blur(((1f - hideAlpha) * 22f).dp)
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
                .heightIn(min = baseCardHeight)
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
            Canvas(modifier = Modifier.matchParentSize()) {
                val path = notchedCardPath(
                    size,
                    cardRadius,
                    mapOf(NotchCorner.TopEnd to NotchSpec(Size(circleSize.toPx(), circleSize.toPx())))
                )
                drawPath(path = path, color = CardFill)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 15.dp, bottom = 12.dp),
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
                                fontSize = 27.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = Display,
                                letterSpacing = 0.81.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 28.sp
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
                                    fontFamily = bodyFont
                                ),
                                cursorBrush = SolidColor(InkLight),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { finishEditing(true) }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(nameFocusRequester)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color.White.copy(alpha = 0.07f))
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

                val nav = LocalXvoxNav.current
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    BlurStaggerItem(isOpen = isOpen, delayMillis = 100) {
                        ProfileMenuItem(
                            icon = Icons.Outlined.Dashboard,
                            label = "Check dashboard",
                            isSelected = false,
                            onClick = {
                                if (isEditing) finishEditing(true)
                                nav.onOpenDashboard()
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
                        enter = expandVertically(tween(300, easing = EaseSpring), Alignment.Top) +
                            fadeIn(tween(300, easing = EaseSpring)),
                        exit = shrinkVertically(tween(240, easing = FastOutSlowInEasing), Alignment.Top) +
                            fadeOut(tween(200, easing = FastOutSlowInEasing))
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
                                    .background(Color.White.copy(alpha = 0.07f))
                                    .animateContentSize(tween(160))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (feedbackText.isEmpty()) {
                                    Text(
                                        text = "Write feedback...",
                                        color = InkMuted,
                                        fontSize = 13.sp,
                                        fontFamily = bodyFont
                                    )
                                }
                                BasicTextField(
                                    value = feedbackText,
                                    onValueChange = { feedbackText = it },
                                    textStyle = TextStyle(
                                        color = InkLight,
                                        fontSize = 13.sp,
                                        lineHeight = 17.sp,
                                        fontFamily = bodyFont
                                    ),
                                    cursorBrush = SolidColor(InkLight),
                                    maxLines = 8,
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
            val bgColor = CardFill

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(bgColor)
                    .clickable(enabled = !hidden) {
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
            .background(if (isSelected) Color.White.copy(alpha = 0.07f) else Color.Transparent)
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
                fontFamily = LocalBodyFont.current,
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
