package com.example.ui.screens

import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AmbientReading
import com.example.ai.AmbientRecordingItem
import com.example.ai.AmbientRecordingStore
import com.example.ai.AmbientSettingsState
import com.example.ai.InterruptionPolicy
import com.example.data.AppLanguage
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
import com.example.ui.theme.SonicSurfaceElevated
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary
import com.example.ui.theme.SonicWarning

@Composable
fun AmbientListeningCard(
    language: AppLanguage,
    serviceStatus: BackgroundServiceStatus,
    ambientLevel: Float,
    ambientReading: AmbientReading?,
    isPaused: Boolean,
    isRecording: Boolean,
    recordingDurationMs: Long,
    settings: AmbientSettingsState,
    recordings: List<AmbientRecordingItem>,
    onStartAmbient: () -> Unit,
    onPauseAmbient: () -> Unit,
    onResumeAmbient: () -> Unit,
    onStopAmbient: () -> Unit,
    onStartRecordingWithConsent: () -> Unit,
    onStopRecording: () -> Unit,
    onSelectPolicy: (InterruptionPolicy) -> Unit,
    onToggleAutoAdapt: (Boolean) -> Unit,
    onConfirmConsent: (Boolean) -> Unit,
    onDeleteRecording: (String) -> Unit,
    onDeleteAllRecordings: () -> Unit,
) {
    val isHindi = language == AppLanguage.HI
    var showConsentDialog by remember { mutableStateOf(false) }
    var checkedNotifyNearby by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    val isAmbientActive = serviceStatus == BackgroundServiceStatus.LISTENING_AMBIENT ||
        serviceStatus == BackgroundServiceStatus.PAUSED_AMBIENT ||
        serviceStatus == BackgroundServiceStatus.RECORDING_WITH_CONSENT

    val pulseTransition = rememberInfiniteTransition(label = "ambient_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "pulse_alpha",
    )

    val badgeColor by animateColorAsState(
        targetValue = when {
            isRecording -> SonicError
            isPaused -> SonicWarning
            isAmbientActive -> SonicSuccess
            serviceStatus == BackgroundServiceStatus.MIC_UNAVAILABLE -> SonicError
            else -> SonicTextMuted
        },
        label = "ambient_badge_color",
    )

    val badgeLabel = when {
        isRecording -> if (isHindi) "रिकॉर्डिंग" else "Recording"
        isPaused -> if (isHindi) "रुका हुआ" else "Paused"
        isAmbientActive -> if (isHindi) "सक्रिय (स्थानीय)" else "Live (Local)"
        serviceStatus == BackgroundServiceStatus.MIC_UNAVAILABLE -> if (isHindi) "माइक बंद" else "Mic Error"
        else -> if (isHindi) "बंद" else "Off"
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            containerColor = SonicSurfaceElevated,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.FiberManualRecord,
                        contentDescription = null,
                        tint = SonicError,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "रिकॉर्डिंग सहमति आवश्यक" else "Recording Consent Required",
                        color = SonicTextPrimary,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isHindi) {
                            "SONIC AI कभी भी चुपचाप रिकॉर्डिंग नहीं करता। ऑडियो केवल आपके फ़ोन में निजी रूप से WAV फ़ाइल में सहेजा जाएगा — क्लाउड पर कभी अपलोड नहीं होगा।"
                        } else {
                            "SONIC AI never records secretly. Audio is saved strictly as a local WAV file inside private app storage and is NEVER uploaded to any cloud server."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(
                            checked = checkedNotifyNearby,
                            onCheckedChange = { checkedNotifyNearby = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = SonicNeonPink,
                                uncheckedColor = SonicTextMuted,
                            ),
                            modifier = Modifier.testTag("ambient_consent_checkbox"),
                        )
                        Text(
                            text = if (isHindi) {
                                "मैंने आस-पास मौजूद सभी लोगों को सूचित कर दिया है और उनकी सहमति ली है।"
                            } else {
                                "I have notified all nearby people and obtained required consent to record."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SonicTextPrimary,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = checkedNotifyNearby,
                    onClick = {
                        onConfirmConsent(true)
                        showConsentDialog = false
                        onStartRecordingWithConsent()
                    },
                    modifier = Modifier.testTag("ambient_consent_confirm_button"),
                ) {
                    Text(
                        text = if (isHindi) "सहमति के साथ शुरू करें" else "Start Recording",
                        color = if (checkedNotifyNearby) SonicNeonPink else SonicTextMuted,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel", color = SonicLavenderGlow)
                }
            },
        )
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            containerColor = SonicSurfaceElevated,
            title = {
                Text(
                    text = if (isHindi) "सभी रिकॉर्डिंग हटाएँ?" else "Delete All Recordings?",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Text(
                    text = if (isHindi) {
                        "फ़ोन में सहेजी गई सभी ${recordings.size} स्थानीय ऑडियो फ़ाइलें स्थायी रूप से हट जाएँगी।"
                    } else {
                        "This permanently deletes all ${recordings.size} locally saved WAV recordings from this device."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SonicTextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllConfirm = false
                        onDeleteAllRecordings()
                    },
                    modifier = Modifier.testTag("ambient_delete_all_confirm"),
                ) {
                    Text(if (isHindi) "सभी हटाएँ" else "Delete All", color = SonicError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel", color = SonicLavenderGlow)
                }
            },
        )
    }

    GlassCard(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ambient_listening_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SecurityCardHeader(
                icon = Icons.Filled.GraphicEq,
                title = if (isHindi) "परिवेश श्रवण और स्थिति समझ" else "Ambient Listening & Awareness",
                badgeText = badgeLabel,
                badgeColor = badgeColor,
            )

            Text(
                text = if (isHindi) {
                    "केवल आपकी स्पष्ट अनुमति से, स्थानीय (ऑन-डिवाइस) ऑडियो विश्लेषण द्वारा माहौल, शोर और तेज़/आपातकालीन आवाज़ों का अनुमान लगाता है। डिफ़ॉल्ट रूप से कोई ऑडियो सेव या अपलोड नहीं होता।"
                } else {
                    "With explicit permission, analyzes acoustics strictly on-device (free, zero cloud upload) to estimate room mood, nearby conversation, and urgent spikes. No audio is saved by default."
                },
                style = MaterialTheme.typography.bodySmall,
                color = SonicTextSecondary,
            )

            // Visible Live Mic / Recording Status Banner
            if (isAmbientActive) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isRecording) Color(0x553B0A1A) else Color(0x4410221C),
                    border = BorderStroke(
                        1.dp,
                        if (isRecording) SonicError else if (isPaused) SonicWarning else SonicSuccess,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ambient_live_indicator"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .alpha(if (isPaused) 1f else pulseAlpha)
                                        .clip(CircleShape)
                                        .background(if (isRecording) SonicError else if (isPaused) SonicWarning else SonicSuccess)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        isRecording -> if (isHindi) {
                                            "सहमति रिकॉर्डिंग चालू • ${AmbientRecordingStore.formatDuration(recordingDurationMs)}"
                                        } else {
                                            "RECORDING WITH CONSENT • ${AmbientRecordingStore.formatDuration(recordingDurationMs)}"
                                        }
                                        isPaused -> if (isHindi) "माइक्रोफ़ोन रोका गया" else "Microphone Paused"
                                        else -> if (isHindi) "लाइव माइक सक्रिय • ऑडियो सेव नहीं" else "MIC ACTIVE • No audio saved"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isRecording) SonicError else if (isPaused) SonicWarning else SonicSuccess,
                                )
                            }
                            Text(
                                text = ambientReading?.let { "${it.rmsDb.toInt()} dBFS" } ?: "--",
                                style = MaterialTheme.typography.labelSmall,
                                color = SonicTextSecondary,
                            )
                        }

                        LinearProgressIndicator(
                            progress = { if (isPaused) 0f else ambientLevel.coerceIn(0f, 1f) },
                            color = if (isRecording) SonicError else SonicNeonPink,
                            trackColor = Color(0x4426153C),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )

                        ambientReading?.let { r ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isHindi) r.environment.labelHi else r.environment.labelEn,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = SonicTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${if (isHindi) r.estimatedMode.labelHi else r.estimatedMode.label} • ${(r.confidence * 100).toInt()}% est.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SonicLavenderGlow,
                                )
                            }
                            Text(
                                text = if (isHindi) r.evidenceHi else r.evidenceEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = SonicTextSecondary,
                            )
                        }
                    }
                }
            }

            // Primary Start / Pause / Resume / Stop Controls
            if (!isAmbientActive) {
                NeonPrimaryButton(
                    text = if (isHindi) "परिवेश श्रवण शुरू करें (स्थानीय)" else "Start Ambient Listening",
                    onClick = onStartAmbient,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ambient_start_button"),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        onClick = if (isPaused) onResumeAmbient else onPauseAmbient,
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0x551F1033),
                        border = BorderStroke(1.dp, if (isPaused) SonicSuccess else SonicWarning),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("ambient_pause_resume_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = if (isPaused) "Resume listening" else "Pause listening",
                                tint = if (isPaused) SonicSuccess else SonicWarning,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPaused) {
                                    if (isHindi) "फिर से शुरू" else "Resume"
                                } else {
                                    if (isHindi) "रोकें" else "Pause"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = SonicTextPrimary,
                            )
                        }
                    }

                    Surface(
                        onClick = onStopAmbient,
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0x442E0D1E),
                        border = BorderStroke(1.dp, SonicError.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("ambient_stop_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop ambient listening",
                                tint = SonicError,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "बंद करें" else "Stop",
                                style = MaterialTheme.typography.labelLarge,
                                color = SonicError,
                            )
                        }
                    }
                }
            }

            // Smart Interruption Policy
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isHindi) "कब बोलें / सूचना दें (स्मार्ट इंटरप्शन)" else "When to Notify (Smart Interruption)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = SonicLavenderGlow,
                )
                InterruptionPolicy.entries.forEach { policy ->
                    val selected = settings.interruptionPolicy == policy
                    Surface(
                        onClick = { onSelectPolicy(policy) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) Color(0x55FF2E93) else Color(0x33120822),
                        border = BorderStroke(1.dp, if (selected) SonicNeonPink else GlassBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("ambient_policy_${policy.name.lowercase()}"),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = if (isHindi) policy.labelHi else policy.labelEn,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = SonicTextPrimary,
                            )
                            Text(
                                text = if (isHindi) policy.detailHi else policy.detailEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = SonicTextMuted,
                            )
                        }
                    }
                }
            }

            // Auto-adapt personality toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "पर्सनैलिटी के लिए ध्वनि संकेत उपयोग करें" else "Adapt Tone from Live Acoustics",
                        style = MaterialTheme.typography.labelLarge,
                        color = SonicTextPrimary,
                    )
                    Text(
                        text = if (isHindi) "केवल अनुमान के रूप में — कभी पक्का तथ्य नहीं मानता" else "Treated strictly as an estimate; never assumed certain",
                        style = MaterialTheme.typography.labelSmall,
                        color = SonicTextMuted,
                    )
                }
                Switch(
                    checked = settings.autoAdaptFromAmbient,
                    onCheckedChange = onToggleAutoAdapt,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SonicTextPrimary,
                        checkedTrackColor = SonicElectricViolet,
                    ),
                    modifier = Modifier.testTag("ambient_auto_adapt_switch"),
                )
            }

            // Consent-Gated Local Recording Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x44120822))
                    .border(1.dp, if (isRecording) SonicError.copy(alpha = 0.7f) else GlassBorderViolet, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = if (isRecording) SonicError else SonicNeonPink,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHindi) "स्थानीय रिकॉर्डिंग (केवल सहमति पर)" else "Local Recording (Consent-Gated)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = SonicTextPrimary,
                        )
                    }
                }

                Surface(
                    onClick = {
                        if (isRecording) {
                            onStopRecording()
                        } else {
                            checkedNotifyNearby = false
                            showConsentDialog = true
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isRecording) Color(0x668F1D2C) else Color(0x441F1033),
                    border = BorderStroke(1.dp, if (isRecording) SonicError else GlassBorderPink),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ambient_record_toggle_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                            contentDescription = if (isRecording) "Stop recording" else "Record with consent",
                            tint = SonicError,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isRecording) {
                                if (isHindi) "रिकॉर्डिंग रोकें और सहेजें" else "Stop & Save Recording"
                            } else {
                                if (isHindi) "सहमति के साथ रिकॉर्ड करें" else "Record with Consent"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = SonicTextPrimary,
                        )
                    }
                }

                // Saved Local Recordings List
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isHindi) {
                            "सहेजी गई फ़ाइलें (${recordings.size})"
                        } else {
                            "Saved on Device (${recordings.size})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = SonicLavenderGlow,
                    )
                    if (recordings.isNotEmpty()) {
                        IconButton(
                            onClick = { showDeleteAllConfirm = true },
                            modifier = Modifier.testTag("ambient_delete_all_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Delete all local recordings",
                                tint = SonicError,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                if (recordings.isEmpty()) {
                    Text(
                        text = if (isHindi) "कोई ऑडियो रिकॉर्डिंग सहेजी नहीं गई है।" else "No local recordings saved.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SonicTextMuted,
                    )
                } else {
                    recordings.take(8).forEach { rec ->
                        val relTime = remember(rec.createdAtMs) {
                            DateUtils.getRelativeTimeSpanString(
                                rec.createdAtMs,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                            ).toString()
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x551B0F2E))
                                .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.fileName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SonicTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${AmbientRecordingStore.formatDuration(rec.durationMs)} • ${AmbientRecordingStore.formatSizeBytes(rec.sizeBytes)} • $relTime",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SonicTextMuted,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteRecording(rec.fileName) },
                                modifier = Modifier.testTag("ambient_delete_${rec.fileName}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete recording",
                                    tint = SonicError.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Honest Native Android & Acoustic Limits Disclosure
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x33120822))
                    .padding(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.PrivacyTip,
                    contentDescription = null,
                    tint = SonicLavenderGlow,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (isHindi) {
                        "सीमाएँ और सुरक्षा: Android सिस्टम माइक्रोफ़ोन इंडिकेटर हमेशा दिखाता है। स्थानीय DSP केवल ध्वनि ऊर्जा/लय का अनुमान लगाता है — भावना की 100% पुष्टि नहीं कर सकता। गहरी आवाज़ पहचान (हँसी/रोना) के लिए नेटिव TFLite/MediaPipe ऑडियो मॉडल और लगातार ट्रांसक्रिप्शन के लिए अलग अनुमति आवश्यक है।"
                    } else {
                        "Native Android Limits: Android displays a mandatory OS mic dot & ongoing notification while listening. Local DSP estimates acoustics (energy, rhythm, spikes) and cannot confirm human emotions with certainty. Semantic sound classification (laughter/crying) requires a native on-device ML model (e.g., TFLite YAMNet/MediaPipe), and continuous HI/EN transcription requires foreground SpeechRecognizer or an offline model."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SonicTextMuted,
                )
            }
        }
    }
}
