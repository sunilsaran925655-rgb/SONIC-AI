package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.assistant.ContactMatch
import com.example.assistant.PhoneAction
import com.example.assistant.PhoneActionSensitivity
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.SonicElectricViolet
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicSuccess
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary
import com.example.ui.theme.SonicWarning

@Composable
fun PhoneActionDialog(
    action: PhoneAction,
    contactCandidates: List<ContactMatch> = emptyList(),
    onConfirm: (updatedAction: PhoneAction) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedContact by remember(action, contactCandidates) {
        mutableStateOf(contactCandidates.firstOrNull())
    }
    var editableBody by remember(action) {
        mutableStateOf(
            when (action) {
                is PhoneAction.WhatsAppMessage -> action.messageBody
                is PhoneAction.DraftMessage -> action.messageBody
                else -> ""
            }
        )
    }

    val isMessageAction = action is PhoneAction.WhatsAppMessage || action is PhoneAction.DraftMessage
    val isCallAction = action is PhoneAction.PhoneCall || action is PhoneAction.WhatsAppCall
    val headerIcon = when {
        isCallAction -> Icons.Filled.Call
        isMessageAction -> Icons.Filled.Chat
        else -> Icons.Filled.Bolt
    }

    fun buildFinalAction(): PhoneAction {
        val contact = selectedContact
        return when (action) {
            is PhoneAction.WhatsAppMessage -> action.copy(
                messageBody = editableBody.trim().ifBlank { action.messageBody },
                resolvedPhone = contact?.normalizedDigits ?: action.resolvedPhone,
                resolvedName = contact?.displayName ?: action.resolvedName,
            )
            is PhoneAction.DraftMessage -> action.copy(
                messageBody = editableBody.trim().ifBlank { action.messageBody },
                recipientHint = contact?.normalizedDigits ?: action.recipientHint,
            )
            is PhoneAction.WhatsAppCall -> action.copy(
                resolvedPhone = contact?.normalizedDigits ?: action.resolvedPhone,
                resolvedName = contact?.displayName ?: action.resolvedName,
                voipUriString = contact?.whatsappVoipUri?.toString() ?: action.voipUriString,
            )
            is PhoneAction.PhoneCall -> action.copy(
                resolvedPhone = contact?.normalizedDigits ?: action.resolvedPhone,
                resolvedName = contact?.displayName ?: action.resolvedName,
            )
            else -> action
        }
    }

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
                .testTag("phone_action_confirm_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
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
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = SonicLavenderGlow,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = action.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = SonicTextPrimary,
                        )
                        if (action.sensitivity == PhoneActionSensitivity.PIN_AND_CONFIRM) {
                            Text(
                                text = "Owner confirmation required before proceeding",
                                style = MaterialTheme.typography.labelSmall,
                                color = SonicWarning,
                            )
                        }
                    }
                }

                // Real Android contact disambiguation picker when 1+ matches exist
                if (contactCandidates.isNotEmpty()) {
                    Text(
                        text = if (contactCandidates.size > 1) {
                            "Confirm the exact contact (${contactCandidates.size} matches):"
                        } else {
                            "Matched contact:"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = SonicLavenderGlow,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        contactCandidates.forEach { contact ->
                            val isSelected = selectedContact == contact
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) Color(0x55FF2E93) else Color(0x441A102E))
                                    .border(
                                        1.dp,
                                        if (isSelected) SonicNeonPink else GlassBorderSubtle,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable { selectedContact = contact }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = if (isSelected) SonicSuccess else SonicTextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = SonicTextPrimary,
                                    )
                                    Text(
                                        text = contact.phoneNumber,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SonicTextSecondary,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = action.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SonicTextSecondary,
                    )
                }

                // Editable message body preview before launching WhatsApp / SMS
                if (isMessageAction) {
                    OutlinedTextField(
                        value = editableBody,
                        onValueChange = { if (it.length <= 500) editableBody = it },
                        label = { Text("Preview / Edit message before opening") },
                        minLines = 2,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = SonicTextPrimary,
                            unfocusedTextColor = SonicTextPrimary,
                            focusedBorderColor = SonicNeonPink,
                            unfocusedBorderColor = GlassBorderViolet,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("phone_action_message_preview"),
                    )
                    if (action is PhoneAction.WhatsAppMessage) {
                        Text(
                            text = "WhatsApp opens pre-filled so you review and tap Send yourself.",
                            style = MaterialTheme.typography.labelSmall,
                            color = SonicTextMuted,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0x441A102E),
                        border = BorderStroke(1.dp, GlassBorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("phone_action_cancel"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = SonicTextSecondary,
                            )
                        }
                    }
                    NeonPrimaryButton(
                        text = when {
                            isCallAction -> "Confirm Call"
                            action is PhoneAction.WhatsAppMessage -> "Open WhatsApp"
                            else -> "Allow"
                        },
                        onClick = { onConfirm(buildFinalAction()) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("phone_action_allow"),
                    )
                }
            }
        }
    }
}
