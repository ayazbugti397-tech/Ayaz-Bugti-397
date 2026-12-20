package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AppLanguage
import com.example.data.ChatMessage
import com.example.ui.theme.AccentColorOption
import com.example.ui.theme.NeonPink
import com.example.ui.theme.OfflineAmber
import com.example.ui.theme.OnlineGreen
import com.example.util.NetworkUtils
import androidx.compose.foundation.clickable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.text.style.TextAlign
import com.example.data.FEEDBACK_EMAIL
import com.example.data.FeedbackReporter
import com.example.data.MAX_GENERATED_PHOTOS
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: ChatViewModel,
    signedInEmail: String? = null,
    isSignedIn: Boolean = !signedInEmail.isNullOrBlank(),
    onSignInClick: (() -> Unit)? = null,
    onSignOutClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val messages by viewModel.messages.collectAsState()
    val inputText by viewModel.inputText.collectAsState()
    val selectedImageUri by viewModel.selectedImageUri.collectAsState()
    val isBotTyping by viewModel.isBotTyping.collectAsState()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsState()
    val pendingVoiceReview by viewModel.pendingVoiceReview.collectAsState()
    val streamingText by viewModel.streamingText.collectAsState()
    val isBusyProcessing = isBotTyping || isGeneratingImage
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val accentOption by viewModel.accentOption.collectAsState()
    val accountName by viewModel.accountName.collectAsState()
    val memoryFacts by viewModel.memoryFacts.collectAsState()
    val preferredLanguage by viewModel.preferredLanguage.collectAsState()
    val generatedPhotoCount by viewModel.generatedPhotoCount.collectAsState()
    val totalPromptsCount by viewModel.totalPromptsCount.collectAsState()
    val billingStatus by viewModel.billingStatus.collectAsState()
    val lastServiceDiagnostic by viewModel.lastServiceDiagnostic.collectAsState()
    val currentUserQuota by viewModel.currentUserQuota.collectAsState()
    val managedUsers by viewModel.managedUsers.collectAsState()
    val liveFeedbackItems by viewModel.liveFeedbackItems.collectAsState()
    val adminFirestoreError by viewModel.adminFirestoreError.collectAsState()
    val appCheckStatus by viewModel.appCheckStatus.collectAsState()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()
    val cachedCount by viewModel.cachedCount.collectAsState()
    val currentPersona by viewModel.currentPersona.collectAsState()
    val speakingMessageId by viewModel.speakingMessageId.collectAsState()
    val isListening by viewModel.voiceManager.isListening.collectAsState()
    val partialSpeechText by viewModel.voiceManager.partialText.collectAsState()
    val selectedVoice by viewModel.voiceManager.selectedVoice.collectAsState()
    val isAutoSpeakEnabled by viewModel.voiceManager.isAutoSpeakEnabled.collectAsState()
    val speechError by viewModel.voiceManager.speechError.collectAsState()
    val userFeedback by viewModel.userFeedbackMessage.collectAsState()

    var showPinnedDrawer by remember { mutableStateOf(false) }
    var showSettingsScreen by remember { mutableStateOf(false) }
    var showPlusPopup by remember { mutableStateOf(false) }
    var selectedMessageForPopup by remember { mutableStateOf<ChatMessage?>(null) }
    var fullScreenImageUri by remember { mutableStateOf<String?>(null) }
    var showLiveCamera by remember { mutableStateOf(false) }
    var latestLensResult by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val itemCount = messages.size + (if (isBotTyping || !streamingText.isNullOrEmpty()) 1 else 0)
    LaunchedEffect(itemCount, streamingText?.length) {
        if (itemCount > 0) {
            listState.animateScrollToItem(itemCount - 1)
        }
    }

    LaunchedEffect(userFeedback) {
        userFeedback?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(speechError) {
        speechError?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.voiceManager.clearSpeechError()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onPhotoSelected(uri)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.voiceManager.startListening(language = preferredLanguage) { query ->
                viewModel.onSpeechRecognized(query)
            }
        } else {
            viewModel.setLiveMode(false)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = "Microphone permission is required for voice input. Please allow it in App Settings to speak.",
                    duration = SnackbarDuration.Long
                )
            }
        }
    }

    val cameraPermissionDeniedMessage = stringResource(R.string.camera_permission_required)
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showLiveCamera = true
        } else {
            showLiveCamera = false
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = cameraPermissionDeniedMessage,
                    duration = SnackbarDuration.Long
                )
            }
        }
    }

    fun handleLiveCameraToggle() {
        if (showLiveCamera) {
            showLiveCamera = false
        } else {
            val permissionCheck = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            )
            if (permissionCheck == PackageManager.PERMISSION_GRANTED) {
                showLiveCamera = true
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    fun handleMicClick(enableLive: Boolean = false) {
        if (enableLive) {
            viewModel.setLiveMode(true)
        }
        if (isListening) {
            viewModel.voiceManager.finishListeningAndUsePartial { query ->
                viewModel.onSpeechRecognized(query)
            }
            if (!enableLive) {
                viewModel.setLiveMode(false)
            }
        } else {
            val permissionCheck = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            )
            if (permissionCheck == PackageManager.PERMISSION_GRANTED) {
                viewModel.voiceManager.startListening(language = preferredLanguage) { query ->
                    viewModel.onSpeechRecognized(query)
                }
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Clean Top Header: ⋮ opens Pinned Drawer, center status & title, ⚙ opens full-screen Settings
                HeaderBar(
                    accentOption = accentOption,
                    preferredLanguage = preferredLanguage,
                    onMenuClick = { showPinnedDrawer = true },
                    onSettingsClick = {
                        viewModel.refreshCacheCount()
                        showSettingsScreen = true
                    }
                )

                // Main Content: Clean left-aligned hero greeting when empty; full-screen chat list during chat
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (messages.isEmpty() && !isBotTyping && streamingText == null) {
                        EmptyChatHeroGreeting(
                            accountName = accountName,
                            preferredLanguage = preferredLanguage,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_messages_list"),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(messages, key = { it.id }) { message ->
                                ChatBubble(
                                    message = message,
                                    isSpeakingThis = speakingMessageId == message.id,
                                    accentOption = accentOption,
                                    onSpeakClick = { viewModel.speakMessage(message) },
                                    onLikeClick = { viewModel.toggleReaction(message, 1) },
                                    onDislikeClick = {
                                        val report = viewModel.toggleReaction(message, -1)
                                        if (report != null) {
                                            coroutineScope.launch {
                                                val res = snackbarHostState.showSnackbar(
                                                    message = "Feedback saved for $FEEDBACK_EMAIL",
                                                    actionLabel = "Email Report",
                                                    duration = SnackbarDuration.Long
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    try {
                                                        context.startActivity(FeedbackReporter.buildEmailIntent(report))
                                                    } catch (_: Exception) {
                                                        Toast.makeText(
                                                            context,
                                                            "No email app found. Report saved locally.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    onCopyToast = { msg ->
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    },
                                    onMessageAction = { msg ->
                                        selectedMessageForPopup = msg
                                    },
                                    onImageClick = { uriString ->
                                        fullScreenImageUri = uriString
                                    },
                                    onDownloadImageClick = { uriString ->
                                        viewModel.savePhotoToGallery(uriString)
                                    }
                                )
                            }

                            if (!streamingText.isNullOrEmpty()) {
                                item(key = "streaming_item") {
                                    StreamingAiMessage(text = streamingText.orEmpty())
                                }
                            } else if (isBotTyping) {
                                item(key = "typing_item") {
                                    BotTypingIndicator()
                                }
                            }
                        }
                    }
                }

                // Compact voice review hint shown after speech recognition before sending
                AnimatedVisibility(visible = pendingVoiceReview && inputText.isNotBlank()) {
                    Text(
                        text = "Voice captured — review or edit, then tap Send",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = accentOption.primary,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 2.dp)
                            .testTag("voice_review_hint")
                    )
                }

                // Bottom expanding input bar (spinning 7-color rainbow border ONLY in Black theme)
                val activeImageUsed = currentUserQuota?.imageUsed?.toInt() ?: generatedPhotoCount
                val activeImageLimit = currentUserQuota?.imageLimit?.toInt() ?: MAX_GENERATED_PHOTOS
                CyberInputBar(
                    inputText = inputText,
                    selectedImageUri = selectedImageUri,
                    showPlusPopup = showPlusPopup,
                    isSending = isBusyProcessing,
                    isDarkTheme = isDarkTheme,
                    accentOption = accentOption,
                    remainingPhotos = (activeImageLimit - activeImageUsed).coerceAtLeast(0),
                    photoLimit = activeImageLimit,
                    onTogglePlusPopup = { showPlusPopup = !showPlusPopup },
                    onDismissPlusPopup = { showPlusPopup = false },
                    onLiveClick = { handleLiveCameraToggle() },
                    onAddPhotoClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onCreatePhotoClick = {
                        if (!isBusyProcessing) {
                            viewModel.onInputChanged("Generate image ")
                        }
                    },
                    onRemovePhoto = { viewModel.clearSelectedImage() },
                    onInputChanged = { viewModel.onInputChanged(it) },
                    onSend = { viewModel.sendMessage() },
                    onMicClick = { handleMicClick(enableLive = false) }
                )
            }
        }

        // Slim left slide-over Pinned Drawer (opened by ⋮)
        PinnedSideDrawer(
            visible = showPinnedDrawer,
            messages = messages,
            accountName = accountName,
            accentOption = accentOption,
            onTogglePin = { msg -> viewModel.togglePin(msg) },
            onSelectMessage = { msg ->
                val idx = messages.indexOfFirst { it.id == msg.id }
                if (idx >= 0) {
                    coroutineScope.launch {
                        listState.animateScrollToItem(idx)
                    }
                }
            },
            onNewChatClick = { viewModel.clearChat() },
            onAccountClick = {
                viewModel.refreshCacheCount()
                showSettingsScreen = true
            },
            onDismiss = { showPinnedDrawer = false }
        )

        // Full-Screen Settings Overlay matching Screenshots 1 & 3 (opened by ⚙)
        AnimatedVisibility(
            visible = showSettingsScreen,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it })
        ) {
            SettingsScreen(
                accountName = accountName,
                memoryFacts = memoryFacts,
                preferredLanguage = preferredLanguage,
                isDarkTheme = isDarkTheme,
                accentOption = accentOption,
                selectedVoice = selectedVoice,
                isAutoSpeakEnabled = isAutoSpeakEnabled,
                notificationsEnabled = notificationsEnabled,
                currentPersona = currentPersona,
                totalMessagesCount = messages.size,
                totalPromptsCount = totalPromptsCount,
                pinnedMessagesCount = messages.count { it.isPinned },
                cachedAnswersCount = cachedCount,
                generatedPhotosCount = generatedPhotoCount,
                billingStatus = billingStatus,
                lastServiceDiagnostic = lastServiceDiagnostic,
                currentUserQuota = currentUserQuota,
                managedUsers = managedUsers,
                liveFeedbackItems = liveFeedbackItems,
                adminFirestoreError = adminFirestoreError,
                appCheckStatus = appCheckStatus,
                onRefreshLiveUsers = { viewModel.refreshAdminLiveData() },
                onRefreshAppCheck = { viewModel.refreshAppCheckStatus() },
                onSaveDebugAppCheckToken = { viewModel.applyDebugAppCheckToken(it) },
                onSyncManagedUserLimits = { user, img, chat, voice, status ->
                    viewModel.syncManagedUserLimits(user, img, chat, voice, status)
                },
                onAccountNameChanged = { viewModel.setAccountName(it) },
                onLanguageSelected = { viewModel.setPreferredLanguage(it) },
                onAddMemoryFact = { viewModel.addMemoryFact(it) },
                onRemoveMemoryFact = { viewModel.removeMemoryFact(it) },
                onClearMemoryFacts = { viewModel.clearMemoryFacts() },
                onThemeChanged = { viewModel.setDarkTheme(it) },
                onAccentChanged = { viewModel.setAccentColor(it) },
                onVoiceSelected = { voice -> viewModel.setSelectedVoice(voice, preview = true) },
                onAutoSpeakChanged = { viewModel.setAutoSpeak(it) },
                onPreviewVoiceMessage = { voice, msg -> viewModel.previewVoicePersona(voice, msg) },
                onNotificationsChanged = { viewModel.setNotificationsEnabled(it) },
                onPersonaSelected = { viewModel.setPersona(it) },
                onClearOfflineCache = { viewModel.clearOfflineCache() },
                onClearChat = { viewModel.clearChat() },
                signedInEmail = signedInEmail,
                onSignInClick = if (!isSignedIn) onSignInClick else null,
                onSignOutClick = if (isSignedIn) onSignOutClick else null,
                onClose = { showSettingsScreen = false }
            )
        }

        // Listening Dialog with live partial transcript & EN/HI/UR language selector
        if (isListening) {
            VoiceListeningOverlay(
                accentOption = accentOption,
                preferredLanguage = preferredLanguage,
                partialText = partialSpeechText,
                onLanguageSelected = { newLang ->
                    viewModel.setPreferredLanguage(newLang, announce = false)
                    viewModel.voiceManager.startListening(language = newLang) { query ->
                        viewModel.onSpeechRecognized(query)
                    }
                },
                onUseCapturedText = {
                    viewModel.voiceManager.finishListeningAndUsePartial { query ->
                        viewModel.onSpeechRecognized(query)
                    }
                },
                onDismiss = {
                    viewModel.voiceManager.stopListening()
                    viewModel.setLiveMode(false)
                }
            )
        }

        // Message Action Popup (Pin/Unpin, Copy, Speak, Delete + Clear All Messages, New Neon Chat, Cancel)
        selectedMessageForPopup?.let { targetMessage ->
            MessageActionPopup(
                message = targetMessage,
                accentOption = accentOption,
                onTogglePin = {
                    viewModel.togglePin(targetMessage)
                    selectedMessageForPopup = null
                },
                onDelete = {
                    viewModel.deleteMessage(targetMessage.id)
                    selectedMessageForPopup = null
                },
                onCopy = {
                    clipboardManager.setText(AnnotatedString(targetMessage.text))
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Copied to clipboard!")
                    }
                    selectedMessageForPopup = null
                },
                onSpeak = {
                    viewModel.speakMessage(targetMessage)
                    selectedMessageForPopup = null
                },
                onClearAllMessages = {
                    viewModel.clearChat()
                    viewModel.clearSelectedImage()
                    viewModel.onInputChanged("")
                    selectedMessageForPopup = null
                },
                onNewChat = {
                    viewModel.clearChat()
                    viewModel.clearSelectedImage()
                    viewModel.onInputChanged("")
                    selectedMessageForPopup = null
                },
                onDismiss = {
                    selectedMessageForPopup = null
                }
            )
        }

        // Full-Screen Photo Viewer with Download to Gallery
        fullScreenImageUri?.let { uriString ->
            FullScreenImageViewer(
                imageUriString = uriString,
                accentOption = accentOption,
                onDownloadClick = { uri -> viewModel.savePhotoToGallery(uri) },
                onDismiss = { fullScreenImageUri = null }
            )
        }

        // Full-Screen Smart Square Lens Camera Overlay
        AnimatedVisibility(
            visible = showLiveCamera,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SmartSquareLensScreen(
                accentOption = accentOption,
                preferredLanguage = preferredLanguage,
                isBusy = isBotTyping,
                latestResult = latestLensResult,
                onAnalyzeCroppedFrame = { croppedBitmap, speakReply ->
                    viewModel.analyzeCameraFrame(
                        bitmap = croppedBitmap,
                        autoSpeak = speakReply,
                        onReplyReady = { reply -> latestLensResult = reply }
                    )
                },
                onStopSpeaking = { viewModel.voiceManager.stopSpeaking() },
                onClose = {
                    showLiveCamera = false
                    latestLensResult = null
                }
            )
        }
    }
}

@Composable
fun HeaderBar(
    accentOption: AccentColorOption = AccentColorOption.BLUE,
    preferredLanguage: AppLanguage = AppLanguage.AUTO,
    onMenuClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOnline = NetworkUtils.isOnline(LocalContext.current)

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left circular 3-dots menu button (opens slim Pinned side drawer)
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.testTag("menu_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, accentOption.primary.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Pinned chats menu",
                            tint = accentOption.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Center title + green/amber online status dot
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isOnline) OnlineGreen else OfflineAmber)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = buildString {
                            append(if (isOnline) "Online AI" else "Offline Cache")
                            if (preferredLanguage != AppLanguage.AUTO) {
                                append(" · Lang: ${preferredLanguage.displayName}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Right circular Settings gear button (opens full-screen Settings)
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("settings_menu_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, accentOption.primary.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = accentOption.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
    }
}

@Composable
private fun EmptyChatHeroGreeting(
    accountName: String,
    preferredLanguage: AppLanguage,
    modifier: Modifier = Modifier
) {
    val firstName = remember(accountName) {
        accountName.trim().substringBefore(" ").trim()
    }
    val greeting = if (firstName.isNotBlank()) {
        when (preferredLanguage) {
            AppLanguage.HINDI -> stringResource(R.string.hero_greeting_hi, firstName)
            AppLanguage.URDU -> stringResource(R.string.hero_greeting_ur, firstName)
            AppLanguage.ARABIC -> stringResource(R.string.hero_greeting_ar, firstName)
            else -> stringResource(R.string.hero_greeting_en, firstName)
        }
    } else {
        when (preferredLanguage) {
            AppLanguage.HINDI -> stringResource(R.string.hero_greeting_plain_hi)
            AppLanguage.URDU -> stringResource(R.string.hero_greeting_plain_ur)
            AppLanguage.ARABIC -> stringResource(R.string.hero_greeting_plain_ar)
            else -> stringResource(R.string.hero_greeting_plain_en)
        }
    }
    val headline = when (preferredLanguage) {
        AppLanguage.HINDI -> stringResource(R.string.hero_title_hi)
        AppLanguage.URDU -> stringResource(R.string.hero_title_ur)
        AppLanguage.ARABIC -> stringResource(R.string.hero_title_ar)
        else -> stringResource(R.string.hero_title_en)
    }
    val subtitle = when (preferredLanguage) {
        AppLanguage.HINDI -> stringResource(R.string.hero_subtitle_hi)
        AppLanguage.URDU -> stringResource(R.string.hero_subtitle_ur)
        AppLanguage.ARABIC -> stringResource(R.string.hero_subtitle_ar)
        else -> stringResource(R.string.hero_subtitle_en)
    }

    Box(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .testTag("hero_empty_greeting"),
        contentAlignment = Alignment.CenterStart
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("hero_greeting_name")
            )
            Text(
                text = headline,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("hero_greeting_title")
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("hero_greeting_subtitle")
            )
        }
    }
}

@Composable
fun VoiceListeningOverlay(
    accentOption: AccentColorOption = AccentColorOption.BLUE,
    preferredLanguage: AppLanguage = AppLanguage.AUTO,
    partialText: String = "",
    onLanguageSelected: (AppLanguage) -> Unit = {},
    onUseCapturedText: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val waveScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave"
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .padding(16.dp)
                .testTag("voice_listening_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 26.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Quick language selector right inside voice modal (Auto / EN / हिंदी / اردو)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = lang == preferredLanguage
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) accentOption.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) accentOption.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onLanguageSelected(lang) }
                                .testTag("voice_lang_${lang.id}")
                        ) {
                            Text(
                                text = lang.shortChip,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Box(
                    modifier = Modifier.size(104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(94.dp)
                            .scale(waveScale)
                            .clip(CircleShape)
                            .background(accentOption.primary.copy(alpha = 0.25f))
                    )
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(accentOption.gradient()),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = when (preferredLanguage) {
                        AppLanguage.HINDI -> "सुन रहा हूँ…"
                        AppLanguage.URDU -> "سن رہا ہوں…"
                        AppLanguage.ARABIC -> "جارٍ الاستماع…"
                        else -> stringResource(R.string.listening)
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (partialText.isNotBlank()) {
                        partialText
                    } else {
                        when (preferredLanguage) {
                            AppLanguage.HINDI -> "हिंदी में बोलिए (जैसे: \"लाल कार की फोटो बनाओ\")"
                            AppLanguage.URDU -> "اردو میں بولیں (مثلاً: \"سفید کار کی تصویر بنائیں\")"
                            AppLanguage.ARABIC -> "تحدث بوضوح باللغة العربية…"
                            else -> "Speak clearly in English, Hindi, Urdu or Arabic…"
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                    color = if (partialText.isNotBlank()) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (partialText.isNotBlank()) {
                        Button(
                            onClick = onUseCapturedText,
                            colors = ButtonDefaults.buttonColors(containerColor = accentOption.primary),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.testTag("use_voice_text_button")
                        ) {
                            Text("Use Text", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("stop_listening_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(NeonPink.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop listening",
                                tint = NeonPink,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
