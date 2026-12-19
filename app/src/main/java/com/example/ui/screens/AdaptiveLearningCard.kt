package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AdaptivePersonaSnapshot
import com.example.data.AppLanguage
import com.example.data.PersonalityMode
import com.example.ui.components.GlassCard
import com.example.ui.theme.GlassBorderSubtle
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
fun AdaptiveLearningCard(
    snapshot: AdaptivePersonaSnapshot,
    language: AppLanguage,
    onToggleAutoAdapt: (Boolean) -> Unit,
    onToggleUseContext: (Boolean) -> Unit,
    onToggleUseVoiceCues: (Boolean) -> Unit,
    onResetLearned: () -> Unit,
) {
    val isHindi = language == AppLanguage.HI
    var showResetDialog by remember { mutableStateOf(false) }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = SonicSurfaceElevated,
            title = {
                Text(
                    text = if (isHindi) "सीखी गई पसंद रीसेट करें?" else "Reset Adaptive Learning?",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Text(
                    text = if (isHindi) {
                        "यह इस डिवाइस पर सहेजी गई सभी मूड प्राथमिकताओं और भाषा संकेतों को हटा देगा।"
                    } else {
                        "This clears all locally learned personality weights, language counts, and decision feedback on this device."
                    },
                    color = SonicTextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetLearned()
                    },
                    modifier = Modifier.testTag("confirm_reset_adaptive_button"),
                ) {
                    Text(
                        text = if (isHindi) "रीसेट करें" else "Reset",
                        color = SonicError,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(
                        text = if (isHindi) "रद्द करें" else "Cancel",
                        color = SonicTextSecondary,
                    )
                }
            },
        )
    }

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
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = SonicNeonPink,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "अडैप्टिव पर्सनैलिटी और स्थिति समझ" else "Adaptive Personality & Learning",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SonicTextPrimary,
                    )
                }
                Text(
                    text = if (snapshot.autoAdaptEnabled) {
                        if (isHindi) "ऑटो चालू" else "Auto ON"
                    } else {
                        if (isHindi) "मैनुअल" else "Manual"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (snapshot.autoAdaptEnabled) SonicSuccess else SonicTextMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            (if (snapshot.autoAdaptEnabled) SonicSuccess else SonicTextMuted).copy(alpha = 0.16f)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            // Auto-adapt toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isHindi) "स्वचालित मूड चयन" else "Automatic mode adaptation",
                        style = MaterialTheme.typography.titleSmall,
                        color = SonicTextPrimary,
                    )
                    Text(
                        text = if (isHindi) {
                            "बातचीत के संदर्भ के अनुसार सैवेज, प्रोफेशनल, सहानुभूति, मज़ाकिया, दोस्ताना या गंभीर मोड चुनें"
                        } else {
                            "Switch between Savage, Professional, Comfort, Funny, Friendly & Serious automatically"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                }
                Switch(
                    checked = snapshot.autoAdaptEnabled,
                    onCheckedChange = onToggleAutoAdapt,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SonicTextPrimary,
                        checkedTrackColor = SonicNeonPink,
                    ),
                    modifier = Modifier.testTag("adaptive_auto_switch"),
                )
            }

            // Recent context toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isHindi) "हाल की बातचीत का संदर्भ" else "Use recent chat context",
                        style = MaterialTheme.typography.titleSmall,
                        color = SonicTextPrimary,
                    )
                    Text(
                        text = if (isHindi) {
                            "केवल मेमोरी में स्थिति समझने के लिए पिछले कुछ संदेशों को देखे"
                        } else {
                            "Inspects last few messages in memory only — never secretly uploaded"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                }
                Switch(
                    checked = snapshot.useRecentContext,
                    onCheckedChange = onToggleUseContext,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SonicTextPrimary,
                        checkedTrackColor = SonicElectricViolet,
                    ),
                    modifier = Modifier.testTag("adaptive_context_switch"),
                )
            }

            // Active mic voice cues toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isHindi) "सक्रिय माइक टोन संकेत" else "Use active mic tone cues",
                        style = MaterialTheme.typography.titleSmall,
                        color = SonicTextPrimary,
                    )
                    Text(
                        text = if (isHindi) {
                            "केवल जब आप खुद माइक दबाएँ तब आवाज़ की गति/ऊर्जा देखे (कोई छिपी रिकॉर्डिंग नहीं)"
                        } else {
                            "Checks pace & energy only during explicit mic taps — zero background listening"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                }
                Switch(
                    checked = snapshot.useActiveVoiceCues,
                    onCheckedChange = onToggleUseVoiceCues,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SonicTextPrimary,
                        checkedTrackColor = SonicElectricViolet,
                    ),
                    modifier = Modifier.testTag("adaptive_voice_cues_switch"),
                )
            }

            // Learned preferences summary (local only)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x55120822))
                    .border(1.dp, GlassBorderSubtle, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isHindi) "स्थानीय रूप से सीखी गई पसंद" else "Locally Learned Preferences",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = SonicLavenderGlow,
                    )
                    Text(
                        text = if (isHindi) {
                            "${snapshot.feedbackCount} फ़ीडबैक • ${snapshot.correctionCount} सुधार"
                        } else {
                            "${snapshot.feedbackCount} feedback • ${snapshot.correctionCount} edits"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SonicTextMuted,
                    )
                }

                val summary = snapshot.buildLearnedSummaryEn()
                Text(
                    text = summary.ifBlank {
                        if (isHindi) {
                            "अभी कोई फ़ीडबैक नहीं है। चैट में 👍 या ✏️ दबाकर SONIC को अपनी पसंद सिखाएँ।"
                        } else {
                            "No feedback yet. Tap 👍 or ✏️ on the mood badge in Chat to teach SONIC your style."
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SonicTextSecondary,
                )

                // Compact preference bars for all 6 personality modes
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    PersonalityMode.entries.forEach { mode ->
                        val weight = snapshot.modeWeights[mode] ?: 0
                        val fillFraction = ((weight + 5f) / 15f).coerceIn(0.06f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isHindi) mode.labelHi else mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = SonicTextSecondary,
                                modifier = Modifier.width(86.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0x442B1A4A)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(fillFraction)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            when {
                                                weight > 0 -> Brush.horizontalGradient(listOf(SonicElectricViolet, SonicNeonPink))
                                                weight < 0 -> Brush.horizontalGradient(listOf(SonicWarning.copy(alpha = 0.6f), SonicError.copy(alpha = 0.6f)))
                                                else -> Brush.horizontalGradient(listOf(SonicTextMuted.copy(alpha = 0.35f), SonicTextMuted.copy(alpha = 0.35f)))
                                            }
                                        ),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (weight > 0) "+$weight" else "$weight",
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    weight > 0 -> SonicLavenderGlow
                                    weight < 0 -> SonicWarning
                                    else -> SonicTextMuted
                                },
                                modifier = Modifier.width(24.dp),
                            )
                        }
                    }
                }

                // Reset button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Surface(
                        onClick = { showResetDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x442E0D1E),
                        border = BorderStroke(1.dp, SonicError.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reset_adaptive_learning_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Reset learned personality preferences",
                                tint = SonicError,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isHindi) "रीसेट करें" else "Reset Learned",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SonicError,
                            )
                        }
                    }
                }
            }

            // Honest Privacy & Native Android Limits Disclosure
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x441B102E))
                    .padding(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Filled.PrivacyTip,
                    contentDescription = null,
                    tint = SonicLavenderGlow,
                    modifier = Modifier.size(16.dp).padding(top = 2.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isHindi) {
                        "गोपनीयता: मूड और स्थिति हमेशा एक अनुमान हैं, पक्के तथ्य नहीं। Android पर बिना अनुमति के बैकग्राउंड में आवाज़ सुनना या ऑडियो रिकॉर्ड करना प्रतिबंधित है। कोई कच्चा ऑडियो सेव या अपलोड नहीं होता।"
                    } else {
                        "Privacy: Emotion/situation cues are estimates, never confirmed facts. No secret listening or recording — Android requires explicit foreground mic permission, and raw audio is never saved or uploaded."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SonicTextSecondary,
                )
            }
        }
    }
}
