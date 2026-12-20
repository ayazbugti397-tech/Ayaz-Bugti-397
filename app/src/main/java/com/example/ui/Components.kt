package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import kotlin.math.hypot
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.R
import com.example.data.ChatMessage
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import com.example.ui.theme.AccentColorOption
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NomiGradients
import com.example.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NomiRobotAvatar(
    modifier: Modifier = Modifier,
    size: Int = 140
) {
    val infiniteTransition = rememberInfiniteTransition(label = "avatar_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.70f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    Box(
        modifier = modifier
            .size(size.dp)
            .testTag("robot_avatar_container"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size((size * 0.98f).dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            NeonCyan.copy(alpha = glowAlpha * 0.45f),
                            NeonPurple.copy(alpha = glowAlpha * 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .size((size * 0.82f).dp)
                .clip(CircleShape)
                .border(
                    BorderStroke(2.dp, Brush.sweepGradient(listOf(NeonCyan, NeonPurple, ElectricBlue, NeonCyan))),
                    CircleShape
                )
                .background(MaterialTheme.colorScheme.surface)
        )

        Image(
            painter = painterResource(id = R.drawable.nomi_avatar),
            contentDescription = "Neon Chat logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size((size * 0.76f).dp)
                .clip(CircleShape)
                .border(2.dp, NeonCyan.copy(alpha = 0.8f), CircleShape)
        )
    }
}

@Composable
fun WelcomeGreeting(
    modifier: Modifier = Modifier
) {
    val titleText = buildAnnotatedString {
        append("Hi, I'm ")
        withStyle(
            style = SpanStyle(
                brush = NomiGradients.cyberRainbow,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 32.sp
            )
        ) {
            append("Neon Chat")
        }
        append(".\nAsk me anything!")
    }

    Text(
        text = titleText,
        style = MaterialTheme.typography.headlineMedium.copy(
            lineHeight = 36.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.3.sp
        ),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .padding(horizontal = 24.dp)
            .testTag("welcome_headline")
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuggestedPrompts(
    onPromptClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val prompts = listOf(
        "Explain black holes simply",
        "कुरान पाक और इस्लाम",
        "Write a short Urdu shayari",
        "Today's science trivia",
        "25 * 48 कितना होता है?",
        "Healthy breakfast ideas"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.quick_prompts),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        FlowRow(
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            prompts.forEachIndexed { index, prompt ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .minimumInteractiveComponentSize()
                        .clickable { onPromptClick(prompt) }
                        .testTag("prompt_chip_$index")
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

/**
 * Formats inline **bold** segments cleanly for mobile AI responses.
 */
@Composable
fun rememberFormattedAiText(raw: String): AnnotatedString {
    val primaryTextColor = MaterialTheme.colorScheme.onBackground
    return remember(raw, primaryTextColor) {
        buildAnnotatedString {
            var index = 0
            while (index < raw.length) {
                val startBold = raw.indexOf("**", index)
                if (startBold == -1) {
                    append(raw.substring(index))
                    break
                }
                append(raw.substring(index, startBold))
                val endBold = raw.indexOf("**", startBold + 2)
                if (endBold == -1) {
                    append(raw.substring(startBold))
                    break
                }
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Bold,
                        color = primaryTextColor
                    )
                ) {
                    append(raw.substring(startBold + 2, endBold))
                }
                index = endBold + 2
            }
        }
    }
}

@Composable
private fun UriThumbnail(
    uriString: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(uriString) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(uriString) {
        bitmap = withContext(Dispatchers.IO) {
            ImageUtils.decodeScaledBitmap(context, Uri.parse(uriString), 512)
        }
    }

    bitmap?.let { bmp ->
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatBubble(
    message: ChatMessage,
    isSpeakingThis: Boolean,
    accentOption: AccentColorOption = AccentColorOption.BLUE,
    onSpeakClick: () -> Unit,
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit,
    onCopyToast: (String) -> Unit,
    onMessageAction: (ChatMessage) -> Unit,
    onImageClick: (String) -> Unit = {},
    onDownloadImageClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val formattedTime = remember(message.timestamp) { timeFormat.format(Date(message.timestamp)) }

    if (message.isUser) {
        // User message: Right-aligned accent gradient bubble
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .shadow(
                        elevation = 4.dp,
                        shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                        spotColor = accentOption.primary.copy(alpha = 0.35f)
                    )
                    .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                    .background(accentOption.gradient())
                    .combinedClickable(
                        onClick = { },
                        onLongClick = { onMessageAction(message) },
                        onDoubleClick = { onMessageAction(message) }
                    )
                    .padding(horizontal = 15.dp, vertical = 11.dp)
                    .testTag("user_message_${message.id}")
            ) {
                Column {
                    if (!message.imageUri.isNullOrBlank()) {
                        UriThumbnail(
                            uriString = message.imageUri,
                            contentDescription = "Attached photo - tap to open full screen",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onImageClick(message.imageUri) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = Color.White,
                            lineHeight = 22.sp,
                            fontSize = 15.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    } else {
        // AI message: Full-screen ChatGPT-style — supports both text and generated photos
        val formattedText = rememberFormattedAiText(message.text)

        Column(
            modifier = modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { },
                    onLongClick = { onMessageAction(message) },
                    onDoubleClick = { onMessageAction(message) }
                )
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .testTag("bot_message_${message.id}")
        ) {
            if (!message.imageUri.isNullOrBlank()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    UriThumbnail(
                        uriString = message.imageUri,
                        contentDescription = "Generated AI photo - tap to open full screen",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .clickable { onImageClick(message.imageUri) }
                            .testTag("ai_photo_${message.id}")
                    )
                    IconButton(
                        onClick = { onDownloadImageClick(message.imageUri) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .testTag("ai_photo_download_${message.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Download image to Gallery",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = formattedText,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    lineHeight = 25.sp,
                    fontSize = 16.sp
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Clean inline action row (Copy, Speak, Like, Dislike + timestamp) using global button color
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                IconButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(message.text))
                        onCopyToast("Copied to clipboard!")
                    },
                    modifier = Modifier
                        .offset(x = (-12).dp)
                        .testTag("copy_button_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copy response",
                        tint = accentOption.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onSpeakClick,
                    modifier = Modifier
                        .offset(x = (-16).dp)
                        .testTag("speak_button_${message.id}")
                ) {
                    Icon(
                        imageVector = if (isSpeakingThis) {
                            Icons.Default.Stop
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = if (isSpeakingThis) "Stop speaking" else "Read aloud",
                        tint = if (isSpeakingThis) NeonPink else accentOption.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onLikeClick,
                    modifier = Modifier
                        .offset(x = (-20).dp)
                        .testTag("like_button_${message.id}")
                ) {
                    Icon(
                        imageVector = if (message.reaction == 1) {
                            Icons.Filled.ThumbUp
                        } else {
                            Icons.Outlined.ThumbUp
                        },
                        contentDescription = "Like response",
                        tint = if (message.reaction == 1) {
                            accentOption.primary
                        } else {
                            accentOption.primary.copy(alpha = 0.65f)
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onDislikeClick,
                    modifier = Modifier
                        .offset(x = (-24).dp)
                        .testTag("dislike_button_${message.id}")
                ) {
                    Icon(
                        imageVector = if (message.reaction == -1) {
                            Icons.Filled.ThumbDown
                        } else {
                            Icons.Outlined.ThumbDown
                        },
                        contentDescription = "Dislike response",
                        tint = if (message.reaction == -1) {
                            NeonPink
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}

/**
 * Full-screen borderless AI message shown while Gemini streams tokens live.
 */
@Composable
fun StreamingAiMessage(
    text: String,
    modifier: Modifier = Modifier
) {
    val formattedText = rememberFormattedAiText(text)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .testTag("streaming_ai_message")
    ) {
        Text(
            text = formattedText,
            style = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onBackground,
                lineHeight = 25.sp,
                fontSize = 16.sp
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun BotTypingIndicator(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "typing_dots")
    val dot1Alpha by infiniteTransition.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), repeatMode = RepeatMode.Reverse),
        label = "d1"
    )
    val dot2Alpha by infiniteTransition.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 180), repeatMode = RepeatMode.Reverse),
        label = "d2"
    )
    val dot3Alpha by infiniteTransition.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 360), repeatMode = RepeatMode.Reverse),
        label = "d3"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag("bot_typing_indicator"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(NeonCyan.copy(alpha = dot1Alpha))
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(ElectricBlue.copy(alpha = dot2Alpha))
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(NeonPurple.copy(alpha = dot3Alpha))
        )
    }
}

private val RainbowRingColors = listOf(
    Color(0xFFFF0000),
    Color(0xFFFF7F00),
    Color(0xFFFFFF00),
    Color(0xFF00FF00),
    Color(0xFF0000FF),
    Color(0xFF4B0082),
    Color(0xFF9400D3),
    Color(0xFFFF0000)
)

@Composable
fun CyberInputBar(
    inputText: String,
    selectedImageUri: Uri?,
    showPlusPopup: Boolean,
    isSending: Boolean,
    isDarkTheme: Boolean = false,
    accentOption: AccentColorOption = AccentColorOption.BLUE,
    remainingPhotos: Int = 10,
    photoLimit: Int = 10,
    onTogglePlusPopup: () -> Unit,
    onDismissPlusPopup: () -> Unit,
    onLiveClick: () -> Unit,
    onAddPhotoClick: () -> Unit,
    onCreatePhotoClick: () -> Unit = {},
    onRemovePhoto: () -> Unit,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canSend = (inputText.isNotBlank() || selectedImageUri != null) && !isSending
    var lineCount by remember { mutableStateOf(1) }
    val isExpanded = inputText.isNotEmpty() || inputText.contains('\n') || lineCount > 1
    val outerCornerRadius by animateDpAsState(
        targetValue = if (isExpanded) 22.dp else 28.dp,
        animationSpec = tween(durationMillis = 150),
        label = "outer_bar_radius"
    )
    val innerCornerRadius by animateDpAsState(
        targetValue = if (isExpanded) 20.dp else 26.dp,
        animationSpec = tween(durationMillis = 150),
        label = "inner_bar_radius"
    )
    val textScrollState = rememberScrollState()

    // Spin the 7-color conic rainbow ring ONLY in Black theme (3.2s linear loop)
    val rainbowAngle = if (isDarkTheme) {
        val infiniteTransition = rememberInfiniteTransition(label = "rainbow_ring")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rainbow_angle"
        )
        angle
    } else {
        0f
    }

    LaunchedEffect(inputText) {
        if (inputText.isEmpty()) {
            lineCount = 1
        } else {
            textScrollState.scrollTo(textScrollState.maxValue)
        }
    }

    val outerShape = RoundedCornerShape(outerCornerRadius)
    val innerShape = RoundedCornerShape(innerCornerRadius)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Attached photo preview chip above the input bar
        AnimatedVisibility(visible = selectedImageUri != null) {
            selectedImageUri?.let { uri ->
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp, bottom = 8.dp)
                        .testTag("attached_photo_preview")
                ) {
                    UriThumbnail(
                        uriString = uri.toString(),
                        contentDescription = "Selected photo",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 8.dp, y = (-8).dp)
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clickable(onClick = onRemovePhoto)
                            .testTag("remove_photo_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove photo",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            // + button floating popup (Live & Add Photo)
            if (showPlusPopup) {
                Popup(
                    alignment = Alignment.BottomStart,
                    offset = IntOffset(0, -172),
                    onDismissRequest = onDismissPlusPopup,
                    properties = PopupProperties(focusable = true)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .width(198.dp)
                            .testTag("plus_popup_menu")
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onDismissPlusPopup()
                                        onAddPhotoClick()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("plus_option_add_photo"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = accentOption.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Add Photo",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onDismissPlusPopup()
                                        onCreatePhotoClick()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("plus_option_create_photo"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = accentOption.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Create Photo ($remainingPhotos/$photoLimit)",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = if (remainingPhotos > 0) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onDismissPlusPopup()
                                        onLiveClick()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("plus_option_live"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = NeonPink,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Live",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Outer ring wrapper: spinning 7-color rainbow in Black theme ONLY; clean border in Light theme
            val outlineColor = MaterialTheme.colorScheme.outline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (isDarkTheme) 0.dp else 6.dp,
                        shape = outerShape,
                        clip = false
                    )
                    .clip(outerShape)
                    .then(
                        if (isDarkTheme) {
                            Modifier.drawWithContent {
                                val sweepRadius = hypot(size.width, size.height)
                                rotate(degrees = rainbowAngle, pivot = center) {
                                    drawCircle(
                                        brush = Brush.sweepGradient(
                                            colors = RainbowRingColors,
                                            center = center
                                        ),
                                        radius = sweepRadius,
                                        center = center
                                    )
                                }
                                drawContent()
                            }
                        } else {
                            Modifier.background(outlineColor)
                        }
                    )
                    .padding(if (isDarkTheme) 2.dp else 1.5.dp)
                    .testTag("cyber_input_bar")
            ) {
                // Inner expanding bar surface (aligns buttons to bottom as textarea grows upward)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(innerShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // + Circular button (48dp touch target, pinned to bottom)
                    IconButton(
                        onClick = onTogglePlusPopup,
                        modifier = Modifier.testTag("plus_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(accentOption.primary.copy(alpha = 0.14f))
                                .border(1.dp, accentOption.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showPlusPopup) Icons.Default.Close else Icons.Default.Add,
                                contentDescription = "More options",
                                tint = accentOption.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    // Upward-expanding multiline input field (min 24dp text area, grows smoothly up to 190dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp, max = 190.dp)
                            .verticalScroll(textScrollState)
                            .padding(horizontal = 6.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = "Ask anything",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                fontSize = 15.sp,
                                lineHeight = 21.sp
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = onInputChanged,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                lineHeight = 21.sp
                            ),
                            cursorBrush = SolidColor(accentOption.primary),
                            onTextLayout = { layoutResult ->
                                lineCount = layoutResult.lineCount
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 24.dp)
                                .testTag("user_input_field")
                        )
                    }

                    // Accent-colored circular Mic button (48dp touch target, pinned to bottom)
                    IconButton(
                        onClick = onMicClick,
                        modifier = Modifier.testTag("voice_input_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(accentOption.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = stringResource(R.string.voice_input),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Accent-colored circular Send button (48dp touch target, pinned to bottom)
                    IconButton(
                        onClick = onSend,
                        enabled = canSend,
                        modifier = Modifier.testTag("send_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) {
                                        accentOption.primary
                                    } else {
                                        accentOption.primary.copy(alpha = 0.45f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.send),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessageActionPopup(
    message: ChatMessage,
    accentOption: AccentColorOption = AccentColorOption.BLUE,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onClearAllMessages: () -> Unit = {},
    onNewChat: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(message.id) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            elevation = CardDefaults.cardElevation(defaultElevation = 18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 310.dp)
                .testTag("message_action_popup")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.popup_message_options_title),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // Compact top row of single-message actions (each reserves >= 48.dp touch target)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactPopupIconAction(
                        icon = if (message.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        label = if (message.isPinned) "Unpin" else "Pin",
                        tint = accentOption.primary,
                        onClick = {
                            onTogglePin()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("popup_pin_option")
                    )
                    CompactPopupIconAction(
                        icon = Icons.Default.ContentCopy,
                        label = "Copy",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            onCopy()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("popup_copy_option")
                    )
                    CompactPopupIconAction(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Speak",
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            onSpeak()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("popup_speak_option")
                    )
                    CompactPopupIconAction(
                        icon = Icons.Default.Delete,
                        label = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("popup_delete_option")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // 1) Clear All Messages (red-tinted action)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onClearAllMessages()
                            onDismiss()
                        }
                        .testTag("popup_clear_all_option")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.popup_clear_all_messages),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        )
                    }
                }

                // 2) New Neon Chat (gradient accent action)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentOption.gradient())
                        .clickable {
                            onNewChat()
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("popup_new_chat_option"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddComment,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.popup_new_neon_chat),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }
                }

                // 3) Cancel
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("popup_cancel_option")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.popup_cancel),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactPopupIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    color = tint,
                    fontSize = 11.sp
                ),
                maxLines = 1
            )
        }
    }
}
