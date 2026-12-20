package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.admin.AdminQuotaBounds
import com.example.admin.ManagedAccountStatus
import com.example.admin.ManagedUserAccount
import com.example.data.ADMIN_EMAIL
import com.example.data.FirestoreFeedbackItem
import com.example.data.checkAdminAccess
import com.example.ui.theme.AccentColorOption
import com.example.util.AppCheckStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun AdminControlSubPage(
    signedInEmail: String?,
    users: List<ManagedUserAccount>,
    liveFeedbackItems: List<FirestoreFeedbackItem>,
    firestoreErrorMessage: String?,
    appCheckStatus: AppCheckStatus,
    lastServiceDiagnostic: String?,
    accentOption: AccentColorOption,
    onRefreshLiveUsers: () -> Unit,
    onRefreshAppCheck: () -> Unit,
    onSaveDebugAppCheckToken: (String) -> Unit,
    onSyncUserLimits: (ManagedUserAccount, Int, Int, Int, ManagedAccountStatus) -> Unit
) {
    // Hard UI lock: only ayazbugti100@gmail.com may view or operate the Admin Control panel
    if (!checkAdminAccess(signedInEmail)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .testTag("admin_locked_panel"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Admin Locked",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Admin Access Locked",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Admin Panel सिर्फ $ADMIN_EMAIL पर खुलेगा।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Live Accounts, 1 = Live Like/Dislike Feed
    var searchQuery by remember { mutableStateOf("") }
    var editingUser by remember { mutableStateOf<ManagedUserAccount?>(null) }
    var showDebugTokenDialog by remember { mutableStateOf(false) }

    val filteredUsers = remember(users, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) users
        else users.filter {
            it.name.lowercase(Locale.ROOT).contains(q) ||
                it.email.lowercase(Locale.ROOT).contains(q)
        }
    }

    val redAlertCount = remember(users) { users.count { it.hasRedAlert } }

    val statusColor = when (appCheckStatus) {
        is AppCheckStatus.Valid -> Color(0xFF16A34A)
        is AppCheckStatus.Invalid -> Color(0xFFEF4444)
        AppCheckStatus.Checking -> accentOption.primary
        AppCheckStatus.Unknown -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val statusText = when (appCheckStatus) {
        is AppCheckStatus.Valid -> {
            val formatted = remember(appCheckStatus.expiresAtMillis) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(appCheckStatus.expiresAtMillis))
            }
            "Valid (expires $formatted)"
        }
        is AppCheckStatus.Invalid -> "Invalid"
        AppCheckStatus.Checking -> "Checking..."
        AppCheckStatus.Unknown -> {
            if (!lastServiceDiagnostic.isNullOrBlank() &&
                lastServiceDiagnostic.contains("App Check", ignoreCase = true)
            ) "Invalid" else "Tap Refresh to check"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_user_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            RoundedCornerShape(18.dp)
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live Accounts (${users.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = accentOption.primary
                            )
                            Text(
                                text = "कोई dummy यूज़र नहीं • सिर्फ असली Gmail sign-in सिंक होगा",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onRefreshLiveUsers,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("admin_refresh_live_btn")
                        ) {
                            Text("Refresh Live", fontSize = 12.sp, maxLines = 1)
                        }
                    }

                    if (redAlertCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFEF4444).copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Red Alert",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$redAlertCount Account Limit Over / Blocked",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF4444)
                                )
                            }
                        }
                    }

                    if (!firestoreErrorMessage.isNullOrBlank()) {
                        Text(
                            text = firestoreErrorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFEF4444)
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "App Check Token",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = statusColor,
                                        modifier = Modifier.testTag("admin_appcheck_status_text")
                                    )
                                }
                                if (appCheckStatus is AppCheckStatus.Checking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp,
                                        color = accentOption.primary
                                    )
                                }
                            }

                            val detailNote = when (appCheckStatus) {
                                is AppCheckStatus.Invalid -> appCheckStatus.message
                                AppCheckStatus.Unknown -> lastServiceDiagnostic
                                else -> null
                            }
                            if (!detailNote.isNullOrBlank()) {
                                Text(
                                    text = detailNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFEF4444)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onRefreshAppCheck,
                                    enabled = appCheckStatus !is AppCheckStatus.Checking,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = accentOption.primary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_refresh_token_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Refresh App Check Token",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Refresh Token", maxLines = 1, fontSize = 13.sp)
                                }

                                if (BuildConfig.DEBUG) {
                                    OutlinedButton(
                                        onClick = { showDebugTokenDialog = true },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("admin_debug_token_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Key,
                                            contentDescription = "Set Debug Token",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Debug Key", maxLines = 1, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = accentOption.primary,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Users (${users.size})") },
                    modifier = Modifier.testTag("admin_tab_users")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Feedback (${liveFeedbackItems.size})") },
                    modifier = Modifier.testTag("admin_tab_feedback")
                )
            }
        }

        if (selectedTab == 0) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("नाम या Gmail से खोजें...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search users"
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_search_input")
                )
            }

            if (filteredUsers.isEmpty()) {
                item {
                    EmptyAdminListCard(
                        message = if (users.isEmpty()) {
                            "अभी किसी ने अकाउंट नहीं बनाया है।"
                        } else {
                            "No matching Gmail accounts found."
                        }
                    )
                }
            } else {
                items(
                    items = filteredUsers,
                    key = { it.userId.ifBlank { "u_${it.id}" } }
                ) { user ->
                    ManagedUserCard(
                        user = user,
                        accentOption = accentOption,
                        onClick = { editingUser = user }
                    )
                }
            }
        } else {
            if (liveFeedbackItems.isEmpty()) {
                item {
                    EmptyAdminListCard(
                        message = "No Like or Dislike feedback reports received yet."
                    )
                }
            } else {
                items(
                    items = liveFeedbackItems,
                    key = { it.id.ifBlank { "${it.userId}_${it.messageId}" } }
                ) { feedback ->
                    LiveFeedbackCard(feedback = feedback)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    editingUser?.let { target ->
        EditUserLimitsDialog(
            user = target,
            accentOption = accentOption,
            onDismiss = { editingUser = null },
            onSave = { imgLimit, chatLimit, voiceLimit, status ->
                onSyncUserLimits(target, imgLimit, chatLimit, voiceLimit, status)
                editingUser = null
            }
        )
    }

    if (showDebugTokenDialog) {
        DebugTokenInputDialog(
            accentOption = accentOption,
            onDismiss = { showDebugTokenDialog = false },
            onSave = { token ->
                onSaveDebugAppCheckToken(token)
                showDebugTokenDialog = false
            }
        )
    }
}

@Composable
private fun EmptyAdminListCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun LiveFeedbackCard(feedback: FirestoreFeedbackItem) {
    val isLike = feedback.feedbackType.equals("like", ignoreCase = true)
    val badgeColor = if (isLike) Color(0xFF16A34A) else Color(0xFFEF4444)
    val timeText = remember(feedback.createdAt) {
        feedback.createdAt?.toDate()?.let {
            SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(it)
        } ?: "Just now"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_feedback_card_${feedback.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(
                    1.dp,
                    badgeColor.copy(alpha = 0.45f),
                    RoundedCornerShape(14.dp)
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isLike) Icons.Outlined.ThumbUp else Icons.Outlined.ThumbDown,
                        contentDescription = feedback.feedbackType,
                        tint = badgeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isLike) "LIKE" else "DISLIKE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor
                    )
                    Text(
                        text = "• ${feedback.userEmail.ifBlank { feedback.userName }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (feedback.userPrompt.isNotBlank()) {
                Text(
                    text = "Prompt: ${feedback.userPrompt}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "AI Reply: ${feedback.aiReply}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ManagedUserCard(
    user: ManagedUserAccount,
    accentOption: AccentColorOption,
    onClick: () -> Unit
) {
    val avatarBrush = remember(accentOption, user.hasRedAlert) {
        if (user.hasRedAlert) {
            Brush.linearGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C)))
        } else {
            Brush.linearGradient(listOf(accentOption.primary, Color(0xFF9333EA)))
        }
    }
    val isActive = user.status == ManagedAccountStatus.ACTIVE
    val borderColor = if (user.hasRedAlert) {
        Color(0xFFEF4444).copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }
    val badgeColor = if (!isActive || user.hasRedAlert) Color(0xFFEF4444) else Color(0xFF16A34A)
    var photoLoadFailed by remember(user.photoUrl) { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("admin_user_card_${user.userId}"),
        shape = RoundedCornerShape(14.dp),
        color = if (user.hasRedAlert) {
            Color(0xFFEF4444).copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(avatarBrush)
                        .border(1.5.dp, accentOption.primary.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (user.photoUrl.isNotBlank() && !photoLoadFailed) {
                        AsyncImage(
                            model = user.photoUrl,
                            contentDescription = "${user.name} avatar",
                            contentScale = ContentScale.Crop,
                            onError = { photoLoadFailed = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = user.name.firstOrNull()?.uppercase() ?: "G",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val badgeText = when {
                        !isActive -> "BLOCKED"
                        user.hasRedAlert -> "LIMIT OVER"
                        else -> "ACTIVE"
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "फोटो: ${user.imageUsed}/${user.imageLimit}",
                    fontSize = 12.sp,
                    color = if (user.isImageLimitReached) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "चैट: ${user.chatUsed}/${user.chatLimit}",
                    fontSize = 12.sp,
                    color = if (user.isChatLimitReached) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "वॉइस: ${user.voiceLimitMinutes}m",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EditUserLimitsDialog(
    user: ManagedUserAccount,
    accentOption: AccentColorOption,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int, ManagedAccountStatus) -> Unit
) {
    var imageLimitText by remember(user.userId) { mutableStateOf(user.imageLimit.toString()) }
    var chatLimitText by remember(user.userId) { mutableStateOf(user.chatLimit.toString()) }
    var voiceLimitText by remember(user.userId) { mutableStateOf(user.voiceLimitMinutes.toString()) }
    var status by remember(user.userId) { mutableStateOf(user.status) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = user.name, fontWeight = FontWeight.Bold)
                Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = imageLimitText,
                    onValueChange = { imageLimitText = it.filter(Char::isDigit) },
                    label = { Text("Image Limit (जैसे 20 या 30)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_image_limit")
                )
                OutlinedTextField(
                    value = chatLimitText,
                    onValueChange = { chatLimitText = it.filter(Char::isDigit) },
                    label = { Text("Chat Limit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_chat_limit")
                )
                OutlinedTextField(
                    value = voiceLimitText,
                    onValueChange = { voiceLimitText = it.filter(Char::isDigit) },
                    label = { Text("Voice Limit (मिनट)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_voice_limit")
                )
                Text(
                    text = "अकाउंट स्टेटस",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = status == ManagedAccountStatus.ACTIVE,
                        onClick = { status = ManagedAccountStatus.ACTIVE },
                        label = { Text("Active (चालू)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_status_active_chip")
                    )
                    FilterChip(
                        selected = status == ManagedAccountStatus.BLOCKED,
                        onClick = { status = ManagedAccountStatus.BLOCKED },
                        label = { Text("Blocked (बंद)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_status_blocked_chip")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val img = (imageLimitText.toIntOrNull() ?: 0).coerceIn(0, AdminQuotaBounds.MAX_IMAGE_LIMIT)
                    val chat = (chatLimitText.toIntOrNull() ?: 0).coerceIn(0, AdminQuotaBounds.MAX_CHAT_LIMIT)
                    val voice = (voiceLimitText.toIntOrNull() ?: 0).coerceIn(0, AdminQuotaBounds.MAX_VOICE_LIMIT_MINUTES)
                    onSave(img, chat, voice, status)
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentOption.primary),
                modifier = Modifier.testTag("admin_save_limits_btn")
            ) {
                Text("Sync Limit")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("admin_cancel_limits_btn")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun DebugTokenInputDialog(
    accentOption: AccentColorOption,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var tokenInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set App Check Debug Token") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste a debug token registered in Firebase Console > App Check. This does not bypass server verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("Registered debug token") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_debug_token_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(tokenInput.trim()) },
                enabled = tokenInput.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accentOption.primary),
                modifier = Modifier.testTag("admin_save_debug_token_btn")
            ) {
                Text("Save & Check")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
