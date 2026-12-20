package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.admin.ManagedAccountStatus
import com.example.admin.ManagedUserAccount
import com.example.data.AppLanguage
import com.example.data.BillingStatus
import com.example.data.FirestoreFeedbackItem
import com.example.data.FirestoreUserQuota
import com.example.data.MAX_GENERATED_PHOTOS
import com.example.data.NomiPersona
import com.example.data.checkAdminAccess
import com.example.ui.theme.AccentColorOption
import com.example.util.AppCheckStatus
import com.example.voice.NomiVoice
import androidx.compose.material.icons.outlined.Language

private enum class SettingsPage(val title: String) {
    MAIN("Settings"),
    ACCOUNT("Account"),
    ABOUT("About"),
    THEME("Theme"),
    LANGUAGE("Language"),
    BUTTON_COLOR("Button Color"),
    PERSONALIZE("Customize & Memory"),
    USAGE("Usage and limits"),
    ADMIN_CONTROL("Admin Control"),
    NOTIFICATIONS("Notifications"),
    VOICE("Voice"),
    SECURITY("Security and login"),
    STORAGE("Storage"),
    PRIVACY("Privacy center"),
    HISTORY("History and data"),
    ADS("Ads controls")
}

@Composable
fun SettingsScreen(
    accountName: String,
    memoryFacts: List<String>,
    preferredLanguage: AppLanguage = AppLanguage.AUTO,
    isDarkTheme: Boolean,
    accentOption: AccentColorOption,
    selectedVoice: NomiVoice,
    isAutoSpeakEnabled: Boolean,
    notificationsEnabled: Boolean,
    currentPersona: NomiPersona,
    totalMessagesCount: Int,
    totalPromptsCount: Int = 0,
    pinnedMessagesCount: Int,
    cachedAnswersCount: Int,
    generatedPhotosCount: Int = 0,
    billingStatus: BillingStatus = BillingStatus.UNVERIFIED,
    lastServiceDiagnostic: String? = null,
    currentUserQuota: FirestoreUserQuota? = null,
    managedUsers: List<ManagedUserAccount> = emptyList(),
    liveFeedbackItems: List<FirestoreFeedbackItem> = emptyList(),
    adminFirestoreError: String? = null,
    appCheckStatus: AppCheckStatus = AppCheckStatus.Unknown,
    onRefreshLiveUsers: () -> Unit = {},
    onRefreshAppCheck: () -> Unit = {},
    onSaveDebugAppCheckToken: (String) -> Unit = {},
    onSyncManagedUserLimits: (ManagedUserAccount, Int, Int, Int, ManagedAccountStatus) -> Unit = { _, _, _, _, _ -> },
    onAccountNameChanged: (String) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit = {},
    onAddMemoryFact: (String) -> Unit,
    onRemoveMemoryFact: (String) -> Unit,
    onClearMemoryFacts: () -> Unit,
    onThemeChanged: (Boolean) -> Unit,
    onAccentChanged: (AccentColorOption) -> Unit,
    onVoiceSelected: (NomiVoice) -> Unit,
    onAutoSpeakChanged: (Boolean) -> Unit,
    onPreviewVoiceMessage: (NomiVoice, String) -> String = { voice, msg -> "[${voice.displayName}] ${msg.trim()}" },
    onNotificationsChanged: (Boolean) -> Unit,
    onPersonaSelected: (NomiPersona) -> Unit,
    onClearOfflineCache: () -> Unit,
    onClearChat: () -> Unit,
    signedInEmail: String? = null,
    onSignInClick: (() -> Unit)? = null,
    onSignOutClick: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    var activePage by remember { mutableStateOf(SettingsPage.MAIN) }
    var searchQuery by remember { mutableStateOf("") }
    val isAdmin = remember(signedInEmail) { checkAdminAccess(signedInEmail) }

    if (!isAdmin && activePage == SettingsPage.ADMIN_CONTROL) {
        activePage = SettingsPage.MAIN
    }

    BackHandler {
        if (activePage == SettingsPage.MAIN) onClose()
        else activePage = SettingsPage.MAIN
    }

    val initials = remember(accountName) {
        accountName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "U" }
    }

    val q = searchQuery.trim().lowercase()
    fun matches(vararg labels: String): Boolean {
        return q.isEmpty() || labels.any { it.lowercase().contains(q) }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_full_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar: Back returns to MAIN Settings or closes Settings; Info opens full-screen About page
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (activePage == SettingsPage.MAIN) onClose()
                        else activePage = SettingsPage.MAIN
                    },
                    modifier = Modifier.testTag("settings_back_btn")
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
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = accentOption.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = activePage.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (activePage == SettingsPage.MAIN) {
                    IconButton(
                        onClick = { activePage = SettingsPage.ABOUT },
                        modifier = Modifier.testTag("settings_info_btn")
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
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "About Neon Chat",
                                tint = accentOption.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            // Full-screen crossfade between MAIN settings list and every dedicated full-screen page
            Crossfade(
                targetState = activePage,
                modifier = Modifier.weight(1f),
                label = "settings_page_crossfade"
            ) { page ->
                if (page == SettingsPage.ADMIN_CONTROL) {
                    AdminControlSubPage(
                        signedInEmail = signedInEmail,
                        users = managedUsers,
                        liveFeedbackItems = liveFeedbackItems,
                        firestoreErrorMessage = adminFirestoreError,
                        appCheckStatus = appCheckStatus,
                        lastServiceDiagnostic = lastServiceDiagnostic,
                        accentOption = accentOption,
                        onRefreshLiveUsers = onRefreshLiveUsers,
                        onRefreshAppCheck = onRefreshAppCheck,
                        onSaveDebugAppCheckToken = onSaveDebugAppCheckToken,
                        onSyncUserLimits = onSyncManagedUserLimits
                    )
                } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (page) {
                        SettingsPage.MAIN -> {
                            // Card 1: Account & Switch account
                            val showAccount = matches("account", accountName)
                            val showSwitch = matches("switch account", "google", "profile")
                            if (showAccount || showSwitch) {
                                FullScreenCard {
                                    if (showAccount) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { activePage = SettingsPage.ACCOUNT }
                                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                                .testTag("settings_account_row"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(accentOption.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = initials,
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Text(
                                                text = "Account",
                                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = accountName.ifBlank { "Guest" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    if (showAccount && showSwitch) SettingsDivider()
                                    if (showSwitch) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.SwapHoriz,
                                            title = "Switch account",
                                            trailingText = "Profile",
                                            onClick = { activePage = SettingsPage.ACCOUNT },
                                            testTag = "settings_switch_account_row"
                                        )
                                    }
                                }
                            }

                            // Card 2: About, Theme (opens full screen), Language, Button Color (opens full screen with 14 colors — NO inline swatches)
                            val showAbout = matches("about", "developer", "ayaz bugti", "creator", "neon chat")
                            val showTheme = matches("theme", "light", "black", "dark")
                            val showLanguage = matches("language", "hindi", "urdu", "arabic", "english", "हिंदी", "اردو", "العربية")
                            val showColor = matches("button color", "send", "voice color", "palette", "accent", "color")
                            if (showAbout || showTheme || showLanguage || showColor) {
                                FullScreenCard {
                                    if (showAbout) {
                                        SettingsNavRow(
                                            icon = Icons.Default.Person,
                                            title = "About",
                                            trailingText = "Developer",
                                            onClick = { activePage = SettingsPage.ABOUT },
                                            testTag = "settings_about_ayaz_row"
                                        )
                                    }
                                    if (showAbout && (showTheme || showLanguage || showColor)) SettingsDivider()
                                    if (showTheme) {
                                        SettingsNavRow(
                                            icon = if (isDarkTheme) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                                            title = "Theme",
                                            trailingText = if (isDarkTheme) "Black" else "Light",
                                            onClick = { activePage = SettingsPage.THEME },
                                            testTag = "settings_theme_row"
                                        )
                                    }
                                    if (showTheme && (showLanguage || showColor)) SettingsDivider()
                                    if (showLanguage) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.Language,
                                            title = "Language",
                                            trailingText = preferredLanguage.nativeLabel,
                                            onClick = { activePage = SettingsPage.LANGUAGE },
                                            testTag = "settings_language_row"
                                        )
                                    }
                                    if (showLanguage && showColor) SettingsDivider()
                                    if (showColor) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.Palette,
                                            title = "Send & Voice Button Color",
                                            trailingText = accentOption.label,
                                            onClick = { activePage = SettingsPage.BUTTON_COLOR },
                                            testTag = "settings_button_color_row"
                                        )
                                    }
                                }
                            }

                            // Card 3: Customize & Memory, Usage, Notifications, Voice — every row opens a full-screen page
                            val showPersonality = matches("customize", "personality", "persona", "memory", currentPersona.title)
                            val showUsage = matches("usage", "limits", "stats")
                            val showAdmin = isAdmin && matches("admin", "gmail", "quota", "app check", "token", "users", "feedback")
                            val showNotif = matches("notifications", "alerts", "feedback")
                            val showVoice = matches(
                                "voice", "persona", "7 voice", "auto-speak",
                                "child", "elder", "young", "doctor", "teacher", "host",
                                "बच्चा", "बूढ़ा", "जवान", "डॉक्टर", "टीचर", "होस्ट"
                            )
                            if (showPersonality || showUsage || showAdmin || showNotif || showVoice) {
                                FullScreenCard {
                                    if (showPersonality) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.Psychology,
                                            title = "Customize Neon Chat",
                                            trailingText = currentPersona.title.substringBefore(" "),
                                            onClick = { activePage = SettingsPage.PERSONALIZE },
                                            testTag = "settings_persona_row"
                                        )
                                    }
                                    if (showPersonality && (showUsage || showAdmin || showNotif || showVoice)) SettingsDivider()
                                    if (showUsage) {
                                        val activeUsed = currentUserQuota?.imageUsed?.toInt() ?: generatedPhotosCount
                                        val activeLimit = currentUserQuota?.imageLimit?.toInt() ?: MAX_GENERATED_PHOTOS
                                        SettingsNavRow(
                                            icon = Icons.Outlined.DataUsage,
                                            title = "Usage and limits",
                                            trailingText = "$activeUsed/$activeLimit imgs",
                                            onClick = { activePage = SettingsPage.USAGE },
                                            testTag = "settings_usage_row"
                                        )
                                    }
                                    if (showUsage && (showAdmin || showNotif || showVoice)) SettingsDivider()
                                    if (showAdmin) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.SupervisorAccount,
                                            title = "Admin Control",
                                            trailingText = "${managedUsers.size} users",
                                            onClick = { activePage = SettingsPage.ADMIN_CONTROL },
                                            testTag = "settings_admin_control_row"
                                        )
                                    }
                                    if (showAdmin && (showNotif || showVoice)) SettingsDivider()
                                    if (showNotif) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.Notifications,
                                            title = "Notifications",
                                            trailingText = if (notificationsEnabled) "On" else "Off",
                                            onClick = { activePage = SettingsPage.NOTIFICATIONS },
                                            testTag = "settings_notifications_row"
                                        )
                                    }
                                    if (showNotif && showVoice) SettingsDivider()
                                    if (showVoice) {
                                        SettingsNavRow(
                                            icon = Icons.Default.GraphicEq,
                                            title = "7 Voice Personas",
                                            trailingText = selectedVoice.displayName,
                                            onClick = { activePage = SettingsPage.VOICE },
                                            testTag = "settings_voice_row"
                                        )
                                    }
                                }
                            }

                            // Card 4: Security, Storage, Privacy, History & Data, Ads Controls
                            val showSecurity = matches("security", "login", "app check")
                            val showStorage = matches("storage", "cache", "offline")
                            val showPrivacy = matches("privacy", "safety", "wellbeing")
                            val showHistory = matches("history", "data", "clear chat", "delete")
                            val showAds = matches("ads", "controls")
                            if (showSecurity || showStorage || showPrivacy || showHistory || showAds) {
                                FullScreenCard {
                                    if (showSecurity) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.Lock,
                                            title = "Security and login",
                                            trailingText = "Protected",
                                            onClick = { activePage = SettingsPage.SECURITY },
                                            testTag = "settings_security_row"
                                        )
                                    }
                                    if (showSecurity && (showStorage || showPrivacy || showHistory || showAds)) SettingsDivider()
                                    if (showStorage) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.Storage,
                                            title = "Storage",
                                            trailingText = "$cachedAnswersCount cached",
                                            onClick = { activePage = SettingsPage.STORAGE },
                                            testTag = "settings_storage_row"
                                        )
                                    }
                                    if (showStorage && (showPrivacy || showHistory || showAds)) SettingsDivider()
                                    if (showPrivacy) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.Security,
                                            title = "Privacy center",
                                            onClick = { activePage = SettingsPage.PRIVACY },
                                            testTag = "settings_privacy_row"
                                        )
                                    }
                                    if (showPrivacy && (showHistory || showAds)) SettingsDivider()
                                    if (showHistory) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.History,
                                            title = "History and data",
                                            trailingText = "Manage",
                                            onClick = { activePage = SettingsPage.HISTORY },
                                            testTag = "settings_history_row"
                                        )
                                    }
                                    if (showHistory && showAds) SettingsDivider()
                                    if (showAds) {
                                        SettingsNavRow(
                                            icon = Icons.Outlined.Campaign,
                                            title = "Ads controls",
                                            trailingText = "Ad-free",
                                            onClick = { activePage = SettingsPage.ADS },
                                            testTag = "settings_ads_row"
                                        )
                                    }
                                }
                            }
                        }

                        SettingsPage.ACCOUNT -> AccountSubPage(
                            accountName = accountName,
                            accentOption = accentOption,
                            initials = initials,
                            signedInEmail = signedInEmail,
                            onSignInClick = onSignInClick?.let { callback ->
                                {
                                    onClose()
                                    callback()
                                }
                            },
                            onSignOutClick = onSignOutClick,
                            onAccountNameChanged = onAccountNameChanged
                        )

                        SettingsPage.THEME -> ThemeSubPage(
                            isDarkTheme = isDarkTheme,
                            accentOption = accentOption,
                            onThemeChanged = onThemeChanged
                        )

                        SettingsPage.LANGUAGE -> LanguageSubPage(
                            preferredLanguage = preferredLanguage,
                            accentOption = accentOption,
                            onLanguageSelected = onLanguageSelected
                        )

                        SettingsPage.BUTTON_COLOR -> ButtonColorSubPage(
                            accentOption = accentOption,
                            onAccentChanged = onAccentChanged
                        )

                        SettingsPage.VOICE -> VoiceSubPage(
                            selectedVoice = selectedVoice,
                            isAutoSpeakEnabled = isAutoSpeakEnabled,
                            accentOption = accentOption,
                            onVoiceSelected = onVoiceSelected,
                            onAutoSpeakChanged = onAutoSpeakChanged,
                            onPreviewVoiceMessage = onPreviewVoiceMessage
                        )

                        SettingsPage.PERSONALIZE -> PersonalizeAndMemorySubPage(
                            currentPersona = currentPersona,
                            accountName = accountName,
                            memoryFacts = memoryFacts,
                            accentOption = accentOption,
                            onPersonaSelected = onPersonaSelected,
                            onAddMemoryFact = onAddMemoryFact,
                            onRemoveMemoryFact = onRemoveMemoryFact,
                            onClearMemoryFacts = onClearMemoryFacts
                        )

                        SettingsPage.NOTIFICATIONS -> NotificationsSubPage(
                            notificationsEnabled = notificationsEnabled,
                            accentOption = accentOption,
                            onNotificationsChanged = onNotificationsChanged
                        )

                        SettingsPage.USAGE -> UsageSubPage(
                            totalMessagesCount = totalMessagesCount,
                            totalPromptsCount = totalPromptsCount,
                            pinnedMessagesCount = pinnedMessagesCount,
                            cachedAnswersCount = cachedAnswersCount,
                            memoryFactsCount = memoryFacts.size,
                            generatedPhotosCount = generatedPhotosCount,
                            billingStatus = billingStatus,
                            lastServiceDiagnostic = lastServiceDiagnostic,
                            currentUserQuota = currentUserQuota,
                            signedInEmail = signedInEmail,
                            isAdmin = isAdmin,
                            appCheckStatus = appCheckStatus,
                            onRefreshAppCheck = onRefreshAppCheck,
                            onOpenAdminControl = { if (isAdmin) activePage = SettingsPage.ADMIN_CONTROL },
                            accentOption = accentOption
                        )

                        SettingsPage.ADMIN_CONTROL -> Unit

                        SettingsPage.ABOUT -> InfoDetailSubPage(
                            heading = "About",
                            bodyParagraphs = listOf(
                                "Developer: Ayaz Bugti",
                                "Neon Chat is a fast, personal AI companion.",
                                "It supports live Gemini text answers and photo creation through Firebase AI Logic with App Check, persistent memory for your name and preferences, local offline caching, 7 voices, 14 global button colors, pinned messages, and Light / pure Black themes."
                            ),
                            accentOption = accentOption
                        )

                        SettingsPage.SECURITY -> InfoDetailSubPage(
                            heading = "Protected by Google Sign-In & App Check",
                            bodyParagraphs = listOf(
                                "Account sign-in uses Google Sign-In via Jetpack Credential Manager and Firebase Authentication.",
                                "All cloud AI requests use Firebase App Check attestation instead of embedding private API keys in the app.",
                                "Active profile: ${accountName.ifBlank { "Guest" }}." + if (!signedInEmail.isNullOrBlank()) " ($signedInEmail)" else ""
                            ),
                            accentOption = accentOption
                        )

                        SettingsPage.PRIVACY -> InfoDetailSubPage(
                            heading = "Your data stays yours",
                            bodyParagraphs = listOf(
                                "Your chat history, pinned messages, persistent memory notes, offline cache, voice preset, button color, and theme are stored privately on your device inside Room and SharedPreferences.",
                                "You can inspect or delete memory notes, offline cache, or chat history anytime from Settings."
                            ),
                            accentOption = accentOption
                        )

                        SettingsPage.ADS -> InfoDetailSubPage(
                            heading = "Completely Ad-Free",
                            bodyParagraphs = listOf(
                                "Neon Chat contains no advertising SDKs, banners, or third-party tracking.",
                                "Enjoy clean, uninterrupted conversations."
                            ),
                            accentOption = accentOption
                        )

                        SettingsPage.STORAGE -> DestructiveActionSubPage(
                            title = "Offline Answer Cache",
                            description = "Saved answers let Neon Chat reply instantly even when your internet is disconnected.",
                            statLabel = "Cached answers",
                            statValue = "$cachedAnswersCount items",
                            buttonLabel = "Clear Offline Cache",
                            accentOption = accentOption,
                            onConfirmAction = onClearOfflineCache
                        )

                        SettingsPage.HISTORY -> DestructiveActionSubPage(
                            title = "Conversation History",
                            description = "Removing your chat history clears all messages and pins from this device while keeping your saved preferences.",
                            statLabel = "Total messages",
                            statValue = "$totalMessagesCount messages",
                            buttonLabel = "Clear Chat History",
                            accentOption = accentOption,
                            onConfirmAction = onClearChat
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }
                }
            }

            // Bottom pinned Search Bar shown on the MAIN Settings page
            if (activePage == SettingsPage.MAIN) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search settings",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 15.sp
                                )
                            },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = accentOption.primary,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_search_input")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(start = 52.dp)
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}
