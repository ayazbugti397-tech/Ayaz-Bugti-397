package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.BillingStatus
import com.example.data.MAX_GENERATED_PHOTOS
import com.example.data.NomiPersona
import com.example.ui.theme.AccentColorOption
import com.example.ui.theme.NeonPink
import com.example.voice.NomiVoice

@Composable
internal fun FullScreenCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
internal fun AccountSubPage(
    accountName: String,
    accentOption: AccentColorOption,
    initials: String,
    signedInEmail: String? = null,
    onSignInClick: (() -> Unit)? = null,
    onSignOutClick: (() -> Unit)? = null,
    onAccountNameChanged: (String) -> Unit
) {
    var customName by remember(accountName) { mutableStateOf(accountName) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FullScreenCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(accentOption.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = accountName.ifBlank { "Guest" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (!signedInEmail.isNullOrBlank()) {
                            "Google • $signedInEmail"
                        } else {
                            "Sign in with Google or set your display name below"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        FullScreenCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Display name",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_custom_name_input")
                )
                Button(
                    onClick = { onAccountNameChanged(customName) },
                    colors = ButtonDefaults.buttonColors(containerColor = accentOption.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("account_save_name_btn")
                ) {
                    Text("Save Name", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (onSignOutClick != null || onSignInClick != null) {
            FullScreenCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Google Account Session",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (onSignOutClick != null) {
                        Text(
                            text = "Sign out to switch Google accounts on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onSignOutClick,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NeonPink.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("account_sign_out_btn")
                        ) {
                            Text(
                                text = "Sign out",
                                color = NeonPink,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (onSignInClick != null) {
                        Text(
                            text = "Sign in with Google to display and sync your Google account name.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onSignInClick,
                            colors = ButtonDefaults.buttonColors(containerColor = accentOption.primary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("account_sign_in_btn")
                        ) {
                            Text(
                                text = "Sign in with Google",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ThemeSubPage(
    isDarkTheme: Boolean,
    accentOption: AccentColorOption,
    onThemeChanged: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FullScreenCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp)
                    .testTag("theme_toggle_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentOption.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                        contentDescription = null,
                        tint = accentOption.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isDarkTheme) "Black Theme Active" else "Light Theme Active",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Toggle between clean Light and pure Black mode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isDarkTheme,
                    onCheckedChange = onThemeChanged,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accentOption.primary
                    ),
                    modifier = Modifier.testTag("theme_page_switch")
                )
            }
        }

        // Visual selector cards for Light vs Black
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ThemePreviewCard(
                title = "Light Theme",
                subtitle = "Bright & minimal",
                selected = !isDarkTheme,
                previewBg = Color(0xFFF4F7FB),
                previewSurface = Color(0xFFFFFFFF),
                previewText = Color(0xFF111827),
                accentColor = accentOption.primary,
                onClick = { onThemeChanged(false) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("theme_select_light")
            )
            ThemePreviewCard(
                title = "Black Theme",
                subtitle = "Rainbow bar ring",
                selected = isDarkTheme,
                previewBg = Color(0xFF050505),
                previewSurface = Color(0xFF15151A),
                previewText = Color(0xFFF5F5F7),
                accentColor = accentOption.primary,
                onClick = { onThemeChanged(true) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("theme_select_black")
            )
        }
    }
}

@Composable
private fun ThemePreviewCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    previewBg: Color,
    previewSurface: Color,
    previewText: Color,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.5.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(previewBg)
                    .padding(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .width(64.dp)
                        .height(20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(22.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(previewSurface)
                ) {
                    Text(
                        text = "Aa",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = previewText,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 10.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ButtonColorSubPage(
    accentOption: AccentColorOption,
    onAccentChanged: (AccentColorOption) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Live preview card demonstrating that ALL buttons update together
        FullScreenCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Live button preview (${accentOption.label})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accentOption.primary.copy(alpha = 0.14f))
                            .border(1.5.dp, accentOption.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = accentOption.primary)
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accentOption.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = null, tint = Color.White)
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accentOption.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White)
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = accentOption.primary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Action Button", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        }
                    }
                }
            }
        }

        FullScreenCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Choose from ${AccentColorOption.entries.size} colors",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Updates Send, Voice, +, Drawer, Action, and Settings buttons across the whole app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentColorOption.entries.forEach { option ->
                        val isSelected = option == accentOption
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) option.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) option.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .clickable { onAccentChanged(option) }
                                .testTag("accent_option_${option.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(option.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = option.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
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
internal fun VoiceSubPage(
    selectedVoice: NomiVoice,
    isAutoSpeakEnabled: Boolean,
    accentOption: AccentColorOption,
    onVoiceSelected: (NomiVoice) -> Unit,
    onAutoSpeakChanged: (Boolean) -> Unit,
    onPreviewVoiceMessage: (NomiVoice, String) -> String = { voice, msg ->
        val clean = msg.trim().ifBlank { "नमस्ते" }
        "[${voice.displayName}] \"$clean\""
    }
) {
    var testInput by remember { mutableStateOf("") }
    var testReply by remember { mutableStateOf("यहाँ किरदार का बोलने का प्रिव्यू दिखेगा। ऊपर कोई भी किरदार चुनकर चैट में भी असली AI से उसी अंदाज़ में बात करें।") }
    val personaRows = remember { NomiVoice.entries.chunked(2) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FullScreenCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Speak replies",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "OFF होने पर सिर्फ स्पीकर बटन टैप करने पर बोलेगा",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isAutoSpeakEnabled,
                    onCheckedChange = onAutoSpeakChanged,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accentOption.primary
                    ),
                    modifier = Modifier.testTag("voice_page_autospeak_switch")
                )
            }
        }

        FullScreenCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "7 Voice Personas (अलग आवाज़ + अलग बात)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                Text(
                    text = "किरदार चुनते ही आवाज़ (Pitch/Rate) और AI का बात करने का अंदाज़ दोनों बदल जाएंगे।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                personaRows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { voice ->
                            val selected = voice == selectedVoice
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) accentOption.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) accentOption.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onVoiceSelected(voice) }
                                    .testTag("voice_7_option_${voice.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = voice.displayName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (selected) accentOption.primary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) accentOption.primary else MaterialTheme.colorScheme.surface
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (selected) Icons.Default.Check else Icons.Default.PlayArrow,
                                                contentDescription = if (selected) "Selected" else "Select and preview voice",
                                                tint = if (selected) Color.White else accentOption.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = voice.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Pitch ${voice.pitch} · Rate ${voice.rate}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) accentOption.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        FullScreenCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "चुना गया किरदार: ${selectedVoice.displayName} | Pitch: ${selectedVoice.pitch} | Rate: ${selectedVoice.rate}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accentOption.primary,
                    modifier = Modifier.testTag("voice_persona_active_label")
                )
                Text(
                    text = "AI स्टाइल: ${selectedVoice.systemPrompt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = testInput,
                    onValueChange = { testInput = it },
                    placeholder = {
                        Text("कुछ लिखें — उसी किरदार की आवाज़ और स्टाइल में बोलकर सुनें...")
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_persona_test_input")
                )
                Button(
                    onClick = {
                        testReply = onPreviewVoiceMessage(selectedVoice, testInput)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentOption.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_persona_test_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("बोलकर जवाब दें", fontWeight = FontWeight.Bold)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = testReply,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(12.dp)
                            .testTag("voice_persona_reply_box")
                    )
                }
            }
        }
    }
}

@Composable
internal fun PersonalizeAndMemorySubPage(
    currentPersona: NomiPersona,
    accountName: String,
    memoryFacts: List<String>,
    accentOption: AccentColorOption,
    onPersonaSelected: (NomiPersona) -> Unit,
    onAddMemoryFact: (String) -> Unit,
    onRemoveMemoryFact: (String) -> Unit,
    onClearMemoryFacts: () -> Unit
) {
    var newFact by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FullScreenCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "AI Personality",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                NomiPersona.entries.forEach { persona ->
                    val selected = persona == currentPersona
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accentOption.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) accentOption.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPersonaSelected(persona) }
                            .testTag("persona_option_${persona.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = persona.title,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = persona.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = accentOption.primary)
                            }
                        }
                    }
                }
            }
        }

        // Persistent Memory Section
        FullScreenCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Persistent Memory",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (accountName.isNotBlank()) {
                        "Active name remembered: $accountName"
                    } else {
                        "No display name saved yet. Sign in with Google or set one in Account."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = accentOption.primary,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newFact,
                        onValueChange = { newFact = it },
                        placeholder = { Text("Add something to remember...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("memory_add_input")
                    )
                    Button(
                        onClick = {
                            if (newFact.isNotBlank()) {
                                onAddMemoryFact(newFact)
                                newFact = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentOption.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("memory_add_btn")
                    ) {
                        Text("Save", color = Color.White)
                    }
                }

                if (memoryFacts.isEmpty()) {
                    Text(
                        text = "No extra memory notes yet. Say \"remember that...\" in chat or add one above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    memoryFacts.forEach { fact ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = fact,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onRemoveMemoryFact(fact) }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove memory",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onClearMemoryFacts,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Clear All Memory Notes", color = NeonPink)
                    }
                }
            }
        }
    }
}

@Composable
internal fun NotificationsSubPage(
    notificationsEnabled: Boolean,
    accentOption: AccentColorOption,
    onNotificationsChanged: (Boolean) -> Unit
) {
    FullScreenCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = null,
                tint = accentOption.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "In-app feedback alerts",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Show toast notices when pinning, saving memory, or switching presets",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = notificationsEnabled,
                onCheckedChange = onNotificationsChanged,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accentOption.primary
                ),
                modifier = Modifier.testTag("notifications_page_switch")
            )
        }
    }
}

@Composable
internal fun InfoDetailSubPage(
    heading: String,
    bodyParagraphs: List<String>,
    accentOption: AccentColorOption
) {
    FullScreenCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accentOption.primary
            )
            bodyParagraphs.forEach { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
internal fun LanguageSubPage(
    preferredLanguage: AppLanguage,
    accentOption: AccentColorOption,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FullScreenCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Conversation & Voice Language",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "You can also say \"Hindi mein baat karo\", \"Speak in English\", or \"اردو میں بات کرو\" directly in chat or voice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == preferredLanguage
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accentOption.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) accentOption.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLanguageSelected(lang) }
                            .testTag("settings_lang_option_${lang.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${lang.displayName} (${lang.nativeLabel})",
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Speech locale: ${lang.speechLocaleTag}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = accentOption.primary,
                                    modifier = Modifier.size(20.dp)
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
internal fun UsageSubPage(
    totalMessagesCount: Int,
    totalPromptsCount: Int = 0,
    pinnedMessagesCount: Int,
    cachedAnswersCount: Int,
    memoryFactsCount: Int,
    generatedPhotosCount: Int,
    billingStatus: BillingStatus = BillingStatus.UNVERIFIED,
    lastServiceDiagnostic: String? = null,
    currentUserQuota: com.example.data.FirestoreUserQuota? = null,
    signedInEmail: String? = null,
    isAdmin: Boolean = false,
    appCheckStatus: com.example.util.AppCheckStatus = com.example.util.AppCheckStatus.Unknown,
    onRefreshAppCheck: () -> Unit = {},
    onOpenAdminControl: () -> Unit = {},
    accentOption: AccentColorOption
) {
    val activeImageUsed = currentUserQuota?.imageUsed?.toInt() ?: generatedPhotosCount
    val activeImageLimit = currentUserQuota?.imageLimit?.toInt() ?: MAX_GENERATED_PHOTOS
    val remaining = (activeImageLimit - activeImageUsed).coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FullScreenCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (currentUserQuota != null) {
                    val statusColor = if (currentUserQuota.isBlocked) NeonPink else Color(0xFF16A34A)
                    StatRow(
                        "Account status",
                        if (currentUserQuota.isBlocked) "Blocked" else "Active",
                        statusColor
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    StatRow(
                        "Chat quota",
                        "${currentUserQuota.chatUsed} / ${currentUserQuota.chatLimit}",
                        if (currentUserQuota.isChatLimitReached) NeonPink else accentOption.primary
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                } else {
                    val syncText = if (signedInEmail.isNullOrBlank()) {
                        "Guest (sign in to sync)"
                    } else {
                        "Syncing profile..."
                    }
                    StatRow("Cloud quota sync", syncText, accentOption.primary)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
                StatRow("Eligible prompts sent", totalPromptsCount.toString(), accentOption.primary)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                StatRow(
                    "Image quota used",
                    "$activeImageUsed / $activeImageLimit ($remaining left)",
                    if (currentUserQuota?.isImageLimitReached == true) NeonPink else accentOption.primary
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                StatRow("Saved messages", totalMessagesCount.toString(), accentOption.primary)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                StatRow("Pinned messages", pinnedMessagesCount.toString(), accentOption.primary)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                StatRow("Offline cached answers", cachedAnswersCount.toString(), accentOption.primary)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                StatRow("Persistent memory notes", memoryFactsCount.toString(), accentOption.primary)
            }
        }

        FullScreenCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "AI Service & Free Tier Status",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatRow(
                    "AI plan status",
                    billingStatus.label,
                    when (billingStatus) {
                        BillingStatus.ACTIVE_GEMINI -> Color(0xFF16A34A)
                        BillingStatus.BILLING_REQUIRED_ON_PROJECT,
                        BillingStatus.QUOTA_EXCEEDED,
                        BillingStatus.SERVICE_ERROR -> NeonPink
                        else -> accentOption.primary
                    }
                )
                val appCheckLabel = when (appCheckStatus) {
                    is com.example.util.AppCheckStatus.Valid -> "Valid"
                    is com.example.util.AppCheckStatus.Invalid -> "Invalid"
                    com.example.util.AppCheckStatus.Checking -> "Checking..."
                    com.example.util.AppCheckStatus.Unknown -> {
                        if (!lastServiceDiagnostic.isNullOrBlank() &&
                            lastServiceDiagnostic.contains("App Check", ignoreCase = true)
                        ) "Invalid" else "Not checked"
                    }
                }
                val appCheckColor = when (appCheckStatus) {
                    is com.example.util.AppCheckStatus.Valid -> Color(0xFF16A34A)
                    is com.example.util.AppCheckStatus.Invalid -> NeonPink
                    com.example.util.AppCheckStatus.Checking -> accentOption.primary
                    com.example.util.AppCheckStatus.Unknown -> {
                        if (appCheckLabel == "Invalid") NeonPink else accentOption.primary
                    }
                }
                StatRow("App Check token", appCheckLabel, appCheckColor)
                Text(
                    text = billingStatus.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val diagnosticText = when (appCheckStatus) {
                    is com.example.util.AppCheckStatus.Invalid -> appCheckStatus.message
                    else -> lastServiceDiagnostic
                }
                if (!diagnosticText.isNullOrBlank()) {
                    Text(
                        text = "Last status: $diagnosticText",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonPink
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRefreshAppCheck,
                        enabled = appCheckStatus !is com.example.util.AppCheckStatus.Checking,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentOption.primary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("usage_refresh_appcheck_btn")
                    ) {
                        if (appCheckStatus is com.example.util.AppCheckStatus.Checking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh App Check Token",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Check Token", fontSize = 13.sp, maxLines = 1)
                    }
                    if (isAdmin) {
                        OutlinedButton(
                            onClick = onOpenAdminControl,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("usage_open_admin_btn")
                        ) {
                            Text("Admin Panel", fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
        Text(text = value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
internal fun DestructiveActionSubPage(
    title: String,
    description: String,
    statLabel: String,
    statValue: String,
    buttonLabel: String,
    accentOption: AccentColorOption,
    onConfirmAction: () -> Unit
) {
    var confirmArmed by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FullScreenCard {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                StatRow(statLabel, statValue, accentOption.primary)
            }
        }

        if (!confirmArmed) {
            Button(
                onClick = { confirmArmed = true },
                colors = ButtonDefaults.buttonColors(containerColor = NeonPink),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("destructive_arm_btn")
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text(buttonLabel, color = Color.White, fontWeight = FontWeight.Bold)
            }
        } else {
            FullScreenCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Are you sure? This action cannot be undone.",
                        fontWeight = FontWeight.SemiBold,
                        color = NeonPink
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { confirmArmed = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                onConfirmAction()
                                confirmArmed = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPink),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("destructive_confirm_btn")
                        ) {
                            Text("Confirm", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
