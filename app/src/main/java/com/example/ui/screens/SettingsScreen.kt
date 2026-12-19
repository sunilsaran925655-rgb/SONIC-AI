package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import java.util.Locale
import com.example.R
import com.example.ai.AdaptivePersonaSnapshot
import com.example.ai.AiProviderInfo
import com.example.data.AiProviderId
import com.example.data.AppLanguage
import com.example.data.PersonalityMode
import com.example.data.ResponseStyle
import com.example.data.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.SonicElectricViolet
import com.example.ui.theme.SonicError
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicSuccess
import com.example.ui.theme.SonicSurfaceElevated
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary
import com.example.ui.theme.SonicWarning

@Composable
fun SettingsScreen(
    profile: UserProfile,
    activeLanguage: AppLanguage,
    totalConversations: Int,
    totalMessages: Long,
    providerStatuses: List<AiProviderInfo>,
    allowPaidFallback: Boolean,
    testingProviderId: AiProviderId?,
    adaptiveSnapshot: AdaptivePersonaSnapshot = AdaptivePersonaSnapshot(),
    onUpdateDisplayName: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectStyle: (ResponseStyle) -> Unit,
    onSelectPersonality: (PersonalityMode) -> Unit,
    onToggleAdultProfanity: (Boolean) -> Unit,
    onToggleAutoAdapt: (Boolean) -> Unit = {},
    onToggleUseRecentContext: (Boolean) -> Unit = {},
    onToggleUseActiveVoiceCues: (Boolean) -> Unit = {},
    onResetAdaptiveLearning: () -> Unit = {},
    onSelectAiProvider: (AiProviderId) -> Unit,
    onTestAiProvider: (AiProviderId) -> Unit,
    onToggleAutoFallback: (Boolean) -> Unit,
    onToggleAllowPaidFallback: (Boolean) -> Unit,
    onToggleCompareMode: (Boolean) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleContinuousVoice: (Boolean) -> Unit,
    onChangeSpeechRate: (Float) -> Unit,
    onToggleOrbPulse: (Boolean) -> Unit,
    onOpenSecurity: () -> Unit,
    onClearAllHistory: () -> Unit,
    onSignOut: () -> Unit,
    bottomBarSpacer: @Composable () -> Unit = {},
) {
    val isHindi = activeLanguage == AppLanguage.HI
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var draftName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var sliderRate by remember(profile.speechRate) { mutableFloatStateOf(profile.speechRate.toFloat()) }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = SonicSurfaceElevated,
            title = {
                Text(
                    text = if (isHindi) "नाम बदलें" else "Edit Display Name",
                    color = SonicTextPrimary,
                )
            },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { if (it.length <= 60) draftName = it },
                    singleLine = true,
                    label = { Text(if (isHindi) "आपका नाम" else "Display Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SonicTextPrimary,
                        unfocusedTextColor = SonicTextPrimary,
                        focusedBorderColor = SonicNeonPink,
                        unfocusedBorderColor = GlassBorderViolet,
                        focusedLabelColor = SonicLavenderGlow,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateDisplayName(draftName)
                        showEditNameDialog = false
                    },
                ) {
                    Text(if (isHindi) "सेव करें" else "Save", color = SonicNeonPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel", color = SonicTextSecondary)
                }
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = SonicSurfaceElevated,
            title = {
                Text(
                    text = if (isHindi) "सभी चैट हटाएँ?" else "Clear all history?",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Text(
                    text = if (isHindi) {
                        "आपकी सभी सहेजी गई बातचीत स्थायी रूप से मिट जाएँगी।"
                    } else {
                        "This permanently deletes all synced conversations from your account."
                    },
                    color = SonicTextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllHistory()
                        showClearDialog = false
                    },
                ) {
                    Text(if (isHindi) "सब हटाएँ" else "Clear All", color = SonicError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel", color = SonicTextSecondary)
                }
            },
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = SonicSurfaceElevated,
            title = {
                Text(
                    text = if (isHindi) "साइन आउट करें?" else "Sign out of SONIC AI?",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Text(
                    text = if (isHindi) {
                        "आपकी चैट हिस्ट्री क्लाउड में सुरक्षित रहेगी।"
                    } else {
                        "Your conversations and settings remain safely synced to your Google account."
                    },
                    color = SonicTextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                ) {
                    Text(if (isHindi) "साइन आउट" else "Sign Out", color = SonicNeonPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel", color = SonicTextSecondary)
                }
            },
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (isHindi) "प्रोफ़ाइल और सेटिंग्स" else "Profile & Settings",
                style = MaterialTheme.typography.headlineLarge,
                color = SonicTextPrimary,
            )
            Text(
                text = if (isHindi) "अपना SONIC AI अनुभव कस्टमाइज़ करें" else "Personalize your AI voice, language & orb",
                style = MaterialTheme.typography.bodyMedium,
                color = SonicTextSecondary,
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Profile Glass Card
            GlassCard(
                shape = RoundedCornerShape(26.dp),
                borderBrush = Brush.horizontalGradient(
                    colors = listOf(GlassBorderPink, GlassBorderViolet)
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .border(
                                    2.dp,
                                    Brush.linearGradient(listOf(SonicNeonPink, SonicElectricViolet)),
                                    CircleShape,
                                ),
                        ) {
                            if (profile.photoUrl.isNotBlank()) {
                                SubcomposeAsyncImage(
                                    model = profile.photoUrl,
                                    contentDescription = "Profile avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    error = {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_profile_avatar_1797661977632),
                                            contentDescription = "Default avatar",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    },
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_profile_avatar_1797661977632),
                                    contentDescription = "Default avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = SonicTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (profile.email.isNotBlank()) {
                                Text(
                                    text = profile.email,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SonicTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                draftName = profile.displayName
                                showEditNameDialog = true
                            },
                            modifier = Modifier.testTag("edit_profile_name_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit name",
                                tint = SonicLavenderGlow,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatBadge(
                            label = if (isHindi) "बातचीत" else "CHATS",
                            value = totalConversations.toString(),
                            modifier = Modifier.weight(1f),
                        )
                        StatBadge(
                            label = if (isHindi) "संदेश" else "MESSAGES",
                            value = totalMessages.toString(),
                            modifier = Modifier.weight(1f),
                        )
                        StatBadge(
                            label = if (isHindi) "भाषा" else "MODE",
                            value = activeLanguage.shortLabel,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Language Preference Section
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    SectionHeader(
                        icon = Icons.Filled.Translate,
                        title = if (isHindi) "भाषा (Language)" else "Language Preference",
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = activeLanguage == lang
                            Surface(
                                onClick = { onSelectLanguage(lang) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) Color(0x55FF2E93) else Color(0x441A102E),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) SonicNeonPink else GlassBorderSubtle,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("lang_option_${lang.name.lowercase()}"),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                ) {
                                    Text(
                                        text = lang.shortLabel,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) SonicTextPrimary else SonicTextSecondary,
                                    )
                                    Text(
                                        text = lang.nativeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) SonicLavenderGlow else SonicTextMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Response Style Section
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    SectionHeader(
                        icon = Icons.Filled.AutoAwesome,
                        title = if (isHindi) "उत्तर शैली" else "Response Style",
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ResponseStyle.entries.forEach { style ->
                            val selected = profile.styleEnum == style
                            Surface(
                                onClick = { onSelectStyle(style) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) Color(0x559D4EDD) else Color(0x441A102E),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) SonicLavenderGlow else GlassBorderSubtle,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("style_option_${style.name.lowercase()}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                ) {
                                    Text(
                                        text = if (isHindi) style.labelHi else style.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) SonicTextPrimary else SonicTextSecondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Personality Mode Section
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    SectionHeader(
                        icon = Icons.Filled.Mood,
                        title = if (isHindi) "AI पर्सनैलिटी मोड" else "Personality Mode",
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val modes = PersonalityMode.entries
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        modes.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { mode ->
                                    val selected = profile.personalityEnum == mode
                                    Surface(
                                        onClick = { onSelectPersonality(mode) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) Color(0x55FF2E93) else Color(0x441A102E),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) SonicNeonPink else GlassBorderSubtle,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("settings_personality_${mode.name.lowercase()}"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        ) {
                                            Text(
                                                text = if (isHindi) mode.labelHi else mode.label,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) SonicTextPrimary else SonicTextSecondary,
                                            )
                                            Text(
                                                text = if (isHindi) mode.descriptionHi else mode.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) SonicLavenderGlow else SonicTextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = if (isHindi) "वैकल्पिक एडल्ट ह्यूमर (फुल सैवेज)" else "Optional adult wit (Full Savage)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SonicTextPrimary,
                            )
                            Text(
                                text = if (isHindi) {
                                    "कोई धमकी, नफ़रत या उत्पीड़न नहीं — केवल हल्का स्पाइसी अंदाज़"
                                } else {
                                    "Opt-in spicy humor only. Never threats, slurs, or harassment."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SonicTextSecondary,
                            )
                        }
                        Switch(
                            checked = profile.adultProfanityEnabled,
                            onCheckedChange = onToggleAdultProfanity,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SonicTextPrimary,
                                checkedTrackColor = SonicNeonPink,
                            ),
                            modifier = Modifier.testTag("adult_profanity_switch"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Adaptive Personality & Situation Awareness Learning Section
            AdaptiveLearningCard(
                snapshot = adaptiveSnapshot,
                language = activeLanguage,
                onToggleAutoAdapt = onToggleAutoAdapt,
                onToggleUseContext = onToggleUseRecentContext,
                onToggleUseVoiceCues = onToggleUseActiveVoiceCues,
                onResetLearned = onResetAdaptiveLearning,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Multi-AI Brain Router Section
            MultiAiBrainCard(
                selectedProvider = profile.aiProviderEnum,
                autoFallbackEnabled = profile.autoFallbackEnabled,
                allowPaidFallback = allowPaidFallback,
                compareModeEnabled = profile.compareModeEnabled,
                providerStatuses = providerStatuses,
                testingProviderId = testingProviderId,
                language = activeLanguage,
                onSelectProvider = onSelectAiProvider,
                onTestProvider = onTestAiProvider,
                onToggleAutoFallback = onToggleAutoFallback,
                onToggleAllowPaidFallback = onToggleAllowPaidFallback,
                onToggleCompareMode = onToggleCompareMode,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Voice & Orb Controls
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(
                        icon = Icons.Filled.GraphicEq,
                        title = if (isHindi) "वॉइस और 3D ऑर्ब" else "Voice & 3D Orb",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "ऑटो-स्पीक उत्तर" else "Auto-speak replies",
                                style = MaterialTheme.typography.titleMedium,
                                color = SonicTextPrimary,
                            )
                            Text(
                                text = if (isHindi) "AI का उत्तर अपने आप सुनें" else "Read every AI response aloud",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicTextSecondary,
                            )
                        }
                        Switch(
                            checked = profile.autoSpeak,
                            onCheckedChange = onToggleAutoSpeak,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SonicTextPrimary,
                                checkedTrackColor = SonicNeonPink,
                            ),
                            modifier = Modifier.testTag("auto_speak_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "हैंड्स-फ़्री वॉइस लूप" else "Continuous voice loop",
                                style = MaterialTheme.typography.titleMedium,
                                color = SonicTextPrimary,
                            )
                            Text(
                                text = if (isHindi) "उत्तर सुनने के बाद फिर से सुनना शुरू करे" else "Auto-listen after SONIC finishes speaking",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicTextSecondary,
                            )
                        }
                        Switch(
                            checked = profile.continuousVoiceMode,
                            onCheckedChange = onToggleContinuousVoice,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SonicTextPrimary,
                                checkedTrackColor = SonicElectricViolet,
                            ),
                            modifier = Modifier.testTag("continuous_voice_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "ऑडियो रिएक्टिव ऑर्ब" else "Audio-reactive orb glow",
                                style = MaterialTheme.typography.titleMedium,
                                color = SonicTextPrimary,
                            )
                            Text(
                                text = if (isHindi) "आवाज़ के साथ 3D ऑर्ब पल्स करे" else "Pulse 3D sphere with speech amplitude",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicTextSecondary,
                            )
                        }
                        Switch(
                            checked = profile.orbPulseEnabled,
                            onCheckedChange = onToggleOrbPulse,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SonicTextPrimary,
                                checkedTrackColor = SonicElectricViolet,
                            ),
                            modifier = Modifier.testTag("orb_pulse_switch"),
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isHindi) "बोलने की गति" else "Speech rate",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicTextSecondary,
                            )
                            Text(
                                text = String.format(Locale.US, "%.2fx", sliderRate),
                                style = MaterialTheme.typography.labelMedium,
                                color = SonicLavenderGlow,
                            )
                        }
                        Slider(
                            value = sliderRate,
                            onValueChange = { sliderRate = it },
                            onValueChangeFinished = { onChangeSpeechRate(sliderRate) },
                            valueRange = 0.6f..1.6f,
                            colors = SliderDefaults.colors(
                                thumbColor = SonicNeonPink,
                                activeTrackColor = SonicNeonPink,
                                inactiveTrackColor = GlassBorderSubtle,
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Security Hub Shortcut
            Surface(
                onClick = onOpenSecurity,
                shape = RoundedCornerShape(22.dp),
                color = Color(0x66170C2B),
                border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(GlassBorderPink, GlassBorderViolet))),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("settings_open_security_button"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = SonicNeonPink,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isHindi) "सुरक्षा, वॉइस लॉक और वेक-वर्ड" else "Security, Voice Lock & Wake-Word",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SonicTextPrimary,
                            )
                            Text(
                                text = if (isHindi) {
                                    "ओनर वॉइस, PIN, ऑटो-रिप्लाई और अनुमतियाँ प्रबंधित करें"
                                } else {
                                    "Configure speaker verification, PIN, auto-reply & permissions"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SonicTextSecondary,
                            )
                        }
                    }
                    Text(
                        text = if (isHindi) "खोलें" else "Open",
                        style = MaterialTheme.typography.labelLarge,
                        color = SonicLavenderGlow,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Account Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    onClick = { showClearDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0x552E0D1E),
                    border = BorderStroke(1.dp, SonicError.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("clear_history_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear history",
                            tint = SonicError,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "हिस्ट्री साफ" else "Clear History",
                            style = MaterialTheme.typography.labelLarge,
                            color = SonicError,
                            maxLines = 1,
                        )
                    }
                }

                Surface(
                    onClick = { showSignOutDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0x55241442),
                    border = BorderStroke(1.dp, GlassBorderViolet),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("sign_out_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            tint = SonicLavenderGlow,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "साइन आउट" else "Sign Out",
                            style = MaterialTheme.typography.labelLarge,
                            color = SonicTextPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            bottomBarSpacer()
        }
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SonicNeonPink,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = SonicTextPrimary,
        )
    }
}

@Composable
private fun StatBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x55120822))
            .border(1.dp, GlassBorderSubtle, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = SonicLavenderGlow,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SonicTextMuted,
        )
    }
}
