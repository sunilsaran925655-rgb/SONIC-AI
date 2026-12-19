package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ai.AiProviderStatus
import com.example.ai.SituationAssessment
import com.example.data.AiProviderId
import com.example.data.AppLanguage
import com.example.data.ChatMessage
import com.example.data.OrbState
import com.example.data.PersonalityMode
import com.example.ui.components.GlassCard
import com.example.ui.components.LanguageCyclePill
import com.example.ui.components.OrbStatusPill
import com.example.ui.components.SonicOrb
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.GlassFillStrong
import com.example.ui.theme.SonicElectricViolet
import com.example.ui.theme.SonicError
import com.example.ui.theme.SonicErrorContainer
import com.example.ui.theme.SonicHotPink
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicSuccess
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary
import com.example.ui.theme.SonicVibrantPurple
import com.example.ui.theme.SonicWarning

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    streamingReply: String?,
    isGenerating: Boolean,
    chatError: String?,
    language: AppLanguage,
    personality: PersonalityMode,
    autoAdaptEnabled: Boolean = true,
    lastAssessment: SituationAssessment? = null,
    lastEffectiveMode: PersonalityMode = personality,
    feedbackGiven: Boolean = false,
    activeProvider: AiProviderId,
    activeProviderStatus: AiProviderStatus = AiProviderStatus.CONNECTED,
    compareModeEnabled: Boolean,
    orbState: OrbState,
    audioLevel: Float,
    orbPulseEnabled: Boolean,
    isListening: Boolean,
    partialTranscript: String,
    speakingMessageId: String?,
    voiceError: String?,
    userName: String,
    speakerLockActive: Boolean,
    speakerVerified: Boolean,
    blockedBanner: String?,
    continuousVoiceMode: Boolean,
    ambientServiceActive: Boolean = false,
    ambientPaused: Boolean = false,
    ambientRecording: Boolean = false,
    onSendMessage: (text: String, voiceInput: Boolean) -> Unit,
    onComparePrompt: (String) -> Unit,
    onOpenProviderSwitcher: () -> Unit,
    onNewChat: () -> Unit,
    onCycleLanguage: () -> Unit,
    onToggleAutoAdapt: (Boolean) -> Unit = {},
    onSelectPersonality: (PersonalityMode) -> Unit,
    onApprovePersona: () -> Unit = {},
    onCorrectPersona: (PersonalityMode) -> Unit = {},
    onToggleContinuousVoice: (Boolean) -> Unit,
    onSaveToMemory: (String) -> Unit,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onSpeakMessage: (messageId: String, text: String, lang: AppLanguage) -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissError: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onDismissBlockedBanner: () -> Unit,
    onOpenSecurity: () -> Unit,
    onCopyMessage: (String) -> Unit,
    bottomBarSpacer: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var lastFailedPrompt by remember { mutableStateOf<String?>(null) }
    var showPersonaCorrectionDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val hasMessages = messages.isNotEmpty() || streamingReply != null

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onStartVoice()
        }
    }

    LaunchedEffect(messages.size, streamingReply) {
        val total = messages.size + if (streamingReply != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val isHindi = language == AppLanguage.HI
    val quickPrompts = remember(language) {
        when (language) {
            AppLanguage.HI -> listOf(
                "आज का फोकस प्लान बनाओ",
                "यूट्यूब खोलो",
                "वाईफाई सेटिंग्स खोलो",
                "तेज़ी से सीखने के 3 तरीके बताओ",
            )
            AppLanguage.AUTO -> listOf(
                "Open YouTube",
                "Open Wi-Fi settings",
                "Search quantum AI",
                "एक मज़ेदार कहानी सुनाओ",
            )
            AppLanguage.EN -> listOf(
                "Open YouTube",
                "Search quantum AI",
                "Open Wi-Fi settings",
                "Plan my productive day",
            )
        }
    }

    fun triggerSend(text: String, voice: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty() || isGenerating) return
        lastFailedPrompt = clean
        if (!voice) inputText = ""
        onSendMessage(clean, voice)
    }

    fun handleMicTap() {
        if (isListening) {
            onStopVoice()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onStartVoice()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (showPersonaCorrectionDialog) {
        val hi = language == AppLanguage.HI
        AlertDialog(
            onDismissRequest = { showPersonaCorrectionDialog = false },
            containerColor = com.example.ui.theme.SonicSurfaceElevated,
            title = {
                Text(
                    text = if (hi) "सही पर्सनैलिटी चुनें" else "Correct AI Tone",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (hi) {
                            "अगली बार ऐसी स्थिति में SONIC कौन सा अंदाज़ चुने?"
                        } else {
                            "Which personality should SONIC favor in moments like this?"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                    PersonalityMode.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { mode ->
                                val isSelected = mode == lastEffectiveMode
                                Surface(
                                    onClick = {
                                        showPersonaCorrectionDialog = false
                                        onCorrectPersona(mode)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) Color(0x55FF2E93) else Color(0x441A102E),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) SonicNeonPink else GlassBorderSubtle,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("correct_persona_${mode.name.lowercase()}"),
                                ) {
                                    Text(
                                        text = if (hi) mode.labelHi else mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SonicTextPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPersonaCorrectionDialog = false }) {
                    Text(if (hi) "बंद करें" else "Close", color = SonicLavenderGlow)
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
                .widthIn(max = 760.dp),
        ) {
            // Top Glass Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasMessages) {
                        SonicOrb(
                            state = orbState,
                            audioLevel = audioLevel,
                            pulseEnabled = orbPulseEnabled,
                            size = 44.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Column {
                        Text(
                            text = "SONIC AI",
                            style = MaterialTheme.typography.titleLarge.copy(
                                letterSpacing = 1.6.sp,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(SonicTextPrimary, SonicLavenderGlow, SonicNeonPink)
                                ),
                            ),
                        )
                        OrbStatusPill(
                            state = orbState,
                            language = language,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ambientServiceActive) {
                        val indicatorColor = when {
                            ambientRecording -> SonicError
                            ambientPaused -> SonicWarning
                            else -> SonicSuccess
                        }
                        Surface(
                            onClick = onOpenSecurity,
                            shape = RoundedCornerShape(16.dp),
                            color = indicatorColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, indicatorColor.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_ambient_indicator"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(indicatorColor)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = when {
                                        ambientRecording -> if (isHindi) "REC" else "REC"
                                        ambientPaused -> if (isHindi) "रुका" else "PAUSED"
                                        else -> if (isHindi) "लाइव" else "LIVE"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = indicatorColor,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    LanguageCyclePill(
                        language = language,
                        onCycle = onCycleLanguage,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            onStopSpeaking()
                            onNewChat()
                        },
                        modifier = Modifier.testTag("new_chat_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddComment,
                            contentDescription = "New Chat",
                            tint = SonicLavenderGlow,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Compact Mode, Continuous Voice & Speaker Guard Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Automatic Situation-Aware Mode Chip
                Surface(
                    onClick = { onToggleAutoAdapt(!autoAdaptEnabled) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (autoAdaptEnabled) Color(0x66FF2E93) else Color(0x44160C26),
                    border = BorderStroke(
                        1.dp,
                        if (autoAdaptEnabled) SonicNeonPink else GlassBorderSubtle,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_personality_auto"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Automatic adaptive personality",
                            tint = if (autoAdaptEnabled) SonicTextPrimary else SonicLavenderGlow,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (autoAdaptEnabled) {
                                if (isHindi) "ऑटो • ${lastEffectiveMode.labelHi}" else "Auto • ${lastEffectiveMode.label}"
                            } else {
                                if (isHindi) "ऑटो" else "Auto"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (autoAdaptEnabled) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (autoAdaptEnabled) SonicTextPrimary else SonicTextSecondary,
                        )
                    }
                }

                PersonalityMode.entries.forEach { mode ->
                    val selected = !autoAdaptEnabled && personality == mode
                    Surface(
                        onClick = { onSelectPersonality(mode) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) Color(0x55FF2E93) else Color(0x44160C26),
                        border = BorderStroke(
                            1.dp,
                            if (selected) SonicNeonPink else GlassBorderSubtle,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_personality_${mode.name.lowercase()}"),
                    ) {
                        Text(
                            text = if (isHindi) mode.labelHi else mode.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) SonicTextPrimary else SonicTextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                // Hands-free Continuous Voice Loop Chip
                Surface(
                    onClick = { onToggleContinuousVoice(!continuousVoiceMode) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (continuousVoiceMode) Color(0x559D4EDD) else Color(0x44160C26),
                    border = BorderStroke(
                        1.dp,
                        if (continuousVoiceMode) SonicLavenderGlow else GlassBorderSubtle,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_voice_loop_chip"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Repeat,
                            contentDescription = "Hands-free voice loop",
                            tint = if (continuousVoiceMode) SonicLavenderGlow else SonicTextMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isHindi) "लूप" else "Loop",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (continuousVoiceMode) SonicTextPrimary else SonicTextSecondary,
                        )
                    }
                }

                // Active AI Provider pill (tap to switch AI brain)
                val providerDotColor = aiStatusColor(activeProviderStatus)
                Surface(
                    onClick = onOpenProviderSwitcher,
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0x44160C26),
                    border = BorderStroke(1.dp, GlassBorderViolet),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_provider_badge"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(providerDotColor),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Hub,
                            contentDescription = "Switch AI provider",
                            tint = SonicLavenderGlow,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = activeProvider.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = SonicLavenderGlow,
                        )
                    }
                }

                if (compareModeEnabled) {
                    Surface(
                        onClick = { onComparePrompt(inputText) },
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0x44241442),
                        border = BorderStroke(1.dp, GlassBorderPink),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_compare_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CompareArrows,
                                contentDescription = "Compare AI providers",
                                tint = SonicNeonPink,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Compare",
                                style = MaterialTheme.typography.labelMedium,
                                color = SonicTextPrimary,
                            )
                        }
                    }
                }

                // Speaker Verification Status Chip
                if (speakerLockActive) {
                    val badgeColor = if (speakerVerified) SonicSuccess else SonicWarning
                    Surface(
                        onClick = onOpenSecurity,
                        shape = RoundedCornerShape(18.dp),
                        color = badgeColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_speaker_badge"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = if (speakerVerified) Icons.Filled.VerifiedUser else Icons.Filled.Shield,
                                contentDescription = "Speaker verification status",
                                tint = badgeColor,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (speakerVerified) {
                                    if (isHindi) "सत्यापित" else "Owner"
                                } else {
                                    if (isHindi) "गार्ड चालू" else "Guest Guard"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = badgeColor,
                            )
                        }
                    }
                }
            }

            // Compact Situation-Awareness Estimate & One-Tap Feedback Strip (Auto mode only)
            val showSituationStrip = lastAssessment != null && hasMessages && (autoAdaptEnabled || lastAssessment.emergencyCalmMode)
            AnimatedVisibility(
                visible = showSituationStrip,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                lastAssessment?.let { assessment ->
                    val badgeTint = when {
                        assessment.emergencyCalmMode -> SonicError
                        assessment.shouldAskOwner -> SonicWarning
                        assessment.defenseTriggered -> SonicNeonPink
                        else -> SonicLavenderGlow
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xAA170C2B))
                            .border(1.dp, badgeTint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                            .testTag("situation_awareness_strip"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = badgeTint,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHindi) {
                                "${lastEffectiveMode.labelHi} • ${assessment.tone.labelHi} (अनुमान)"
                            } else {
                                "${lastEffectiveMode.label} • ${assessment.tone.labelEn} (est.)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SonicTextPrimary,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        if (!feedbackGiven && !assessment.emergencyCalmMode) {
                            IconButton(
                                onClick = onApprovePersona,
                                modifier = Modifier.testTag("approve_persona_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ThumbUp,
                                    contentDescription = "Like chosen personality",
                                    tint = SonicSuccess,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { showPersonaCorrectionDialog = true },
                            modifier = Modifier.testTag("correct_persona_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Correct chosen personality",
                                tint = SonicLavenderGlow,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Center Content: Hero 3D Orb when empty, streaming conversation when active
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (!hasMessages) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        SonicOrb(
                            state = orbState,
                            audioLevel = audioLevel,
                            pulseEnabled = orbPulseEnabled,
                            size = 240.dp,
                            modifier = Modifier.clickable { handleMicTap() },
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        val greetingTitle = when (language) {
                            AppLanguage.HI -> "नमस्ते, ${userName.split(" ").firstOrNull() ?: "दोस्त"}"
                            else -> "Hey, ${userName.split(" ").firstOrNull() ?: "Explorer"}"
                        }
                        Text(
                            text = greetingTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = SonicTextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when (language) {
                                AppLanguage.HI -> "बोलकर या लिखकर पूछें — मैं सुन रहा हूँ।"
                                AppLanguage.AUTO -> "Speak or type in English or हिंदी"
                                AppLanguage.EN -> "Ask anything or tap the orb to speak"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SonicTextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            quickPrompts.forEach { prompt ->
                                Surface(
                                    onClick = { triggerSend(prompt, voice = false) },
                                    shape = RoundedCornerShape(20.dp),
                                    color = GlassFillStrong,
                                    border = BorderStroke(
                                        1.dp,
                                        Brush.horizontalGradient(
                                            colors = listOf(GlassBorderPink, GlassBorderViolet)
                                        ),
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SonicTextPrimary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(
                            items = messages,
                            key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } },
                        ) { msg ->
                            ChatBubble(
                                message = msg,
                                isSpeaking = speakingMessageId == msg.id && msg.id.isNotBlank(),
                                onCopy = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("SONIC AI", msg.text))
                                    onCopyMessage(if (isHindi) "कॉपी हो गया" else "Copied")
                                },
                                onToggleSpeak = {
                                    if (speakingMessageId == msg.id && msg.id.isNotBlank()) {
                                        onStopSpeaking()
                                    } else {
                                        onSpeakMessage(msg.id, msg.text, msg.languageEnum)
                                    }
                                },
                                onSaveMemory = { onSaveToMemory(msg.text) },
                            )
                        }

                        if (streamingReply != null) {
                            item(key = "streaming_reply") {
                                StreamingAiBubble(
                                    text = streamingReply,
                                    language = language,
                                )
                            }
                        }
                    }
                }
            }

            // Live Voice Listening Banner
            AnimatedVisibility(
                visible = isListening,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                GlassCard(
                    shape = RoundedCornerShape(20.dp),
                    borderBrush = Brush.horizontalGradient(
                        colors = listOf(SonicNeonPink, SonicLavenderGlow)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SonicOrb(
                            state = OrbState.LISTENING,
                            audioLevel = audioLevel,
                            pulseEnabled = true,
                            size = 36.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "सुन रहा हूँ (${language.shortLabel})..." else "Listening (${language.shortLabel})...",
                                style = MaterialTheme.typography.labelMedium,
                                color = SonicNeonPink,
                            )
                            Text(
                                text = partialTranscript.ifBlank {
                                    if (isHindi) "अब बोलिए..." else "Speak now..."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicTextPrimary,
                            )
                        }
                        IconButton(onClick = onStopVoice) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop listening",
                                tint = SonicNeonPink,
                            )
                        }
                    }
                }
            }

            // Blocked Speaker Command Banner
            AnimatedVisibility(
                visible = !blockedBanner.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xCC2E0D1E))
                        .border(1.dp, SonicWarning.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                        .testTag("blocked_command_banner"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = SonicWarning,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = blockedBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SonicTextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = {
                                onDismissBlockedBanner()
                                onOpenSecurity()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0x55FF2E93),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(
                                text = if (isHindi) "जाँचें" else "Verify",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SonicTextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                        IconButton(onClick = onDismissBlockedBanner) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss warning",
                                tint = SonicTextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Error Banner (AI or Voice)
            val activeError = chatError ?: voiceError
            if (!activeError.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SonicErrorContainer)
                        .border(1.dp, SonicError.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = activeError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SonicTextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (chatError != null && lastFailedPrompt != null) {
                            IconButton(
                                onClick = {
                                    val retryPrompt = lastFailedPrompt.orEmpty()
                                    onDismissError()
                                    triggerSend(retryPrompt)
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Retry",
                                    tint = SonicLavenderGlow,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                onDismissError()
                                onDismissVoiceError()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss error",
                                tint = SonicTextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Floating Glass Composer Bar
            GlassCard(
                shape = RoundedCornerShape(28.dp),
                fillColor = Color(0xCC130A24),
                borderBrush = Brush.horizontalGradient(
                    colors = listOf(GlassBorderPink, GlassBorderViolet, GlassBorderSubtle)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Voice Mic Button (48.dp target)
                    IconButton(
                        onClick = { handleMicTap() },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isListening) SonicNeonPink.copy(alpha = 0.28f)
                                else Color.Transparent
                            )
                            .testTag("voice_mic_button"),
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (isListening) "Stop voice input" else "Voice input",
                            tint = if (isListening) SonicNeonPink else SonicLavenderGlow,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = when (language) {
                                    AppLanguage.HI -> "सोनिक AI से कुछ पूछें..."
                                    AppLanguage.AUTO -> "Message SONIC AI (EN / हिं)..."
                                    AppLanguage.EN -> "Message SONIC AI..."
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = SonicTextMuted,
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = SonicTextPrimary),
                            cursorBrush = SolidColor(SonicNeonPink),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = { triggerSend(inputText) }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_input_field"),
                        )
                    }

                    val canSend = inputText.isNotBlank() && !isGenerating
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) {
                                    Brush.linearGradient(
                                        colors = listOf(SonicNeonPink, SonicElectricViolet)
                                    )
                                } else {
                                    Brush.linearGradient(
                                        colors = listOf(Color(0x552E194A), Color(0x55201038))
                                    )
                                }
                            )
                            .clickable(enabled = canSend) { triggerSend(inputText) }
                            .testTag("send_message_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (canSend) SonicTextPrimary else SonicTextMuted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            bottomBarSpacer()
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    isSpeaking: Boolean,
    onCopy: () -> Unit,
    onToggleSpeak: () -> Unit,
    onSaveMemory: () -> Unit,
) {
    val fromUser = message.fromUser
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start,
    ) {
        if (fromUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 22.dp,
                            topEnd = 6.dp,
                            bottomStart = 22.dp,
                            bottomEnd = 22.dp,
                        )
                    )
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xCCB91C7A),
                                Color(0xCC6D28D9),
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.horizontalGradient(
                            colors = listOf(SonicHotPink.copy(alpha = 0.65f), SonicLavenderGlow.copy(alpha = 0.4f))
                        ),
                        RoundedCornerShape(
                            topStart = 22.dp,
                            topEnd = 6.dp,
                            bottomStart = 22.dp,
                            bottomEnd = 22.dp,
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SonicTextPrimary,
                    )
                    if (message.voiceInput) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = null,
                                tint = SonicLavenderGlow,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Voice",
                                style = MaterialTheme.typography.labelSmall,
                                color = SonicLavenderGlow,
                            )
                        }
                    }
                }
            }
        } else {
            GlassCard(
                shape = RoundedCornerShape(
                    topStart = 6.dp,
                    topEnd = 22.dp,
                    bottomStart = 22.dp,
                    bottomEnd = 22.dp,
                ),
                borderBrush = Brush.linearGradient(
                    colors = listOf(GlassBorderViolet, GlassBorderSubtle)
                ),
                modifier = Modifier.widthIn(max = 330.dp),
            ) {
                Column(
                    modifier = Modifier.padding(
                        start = 16.dp,
                        end = 10.dp,
                        top = 12.dp,
                        bottom = 6.dp,
                    )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SonicNeonPink)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SONIC AI",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SonicLavenderGlow,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SonicTextPrimary,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        IconButton(onClick = onSaveMemory) {
                            Icon(
                                imageVector = Icons.Filled.Psychology,
                                contentDescription = "Save to AI Memory",
                                tint = SonicTextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = onToggleSpeak) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isSpeaking) "Stop speaking" else "Speak reply",
                                tint = if (isSpeaking) SonicNeonPink else SonicTextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = onCopy) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy reply",
                                tint = SonicTextMuted,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAiBubble(
    text: String,
    language: AppLanguage,
) {
    GlassCard(
        shape = RoundedCornerShape(
            topStart = 6.dp,
            topEnd = 22.dp,
            bottomStart = 22.dp,
            bottomEnd = 22.dp,
        ),
        borderBrush = Brush.linearGradient(
            colors = listOf(SonicNeonPink.copy(alpha = 0.7f), SonicVibrantPurple.copy(alpha = 0.5f))
        ),
        modifier = Modifier.widthIn(max = 330.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SonicOrb(
                    state = OrbState.THINKING,
                    size = 24.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (text.isBlank()) {
                        if (language == AppLanguage.HI) "सोच रहा हूँ..." else "Thinking..."
                    } else {
                        "SONIC AI"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SonicLavenderGlow,
                )
            }
            if (text.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "$text ▍",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SonicTextPrimary,
                )
            }
        }
    }
}
