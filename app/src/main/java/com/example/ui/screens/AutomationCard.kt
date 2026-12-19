package com.example.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.example.service.IncomingMessageEntry
import com.example.ui.components.GlassCard
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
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
internal fun AndroidAutomationHubCard(
    isHindi: Boolean,
    contactsGranted: Boolean,
    callPhoneGranted: Boolean,
    answerCallsGranted: Boolean,
    accessibilityConnected: Boolean,
    notificationAccessGranted: Boolean,
    incomingMessages: List<IncomingMessageEntry>,
    onRequestContacts: () -> Unit,
    onRequestCallPhone: () -> Unit,
    onRequestAnswerCalls: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onReadMessageAloud: (IncomingMessageEntry) -> Unit,
    onDraftReplyToMessage: (IncomingMessageEntry) -> Unit,
    onClearIncomingMessages: () -> Unit,
) {
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            containerColor = SonicSurfaceElevated,
            icon = {
                Icon(
                    imageVector = Icons.Filled.AccessibilityNew,
                    contentDescription = null,
                    tint = SonicNeonPink,
                )
            },
            title = {
                Text(
                    text = "Accessibility Consent Disclosure",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Text(
                    text = "SONIC AI uses Android Accessibility Service ONLY when you explicitly run a typing, editing, copy/paste, or navigation voice command.\n\n" +
                        "• Never reads password fields\n" +
                        "• Never logs keystrokes or screens in the background\n" +
                        "• Never bypasses WhatsApp or Android security\n" +
                        "• Can be turned off anytime in Android Accessibility Settings.",
                    color = SonicTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccessibilityDisclosure = false
                        onOpenAccessibilitySettings()
                    },
                ) {
                    Text("Agree & Open Settings", color = SonicNeonPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) {
                    Text("Cancel", color = SonicTextSecondary)
                }
            },
        )
    }

    GlassCard(
        shape = RoundedCornerShape(24.dp),
        borderBrush = Brush.horizontalGradient(listOf(GlassBorderPink, GlassBorderViolet)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SecurityCardHeader(
                icon = Icons.Filled.AutoAwesome,
                title = if (isHindi) "एंड्रॉइड ऑटोमेशन हब" else "Android Automation Hub",
                badgeText = "Consent-First",
                badgeColor = SonicLavenderGlow,
            )

            Text(
                text = if (isHindi) {
                    "व्हाट्सएप मैसेज/कॉल, सामान्य कॉल, ऑटो-टाइपिंग और नोटिफिकेशन रीडिंग आधिकारिक Android अनुमतियों से ही चलेंगे।"
                } else {
                    "Real WhatsApp, Calling, Accessibility typing, and Incoming Message tools run strictly through official Android permissions & explicit consent."
                },
                style = MaterialTheme.typography.bodySmall,
                color = SonicTextSecondary,
            )

            PermissionStatusRow(
                label = "Contacts (READ_CONTACTS)",
                detail = "Lookup real contact names for calls & WhatsApp confirmation",
                granted = contactsGranted,
                actionLabel = "Allow",
                onAction = onRequestContacts,
            )
            PermissionStatusRow(
                label = "Direct Calls (CALL_PHONE)",
                detail = "Places normal calls after confirmation (otherwise opens Dialer)",
                granted = callPhoneGranted,
                actionLabel = "Allow",
                onAction = onRequestCallPhone,
            )
            PermissionStatusRow(
                label = "End Calls (ANSWER_PHONE_CALLS)",
                detail = "Ends active calls on Android 9+ (carrier/OEM support varies)",
                granted = answerCallsGranted,
                actionLabel = "Allow",
                onAction = onRequestAnswerCalls,
            )
            PermissionStatusRow(
                label = "Auto-Typing (Accessibility)",
                detail = if (accessibilityConnected) {
                    "Enabled — non-password typing, paste, select & navigation ready"
                } else {
                    "Tap to review disclosure and enable in Android Settings"
                },
                granted = accessibilityConnected,
                actionLabel = "Enable",
                onAction = { showAccessibilityDisclosure = true },
            )
            PermissionStatusRow(
                label = "Incoming Messages (Notifications)",
                detail = if (notificationAccessGranted) {
                    "Active in-memory only — WhatsApp/SMS read aloud & draft replies"
                } else {
                    "Opt-in Android Notification Access (zero cloud upload)"
                },
                granted = notificationAccessGranted,
                actionLabel = "Setup",
                onAction = onOpenNotificationListenerSettings,
            )

            // Recent incoming messages (in-memory only)
            if (notificationAccessGranted || incomingMessages.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x44120822))
                        .border(1.dp, GlassBorderSubtle, RoundedCornerShape(16.dp))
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
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = SonicLavenderGlow,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Recent Incoming Messages (${incomingMessages.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = SonicTextPrimary,
                            )
                        }
                        if (incomingMessages.isNotEmpty()) {
                            IconButton(
                                onClick = onClearIncomingMessages,
                                modifier = Modifier.testTag("clear_incoming_messages_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = "Clear cached incoming messages",
                                    tint = SonicError.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }

                    if (incomingMessages.isEmpty()) {
                        Text(
                            text = "No WhatsApp or SMS notifications captured yet (stored strictly in memory).",
                            style = MaterialTheme.typography.labelSmall,
                            color = SonicTextMuted,
                        )
                    } else {
                        incomingMessages.take(5).forEach { entry ->
                            val rel = remember(entry.timestampMs) {
                                DateUtils.getRelativeTimeSpanString(
                                    entry.timestampMs,
                                    System.currentTimeMillis(),
                                    DateUtils.MINUTE_IN_MILLIS,
                                ).toString()
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x551A102E))
                                    .border(1.dp, GlassBorderViolet.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${entry.sender} • ${entry.appLabel}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SonicLavenderGlow,
                                    )
                                    Text(
                                        text = rel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SonicTextMuted,
                                    )
                                }
                                Text(
                                    text = entry.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonicTextPrimary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        onClick = { onReadMessageAloud(entry) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0x44241442),
                                        border = BorderStroke(1.dp, GlassBorderViolet),
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Read aloud",
                                                tint = SonicLavenderGlow,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Read", style = MaterialTheme.typography.labelSmall, color = SonicTextPrimary)
                                        }
                                    }
                                    Surface(
                                        onClick = { onDraftReplyToMessage(entry) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0x44FF2E93),
                                        border = BorderStroke(1.dp, GlassBorderPink),
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Reply,
                                                contentDescription = "Draft safe reply",
                                                tint = SonicTextPrimary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Draft Reply", style = MaterialTheme.typography.labelSmall, color = SonicTextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "Platform note: WhatsApp blocks silent auto-sending from third-party apps; SONIC AI pre-fills messages for your final tap. Incoming notification listening & auto-typing are native Android services requiring manual OS toggle.",
                style = MaterialTheme.typography.labelSmall,
                color = SonicWarning,
            )
        }
    }
}
