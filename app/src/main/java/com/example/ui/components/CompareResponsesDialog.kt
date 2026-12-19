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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.ai.AiProviderStatus
import com.example.ai.ProviderComparisonResult
import com.example.ui.screens.aiBillingTierColor
import com.example.ui.screens.aiStatusColor
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.SonicError
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicSuccess
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary
import com.example.ui.theme.SonicWarning

@Composable
fun CompareResponsesDialog(
    prompt: String,
    results: List<ProviderComparisonResult>,
    isLoading: Boolean,
    onCopyResponse: (String) -> Unit,
    onDismiss: () -> Unit,
) {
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
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .heightIn(max = 620.dp)
                .testTag("compare_responses_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CompareArrows,
                            contentDescription = null,
                            tint = SonicNeonPink,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Multi-AI Compare",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = SonicTextPrimary,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close compare dialog",
                            tint = SonicTextSecondary,
                        )
                    }
                }

                Text(
                    text = "\"${prompt.take(110)}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = SonicLavenderGlow,
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = SonicNeonPink)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Querying configured AI providers...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicTextSecondary,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        results.forEach { item ->
                            val statusColor = aiStatusColor(item.status)
                            val tierColor = aiBillingTierColor(item.billingTier)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0x66160C28))
                                    .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = item.providerId.displayName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = SonicTextPrimary,
                                            )
                                            Text(
                                                text = item.billingTier.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tierColor,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(tierColor.copy(alpha = 0.14f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        Text(
                                            text = if (item.latencyMs > 0L) {
                                                "${item.modelLabel} • ${item.latencyMs}ms"
                                            } else {
                                                item.modelLabel
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SonicTextMuted,
                                        )
                                    }
                                    Text(
                                        text = item.status.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = statusColor,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(statusColor.copy(alpha = 0.16f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }

                                Text(
                                    text = item.responseText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (item.status == AiProviderStatus.CONNECTED) SonicTextPrimary else SonicTextSecondary,
                                )

                                if (item.status == AiProviderStatus.CONNECTED && item.responseText.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        Surface(
                                            onClick = { onCopyResponse(item.responseText) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0x44241442),
                                            border = BorderStroke(1.dp, GlassBorderSubtle),
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ContentCopy,
                                                    contentDescription = "Copy response",
                                                    tint = SonicLavenderGlow,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Copy",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SonicLavenderGlow,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
