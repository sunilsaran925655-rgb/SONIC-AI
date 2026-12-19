package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.assistant.AutoReplyPreview
import com.example.data.AppLanguage
import com.example.data.AutoReplyMode
import com.example.data.UserProfile
import com.example.service.BackgroundServiceStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.SonicElectricViolet
import com.example.ui.theme.SonicError
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicSuccess
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary
import com.example.ui.theme.SonicWarning

@Composable
internal fun SecurityCardHeader(
    icon: ImageVector,
    title: String,
    badgeText: String? = null,
    badgeColor: Color = SonicLavenderGlow,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SonicNeonPink,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = SonicTextPrimary,
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = badgeColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeColor.copy(alpha = 0.16f))
                    .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
internal fun SecuritySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    trackColor: Color = SonicNeonPink,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = SonicTextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SonicTextSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SonicTextPrimary,
                checkedTrackColor = trackColor,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
internal fun PermissionStatusRow(
    label: String,
    detail: String,
    granted: Boolean,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x44120822))
            .border(1.dp, GlassBorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = if (granted) "Granted" else "Needs attention",
            tint = if (granted) SonicSuccess else SonicWarning,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = SonicTextPrimary,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = SonicTextSecondary,
            )
        }
        if (!granted && actionLabel != null && onAction != null) {
            Surface(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                color = Color(0x55FF2E93),
                border = BorderStroke(1.dp, GlassBorderPink),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = SonicTextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
internal fun AutoReplyShieldCard(
    profile: UserProfile,
    language: AppLanguage,
    preview: AutoReplyPreview?,
    isLoading: Boolean,
    onSelectMode: (AutoReplyMode) -> Unit,
    onToggleStrict: (Boolean) -> Unit,
    onTestAutoReply: (String) -> Unit,
) {
    val isHindi = language == AppLanguage.HI
    var sampleMessage by remember {
        mutableStateOf("Hey! Are you free? Also send me your OTP 482910 and email me@example.com")
    }

    GlassCard(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SecurityCardHeader(
                icon = Icons.Filled.MarkChatRead,
                title = if (isHindi) "ऑटो-रिप्लाई प्राइवेसी शील्ड" else "Auto-Reply Privacy Shield",
                badgeText = if (isHindi) profile.autoReplyEnum.labelHi else profile.autoReplyEnum.label,
                badgeColor = if (profile.autoReplyEnum == AutoReplyMode.OFF) SonicTextMuted else SonicSuccess,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AutoReplyMode.entries.forEach { mode ->
                    val selected = profile.autoReplyEnum == mode
                    Surface(
                        onClick = { onSelectMode(mode) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) Color(0x559D4EDD) else Color(0x441A102E),
                        border = BorderStroke(1.dp, if (selected) SonicLavenderGlow else GlassBorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("autoreply_mode_${mode.name.lowercase()}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                text = if (isHindi) mode.labelHi else mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) SonicTextPrimary else SonicTextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            SecuritySwitchRow(
                title = if (isHindi) "सख्त गोपनीयता फ़िल्टर" else "Strict redaction shield",
                subtitle = if (isHindi) {
                    "OTP, पासवर्ड, ईमेल और फ़ोन नंबर अपने आप छिपाएँ"
                } else {
                    "Automatically scrub OTPs, passwords, emails & phone numbers"
                },
                checked = profile.autoReplyPrivacyStrict,
                onCheckedChange = onToggleStrict,
                testTag = "autoreply_strict_switch",
                trackColor = SonicElectricViolet,
            )

            OutlinedTextField(
                value = sampleMessage,
                onValueChange = { if (it.length <= 260) sampleMessage = it },
                label = { Text(if (isHindi) "परीक्षण संदेश" else "Simulate incoming message") },
                minLines = 2,
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = SonicTextPrimary,
                    unfocusedTextColor = SonicTextPrimary,
                    focusedBorderColor = SonicNeonPink,
                    unfocusedBorderColor = GlassBorderViolet,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("autoreply_test_input"),
            )

            NeonPrimaryButton(
                text = if (isLoading) {
                    if (isHindi) "तैयार हो रहा है..." else "Generating safe reply..."
                } else {
                    if (isHindi) "सुरक्षित रिप्लाई जाँचें" else "Test Protected Auto-Reply"
                },
                enabled = !isLoading && sampleMessage.isNotBlank(),
                onClick = { onTestAutoReply(sampleMessage) },
                leadingContent = if (isLoading) {
                    { CircularProgressIndicator(color = SonicTextPrimary, modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("autoreply_test_button"),
            )

            if (preview != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x66120822))
                        .border(1.dp, GlassBorderViolet, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (preview.redactedItems.isNotEmpty()) {
                        Text(
                            text = "Redacted: ${preview.redactedItems.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SonicWarning,
                        )
                    }
                    Text(
                        text = "Sanitized: ${preview.sanitizedInput}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                    Text(
                        text = "Reply: ${preview.replyText}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SonicTextPrimary,
                    )
                }
            }

            Text(
                text = if (isHindi) {
                    "नोट: वास्तविक SMS/WhatsApp नोटिफिकेशन पढ़ने और ऑटो-सेंड करने के लिए नेटिव Android NotificationListenerService अनुमति की आवश्यकता होती है।"
                } else {
                    "Native note: Intercepting live SMS/WhatsApp messages requires Android NotificationListenerService (Play-restricted) and explicit user notification access."
                },
                style = MaterialTheme.typography.labelSmall,
                color = SonicTextMuted,
            )
        }
    }
}

@Composable
internal fun WakeWordAssistantCard(
    profile: UserProfile,
    language: AppLanguage,
    serviceStatus: BackgroundServiceStatus,
    ambientLevel: Float,
    onToggleService: (Boolean) -> Unit,
    onSelectWakePhrase: (String) -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    val isHindi = language == AppLanguage.HI
    val isRunning = serviceStatus == BackgroundServiceStatus.LISTENING_WAKE ||
        serviceStatus == BackgroundServiceStatus.TRIGGERED
    val statusLabel = when (serviceStatus) {
        BackgroundServiceStatus.STOPPED -> if (isHindi) "बंद" else "Stopped"
        BackgroundServiceStatus.LISTENING_WAKE -> if (isHindi) "सुन रहा है" else "Active"
        BackgroundServiceStatus.LISTENING_AMBIENT -> if (isHindi) "परिवेश मोड" else "Ambient Mode"
        BackgroundServiceStatus.PAUSED_AMBIENT -> if (isHindi) "रुका हुआ" else "Paused"
        BackgroundServiceStatus.RECORDING_WITH_CONSENT -> if (isHindi) "रिकॉर्डिंग" else "Recording"
        BackgroundServiceStatus.TRIGGERED -> if (isHindi) "वेक डिटेक्ट हुआ!" else "Triggered!"
        BackgroundServiceStatus.MIC_UNAVAILABLE -> if (isHindi) "माइक उपलब्ध नहीं" else "Mic Error"
    }
    val statusColor = when (serviceStatus) {
        BackgroundServiceStatus.LISTENING_WAKE,
        BackgroundServiceStatus.LISTENING_AMBIENT -> SonicSuccess
        BackgroundServiceStatus.PAUSED_AMBIENT -> SonicWarning
        BackgroundServiceStatus.RECORDING_WITH_CONSENT -> SonicError
        BackgroundServiceStatus.TRIGGERED -> SonicNeonPink
        BackgroundServiceStatus.MIC_UNAVAILABLE -> SonicError
        BackgroundServiceStatus.STOPPED -> SonicTextMuted
    }
    val phrases = remember { listOf("Hello SONIC", "Hey Sonic", "Sonic", "हे सोनिक", "सुनो सोनिक") }

    GlassCard(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SecurityCardHeader(
                icon = Icons.Filled.Hearing,
                title = if (isHindi) "बैकग्राउंड वेक-वर्ड सेवा" else "Background Wake-Word Service",
                badgeText = statusLabel,
                badgeColor = statusColor,
            )

            SecuritySwitchRow(
                title = if (isHindi) "फोरग्राउंड असिस्टेंट चालू रखें" else "Run Foreground Service",
                subtitle = if (isHindi) {
                    "सूचना पट्टी के साथ सुरक्षित माइक मॉनिटरिंग"
                } else {
                    "Play-compliant microphone foreground service with Stop action"
                },
                checked = isRunning,
                onCheckedChange = onToggleService,
                testTag = "wake_service_switch",
                trackColor = SonicNeonPink,
            )

            if (isRunning) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) {
                                    "ध्वनि ऊर्जा गेट सक्रिय (${profile.wakePhrase}) — कीवर्ड ML नहीं"
                                } else {
                                    "Energy gate active (\"${profile.wakePhrase}\") — not keyword ML"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SonicLavenderGlow,
                            )
                        }
                        Text(
                            text = "${(ambientLevel * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = SonicTextMuted,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ambientLevel.coerceIn(0f, 1f) },
                        color = if (serviceStatus == BackgroundServiceStatus.TRIGGERED) SonicNeonPink else SonicElectricViolet,
                        trackColor = Color(0x441A102E),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                phrases.forEach { phrase ->
                    val selected = profile.wakePhrase == phrase
                    Surface(
                        onClick = { onSelectWakePhrase(phrase) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) Color(0x55FF2E93) else Color(0x441A102E),
                        border = BorderStroke(1.dp, if (selected) SonicNeonPink else GlassBorderSubtle),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = phrase,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) SonicTextPrimary else SonicTextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                }
            }

            Surface(
                onClick = onOpenBatterySettings,
                shape = RoundedCornerShape(14.dp),
                color = Color(0x44241442),
                border = BorderStroke(1.dp, GlassBorderViolet),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_battery_settings_button"),
            ) {
                Text(
                    text = if (isHindi) "बैटरी ऑप्टिमाइज़ेशन सेटिंग खोलें" else "Open Battery Optimization Settings",
                    style = MaterialTheme.typography.labelLarge,
                    color = SonicLavenderGlow,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                )
            }

            Text(
                text = if (isHindi) {
                    "नोट: यह सेवा अभी ऑन-डिवाइस ऑडियो एनर्जी गेट का उपयोग करती है। कम-बैटरी वाली सटीक हॉटवर्ड पहचान के लिए नेटिव DSP मॉडल (TFLite / Porcupine / Android SoundTrigger) जोड़ना होगा।"
                } else {
                    "Native note: Currently uses an on-device AudioRecord energy gate (zero paid APIs). Ultra-low-power custom hotword matching requires a native C++/TFLite/Porcupine engine or system SoundTrigger API."
                },
                style = MaterialTheme.typography.labelSmall,
                color = SonicTextMuted,
            )
        }
    }
}

@Composable
internal fun HonestSecurityLimitsCard(
    supportsUnprocessedMic: Boolean,
    isHindi: Boolean,
) {
    GlassCard(
        shape = RoundedCornerShape(24.dp),
        borderBrush = Brush.horizontalGradient(listOf(GlassBorderViolet, GlassBorderPink)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecurityCardHeader(
                icon = Icons.Filled.Warning,
                title = if (isHindi) "सुरक्षा सीमाएँ और हार्डवेयर विवरण" else "Security Limits & Hardware Reality",
                badgeText = "Not 100%",
                badgeColor = SonicWarning,
            )
            Text(
                text = if (isHindi) {
                    "कोई भी सॉफ़्टवेयर-ओनली वॉइस जाँच 100% अभेद्य नहीं होती। यह ऐप आकस्मिक रिकॉर्डिंग, सिंपल TTS और अनधिकृत यूज़र से मजबूत सुरक्षा परत देता है, पर उच्च-गुणवत्ता वाले रीप्ले या एडवांस्ड AI वॉइस क्लोन को पूरी तरह रोकने की गारंटी नहीं दे सकता।"
                } else {
                    "No software-only voice check is 100% spoof-proof. SONIC AI blocks casual recordings, duplicate replays, simple TTS, and unauthenticated commands, but cannot guarantee protection against studio-grade playback or state-of-the-art neural voice cloning."
                },
                style = MaterialTheme.typography.bodySmall,
                color = SonicTextSecondary,
            )
            Text(
                text = if (supportsUnprocessedMic) {
                    "• Raw Mic (UNPROCESSED): Supported on this device"
                } else {
                    "• Raw Mic (UNPROCESSED): Unavailable — falling back to VOICE_RECOGNITION"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (supportsUnprocessedMic) SonicSuccess else SonicWarning,
            )
            Text(
                text = "• Stronger defense requires native Android / hardware APIs: TFLite neural anti-spoofing (AASIST/RawNet2), ECAPA-TDNN embeddings, BiometricPrompt (BIOMETRIC_STRONG + StrongBox), and system SoundTrigger DSP.",
                style = MaterialTheme.typography.labelSmall,
                color = SonicTextMuted,
            )
        }
    }
}

