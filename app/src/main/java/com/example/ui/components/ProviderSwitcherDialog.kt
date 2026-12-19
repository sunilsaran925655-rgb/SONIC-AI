package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.AiBillingTier
import com.example.ai.AiProviderInfo
import com.example.data.AiProviderId
import com.example.data.AppLanguage
import com.example.ui.screens.aiBillingTierColor
import com.example.ui.screens.aiStatusColor
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary
import com.example.ui.theme.SonicWarning

@Composable
fun ProviderSwitcherDialog(
    selectedProvider: AiProviderId,
    providerStatuses: List<AiProviderInfo>,
    allowPaidFallback: Boolean,
    language: AppLanguage,
    onSelectProvider: (AiProviderId) -> Unit,
    onComparePrompt: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isHindi = language == AppLanguage.HI

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassCard(
            shape = RoundedCornerShape(26.dp),
            fillColor = Color(0xF2120822),
            borderBrush = Brush.linearGradient(listOf(GlassBorderPink, GlassBorderViolet)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("provider_switcher_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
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
                            text = if (isHindi) "AI ब्रेन चुनें" else "Switch AI Brain",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = SonicTextPrimary,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close provider switcher",
                            tint = SonicTextSecondary,
                        )
                    }
                }

                providerStatuses.forEach { info ->
                    val selected = selectedProvider == info.id
                    val statusColor = aiStatusColor(info.status)
                    val tierColor = aiBillingTierColor(info.billingTier)
                    val paidLocked = info.billingTier == AiBillingTier.PAID_API && !allowPaidFallback

                    Surface(
                        onClick = {
                            onSelectProvider(info.id)
                            if (!paidLocked) onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) Color(0x559D4EDD) else Color(0x441A102E),
                        border = BorderStroke(
                            1.dp,
                            if (selected) SonicNeonPink else GlassBorderSubtle,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("switcher_provider_${info.id.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tierColor,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(tierColor.copy(alpha = 0.14f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = if (!info.lastError.isNullOrBlank()) {
                                        info.lastError
                                    } else if (paidLocked) {
                                        if (isHindi) "सेटिंग्स में पेड API अनुमति आवश्यक" else "Approve Paid API in Settings first"
                                    } else {
                                        info.modelLabel
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!info.lastError.isNullOrBlank()) statusColor else SonicTextMuted,
                                    maxLines = 2,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (paidLocked) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Paid API locked",
                                        tint = SonicWarning,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Selected provider",
                                        tint = SonicNeonPink,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = if (isHindi) info.status.labelHi else info.status.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = statusColor,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(statusColor.copy(alpha = 0.16f))
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        onClick = {
                            onDismiss()
                            onComparePrompt()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0x55241442),
                        border = BorderStroke(1.dp, GlassBorderPink),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("switcher_compare_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CompareArrows,
                                contentDescription = null,
                                tint = SonicNeonPink,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "तुलना करें" else "Compare",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SonicTextPrimary,
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0x441A102E),
                        border = BorderStroke(1.dp, GlassBorderViolet),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("switcher_settings_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isHindi) "AI सेटिंग्स" else "AI Settings",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SonicLavenderGlow,
                            )
                        }
                    }
                }
            }
        }
    }
}
