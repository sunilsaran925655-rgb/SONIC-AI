package com.example.ui.components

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppLanguage
import com.example.security.VerificationResult
import com.example.security.VoiceChallenge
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
import kotlinx.coroutines.delay

enum class LivenessStage {
    SPEAK_CHALLENGE,
    LISTENING_STT,
    CAPTURING_PCM,
    RESULT,
}

data class LivenessDialogState(
    val challenge: VoiceChallenge,
    val stage: LivenessStage = LivenessStage.SPEAK_CHALLENGE,
    val transcript: String = "",
    val statusMessage: String? = null,
    val result: VerificationResult? = null,
)

@Composable
fun VoiceLivenessDialog(
    state: LivenessDialogState,
    language: AppLanguage,
    pinSet: Boolean,
    onStartChallengeSpeech: () -> Unit,
    onRefreshChallenge: () -> Unit,
    onUsePinFallback: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isHindi = language == AppLanguage.HI
    var secondsLeft by remember(state.challenge.nonce) {
        mutableLongStateOf(state.challenge.secondsRemaining())
    }

    LaunchedEffect(state.challenge.nonce, state.stage) {
        while (state.stage != LivenessStage.RESULT && secondsLeft > 0L) {
            delay(500L)
            secondsLeft = state.challenge.secondsRemaining()
        }
    }

    val expired = secondsLeft <= 0L && state.stage != LivenessStage.RESULT

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassCard(
            shape = RoundedCornerShape(28.dp),
            fillColor = Color(0xF2120822),
            borderBrush = Brush.linearGradient(listOf(GlassBorderPink, GlassBorderViolet)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("voice_liveness_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(SonicNeonPink.copy(alpha = 0.35f), SonicElectricViolet.copy(alpha = 0.35f))
                                    )
                                )
                                .border(1.dp, GlassBorderPink, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.result?.verified == true) Icons.Filled.VerifiedUser else Icons.Filled.Shield,
                                contentDescription = null,
                                tint = if (state.result?.verified == true) SonicSuccess else SonicLavenderGlow,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isHindi) "लाइव ओनर सत्यापन" else "Live Owner Verification",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SonicTextPrimary,
                            )
                            Text(
                                text = if (isHindi) {
                                    "चैलेंज + वॉइसप्रिंट + एंटी-रिप्ले"
                                } else {
                                    "Challenge + Voiceprint + Anti-Replay"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SonicLavenderGlow,
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("liveness_dialog_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close verification dialog",
                            tint = SonicTextSecondary,
                        )
                    }
                }

                // Step progress bar
                val stepProgress = when (state.stage) {
                    LivenessStage.SPEAK_CHALLENGE -> 0.2f
                    LivenessStage.LISTENING_STT -> 0.48f
                    LivenessStage.CAPTURING_PCM -> 0.80f
                    LivenessStage.RESULT -> 1f
                }
                LinearProgressIndicator(
                    progress = { stepProgress },
                    color = when {
                        state.result?.verified == true -> SonicSuccess
                        state.stage == LivenessStage.RESULT -> SonicError
                        else -> SonicNeonPink
                    },
                    trackColor = Color(0x441A102E),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )

                // Randomized Challenge Phrase Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0x661A102E))
                        .border(1.dp, if (expired) SonicError.copy(alpha = 0.6f) else GlassBorderPink, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when (state.stage) {
                                LivenessStage.CAPTURING_PCM ->
                                    if (isHindi) "चरण 2: फिर से लाइव बोलें" else "STEP 2: REPEAT LIVE NOW"
                                LivenessStage.RESULT ->
                                    if (isHindi) "सत्यापन परिणाम" else "VERIFICATION RESULT"
                                else ->
                                    if (isHindi) "चरण 1: यह वाक्य लाइव बोलें" else "STEP 1: SPEAK THIS LIVE"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SonicLavenderGlow,
                        )
                        if (state.stage != LivenessStage.RESULT) {
                            Text(
                                text = if (expired) "Expired" else "${secondsLeft}s",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (expired || secondsLeft <= 8L) SonicError else SonicWarning,
                            )
                        }
                    }

                    Text(
                        text = if (state.stage == LivenessStage.CAPTURING_PCM) {
                            "\"${state.challenge.confirmCue}\""
                        } else {
                            "\"${state.challenge.phrase}\""
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = SonicTextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("liveness_challenge_phrase"),
                    )

                    Text(
                        text = when (state.stage) {
                            LivenessStage.SPEAK_CHALLENGE ->
                                "One-time random phrase. Text match alone never unlocks owner mode."
                            LivenessStage.LISTENING_STT ->
                                "Listening for live challenge phrase..."
                            LivenessStage.CAPTURING_PCM ->
                                "Recording raw mic audio for voiceprint, anti-replay & liveness DSP..."
                            LivenessStage.RESULT ->
                                state.result?.verdict?.label ?: "Denied"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SonicTextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                if (state.transcript.isNotBlank()) {
                    Text(
                        text = "Heard: \"${state.transcript}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicLavenderGlow,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (!state.statusMessage.isNullOrBlank()) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.result?.verified == true) SonicSuccess else SonicWarning,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Detailed real DSP metrics when result is available
                state.result?.let { res ->
                    val statusColor = when {
                        res.verified -> SonicSuccess
                        res.spoofFlagged -> SonicWarning
                        else -> SonicError
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(statusColor.copy(alpha = 0.13f))
                            .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (res.verified) Icons.Filled.VerifiedUser else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = res.verdict.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MetricChip("Match", "${(res.score * 100).toInt()}%", Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(6.dp))
                            MetricChip("Live", "${(res.livenessScore * 100).toInt()}%", Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(6.dp))
                            MetricChip("Replay", "${(res.replayRisk * 100).toInt()}%", Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(6.dp))
                            MetricChip("SNR", "${res.snrDb.toInt()}dB", Modifier.weight(1f))
                        }

                        Text(
                            text = if (res.usedUnprocessedMic) {
                                "Mic source: Raw UNPROCESSED audio"
                            } else {
                                "Mic source: VOICE_RECOGNITION (device lacks raw UNPROCESSED support)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SonicTextMuted,
                        )

                        if (!res.spoofReason.isNullOrBlank()) {
                            Text(
                                text = res.spoofReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = SonicWarning,
                            )
                        }
                        if (res.flags.isNotEmpty() && !res.verified) {
                            res.flags.take(2).forEach { flag ->
                                Text(
                                    text = "• $flag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SonicTextSecondary,
                                )
                            }
                        }
                    }
                }

                // Actions
                when (state.stage) {
                    LivenessStage.SPEAK_CHALLENGE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NeonPrimaryButton(
                                text = if (expired) "New Challenge" else "Speak Live",
                                onClick = if (expired) onRefreshChallenge else onStartChallengeSpeech,
                                leadingContent = {
                                    Icon(
                                        imageVector = if (expired) Icons.Filled.Refresh else Icons.Filled.Mic,
                                        contentDescription = null,
                                        tint = SonicTextPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("liveness_speak_button"),
                            )
                            Surface(
                                onClick = onRefreshChallenge,
                                shape = RoundedCornerShape(28.dp),
                                color = Color(0x55241442),
                                border = BorderStroke(1.dp, GlassBorderViolet),
                                modifier = Modifier
                                    .size(54.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("liveness_refresh_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "New challenge phrase",
                                        tint = SonicLavenderGlow,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }

                    LivenessStage.LISTENING_STT, LivenessStage.CAPTURING_PCM -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                color = SonicNeonPink,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (state.stage == LivenessStage.LISTENING_STT) {
                                    "Listening live..."
                                } else {
                                    "Checking voiceprint & anti-replay..."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicLavenderGlow,
                            )
                        }
                    }

                    LivenessStage.RESULT -> {
                        if (state.result?.verified == true) {
                            NeonPrimaryButton(
                                text = if (isHindi) "जारी रखें" else "Continue as Owner",
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("liveness_done_button"),
                            )
                        } else {
                            NeonPrimaryButton(
                                text = if (isHindi) "नए वाक्य से फिर प्रयास करें" else "Retry with Fresh Phrase",
                                onClick = onRefreshChallenge,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("liveness_retry_button"),
                            )
                        }
                    }
                }

                // Always offer PIN fallback when verification hasn't passed
                if (state.result?.verified != true && pinSet) {
                    Surface(
                        onClick = onUsePinFallback,
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0x441A102E),
                        border = BorderStroke(1.dp, GlassBorderViolet),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("liveness_pin_fallback_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = SonicLavenderGlow,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "इसके बजाय ओनर PIN उपयोग करें" else "Use Owner PIN Fallback",
                                style = MaterialTheme.typography.labelLarge,
                                color = SonicTextPrimary,
                            )
                        }
                    }
                }

                Text(
                    text = "Software mic heuristics cannot guarantee 100% protection against studio playback or neural voice clones. Never rely on voice alone for critical secrets.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SonicTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = if (isHindi) "बंद करें" else "Close",
                        color = SonicTextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x55120822))
            .border(1.dp, GlassBorderSubtle, RoundedCornerShape(10.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = SonicTextPrimary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SonicTextMuted,
        )
    }
}
