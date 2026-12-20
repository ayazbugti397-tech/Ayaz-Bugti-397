package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.AppLanguage
import com.example.ui.theme.AccentColorOption
import com.example.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "SmartSquareLens"
private val LensCyan = Color(0xFF00E5FF)
private val LensAmber = Color(0xFFFFBE0B)
private val LensGlass = Color(0x99000000)

private data class MotionEdgeMetrics(
    val detected: Boolean,
    val targetScale: Float
)

/**
 * Full-screen Smart Square Lens camera view powered by real CameraX hardware APIs.
 * - Dynamic square target reticle hides on plain backgrounds and scales cleanly on detected objects.
 * - Real hardware flashlight (torch), front/back camera flip, pinch & preset zoom ratios (clamped to real device range).
 * - Session timer with reset, rule-of-thirds grid overlay, Audio readout toggle, and cropped square capture for AI vision.
 */
@Composable
fun SmartSquareLensScreen(
    accentOption: AccentColorOption,
    preferredLanguage: AppLanguage,
    isBusy: Boolean,
    latestResult: String?,
    onAnalyzeCroppedFrame: (Bitmap, Boolean) -> Unit,
    onStopSpeaking: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var useFrontCamera by remember { mutableStateOf(false) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var hasFlash by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var audioOn by remember { mutableStateOf(true) }
    var showGrid by remember { mutableStateOf(true) }
    var autoScanOn by remember { mutableStateOf(true) }

    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(4f) }
    var currentZoom by remember { mutableFloatStateOf(1f) }

    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var subjectDetected by remember { mutableStateOf(false) }
    var targetScale by remember { mutableFloatStateOf(1f) }
    var lastAutoScanMs by remember { mutableLongStateOf(0L) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val latestIsBusy by rememberUpdatedState(isBusy)
    val latestOnAnalyze by rememberUpdatedState(onAnalyzeCroppedFrame)
    val latestAutoScanOn by rememberUpdatedState(autoScanOn)
    val latestAudioOn by rememberUpdatedState(audioOn)

    val torchUnavailableMsg = stringResource(R.string.lens_torch_unavailable)

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val cameraProviderFuture = remember(context) {
        ProcessCameraProvider.getInstance(context)
    }

    // Bind CameraX Preview and read real sensor capabilities (flash + min/max zoom)
    LaunchedEffect(useFrontCamera, lifecycleOwner) {
        val executor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val primary = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                val selector = when {
                    cameraProvider.hasCamera(primary) -> primary
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> null
                }
                if (selector == null) {
                    statusNotice = "No camera found on this device."
                    return@addListener
                }
                cameraProvider.unbindAll()
                val cam = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)
                activeCamera = cam
                hasFlash = cam.cameraInfo.hasFlashUnit()
                torchOn = false
                val zState = cam.cameraInfo.zoomState.value
                minZoom = (zState?.minZoomRatio ?: 1f).coerceAtLeast(0.5f)
                maxZoom = (zState?.maxZoomRatio ?: 1f).coerceAtLeast(minZoom)
                currentZoom = (zState?.zoomRatio ?: 1f).coerceIn(minZoom, maxZoom)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to bind CameraX", e)
                statusNotice = "Unable to start camera preview."
            }
        }, executor)
    }

    DisposableEffect(cameraProviderFuture) {
        onDispose {
            onStopSpeaking()
            try {
                activeCamera?.cameraControl?.enableTorch(false)
                if (cameraProviderFuture.isDone) {
                    cameraProviderFuture.get().unbindAll()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Cleanup error on lens dispose", e)
            }
        }
    }

    // 1-second session timer
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    // Real motion + horizontal edge detector to hide square on blank wall & scale on subjects
    LaunchedEffect(previewView, useFrontCamera) {
        var prevLuma: IntArray? = null
        while (true) {
            delay(380L)
            val bmp = previewView.bitmap ?: continue
            val metrics = withContext(Dispatchers.Default) {
                computeMotionAndEdges(bmp, prevLuma) { next -> prevLuma = next }
            }
            subjectDetected = metrics.detected
            if (metrics.detected) {
                targetScale = metrics.targetScale
                val now = System.currentTimeMillis()
                if (latestAutoScanOn && !latestIsBusy && now - lastAutoScanMs > 5000L) {
                    lastAutoScanMs = now
                    val cropped = cropSquareCenter(bmp, metrics.targetScale)
                    latestOnAnalyze(ImageUtils.scaleBitmap(cropped, 768), latestAudioOn)
                }
            }
        }
    }

    val squareAlpha by animateFloatAsState(
        targetValue = if (subjectDetected || isBusy) 1f else 0f,
        animationSpec = tween(220),
        label = "square_alpha"
    )
    val animatedScale by animateFloatAsState(
        targetValue = targetScale.coerceIn(0.68f, 1.38f),
        animationSpec = tween(220),
        label = "square_scale"
    )

    // Real device-supported zoom presets (never shows fake unsupported hardware zoom)
    val zoomPresets = remember(minZoom, maxZoom) {
        val candidates = listOf(0.5f, 1f, 2f, 3f, 5f, 10f)
            .filter { it >= minZoom - 0.05f && it <= maxZoom + 0.05f }
            .map { it.coerceIn(minZoom, maxZoom) }
            .distinctBy { (it * 10).roundToInt() }
            .toMutableList()
        if (candidates.isEmpty()) candidates.add(1f)
        if (maxZoom > candidates.last() + 0.4f) candidates.add(maxZoom)
        candidates.take(6)
    }

    fun applyZoom(ratio: Float) {
        val clamped = ratio.coerceIn(minZoom, maxZoom)
        currentZoom = clamped
        activeCamera?.cameraControl?.setZoomRatio(clamped)
    }

    fun captureAndAnalyze() {
        val raw = previewView.bitmap
        if (raw == null) {
            statusNotice = "Camera frame not ready yet. Try again."
            return
        }
        statusNotice = null
        val cropScale = if (subjectDetected) targetScale else 1f
        val cropped = cropSquareCenter(raw, cropScale)
        onAnalyzeCroppedFrame(ImageUtils.scaleBitmap(cropped, 768), audioOn)
    }

    val formattedTimer = remember(elapsedSeconds) {
        String.format(Locale.US, "%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF05060A))
            .pointerInput(minZoom, maxZoom) {
                detectTransformGestures { _, _, zoomChange, _ ->
                    if (zoomChange != 1f) {
                        applyZoom(currentZoom * zoomChange)
                    }
                }
            }
            .testTag("smart_square_lens_screen")
    ) {
        // Real full-screen CameraX viewfinder
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // Optional rule-of-thirds camera alignment grid (inspired by screenshot)
        if (showGrid) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val color = Color.White.copy(alpha = 0.16f)
                val thirdW = size.width / 3f
                val thirdH = size.height / 3f
                drawLine(color, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeWidth = 1f)
                drawLine(color, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), strokeWidth = 1f)
                drawLine(color, Offset(0f, thirdH), Offset(size.width, thirdH), strokeWidth = 1f)
                drawLine(color, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), strokeWidth = 1f)
            }
        }

        // Dynamic Smart Target Square reticle (hidden on empty background, scales cleanly on subject)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(squareAlpha),
            contentAlignment = Alignment.Center
        ) {
            val boxSizeDp = (180f * animatedScale).dp
            Box(modifier = Modifier.size(boxSizeDp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeOuter = Stroke(width = 2.dp.toPx())
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    val cornerLen = 20.dp.toPx()

                    // Outer subtle glow frame
                    drawRoundRect(
                        color = LensCyan.copy(alpha = 0.48f),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = strokeOuter
                    )
                    // Inner dashed guide square
                    val inset = 9.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.48f),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect)
                    )
                    // Crisp neon cyan corner brackets
                    val bracketStroke = 3.dp.toPx()
                    // Top-left
                    drawLine(LensCyan, Offset(0f, cornerLen), Offset(0f, 0f), bracketStroke, StrokeCap.Round)
                    drawLine(LensCyan, Offset(0f, 0f), Offset(cornerLen, 0f), bracketStroke, StrokeCap.Round)
                    // Top-right
                    drawLine(LensCyan, Offset(size.width - cornerLen, 0f), Offset(size.width, 0f), bracketStroke, StrokeCap.Round)
                    drawLine(LensCyan, Offset(size.width, 0f), Offset(size.width, cornerLen), bracketStroke, StrokeCap.Round)
                    // Bottom-left
                    drawLine(LensCyan, Offset(0f, size.height - cornerLen), Offset(0f, size.height), bracketStroke, StrokeCap.Round)
                    drawLine(LensCyan, Offset(0f, size.height), Offset(cornerLen, size.height), bracketStroke, StrokeCap.Round)
                    // Bottom-right
                    drawLine(LensCyan, Offset(size.width - cornerLen, size.height), Offset(size.width, size.height), bracketStroke, StrokeCap.Round)
                    drawLine(LensCyan, Offset(size.width, size.height - cornerLen), Offset(size.width, size.height), bracketStroke, StrokeCap.Round)
                    // Center crosshair
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val ch = 10.dp.toPx()
                    drawLine(LensAmber, Offset(cx - ch, cy), Offset(cx + ch, cy), 1.6.dp.toPx(), StrokeCap.Round)
                    drawLine(LensAmber, Offset(cx, cy - ch), Offset(cx, cy + ch), 1.6.dp.toPx(), StrokeCap.Round)
                }

                // Readout badges along the reticle corners (matching screenshot vibe)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 6.dp, top = 6.dp)
                ) {
                    Text(
                        text = if (isBusy) "AI..." else String.format(Locale.US, "%.1fx", currentZoom),
                        color = LensCyan,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (autoScanOn) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 6.dp)
                    ) {
                        Text(
                            text = "AUTO",
                            color = LensAmber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Top translucent bar: Close, Live Timer, Torch & Flip
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("lens_close_btn")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LensGlass)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.camera_close),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = LensGlass,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier.testTag("lens_timer_pill")
            ) {
                Text(
                    text = formattedTimer,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = {
                        if (!hasFlash) {
                            statusNotice = torchUnavailableMsg
                        } else {
                            val next = !torchOn
                            torchOn = next
                            activeCamera?.cameraControl?.enableTorch(next)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lens_torch_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (torchOn) LensAmber.copy(alpha = 0.25f) else LensGlass)
                            .border(
                                1.dp,
                                if (torchOn) LensAmber else Color.White.copy(alpha = 0.25f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (torchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Toggle flashlight",
                            tint = if (torchOn) LensAmber else Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { useFrontCamera = !useFrontCamera },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lens_flip_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(LensGlass)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = stringResource(R.string.camera_switch),
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // Right-side vertical utility rail (Audio, Timer Reset, Grid)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LensRailButton(
                icon = if (audioOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                label = stringResource(R.string.lens_audio),
                active = audioOn,
                activeColor = LensCyan,
                onClick = {
                    val next = !audioOn
                    audioOn = next
                    if (!next) onStopSpeaking()
                },
                testTag = "lens_audio_btn"
            )
            LensRailButton(
                icon = Icons.Default.Timer,
                label = stringResource(R.string.lens_reset),
                active = false,
                activeColor = LensCyan,
                onClick = { elapsedSeconds = 0 },
                testTag = "lens_timer_reset_btn"
            )
            LensRailButton(
                icon = if (showGrid) Icons.Default.GridOn else Icons.Default.GridOff,
                label = stringResource(R.string.lens_grid),
                active = showGrid,
                activeColor = LensCyan,
                onClick = { showGrid = !showGrid },
                testTag = "lens_grid_btn"
            )
        }

        // Bottom dock: Result bar + Real Zoom Strip + Shutter / Auto controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val messageToShow = statusNotice ?: latestResult
            AnimatedVisibility(visible = !messageToShow.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xD9080C16),
                    border = BorderStroke(1.dp, LensCyan.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lens_result_bar")
                ) {
                    Text(
                        text = messageToShow.orEmpty(),
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Real Zoom Ratio preset strip (honestly clamped to device hardware min/max)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(LensGlass)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                zoomPresets.forEach { preset ->
                    val selected = abs(currentZoom - preset) < 0.25f
                    val label = if (preset % 1.0f == 0f) {
                        "${preset.toInt()}x"
                    } else {
                        String.format(Locale.US, "%.1fx", preset)
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) accentOption.primary else Color.Transparent)
                            .clickable { applyZoom(preset) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("lens_zoom_$label"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Shutter row: Auto-Scan toggle | Circular Shutter | Close / Back to Chat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (autoScanOn) LensAmber.copy(alpha = 0.22f) else LensGlass,
                    border = BorderStroke(1.dp, if (autoScanOn) LensAmber else Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { autoScanOn = !autoScanOn }
                        .testTag("lens_auto_btn")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.lens_auto) + if (autoScanOn) " ON" else " OFF",
                            color = if (autoScanOn) LensAmber else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Prominent circular shutter button to capture & analyze inside the square
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .border(3.5.dp, Color.White, CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isBusy) Brush.linearGradient(listOf(Color.Gray, Color.DarkGray))
                            else Brush.linearGradient(listOf(Color.White, Color(0xFFDDE3EE)))
                        )
                        .clickable(enabled = !isBusy) { captureAndAnalyze() }
                        .testTag("lens_shutter_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = when (preferredLanguage) {
                                AppLanguage.HINDI -> stringResource(R.string.camera_analyze_hi)
                                AppLanguage.URDU -> stringResource(R.string.camera_analyze_ur)
                                else -> stringResource(R.string.camera_analyze_en)
                            },
                            tint = Color(0xFF0E101A),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = LensGlass,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onClose)
                        .testTag("lens_done_btn")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Chat",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LensRailButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = LensGlass,
        border = BorderStroke(1.dp, if (active) activeColor else Color.White.copy(alpha = 0.25f)),
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else Color.White,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                color = if (active) activeColor else Color.White,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Downscales the live frame to 64x48 and measures motion delta + horizontal edge energy
 * so the target square hides on blank backgrounds and scales smoothly when an object enters.
 */
private fun computeMotionAndEdges(
    source: Bitmap,
    prevLuma: IntArray?,
    onStorePrev: (IntArray) -> Unit
): MotionEdgeMetrics {
    val w = 64
    val h = 48
    val small = Bitmap.createScaledBitmap(source, w, h, false)
    val pixels = IntArray(w * h)
    small.getPixels(pixels, 0, w, 0, 0, w, h)
    if (small != source) small.recycle()

    val luma = IntArray(w * h)
    for (i in pixels.indices) {
        val c = pixels[i]
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        luma[i] = (r * 3 + g * 6 + b) / 10
    }

    if (prevLuma == null || prevLuma.size != luma.size) {
        onStorePrev(luma)
        return MotionEdgeMetrics(detected = false, targetScale = 1f)
    }

    var motionSum = 0.0
    var edgeSum = 0.0
    var count = 0
    for (y in 1 until h - 1 step 2) {
        for (x in 1 until w - 1 step 2) {
            val idx = y * w + x
            motionSum += abs(luma[idx] - prevLuma[idx])
            edgeSum += abs(luma[idx + 1] - luma[idx - 1])
            count++
        }
    }
    onStorePrev(luma)

    if (count == 0) return MotionEdgeMetrics(detected = false, targetScale = 1f)
    val avgMotion = motionSum / count
    val avgEdge = edgeSum / count
    val hasObject = avgMotion > 9.0 || avgEdge > 24.0
    val scale = (0.68 + avgEdge / 55.0).toFloat().coerceIn(0.68f, 1.38f)
    return MotionEdgeMetrics(detected = hasObject, targetScale = scale)
}

/**
 * Crops the exact square region centered inside the target reticle.
 */
private fun cropSquareCenter(source: Bitmap, scale: Float): Bitmap {
    val minDim = min(source.width, source.height)
    val side = (minDim * (0.48f * scale).coerceIn(0.32f, 0.92f)).toInt().coerceIn(64, minDim)
    val left = ((source.width - side) / 2).coerceAtLeast(0)
    val top = ((source.height - side) / 2).coerceAtLeast(0)
    return Bitmap.createBitmap(source, left, top, side, side)
}
