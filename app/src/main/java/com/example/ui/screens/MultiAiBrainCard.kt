package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiBillingTier
import com.example.ai.AiProviderInfo
import com.example.ai.AiProviderStatus
import com.example.data.AiProviderId
import com.example.data.AppLanguage
import com.example.ui.components.GlassCard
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

fun aiStatusColor(status: AiProviderStatus): Color = when (status) {
    AiProviderStatus.CONNECTED -> SonicSuccess
    AiProviderStatus.NOT_CONFIGURED -> SonicWarning
    AiProviderStatus.QUOTA_EXHAUSTED -> SonicWarning
    AiProviderStatus.AUTH_ERROR -> SonicError
    AiProviderStatus.UNAVAILABLE -> SonicWarning
    AiProviderStatus.ERROR -> SonicError
}

fun aiBillingTierColor(tier: AiBillingTier): Color = when (tier) {
    AiBillingTier.FREE_BUILTIN -> SonicSuccess
    AiBillingTier.FREE_TIER_KEY -> SonicLavenderGlow
    AiBillingTier.PAID_API -> SonicError
}

@Composable
fun MultiAiBrainCard(
    selectedProvider: AiProviderId,
    autoFallbackEnabled: Boolean,
    allowPaidFallback: Boolean,
    compareModeEnabled: Boolean,
    providerStatuses: List<AiProviderInfo>,
    testingProviderId: AiProviderId?,
    language: AppLanguage,
    onSelectProvider: (AiProviderId) -> Unit,
    onTestProvider: (AiProviderId) -> Unit,
    onToggleAutoFallback: (Boolean) -> Unit,
    onToggleAllowPaidFallback: (Boolean) -> Unit,
    onToggleCompareMode: (Boolean) -> Unit,
) {
    val isHindi = language == AppLanguage.HI
    var showPaidConfirmDialog by remember { mutableStateOf(false) }
    var showSetupGuide by remember { mutableStateOf(false) }

    if (showPaidConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showPaidConfirmDialog = false },
            containerColor = SonicSurfaceElevated,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = SonicWarning,
                )
            },
            title = {
                Text(
                    text = if (isHindi) "पेड AI API की अनुमति दें?" else "Allow Paid AI API?",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Text(
                    text = if (isHindi) {
                        "पेड प्रदाता (जैसे OpenAI ChatGPT API) आपके अकाउंट से शुल्क काट सकते हैं। फ्री प्रदाता (Gemini, Groq, OpenRouter :free) हमेशा पहले उपयोग किए जाएंगे। क्या आप अनुमति देना चाहते हैं?"
                    } else {
                        "Paid providers (such as the official OpenAI ChatGPT API) bill your API account per token. Free providers (Gemini, Groq, OpenRouter :free) are always tried first. Allow paid API access on this device?"
                    },
                    color = SonicTextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPaidConfirmDialog = false
                        onToggleAllowPaidFallback(true)
                    },
                    modifier = Modifier.testTag("confirm_paid_api_button"),
                ) {
                    Text(
                        text = if (isHindi) "हाँ, अनुमति दें" else "Approve Paid API",
                        color = SonicNeonPink,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showPaidConfirmDialog = false }) {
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
                        imageVector = Icons.Filled.Hub,
                        contentDescription = null,
                        tint = SonicNeonPink,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "मल्टी-AI ब्रेन राउटर" else "Multi-AI Brain Router",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SonicTextPrimary,
                    )
                }
                Text(
                    text = if (allowPaidFallback) {
                        if (isHindi) "पेड स्वीकृत" else "Paid OK"
                    } else {
                        if (isHindi) "केवल फ्री" else "Free Only"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (allowPaidFallback) SonicWarning else SonicSuccess,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            (if (allowPaidFallback) SonicWarning else SonicSuccess).copy(alpha = 0.16f)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            Text(
                text = if (isHindi) {
                    "इनबिल्ट Google Gemini बिना API कुंजी के फ्री है। बाकी प्रदाता केवल असली API कुंजी जुड़ने पर ही कनेक्टेड दिखते हैं।"
                } else {
                    "Built-in Google Gemini is free and keyless. Third-party providers honestly show their real status and errors — never faked."
                },
                style = MaterialTheme.typography.bodySmall,
                color = SonicTextSecondary,
            )

            providerStatuses.forEach { info ->
                val selected = selectedProvider == info.id
                val statusColor = aiStatusColor(info.status)
                val tierColor = aiBillingTierColor(info.billingTier)
                val paidLocked = info.billingTier == AiBillingTier.PAID_API && !allowPaidFallback
                val isTesting = testingProviderId == info.id

                Surface(
                    onClick = { onSelectProvider(info.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) Color(0x559D4EDD) else Color(0x441A102E),
                    border = BorderStroke(
                        1.dp,
                        if (selected) SonicNeonPink else GlassBorderSubtle,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("ai_provider_${info.id.name.lowercase()}"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (isHindi) info.id.displayNameHi else info.id.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = SonicTextPrimary,
                                    )
                                    Text(
                                        text = if (isHindi) info.billingTier.labelHi else info.billingTier.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = tierColor,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(tierColor.copy(alpha = 0.14f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = info.modelLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SonicTextMuted,
                                )
                            }

                            Text(
                                text = if (isHindi) info.status.labelHi else info.status.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(statusColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }

                        Text(
                            text = if (isHindi) info.noteHi else info.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = SonicTextSecondary,
                        )

                        // Live runtime telemetry or honest last error
                        if (info.requestCount > 0 || info.lastLatencyMs > 0L || !info.lastError.isNullOrBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x55120822))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (info.requestCount > 0 || info.lastLatencyMs > 0L) {
                                    Text(
                                        text = buildString {
                                            if (info.lastLatencyMs > 0L) append("${info.lastLatencyMs}ms")
                                            if (info.requestCount > 0) {
                                                if (isNotEmpty()) append(" • ")
                                                append(if (isHindi) "${info.requestCount} कॉल" else "${info.requestCount} call(s)")
                                            }
                                            if (info.quotaHitCount > 0) {
                                                append(if (isHindi) " • ${info.quotaHitCount} कोटा हिट" else " • ${info.quotaHitCount} quota hit(s)")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SonicLavenderGlow,
                                    )
                                }
                                if (!info.lastError.isNullOrBlank()) {
                                    Text(
                                        text = info.lastError,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                    )
                                }
                            }
                        }

                        if (info.isConfigured) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (paidLocked) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = SonicWarning,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isHindi) "स्वीकृति आवश्यक" else "Approval required",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SonicWarning,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (selected) {
                                            if (isHindi) "चयनित प्राथमिक" else "Selected primary"
                                        } else {
                                            if (isHindi) "चुनने के लिए टैप करें" else "Tap to select"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) SonicNeonPink else SonicTextMuted,
                                    )
                                }

                                Surface(
                                    onClick = { onTestProvider(info.id) },
                                    enabled = !isTesting && !paidLocked,
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0x55241442),
                                    border = BorderStroke(1.dp, GlassBorderViolet),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("test_provider_${info.id.name.lowercase()}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (isTesting) {
                                            CircularProgressIndicator(
                                                color = SonicNeonPink,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.NetworkCheck,
                                                contentDescription = "Test ${info.id.displayName} connection",
                                                tint = if (paidLocked) SonicTextMuted else SonicLavenderGlow,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (isTesting) {
                                                if (isHindi) "जाँच..." else "Testing..."
                                            } else {
                                                if (isHindi) "जाँचें" else "Test"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (paidLocked) SonicTextMuted else SonicLavenderGlow,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Auto-Fallback Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isHindi) "ऑटो-फ़ॉलबैक (कोटा / त्रुटि)" else "Auto-fallback on quota or error",
                        style = MaterialTheme.typography.titleSmall,
                        color = SonicTextPrimary,
                    )
                    Text(
                        text = if (isHindi) {
                            "यदि मुख्य AI का कोटा समाप्त हो या बंद हो, तो दूसरे उपलब्ध फ्री AI पर स्विच करें"
                        } else {
                            "Automatically switch to another healthy free AI if primary hits quota or fails"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                }
                Switch(
                    checked = autoFallbackEnabled,
                    onCheckedChange = onToggleAutoFallback,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SonicTextPrimary,
                        checkedTrackColor = SonicElectricViolet,
                    ),
                    modifier = Modifier.testTag("ai_fallback_switch"),
                )
            }

            // Explicit Paid API Approval Toggle (defaults OFF)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isHindi) "पेड API की अनुमति दें" else "Allow Paid API fallback",
                        style = MaterialTheme.typography.titleSmall,
                        color = SonicTextPrimary,
                    )
                    Text(
                        text = if (isHindi) {
                            "डिफ़ॉल्ट रूप से बंद। केवल मालिक की स्पष्ट स्वीकृति पर ही OpenAI जैसे पेड API चलेंगे"
                        } else {
                            "Off by default. Paid APIs (like OpenAI) are never called without your explicit approval"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (allowPaidFallback) SonicWarning else SonicTextSecondary,
                    )
                }
                Switch(
                    checked = allowPaidFallback,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) {
                            showPaidConfirmDialog = true
                        } else {
                            onToggleAllowPaidFallback(false)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SonicTextPrimary,
                        checkedTrackColor = SonicWarning,
                    ),
                    modifier = Modifier.testTag("ai_paid_approval_switch"),
                )
            }

            // Compare Mode Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isHindi) "चैट में Compare बटन" else "Compare button in Chat",
                        style = MaterialTheme.typography.titleSmall,
                        color = SonicTextPrimary,
                    )
                    Text(
                        text = if (isHindi) {
                            "कॉन्फ़िगर किए गए AI प्रदाताओं के उत्तर साथ-साथ देखें"
                        } else {
                            "Compare replies side-by-side across configured providers"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                }
                Switch(
                    checked = compareModeEnabled,
                    onCheckedChange = onToggleCompareMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SonicTextPrimary,
                        checkedTrackColor = SonicNeonPink,
                    ),
                    modifier = Modifier.testTag("ai_compare_switch"),
                )
            }

            // Collapsible Free Setup & Security Guide (NO raw API key input boxes!)
            Surface(
                onClick = { showSetupGuide = !showSetupGuide },
                shape = RoundedCornerShape(14.dp),
                color = Color(0x55120822),
                border = BorderStroke(1.dp, GlassBorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("ai_setup_guide_toggle"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = SonicLavenderGlow,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "फ्री सेटअप और सुरक्षा जानकारी" else "Free Setup & Key Security Guide",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = SonicLavenderGlow,
                        )
                    }
                    Icon(
                        imageVector = if (showSetupGuide) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = SonicTextMuted,
                    )
                }
            }

            AnimatedVisibility(visible = showSetupGuide) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x66120822))
                        .border(1.dp, GlassBorderSubtle, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (isHindi) {
                            "• Google Gemini (इनबिल्ट फ्री): Firebase AI Logic से सुरक्षित रूप से चलता है — कोई API कुंजी नहीं चाहिए।"
                        } else {
                            "• Google Gemini (Built-in Free): Works immediately via keyless Firebase AI Logic + App Check."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextPrimary,
                    )
                    Text(
                        text = if (isHindi) {
                            "• Groq फ्री-टियर: AI Studio Secrets में GROQ_API_KEY जोड़ें (डिफ़ॉल्ट मॉडल: llama-3.1-8b-instant)।"
                        } else {
                            "• Groq Free Tier: Add GROQ_API_KEY in AI Studio Secrets (default: llama-3.1-8b-instant)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                    Text(
                        text = if (isHindi) {
                            "• OpenRouter फ्री / कम्पैटिबल: COMPATIBLE_AI_API_KEY जोड़ें (:free मॉडल बिना शुल्क)।"
                        } else {
                            "• OpenRouter Free / Compatible: Add COMPATIBLE_AI_API_KEY (defaults to :free models)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                    Text(
                        text = if (isHindi) {
                            "• OpenAI (ChatGPT API - पेड): केवल चाहने पर OPENAI_API_KEY जोड़ें और ऊपर अनुमति चालू करें।"
                        } else {
                            "• OpenAI (ChatGPT API - Paid): Optional OPENAI_API_KEY; stays locked unless you approve Paid API."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonicTextSecondary,
                    )
                    Text(
                        text = if (isHindi) {
                            "सुरक्षा नोट: इस ऐप के UI में कोई API कुंजी नहीं माँगी जाती। यदि आप सार्वजनिक APK बाँटते हैं, तो निजी थर्ड-पार्टी कुंजियों को APK में बंडल न करें — वे एक्सट्रैक्ट की जा सकती हैं।"
                        } else {
                            "Security note: Keys are never entered or shown in the app UI. For public APK distribution, avoid bundling personal third-party API keys directly inside the APK."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SonicWarning,
                    )
                }
            }
        }
    }
}
