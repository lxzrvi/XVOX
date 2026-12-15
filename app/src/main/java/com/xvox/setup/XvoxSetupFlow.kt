package com.xvox.setup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random





private const val TOTAL_STEPS = 8
private const val PARALLAX_STEP_PX = 420f
private const val STEP_TRANSITION_MS = 600

private val EaseIos = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val EaseLetter = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

private object XvoxColors {
    val BgPitch = Color(0xFF000000)
    val SurfaceDrawer = Color(0xFF09090B)
    val Surface2 = Color(0xFF111115)
    val Surface3 = Color(0xFF18181D)

    val InkPrimary = Color(0xFFFFFFFF)
    val InkSecondary72 = Color.White.copy(alpha = 0.72f)
    val InkSecondary58 = Color.White.copy(alpha = 0.58f)
    val InkMuted52 = Color.White.copy(alpha = 0.52f)
    val InkMuted48 = Color.White.copy(alpha = 0.48f)
    val InkMuted44 = Color.White.copy(alpha = 0.44f)
    val InkMuted34 = Color.White.copy(alpha = 0.34f)

    val BorderSubtle = Color.White.copy(alpha = 0.14f)
    val BorderAvatar = Color.White.copy(alpha = 0.22f)
    val BorderPill = Color.White.copy(alpha = 0.22f)
    val BorderPillHover = Color.White.copy(alpha = 0.48f)
    val BorderFocus = Color.White.copy(alpha = 0.78f)
}

enum class DurationMode {
    PRESET,
    CUSTOM
}

enum class NavDirection {
    FORWARD,
    BACKWARD
}

data class LibraryFolderItem(
    val id: String,
    val label: String
)

private val LIBRARY_FOLDERS = listOf(
    LibraryFolderItem("whatsappAudio", "WhatsApp Audio"),
    LibraryFolderItem("voiceNotes", "Voice Notes"),
    LibraryFolderItem("callRecordings", "Call Recordings"),
    LibraryFolderItem("downloads", "Downloads")
)

private val DURATION_PRESET_OPTIONS = listOf(15, 30, 60, 120)
private val CUSTOM_QUICK_PRESETS = listOf(45, 90, 180)

data class PermissionsState(
    val audioFiles: Boolean = false,
    val notifications: Boolean = false,
    val backgroundPlayback: Boolean = false
)

data class XvoxSetupState(
    val step: Int = 0,
    val name: String = "",
    val photoUri: Uri? = null,
    val permissions: PermissionsState = PermissionsState(),
    val hiddenFolders: Map<String, Boolean> = mapOf(
        "whatsappAudio" to true,
        "voiceNotes" to true,
        "callRecordings" to true,
        "downloads" to false
    ),
    val minDurationSec: Int = 30,
    val durationMode: DurationMode = DurationMode.PRESET,
    val customDurationSec: Int = 45
)

private data class StepMeta(
    val showSkip: Boolean,
    val allowSkip: Boolean,
    val permKey: String?,
    val nextLabel: String
)

private val STEP_META: Map<Int, StepMeta> = mapOf(
    0 to StepMeta(showSkip = false, allowSkip = false, permKey = null, nextLabel = "Next"),
    1 to StepMeta(showSkip = true, allowSkip = false, permKey = "audioFiles", nextLabel = "Next"),
    2 to StepMeta(showSkip = true, allowSkip = false, permKey = "notifications", nextLabel = "Next"),
    3 to StepMeta(showSkip = true, allowSkip = true, permKey = "backgroundPlayback", nextLabel = "Next"),
    4 to StepMeta(showSkip = true, allowSkip = true, permKey = null, nextLabel = "Next"),
    5 to StepMeta(showSkip = true, allowSkip = true, permKey = null, nextLabel = "Next"),
    6 to StepMeta(showSkip = false, allowSkip = false, permKey = null, nextLabel = "Start Listening"),
    7 to StepMeta(showSkip = false, allowSkip = false, permKey = null, nextLabel = "Next")
)

private fun formatStepCounter(stepIndex: Int): String {
    val human = (stepIndex + 1).coerceAtMost(TOTAL_STEPS)
    return "0$human / 0$TOTAL_STEPS"
}





@Composable
fun XvoxSetupFlow(
    modifier: Modifier = Modifier,
    githubUrl: String = "https://github.com",
    onFinished: (XvoxSetupState) -> Unit = {}
) {
    var state by remember { mutableStateOf(XvoxSetupState()) }
    var navDirection by remember { mutableStateOf(NavDirection.FORWARD) }
    var grantedFlashStep by remember { mutableIntStateOf(-1) }
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current

    fun goToStep(targetIndex: Int, direction: NavDirection = NavDirection.FORWARD) {
        val clamped = targetIndex.coerceIn(0, TOTAL_STEPS - 1)
        navDirection = direction
        state = state.copy(step = clamped)
    }

    fun triggerNextStep() {
        if (state.step >= TOTAL_STEPS - 1) return
        val currentStep = state.step
        val meta = STEP_META[currentStep] ?: return

        if (meta.permKey != null) {
            state = state.copy(
                permissions = when (meta.permKey) {
                    "audioFiles" -> state.permissions.copy(audioFiles = true)
                    "notifications" -> state.permissions.copy(notifications = true)
                    "backgroundPlayback" -> state.permissions.copy(backgroundPlayback = true)
                    else -> state.permissions
                }
            )
            grantedFlashStep = currentStep
            coroutineScope.launch {
                delay(110L)
                grantedFlashStep = -1
                goToStep(currentStep + 1, NavDirection.FORWARD)
            }
        } else {
            goToStep(currentStep + 1, NavDirection.FORWARD)
        }
    }

    fun triggerSkipStep() {
        val meta = STEP_META[state.step] ?: return
        if (!meta.showSkip || !meta.allowSkip || state.step >= TOTAL_STEPS - 1) return

        val updatedPerms = when (meta.permKey) {
            "audioFiles" -> state.permissions.copy(audioFiles = true)
            "notifications" -> state.permissions.copy(notifications = true)
            "backgroundPlayback" -> state.permissions.copy(backgroundPlayback = true)
            else -> state.permissions
        }
        state = state.copy(permissions = updatedPerms)
        goToStep(state.step + 1, NavDirection.FORWARD)
    }

    fun resetToStepZero() {
        grantedFlashStep = -1
        state = XvoxSetupState()
        goToStep(0, NavDirection.BACKWARD)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            state = state.copy(photoUri = uri)
        }
    }

    LaunchedEffect(state.step) {
        if (state.step == TOTAL_STEPS - 1) {
            delay(18000)
            delay(Random.nextLong(0L, 4000L))
            onFinished(state)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(XvoxColors.BgPitch)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
    ) {
        AmbientParallaxCanvas(stepIndex = state.step)

        AnimatedContent(
            targetState = state.step,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 28.dp, bottom = 96.dp),
            transitionSpec = {
                val forward = navDirection == NavDirection.FORWARD
                val enterOffset: (Int) -> Int = { fullHeight ->
                    if (forward) (fullHeight * 0.05f).roundToInt().coerceAtLeast(42)
                    else -(fullHeight * 0.05f).roundToInt().coerceAtLeast(42)
                }
                val exitOffset: (Int) -> Int = { fullHeight ->
                    if (forward) -(fullHeight * 0.05f).roundToInt().coerceAtLeast(42)
                    else (fullHeight * 0.05f).roundToInt().coerceAtLeast(42)
                }

                (slideInVertically(
                    animationSpec = tween(durationMillis = STEP_TRANSITION_MS, easing = EaseIos),
                    initialOffsetY = enterOffset
                ) + fadeIn(
                    animationSpec = tween(durationMillis = STEP_TRANSITION_MS, easing = EaseIos)
                )).togetherWith(
                    slideOutVertically(
                        animationSpec = tween(durationMillis = STEP_TRANSITION_MS, easing = EaseIos),
                        targetOffsetY = exitOffset
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = STEP_TRANSITION_MS, easing = EaseIos)
                    )
                )
            },
            label = "xvox_step_transition"
        ) { activeStep ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                when (activeStep) {
                    0 -> EditorialPermissionStep(
                        icon = {
                            Image(
                                painter = painterResource(R.drawable.ic_xvox_welcome),
                                contentDescription = null,
                                modifier = Modifier.size(42.dp)
                            )
                        },
                        title = "Welcome to xvox",
                        description = "Minimal offline music. Built for calm, focused, distraction-free listening.",
                        isGranted = false,
                        maxWidthDp = 420
                    )

                    1 -> EditorialPermissionStep(
                        icon = { XvoxIcons.FolderMusic(Modifier.size(42.dp)) },
                        title = "Music Library Access",
                        description = "Allow access to your local music folders so xvox can scan and organize your tracks automatically.",
                        isGranted = state.permissions.audioFiles || grantedFlashStep == 1,
                        maxWidthDp = 420
                    )

                    2 -> EditorialPermissionStep(
                        icon = { XvoxIcons.NotificationBell(Modifier.size(42.dp)) },
                        title = "Playback Notifications",
                        description = "Allow notifications so active track controls and playback updates stay visible when you step away.",
                        isGranted = state.permissions.notifications || grantedFlashStep == 2,
                        maxWidthDp = 420
                    )

                    3 -> EditorialPermissionStep(
                        icon = { XvoxIcons.BackgroundPlay(Modifier.size(42.dp)) },
                        title = "Background Playback",
                        description = "Keep your music playing smoothly when xvox runs in the background or while you switch apps.",
                        isGranted = state.permissions.backgroundPlayback || grantedFlashStep == 3,
                        maxWidthDp = 420
                    )

                    4 -> FilterLibraryStep(
                        state = state,
                        onToggleFolder = { folderId ->
                            val current = state.hiddenFolders[folderId] ?: false
                            state = state.copy(
                                hiddenFolders = state.hiddenFolders + (folderId to !current)
                            )
                        },
                        onSelectPresetDuration = { seconds ->
                            state = state.copy(
                                durationMode = DurationMode.PRESET,
                                minDurationSec = seconds
                            )
                        },
                        onSelectCustomMode = {
                            state = state.copy(
                                durationMode = DurationMode.CUSTOM,
                                minDurationSec = state.customDurationSec
                            )
                        },
                        onUpdateCustomDuration = { newSec ->
                            val clamped = newSec.coerceIn(1, 3600)
                            state = state.copy(
                                durationMode = DurationMode.CUSTOM,
                                customDurationSec = clamped,
                                minDurationSec = clamped
                            )
                        }
                    )

                    5 -> ProfileSetupStep(
                        name = state.name,
                        photoUri = state.photoUri,
                        onNameChange = { updated -> state = state.copy(name = updated) },
                        onPickPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onSubmitName = { goToStep(6, NavDirection.FORWARD) }
                    )

                    6 -> CreatorNoteStep(
                        onStarGitHub = {
                            runCatching { uriHandler.openUri(githubUrl) }
                        }
                    )

                    7 -> LoadingLogoStep(
                        onResetToStart = { resetToStepZero() }
                    )
                }
            }
        }

        if (state.step != 7) {
            val meta = STEP_META[state.step] ?: StepMeta(false, false, null, "Next")
            BottomNavigationDock(
                stepIndex = state.step,
                meta = meta,
                onBack = {
                    if (state.step > 0 && state.step < TOTAL_STEPS - 1) {
                        goToStep(state.step - 1, NavDirection.BACKWARD)
                    }
                },
                onSkip = { triggerSkipStep() },
                onNext = { triggerNextStep() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }
    }
}





private data class AmbientPoolSpec(
    val shape: Int,
    val widthDp: Float,
    val heightDp: Float,
    val xFraction: Float,
    val yPx: Float,
    val primaryAlpha: Float,
    val secondaryAlpha: Float,
    val dxPx: Float,
    val dyPx: Float,
    val rotStartDeg: Float,
    val rotEndDeg: Float,
    val driftDurationMs: Int,
    val blendMode: BlendMode,
    val blurDp: Float
)

private val BACK_POOLS = listOf(
    AmbientPoolSpec(0, 560f, 560f, -0.22f, -120f, 0.17f, 0.05f, 16f, -14f, 0f, 6f, 18000, BlendMode.Screen, 62f),
    AmbientPoolSpec(1, 460f, 460f, 0.55f, 260f, 0.14f, 0.04f, -18f, 14f, -5f, 7f, 20000, BlendMode.Overlay, 54f),
    AmbientPoolSpec(0, 640f, 480f, 0.02f, 640f, 0.13f, 0.04f, 15f, 16f, 0f, -8f, 19000, BlendMode.Lighten, 70f),
    AmbientPoolSpec(1, 420f, 420f, 0.75f, 1020f, 0.15f, 0.045f, -16f, -14f, 6f, -5f, 21000, BlendMode.Softlight, 50f),
    AmbientPoolSpec(0, 520f, 520f, -0.12f, 1400f, 0.16f, 0.05f, 16f, -12f, 0f, 7f, 17500, BlendMode.Screen, 64f),
    AmbientPoolSpec(1, 600f, 440f, 0.32f, 1780f, 0.13f, 0.04f, -14f, 15f, -6f, 4f, 22000, BlendMode.Overlay, 58f),
    AmbientPoolSpec(0, 580f, 580f, 0.62f, 2160f, 0.15f, 0.045f, 13f, -14f, 5f, -4f, 18500, BlendMode.Lighten, 72f),
    AmbientPoolSpec(1, 440f, 440f, -0.28f, 2540f, 0.14f, 0.04f, -15f, 13f, 0f, 8f, 20500, BlendMode.Softlight, 52f)
)

private val FRONT_POOLS = listOf(
    AmbientPoolSpec(0, 380f, 380f, 0.68f, 250f, 0.18f, 0.05f, -14f, 12f, 8f, 15f, 14000, BlendMode.Screen, 42f),
    AmbientPoolSpec(1, 320f, 320f, -0.18f, 620f, 0.16f, 0.045f, 14f, -12f, 0f, -9f, 15000, BlendMode.Overlay, 38f),
    AmbientPoolSpec(0, 360f, 360f, 0.22f, 1020f, 0.17f, 0.05f, -15f, -12f, -7f, 5f, 14000, BlendMode.Lighten, 46f),
    AmbientPoolSpec(1, 360f, 280f, 0.80f, 1330f, 0.16f, 0.045f, 15f, 13f, 0f, 8f, 16000, BlendMode.Softlight, 40f),
    AmbientPoolSpec(0, 330f, 330f, 0.42f, 1560f, 0.16f, 0.045f, 13f, -14f, 5f, -4f, 15500, BlendMode.Overlay, 38f),
    AmbientPoolSpec(1, 400f, 400f, -0.10f, 1820f, 0.17f, 0.05f, -14f, -12f, 6f, -6f, 14500, BlendMode.Screen, 42f),
    AmbientPoolSpec(0, 340f, 340f, 0.85f, 1980f, 0.16f, 0.045f, 14f, -13f, 4f, -5f, 14800, BlendMode.Softlight, 38f),
    AmbientPoolSpec(1, 360f, 360f, 0.15f, 2130f, 0.17f, 0.05f, -13f, 13f, -4f, 5f, 14200, BlendMode.Screen, 40f),
    AmbientPoolSpec(0, 300f, 300f, 0.55f, 2320f, 0.16f, 0.045f, 13f, -12f, 0f, -8f, 15000, BlendMode.Lighten, 36f),
    AmbientPoolSpec(1, 360f, 360f, 0.30f, 2500f, 0.17f, 0.05f, -14f, 12f, 5f, -4f, 14500, BlendMode.Screen, 42f),
    AmbientPoolSpec(0, 320f, 320f, 0.75f, 2820f, 0.16f, 0.045f, 14f, -12f, -5f, 6f, 15500, BlendMode.Overlay, 38f),
    AmbientPoolSpec(1, 340f, 340f, 0.10f, 3080f, 0.16f, 0.045f, -13f, 13f, 4f, -5f, 14800, BlendMode.Softlight, 38f)
)

@Composable
private fun AmbientParallaxCanvas(stepIndex: Int) {
    val backTargetY = -(stepIndex * PARALLAX_STEP_PX * 0.36f).roundToInt()
    val frontTargetY = -(stepIndex * PARALLAX_STEP_PX * 0.72f).roundToInt()

    val backOffsetY by animateIntOffsetAsState(
        targetValue = IntOffset(0, backTargetY),
        animationSpec = tween(durationMillis = 680, easing = EaseIos),
        label = "parallax_back"
    )
    val frontOffsetY by animateIntOffsetAsState(
        targetValue = IntOffset(0, frontTargetY),
        animationSpec = tween(durationMillis = 680, easing = EaseIos),
        label = "parallax_front"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.06f),
                        Color(0xFFA1A1AA).copy(alpha = 0.025f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.18f),
                    radius = maxOf(size.width, size.height) * 0.72f
                ),
                blendMode = BlendMode.Softlight
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFF4F4F5).copy(alpha = 0.05f),
                        Color(0xFF71717A).copy(alpha = 0.02f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.84f, size.height * 0.54f),
                    radius = maxOf(size.width, size.height) * 0.68f
                ),
                blendMode = BlendMode.Softlight
            )
        }

        ParallaxPoolLayer(
            pools = BACK_POOLS,
            offset = backOffsetY,
            layerPrefix = "back"
        )
        ParallaxPoolLayer(
            pools = FRONT_POOLS,
            offset = frontOffsetY,
            layerPrefix = "front"
        )
    }
}

@Composable
private fun ParallaxPoolLayer(
    pools: List<AmbientPoolSpec>,
    offset: IntOffset,
    layerPrefix: String
) {
    val infiniteTransition = rememberInfiniteTransition(label = "${layerPrefix}_pools")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { offset }
    ) {
        pools.forEachIndexed { index, pool ->
            val progress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = pool.driftDurationMs, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "${layerPrefix}_pool_$index"
            )

            val dx = (pool.dxPx * progress).roundToInt()
            val dy = (pool.dyPx * progress).roundToInt()
            val rot = pool.rotStartDeg + (pool.rotEndDeg - pool.rotStartDeg) * progress
            val scale = 0.96f + 0.09f * progress

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pool.heightDp.dp + 120.dp)
                    .graphicsLayer {
                        if (pool.blurDp > 0f) {
                            val r = pool.blurDp.dp.toPx()
                            renderEffect = BlurEffect(r, r, TileMode.Decal)
                        }
                    }
                    .offset { IntOffset(dx, pool.yPx.roundToInt() + dy) }
            ) {
                val centerX = size.width * pool.xFraction + (pool.widthDp.dp.toPx() * 0.5f)
                val centerY = pool.heightDp.dp.toPx() * 0.5f + 40f
                val radius = maxOf(pool.widthDp.dp.toPx(), pool.heightDp.dp.toPx()) * 0.52f * scale

                rotate(degrees = rot, pivot = Offset(centerX, centerY)) {
                    when (pool.shape) {
                        1 -> {
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = pool.primaryAlpha),
                                        Color.White.copy(alpha = pool.primaryAlpha * 0.5f),
                                        Color(0xFFA1A1AA).copy(alpha = pool.secondaryAlpha),
                                        Color(0xFFA1A1AA).copy(alpha = pool.secondaryAlpha * 0.3f),
                                        Color.Transparent
                                    ),
                                    start = Offset(centerX - radius, centerY - radius * 0.8f),
                                    end = Offset(centerX + radius, centerY + radius * 0.8f)
                                ),
                                topLeft = Offset(centerX - radius, centerY - radius * 0.72f),
                                size = Size(radius * 2f, radius * 1.44f),
                                cornerRadius = CornerRadius(radius * 0.3f),
                                blendMode = pool.blendMode
                            )
                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = pool.primaryAlpha * 0.9f),
                                        Color.White.copy(alpha = pool.primaryAlpha * 0.45f),
                                        Color(0xFFA1A1AA).copy(alpha = pool.secondaryAlpha),
                                        Color(0xFFA1A1AA).copy(alpha = pool.secondaryAlpha * 0.3f),
                                        Color.Transparent
                                    ),
                                    center = Offset(centerX + radius * 0.25f, centerY + radius * 0.2f),
                                    radius = radius * 1.1f
                                ),
                                topLeft = Offset(centerX - radius * 0.8f, centerY - radius * 0.58f),
                                size = Size(radius * 1.6f, radius * 1.16f),
                                cornerRadius = CornerRadius(radius * 0.24f),
                                blendMode = pool.blendMode
                            )
                        }

                        else -> {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = pool.primaryAlpha),
                                        Color.White.copy(alpha = pool.primaryAlpha * 0.5f),
                                        Color(0xFFA1A1AA).copy(alpha = pool.secondaryAlpha),
                                        Color(0xFFA1A1AA).copy(alpha = pool.secondaryAlpha * 0.3f),
                                        Color.Transparent
                                    ),
                                    center = Offset(centerX * 0.96f, centerY * 0.96f),
                                    radius = radius
                                ),
                                radius = radius,
                                center = Offset(centerX, centerY),
                                blendMode = pool.blendMode
                            )
                            drawCircle(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = pool.primaryAlpha * 0.85f),
                                        Color.White.copy(alpha = pool.primaryAlpha * 0.42f),
                                        Color(0xFFA1A1AA).copy(alpha = pool.secondaryAlpha),
                                        Color(0xFFA1A1AA).copy(alpha = pool.secondaryAlpha * 0.3f),
                                        Color.Transparent
                                    ),
                                    start = Offset(centerX - radius * 0.7f, centerY - radius * 0.7f),
                                    end = Offset(centerX + radius * 0.7f, centerY + radius * 0.7f)
                                ),
                                radius = radius * 0.78f,
                                center = Offset(centerX + radius * 0.18f, centerY + radius * 0.16f),
                                blendMode = pool.blendMode
                            )
                        }
                    }
                }
            }
        }
    }
}





@Composable
private fun EditorialPermissionStep(
    icon: @Composable () -> Unit,
    title: String,
    description: String,
    isGranted: Boolean,
    maxWidthDp: Int
) {
    val iconScale by animateFloatAsState(
        targetValue = if (isGranted) 1.05f else 1f,
        animationSpec = tween(durationMillis = 240, easing = EaseIos),
        label = "perm_icon_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = maxWidthDp.dp)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .scale(iconScale),
            contentAlignment = Alignment.CenterStart
        ) {
            icon()
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = title,
            color = XvoxColors.InkPrimary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.032 * 32).sp,
            lineHeight = (1.14 * 32).sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = description,
            color = XvoxColors.InkSecondary72,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.012 * 16).sp,
            lineHeight = (1.56 * 16).sp,
            modifier = Modifier.widthIn(max = 356.dp)
        )
    }
}





@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterLibraryStep(
    state: XvoxSetupState,
    onToggleFolder: (String) -> Unit,
    onSelectPresetDuration: (Int) -> Unit,
    onSelectCustomMode: () -> Unit,
    onUpdateCustomDuration: (Int) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val isCustomMode = state.durationMode == DurationMode.CUSTOM

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 432.dp)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.Start
    ) {
        XvoxIcons.FilterClean(modifier = Modifier.size(42.dp))

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "Filter & Clean Library",
            color = XvoxColors.InkPrimary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.032 * 32).sp,
            lineHeight = (1.14 * 32).sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Hide noisy folders and skip short clips or unwanted audio before your library loads.",
            color = XvoxColors.InkSecondary72,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.012 * 16).sp,
            lineHeight = (1.56 * 16).sp,
            modifier = Modifier.widthIn(max = 356.dp)
        )

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "HIDE FOLDERS",
            color = XvoxColors.InkMuted44,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (0.08 * 11.5).sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        HorizontalDivider(thickness = 1.dp, color = XvoxColors.BorderSubtle)

        LIBRARY_FOLDERS.forEach { folder ->
            val isHidden = state.hiddenFolders[folder.id] ?: false
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onToggleFolder(folder.id) }
                    .padding(vertical = 11.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = folder.label,
                    color = if (isHidden) XvoxColors.InkMuted44 else XvoxColors.InkPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.01 * 14.5).sp,
                    textDecoration = if (isHidden) TextDecoration.LineThrough else TextDecoration.None
                )

                Text(
                    text = if (isHidden) "Hidden" else "Included",
                    color = if (isHidden) XvoxColors.InkPrimary else XvoxColors.InkMuted44,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (0.02 * 12).sp
                )
            }
            HorizontalDivider(thickness = 1.dp, color = XvoxColors.BorderSubtle)
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "MINIMUM SONG DURATION",
            color = XvoxColors.InkMuted44,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (0.08 * 11.5).sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DURATION_PRESET_OPTIONS.forEach { sec ->
                val selected = !isCustomMode && state.minDurationSec == sec
                DurationPillChip(
                    label = "${sec}s+",
                    selected = selected,
                    onClick = { onSelectPresetDuration(sec) }
                )
            }

            DurationPillChip(
                label = "Custom",
                selected = isCustomMode,
                onClick = { onSelectCustomMode() }
            )
        }

        if (isCustomMode) {
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = XvoxColors.SurfaceDrawer,
                border = BorderStroke(1.dp, XvoxColors.BorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StepperButton(
                                symbol = "−",
                                contentDescription = "Decrease 5 seconds",
                                onClick = { onUpdateCustomDuration(state.customDurationSec - 5) }
                            )
                            StepperButton(
                                symbol = "+",
                                contentDescription = "Increase 5 seconds",
                                onClick = { onUpdateCustomDuration(state.customDurationSec + 5) }
                            )
                        }

                        var rawText by remember(state.customDurationSec) {
                            mutableStateOf(state.customDurationSec.toString())
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(XvoxColors.Surface2)
                                .border(1.dp, XvoxColors.BorderPill, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = rawText,
                                onValueChange = { incoming ->
                                    val digitsOnly = incoming.filter { it.isDigit() }
                                    rawText = digitsOnly
                                    digitsOnly.toIntOrNull()?.let { parsed ->
                                        onUpdateCustomDuration(parsed)
                                    }
                                },
                                singleLine = true,
                                textStyle = LocalTextStyle.current.copy(
                                    color = XvoxColors.InkPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.End,
                                    fontFeatureSettings = "tnum"
                                ),
                                cursorBrush = SolidColor(XvoxColors.InkPrimary),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.clearFocus() }
                                ),
                                modifier = Modifier.width(52.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "sec",
                                color = XvoxColors.InkMuted52,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CUSTOM_QUICK_PRESETS.forEach { presetSec ->
                            val isActive = state.customDurationSec == presetSec
                            Box(
                                modifier = Modifier
                                    .height(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isActive) XvoxColors.InkPrimary else XvoxColors.Surface2
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isActive) XvoxColors.InkPrimary else XvoxColors.BorderSubtle,
                                        shape = CircleShape
                                    )
                                    .clickable { onUpdateCustomDuration(presetSec) }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${presetSec}s",
                                    color = if (isActive) XvoxColors.BgPitch else XvoxColors.InkSecondary72,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Excluding tracks shorter than ${state.minDurationSec}s",
            color = XvoxColors.InkMuted48,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun DurationPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(if (selected) XvoxColors.InkPrimary else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) XvoxColors.InkPrimary else XvoxColors.BorderPill,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) XvoxColors.BgPitch else XvoxColors.InkSecondary72,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = (-0.01 * 12.5).sp
        )
    }
}

@Composable
private fun StepperButton(
    symbol: String,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(XvoxColors.Surface2)
            .border(1.dp, XvoxColors.BorderPill, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = XvoxColors.InkPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 15.sp
        )
    }
}





@Composable
private fun ProfileSetupStep(
    name: String,
    photoUri: Uri?,
    onNameChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onSubmitName: () -> Unit
) {
    var previousName by remember { mutableStateOf(name) }
    var lastZoomedIndex by remember { mutableIntStateOf(-1) }
    var zoomTriggerNonce by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 380.dp)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Your profile",
            color = XvoxColors.InkPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.028 * 26).sp,
            lineHeight = (1.2 * 26).sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier.size(96.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(XvoxColors.Surface2)
                    .border(1.dp, XvoxColors.BorderAvatar, CircleShape)
                    .clickable(onClick = onPickPhoto),
                contentAlignment = Alignment.Center
            ) {
                val trimmed = name.trim()
                when {
                    photoUri != null -> {
                        AsyncImage(
                            model = photoUri,
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    trimmed.isNotEmpty() -> {
                        Text(
                            text = trimmed.first().uppercaseChar().toString(),
                            color = XvoxColors.InkPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.02 * 30).sp
                        )
                    }
                    else -> {
                        XvoxIcons.UserGlyph(modifier = Modifier.size(30.dp))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(XvoxColors.InkPrimary)
                    .clickable(onClick = onPickPhoto),
                contentAlignment = Alignment.Center
            ) {
                XvoxIcons.PlusSign(
                    tint = XvoxColors.BgPitch,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 260.dp)
                .height(48.dp),
            contentAlignment = Alignment.Center
        ) {
            if (name.isEmpty()) {
                Text(
                    text = "Your name",
                    color = XvoxColors.InkMuted34,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.01 * 18).sp,
                    textAlign = TextAlign.Center
                )
            } else {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    name.forEachIndexed { idx, ch ->
                        val shouldAnimate = idx == lastZoomedIndex
                        ZoomSettlingChar(
                            char = ch,
                            animate = shouldAnimate,
                            nonce = if (shouldAnimate) zoomTriggerNonce else 0
                        )
                    }
                }
            }

            BasicTextField(
                value = name,
                onValueChange = { incoming ->
                    val limited = incoming.take(24)
                    if (limited.length > previousName.length) {
                        lastZoomedIndex = (limited.length - 1).coerceAtLeast(0)
                        zoomTriggerNonce += 1
                    } else {
                        lastZoomedIndex = -1
                    }
                    previousName = limited
                    onNameChange(limited)
                },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    color = Color.Transparent,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.02 * 18).sp,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(XvoxColors.InkPrimary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onSubmitName() }
                ),
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                thickness = 1.dp,
                color = if (name.isNotEmpty()) XvoxColors.BorderFocus else XvoxColors.BorderSubtle
            )
        }
    }
}

@Composable
private fun ZoomSettlingChar(
    char: Char,
    animate: Boolean,
    nonce: Int
) {
    val scaleAnim = remember { Animatable(1f) }
    val alphaAnim = remember { Animatable(1f) }

    LaunchedEffect(nonce) {
        if (animate && nonce > 0) {
            scaleAnim.snapTo(1.52f)
            alphaAnim.snapTo(0.55f)
            launch {
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = 440
                        1.52f at 0 using EaseLetter
                        0.97f at 242 using EaseLetter
                        1.0f at 440 using EaseLetter
                    }
                )
            }
            launch {
                alphaAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = 440
                        0.55f at 0 using EaseLetter
                        1.0f at 242 using EaseLetter
                        1.0f at 440 using EaseLetter
                    }
                )
            }
        }
    }

    Text(
        text = if (char == ' ') "\u00A0" else char.toString(),
        color = XvoxColors.InkPrimary,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.02 * 18).sp,
        modifier = Modifier.graphicsLayer {
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
            alpha = alphaAnim.value
        }
    )
}





@Composable
private fun CreatorNoteStep(
    onStarGitHub: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 452.dp)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "A note from lxzrvi",
            color = XvoxColors.InkPrimary,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.03 * 30).sp,
            lineHeight = (1.15 * 30).sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        val noteText = buildAnnotatedString {
            withStyle(SpanStyle(color = XvoxColors.InkSecondary58, fontWeight = FontWeight.Normal)) {
                append("I built ")
            }
            withStyle(SpanStyle(color = XvoxColors.InkPrimary, fontWeight = FontWeight.SemiBold)) {
                append("xvox")
            }
            withStyle(SpanStyle(color = XvoxColors.InkSecondary58, fontWeight = FontWeight.Normal)) {
                append(" as ")
            }
            withStyle(SpanStyle(color = XvoxColors.InkPrimary, fontWeight = FontWeight.SemiBold)) {
                append("lxzrvi")
            }
            withStyle(SpanStyle(color = XvoxColors.InkSecondary58, fontWeight = FontWeight.Normal)) {
                append(
                    " so you can listen to music effortlessly without distractions. Along the way I faced plenty of hurdles and rough patches during app making, pushing through each one so your experience feels clean, steady, and natural."
                )
            }
        }

        Text(
            text = noteText,
            fontSize = 15.5.sp,
            letterSpacing = (-0.01 * 15.5).sp,
            lineHeight = (1.66 * 15.5).sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(CircleShape)
                .background(XvoxColors.Surface2)
                .border(1.dp, XvoxColors.BorderSubtle, CircleShape)
                .clickable(onClick = onStarGitHub)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            XvoxIcons.StarOutline(modifier = Modifier.size(15.dp))
            Text(
                text = "Star on GitHub",
                color = XvoxColors.InkPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.01 * 13.5).sp
            )
        }
    }
}

@Composable
private fun LoadingLogoStep(
    onResetToStart: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onResetToStart() })
            },
        contentAlignment = Alignment.Center
    ) {
        LogoLoader(size = 160.dp, color = XvoxColors.InkPrimary)
    }
}

@Composable
private fun BottomNavigationDock(
    stepIndex: Int,
    meta: StepMeta,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, top = 20.dp, bottom = 32.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (stepIndex > 0) {
                Text(
                    text = "Back",
                    color = XvoxColors.InkSecondary58,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.01 * 14.5).sp,
                    modifier = Modifier
                        .clickable(onClick = onBack)
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                )
            }
        }

        Text(
            text = formatStepCounter(stepIndex),
            color = XvoxColors.InkMuted34,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (0.08 * 12.5).sp,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
        )

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (meta.showSkip) {
                val skipEnabled = meta.allowSkip
                Text(
                    text = "Skip",
                    color = if (skipEnabled) XvoxColors.InkPrimary else XvoxColors.InkMuted48,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.01 * 14.5).sp,
                    modifier = Modifier
                        .alpha(if (skipEnabled) 1f else 0.56f)
                        .clickable(enabled = skipEnabled, onClick = onSkip)
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
            }

            Text(
                text = meta.nextLabel,
                color = XvoxColors.InkPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.01 * 14.5).sp,
                modifier = Modifier
                    .clickable(onClick = onNext)
                    .padding(vertical = 8.dp, horizontal = 4.dp)
            )
        }
    }
}





private object XvoxIcons {

    @Composable
    fun FolderMusic(modifier: Modifier = Modifier, tint: Color = XvoxColors.InkPrimary) {
        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * (1.65f / 24f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun x(v: Float) = w * (v / 24f)
            fun y(v: Float) = h * (v / 24f)

            val folder = Path().apply {
                moveTo(x(3f), y(7f))
                quadraticTo(x(3f), y(5f), x(5f), y(5f))
                lineTo(x(9.2f), y(5f))
                lineTo(x(11.2f), y(7f))
                lineTo(x(19f), y(7f))
                quadraticTo(x(21f), y(7f), x(21f), y(9f))
                lineTo(x(21f), y(17f))
                quadraticTo(x(21f), y(19f), x(19f), y(19f))
                lineTo(x(5f), y(19f))
                quadraticTo(x(3f), y(19f), x(3f), y(17f))
                close()
            }
            drawPath(folder, color = tint, style = stroke)

            drawLine(tint, Offset(x(13f), y(15.5f)), Offset(x(13f), y(10.5f)), stroke.width, StrokeCap.Round)
            drawLine(tint, Offset(x(13f), y(10.5f)), Offset(x(16f), y(9.8f)), stroke.width, StrokeCap.Round)
            drawLine(tint, Offset(x(16f), y(9.8f)), Offset(x(16f), y(14f)), stroke.width, StrokeCap.Round)

            drawCircle(
                color = tint,
                radius = w * (1.5f / 24f),
                center = Offset(x(11.5f), y(15.5f)),
                style = stroke
            )
        }
    }

    @Composable
    fun NotificationBell(modifier: Modifier = Modifier, tint: Color = XvoxColors.InkPrimary) {
        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * (1.65f / 24f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun x(v: Float) = w * (v / 24f)
            fun y(v: Float) = h * (v / 24f)

            val bell = Path().apply {
                moveTo(x(18f), y(8f))
                cubicTo(x(18f), y(4.686f), x(15.314f), y(2f), x(12f), y(2f))
                cubicTo(x(8.686f), y(2f), x(6f), y(4.686f), x(6f), y(8f))
                cubicTo(x(6f), y(15f), x(3f), y(17f), x(3f), y(17f))
                lineTo(x(21f), y(17f))
                cubicTo(x(21f), y(17f), x(18f), y(15f), x(18f), y(8f))
            }
            drawPath(bell, color = tint, style = stroke)

            val clapper = Path().apply {
                moveTo(x(13.73f), y(21f))
                cubicTo(x(13.396f), y(21.575f), x(12.782f), y(21.93f), x(12.115f), y(21.93f))
                cubicTo(x(11.448f), y(21.93f), x(10.834f), y(21.575f), x(10.5f), y(21f))
            }
            drawPath(clapper, color = tint, style = stroke)
        }
    }

    @Composable
    fun BackgroundPlay(modifier: Modifier = Modifier, tint: Color = XvoxColors.InkPrimary) {
        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * (1.65f / 24f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun x(v: Float) = w * (v / 24f)
            fun y(v: Float) = h * (v / 24f)

            drawCircle(
                color = tint,
                radius = w * (9f / 24f),
                center = Offset(x(12f), y(12f)),
                style = stroke
            )

            val tri = Path().apply {
                moveTo(x(10.25f), y(8.75f))
                lineTo(x(15.75f), y(12f))
                lineTo(x(10.25f), y(15.25f))
                close()
            }
            drawPath(tri, color = tint, style = stroke)
        }
    }

    @Composable
    fun FilterClean(modifier: Modifier = Modifier, tint: Color = XvoxColors.InkPrimary) {
        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val strokeWidth = w * (1.65f / 24f)
            fun x(v: Float) = w * (v / 24f)
            fun y(v: Float) = h * (v / 24f)

            drawLine(tint, Offset(x(4f), y(6f)), Offset(x(20f), y(6f)), strokeWidth, StrokeCap.Round)
            drawLine(tint, Offset(x(7f), y(12f)), Offset(x(17f), y(12f)), strokeWidth, StrokeCap.Round)
            drawLine(tint, Offset(x(10.5f), y(18f)), Offset(x(13.5f), y(18f)), strokeWidth, StrokeCap.Round)
        }
    }

    @Composable
    fun UserGlyph(modifier: Modifier = Modifier, tint: Color = XvoxColors.InkPrimary) {
        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * (1.6f / 24f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun x(v: Float) = w * (v / 24f)
            fun y(v: Float) = h * (v / 24f)

            drawCircle(
                color = tint,
                radius = w * (3.5f / 24f),
                center = Offset(x(12f), y(8.5f)),
                style = stroke
            )
            val shoulders = Path().apply {
                moveTo(x(5.5f), y(19.5f))
                cubicTo(x(5.5f), y(15.91f), x(8.41f), y(13f), x(12f), y(13f))
                cubicTo(x(15.59f), y(13f), x(18.5f), y(15.91f), x(18.5f), y(19.5f))
            }
            drawPath(shoulders, color = tint, style = stroke)
        }
    }

    @Composable
    fun PlusSign(modifier: Modifier = Modifier, tint: Color = XvoxColors.BgPitch) {
        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val strokeWidth = w * (2.2f / 24f)
            fun x(v: Float) = w * (v / 24f)
            fun y(v: Float) = h * (v / 24f)

            drawLine(tint, Offset(x(12f), y(5f)), Offset(x(12f), y(19f)), strokeWidth, StrokeCap.Round)
            drawLine(tint, Offset(x(5f), y(12f)), Offset(x(19f), y(12f)), strokeWidth, StrokeCap.Round)
        }
    }

    @Composable
    fun StarOutline(modifier: Modifier = Modifier, tint: Color = XvoxColors.InkPrimary) {
        Canvas(modifier = modifier) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val outerR = minOf(size.width, size.height) * 0.45f
            val innerR = outerR * 0.42f
            val stroke = Stroke(width = size.width * (1.7f / 24f), cap = StrokeCap.Round, join = StrokeJoin.Round)

            val star = Path()
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) outerR else innerR
                val angleRad = Math.toRadians((-90.0 + i * 36.0))
                val px = cx + (r * cos(angleRad)).toFloat()
                val py = cy + (r * sin(angleRad)).toFloat()
                if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
            }
            star.close()
            drawPath(star, color = tint, style = stroke)
        }
    }
}
