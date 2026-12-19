package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.speech.SpeechRecognizer
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.AmbientReading
import com.example.ai.AmbientRecordingItem
import com.example.ai.AmbientSettingsState
import com.example.ai.InterruptionPolicy
import com.example.assistant.AutoReplyPreview
import com.example.data.AppLanguage
import com.example.data.AutoReplyMode
import com.example.data.SecurityEvent
import com.example.data.UserProfile
import com.example.security.VerificationResult
import com.example.service.BackgroundServiceStatus
import com.example.service.IncomingMessageEntry
import com.example.service.SonicNotificationListenerService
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
import java.util.Locale

@Composable
fun SecurityScreen(
    profile: UserProfile,
    language: AppLanguage,
    localPinSet: Boolean,
    localVoiceEnrolled: Boolean,
    isEnrollingSpeaker: Boolean,
    enrollmentProgress: Int,
    enrollmentMessage: String?,
    isVerifyingSpeaker: Boolean,
    lastVerification: VerificationResult?,
    autoReplyPreview: AutoReplyPreview?,
    isAutoReplyLoading: Boolean,
    serviceStatus: BackgroundServiceStatus,
    ambientLevel: Float,
    ambientReading: AmbientReading? = null,
    ambientPaused: Boolean = false,
    ambientRecording: Boolean = false,
    ambientRecordingDurationMs: Long = 0L,
    ambientSettings: AmbientSettingsState = AmbientSettingsState(),
    ambientRecordings: List<AmbientRecordingItem> = emptyList(),
    securityEvents: List<SecurityEvent>,
    ownerSessionUnlocked: Boolean,
    ownerUnlockMethod: String?,
    ownerSessionSecondsLeft: Long,
    supportsUnprocessedMic: Boolean,
    accessibilityConnected: Boolean,
    incomingMessages: List<IncomingMessageEntry>,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onReadIncomingAloud: (IncomingMessageEntry) -> Unit,
    onDraftReplyIncoming: (IncomingMessageEntry) -> Unit,
    onClearIncomingMessages: () -> Unit,
    onLockOwnerNow: () -> Unit,
    onUnlockOwnerWithPin: () -> Unit,
    onToggleSpeakerLock: (Boolean) -> Unit,
    onToggleAntiSpoof: (Boolean) -> Unit,
    onToggleGuestPublic: (Boolean) -> Unit,
    onChangeVoiceThreshold: (Float) -> Unit,
    onEnrollSample: () -> Unit,
    onVerifyVoiceNow: () -> Unit,
    onResetVoiceprint: () -> Unit,
    onSetupPin: () -> Unit,
    onChangePin: () -> Unit,
    onDisablePin: () -> Unit,
    onSelectAutoReplyMode: (AutoReplyMode) -> Unit,
    onToggleAutoReplyStrict: (Boolean) -> Unit,
    onTestAutoReply: (String) -> Unit,
    onStartWakeService: () -> Unit,
    onStopWakeService: () -> Unit,
    onStartAmbientService: () -> Unit = {},
    onPauseAmbientService: () -> Unit = {},
    onResumeAmbientService: () -> Unit = {},
    onStopAmbientService: () -> Unit = {},
    onStartAmbientRecording: () -> Unit = {},
    onStopAmbientRecording: () -> Unit = {},
    onSelectInterruptionPolicy: (InterruptionPolicy) -> Unit = {},
    onToggleAmbientAutoAdapt: (Boolean) -> Unit = {},
    onConfirmRecordingConsent: (Boolean) -> Unit = {},
    onDeleteAmbientRecording: (String) -> Unit = {},
    onDeleteAllAmbientRecordings: () -> Unit = {},
    onSelectWakePhrase: (String) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onClearSecurityLog: () -> Unit,
    bottomBarSpacer: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val isHindi = language == AppLanguage.HI
    var sliderThreshold by remember(profile.voiceThreshold) {
        mutableFloatStateOf(profile.voiceThreshold.toFloat().coerceIn(0.65f, 0.95f))
    }

    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var notifPermissionGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        micPermissionGranted = granted
        if (granted) {
            pendingMicAction?.invoke()
        }
        pendingMicAction = null
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifPermissionGranted = granted
    }

    var contactsGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var callPhoneGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var answerCallsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) ==
                    PackageManager.PERMISSION_GRANTED
            } else false
        )
    }

    val contactsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> contactsGranted = granted }

    val callPhoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> callPhoneGranted = granted }

    val answerCallsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> answerCallsGranted = granted }

    val notificationListenerGranted = remember(incomingMessages, serviceStatus) {
        SonicNotificationListenerService.isPermissionGranted(context)
    }

    fun runWithMicPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        micPermissionGranted = granted
        if (granted) {
            action()
        } else {
            pendingMicAction = action
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val speechEngineAvailable = remember(context) {
        try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (_: Exception) {
            false
        }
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            Column {
                Text(
                    text = if (isHindi) "सुरक्षा और गोपनीयता" else "Security & Control",
                    style = MaterialTheme.typography.headlineLarge,
                    color = SonicTextPrimary,
                )
                Text(
                    text = if (isHindi) {
                        "वॉइस लॉक, PIN सुरक्षा, ऑटो-रिप्लाई और वेक-वर्ड सेवा"
                    } else {
                        "Speaker lock, PIN guard, privacy shield & background service"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SonicTextSecondary,
                )
            }

            // Hero status summary card
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                borderBrush = Brush.horizontalGradient(listOf(GlassBorderPink, GlassBorderViolet)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SecurityMetricPill(
                            label = "SESSION",
                            value = if (ownerSessionUnlocked) "Owner" else "Locked",
                            active = ownerSessionUnlocked,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SecurityMetricPill(
                            label = "VOICE",
                            value = if (localVoiceEnrolled) "Enrolled" else "Open",
                            active = localVoiceEnrolled,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SecurityMetricPill(
                            label = "PIN",
                            value = if (localPinSet) "Locked" else "Off",
                            active = localPinSet,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (ownerSessionUnlocked) {
                        val min = ownerSessionSecondsLeft / 60L
                        val sec = ownerSessionSecondsLeft % 60L
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Unlocked via ${ownerUnlockMethod ?: "Owner"} • ${min}m ${sec}s left",
                                style = MaterialTheme.typography.labelSmall,
                                color = SonicSuccess,
                            )
                            Surface(
                                onClick = onLockOwnerNow,
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x442E0D1E),
                                border = BorderStroke(1.dp, SonicError.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("lock_owner_now_button"),
                            ) {
                                Text(
                                    text = "Lock Now",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SonicError,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    } else if (localPinSet) {
                        Surface(
                            onClick = onUnlockOwnerWithPin,
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0x44241442),
                            border = BorderStroke(1.dp, GlassBorderViolet),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("unlock_owner_pin_button"),
                        ) {
                            Text(
                                text = if (isHindi) "ओनर PIN से अनलॉक करें" else "Unlock Owner Mode with PIN Fallback",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SonicLavenderGlow,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // 1. Speaker Verification Card
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SecurityCardHeader(
                        icon = Icons.Filled.Mic,
                        title = if (isHindi) "ओनर वॉइस सत्यापन" else "Owner Speaker Verification",
                        badgeText = if (localVoiceEnrolled) {
                            if (isHindi) "सक्रिय" else "Enrolled"
                        } else {
                            if (isHindi) "सेटअप बाकी" else "Not Enrolled"
                        },
                        badgeColor = if (localVoiceEnrolled) SonicSuccess else SonicWarning,
                    )

                    SecuritySwitchRow(
                        title = if (isHindi) "अज्ञात आवाज़ पर निजी कमांड रोकें" else "Block private commands from guests",
                        subtitle = if (isHindi) {
                            "मेमोरी, सेटिंग और संवेदनशील वॉइस कमांड सुरक्षित रखें"
                        } else {
                            "Reject unrecognized speakers on private & sensitive voice requests"
                        },
                        checked = profile.speakerLockEnabled,
                        onCheckedChange = onToggleSpeakerLock,
                        testTag = "speaker_lock_switch",
                    )

                    SecuritySwitchRow(
                        title = if (isHindi) "एंटी-स्पूफिंग जांच" else "Anti-spoofing liveness guard",
                        subtitle = if (isHindi) {
                            "रिकॉर्ड की गई या रोबोटिक आवाज़ की नकल को रोकने में मदद करें"
                        } else {
                            "Flag clipped replay, flat-volume & monotone synthetic audio heuristics"
                        },
                        checked = profile.antiSpoofEnabled,
                        onCheckedChange = onToggleAntiSpoof,
                        testTag = "anti_spoof_switch",
                        trackColor = SonicElectricViolet,
                    )

                    SecuritySwitchRow(
                        title = if (isHindi) "मेहमान को सामान्य सवाल पूछने दें" else "Allow guests public queries",
                        subtitle = if (isHindi) {
                            "केवल सामान्य ज्ञान उत्तर दें (कोई निजी मेमोरी नहीं)"
                        } else {
                            "Let unverified voices ask general questions without memory access"
                        },
                        checked = profile.guestPublicAllowed,
                        onCheckedChange = onToggleGuestPublic,
                        testTag = "guest_public_switch",
                        trackColor = SonicElectricViolet,
                    )

                    // Enrollment progress bar
                    val progressFraction = if (localVoiceEnrolled) 1f else (enrollmentProgress / 3f).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (localVoiceEnrolled) {
                                    "Owner voiceprint ready (stored locally)"
                                } else {
                                    "Enrollment samples: $enrollmentProgress / 3"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = SonicTextSecondary,
                            )
                            Text(
                                text = "${(progressFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = SonicLavenderGlow,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            color = if (localVoiceEnrolled) SonicSuccess else SonicNeonPink,
                            trackColor = Color(0x441A102E),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                    }

                    if (!enrollmentMessage.isNullOrBlank()) {
                        Text(
                            text = enrollmentMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = SonicLavenderGlow,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NeonPrimaryButton(
                            text = if (isEnrollingSpeaker) {
                                "Recording..."
                            } else if (localVoiceEnrolled) {
                                "Re-enroll"
                            } else {
                                "Record (${enrollmentProgress + 1}/3)"
                            },
                            enabled = !isEnrollingSpeaker && !isVerifyingSpeaker,
                            onClick = { runWithMicPermission(onEnrollSample) },
                            leadingContent = if (isEnrollingSpeaker) {
                                { CircularProgressIndicator(color = SonicTextPrimary, modifier = Modifier.size(16.dp), strokeWidth = 2.dp) }
                            } else null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("enroll_voice_button"),
                        )

                        Surface(
                            onClick = { runWithMicPermission(onVerifyVoiceNow) },
                            enabled = localVoiceEnrolled && !isVerifyingSpeaker && !isEnrollingSpeaker,
                            shape = RoundedCornerShape(28.dp),
                            color = Color(0x55241442),
                            border = BorderStroke(1.dp, GlassBorderViolet),
                            modifier = Modifier
                                .height(54.dp)
                                .weight(1f)
                                .testTag("verify_voice_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                if (isVerifyingSpeaker) {
                                    CircularProgressIndicator(
                                        color = SonicLavenderGlow,
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = if (localVoiceEnrolled) SonicLavenderGlow else SonicTextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isVerifyingSpeaker) "Checking..." else "Live Verify",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (localVoiceEnrolled) SonicTextPrimary else SonicTextMuted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    lastVerification?.let { res ->
                        val color = when {
                            res.spoofFlagged -> SonicWarning
                            res.verified -> SonicSuccess
                            else -> SonicError
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(color.copy(alpha = 0.14f))
                                .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = res.verdict.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = color,
                                )
                                Text(
                                    text = "${(res.score * 100).toInt()}% (min ${(res.threshold * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SonicTextSecondary,
                                )
                            }
                            Text(
                                text = "Live ${(res.livenessScore * 100).toInt()}% • Replay ${(res.replayRisk * 100).toInt()}% • Synth ${(res.syntheticRisk * 100).toInt()}% • SNR ${res.snrDb.toInt()} dB",
                                style = MaterialTheme.typography.labelSmall,
                                color = SonicTextSecondary,
                            )
                            if (!res.spoofReason.isNullOrBlank()) {
                                Text(
                                    text = res.spoofReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonicWarning,
                                )
                            }
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isHindi) "मिलान संवेदनशीलता" else "Match threshold (fail-closed)",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonicTextSecondary,
                            )
                            Text(
                                text = String.format(Locale.US, "%.0f%%", sliderThreshold * 100f),
                                style = MaterialTheme.typography.labelMedium,
                                color = SonicLavenderGlow,
                            )
                        }
                        Slider(
                            value = sliderThreshold,
                            onValueChange = { sliderThreshold = it },
                            onValueChangeFinished = { onChangeVoiceThreshold(sliderThreshold) },
                            valueRange = 0.65f..0.95f,
                            colors = SliderDefaults.colors(
                                thumbColor = SonicNeonPink,
                                activeTrackColor = SonicNeonPink,
                                inactiveTrackColor = GlassBorderSubtle,
                            ),
                        )
                    }

                    if (localVoiceEnrolled) {
                        Surface(
                            onClick = onResetVoiceprint,
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x442E0D1E),
                            border = BorderStroke(1.dp, SonicError.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("reset_voiceprint_button"),
                        ) {
                            Text(
                                text = if (isHindi) "वॉइसप्रिंट रीसेट करें" else "Reset Owner Voiceprint",
                                style = MaterialTheme.typography.labelLarge,
                                color = SonicError,
                                modifier = Modifier.padding(vertical = 11.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }

                    Text(
                        text = "On-device acoustic screening uses Android AudioRecord (zero paid APIs) and stores your numeric vector strictly in private app storage. It is convenient speaker gating, not military-grade biometrics.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SonicTextMuted,
                    )
                }
            }

            // 2. PIN Confirmation Card
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SecurityCardHeader(
                        icon = Icons.Filled.Lock,
                        title = if (isHindi) "संवेदनशील कार्य PIN सुरक्षा" else "PIN Confirmation Guard",
                        badgeText = if (localPinSet) "Enabled" else "Off",
                        badgeColor = if (localPinSet) SonicSuccess else SonicTextMuted,
                    )
                    Text(
                        text = if (isHindi) {
                            "हिस्ट्री मिटाने, मेमोरी साफ करने, वॉइसप्रिंट रीसेट और संवेदनशील कमांड के लिए PIN माँगा जाएगा।"
                        } else {
                            "Requires your salted, locally hashed 4–6 digit PIN before clearing history/memories, resetting voiceprint, or running sensitive commands."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NeonPrimaryButton(
                            text = if (localPinSet) "Change PIN" else "Set Security PIN",
                            onClick = if (localPinSet) onChangePin else onSetupPin,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pin_setup_button"),
                        )
                        if (localPinSet) {
                            Surface(
                                onClick = onDisablePin,
                                shape = RoundedCornerShape(28.dp),
                                color = Color(0x442E0D1E),
                                border = BorderStroke(1.dp, SonicError.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .height(54.dp)
                                    .weight(0.75f)
                                    .testTag("pin_disable_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Disable",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SonicError,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Auto-Reply Privacy Shield Card
            AutoReplyShieldCard(
                profile = profile,
                language = language,
                preview = autoReplyPreview,
                isLoading = isAutoReplyLoading,
                onSelectMode = onSelectAutoReplyMode,
                onToggleStrict = onToggleAutoReplyStrict,
                onTestAutoReply = onTestAutoReply,
            )

            // 3b. Ambient Listening & Real-Time Situation Awareness Card
            AmbientListeningCard(
                language = language,
                serviceStatus = serviceStatus,
                ambientLevel = ambientLevel,
                ambientReading = ambientReading,
                isPaused = ambientPaused,
                isRecording = ambientRecording,
                recordingDurationMs = ambientRecordingDurationMs,
                settings = ambientSettings,
                recordings = ambientRecordings,
                onStartAmbient = {
                    runWithMicPermission {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionGranted) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onStartAmbientService()
                    }
                },
                onPauseAmbient = onPauseAmbientService,
                onResumeAmbient = onResumeAmbientService,
                onStopAmbient = onStopAmbientService,
                onStartRecordingWithConsent = {
                    runWithMicPermission {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionGranted) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onStartAmbientRecording()
                    }
                },
                onStopRecording = onStopAmbientRecording,
                onSelectPolicy = onSelectInterruptionPolicy,
                onToggleAutoAdapt = onToggleAmbientAutoAdapt,
                onConfirmConsent = onConfirmRecordingConsent,
                onDeleteRecording = onDeleteAmbientRecording,
                onDeleteAllRecordings = onDeleteAllAmbientRecordings,
            )

            // 4. Background Wake-Word Assistant Card
            WakeWordAssistantCard(
                profile = profile,
                language = language,
                serviceStatus = serviceStatus,
                ambientLevel = ambientLevel,
                onToggleService = { turnOn ->
                    if (turnOn) {
                        runWithMicPermission {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionGranted) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            onStartWakeService()
                        }
                    } else {
                        onStopWakeService()
                    }
                },
                onSelectWakePhrase = onSelectWakePhrase,
                onOpenBatterySettings = onOpenBatterySettings,
            )

            // 4b. Android Automation Hub (WhatsApp, Calls, Auto-Typing, Incoming Reader)
            AndroidAutomationHubCard(
                isHindi = isHindi,
                contactsGranted = contactsGranted,
                callPhoneGranted = callPhoneGranted,
                answerCallsGranted = answerCallsGranted,
                accessibilityConnected = accessibilityConnected,
                notificationAccessGranted = notificationListenerGranted,
                incomingMessages = incomingMessages,
                onRequestContacts = { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) },
                onRequestCallPhone = { callPhoneLauncher.launch(Manifest.permission.CALL_PHONE) },
                onRequestAnswerCalls = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        answerCallsLauncher.launch(Manifest.permission.ANSWER_PHONE_CALLS)
                    }
                },
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenNotificationListenerSettings = onOpenNotificationListenerSettings,
                onReadMessageAloud = onReadIncomingAloud,
                onDraftReplyToMessage = onDraftReplyIncoming,
                onClearIncomingMessages = onClearIncomingMessages,
            )

            // 5. Permissions Status Dashboard
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecurityCardHeader(
                        icon = Icons.Filled.Shield,
                        title = if (isHindi) "अनुमतियाँ और सिस्टम स्थिति" else "Permissions & System Status",
                    )
                    PermissionStatusRow(
                        label = "Microphone (RECORD_AUDIO)",
                        detail = "Required for EN/HI voice chat, speaker verification & wake service",
                        granted = micPermissionGranted,
                        actionLabel = "Allow",
                        onAction = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        PermissionStatusRow(
                            label = "Notifications (POST_NOTIFICATIONS)",
                            detail = "Shows active background assistant indicator & Stop control",
                            granted = notifPermissionGranted,
                            actionLabel = "Allow",
                            onAction = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        )
                    }
                    PermissionStatusRow(
                        label = "Foreground Service (microphone)",
                        detail = "Declared in AndroidManifest for Play-compliant background wake mode",
                        granted = true,
                    )
                    PermissionStatusRow(
                        label = "Android Speech Engine",
                        detail = if (speechEngineAvailable) "Ready for English & Hindi recognition" else "Unavailable on this device",
                        granted = speechEngineAvailable,
                    )
                }
            }

            // 5b. Honest Security Capabilities & Limitations
            HonestSecurityLimitsCard(
                supportsUnprocessedMic = supportsUnprocessedMic,
                isHindi = isHindi,
            )

            // 6. Security Audit Log
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = SonicNeonPink,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isHindi) "सुरक्षा लॉग" else "Security Audit Log",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SonicTextPrimary,
                            )
                        }
                        if (securityEvents.isNotEmpty()) {
                            IconButton(
                                onClick = onClearSecurityLog,
                                modifier = Modifier.testTag("clear_security_log_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = "Clear security log",
                                    tint = SonicError.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }

                    if (securityEvents.isEmpty()) {
                        Text(
                            text = if (isHindi) "अभी तक कोई सुरक्षा घटना दर्ज नहीं।" else "No security events recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SonicTextMuted,
                        )
                    } else {
                        securityEvents.take(10).forEach { ev ->
                            val dotColor = if (ev.blocked) SonicError else SonicSuccess
                            val rel = remember(ev.createdAt) {
                                val ms = ev.createdAt?.toDate()?.time
                                if (ms != null) {
                                    DateUtils.getRelativeTimeSpanString(
                                        ms,
                                        System.currentTimeMillis(),
                                        DateUtils.MINUTE_IN_MILLIS,
                                    ).toString()
                                } else "Just now"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x44120822))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ev.typeEnum.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = SonicTextPrimary,
                                    )
                                    Text(
                                        text = ev.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SonicTextSecondary,
                                    )
                                }
                                Text(
                                    text = rel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SonicTextMuted,
                                )
                            }
                        }
                    }
                }
            }

            bottomBarSpacer()
        }
    }
}

@Composable
private fun SecurityMetricPill(
    label: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x55120822))
            .border(
                1.dp,
                if (active) GlassBorderPink else GlassBorderSubtle,
                RoundedCornerShape(14.dp),
            )
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = if (active) SonicLavenderGlow else SonicTextMuted,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SonicTextMuted,
        )
    }
}
