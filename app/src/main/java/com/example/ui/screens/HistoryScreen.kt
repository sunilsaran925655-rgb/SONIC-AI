package com.example.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.Conversation
import com.example.data.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.SonicError
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicSurfaceElevated
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary

@Composable
fun HistoryScreen(
    state: UiState<List<Conversation>>,
    activeConversationId: String?,
    searchQuery: String,
    language: AppLanguage,
    onSearchQueryChange: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onStartNewChat: () -> Unit,
    onTogglePin: (Conversation) -> Unit,
    onDeleteConversation: (String) -> Unit,
    bottomBarSpacer: @Composable () -> Unit = {},
) {
    val isHindi = language == AppLanguage.HI
    var pendingDelete by remember { mutableStateOf<Conversation?>(null) }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SonicSurfaceElevated,
            title = {
                Text(
                    text = if (isHindi) "चैट हटाएँ?" else "Delete conversation?",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Text(
                    text = if (isHindi) {
                        "\"${target.title}\" स्थायी रूप से हटा दिया जाएगा।"
                    } else {
                        "\"${target.title}\" will be permanently removed from your cloud history."
                    },
                    color = SonicTextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteConversation(target.id)
                        pendingDelete = null
                    },
                ) {
                    Text(
                        text = if (isHindi) "हटाएँ" else "Delete",
                        color = SonicError,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(
                        text = if (isHindi) "रद्द करें" else "Cancel",
                        color = SonicTextSecondary,
                    )
                }
            },
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = if (isHindi) "चैट इतिहास" else "Chat History",
                        style = MaterialTheme.typography.headlineLarge,
                        color = SonicTextPrimary,
                    )
                    Text(
                        text = if (isHindi) "क्लाउड में सुरक्षित बातचीत" else "Synced to your private cloud",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SonicTextSecondary,
                    )
                }

                IconButton(
                    onClick = onStartNewChat,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0x66FF2E93), Color(0x669D4EDD))
                            )
                        )
                        .border(1.dp, GlassBorderPink, RoundedCornerShape(14.dp))
                        .testTag("history_new_chat_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "New Chat",
                        tint = SonicTextPrimary,
                    )
                }
            }

            // Glass Search Input
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search history",
                        tint = SonicLavenderGlow,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = if (isHindi) "चैट खोजें..." else "Search conversations...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicTextMuted,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = SonicTextPrimary),
                            cursorBrush = SolidColor(SonicNeonPink),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_search_field"),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = SonicTextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when (state) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = SonicNeonPink)
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicError,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = SonicLavenderGlow.copy(alpha = 0.7f),
                                    modifier = Modifier.size(56.dp),
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = if (searchQuery.isNotBlank()) {
                                        if (isHindi) "कोई परिणाम नहीं मिला" else "No matching chats"
                                    } else {
                                        if (isHindi) "अभी तक कोई चैट नहीं है" else "No conversations yet"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = SonicTextPrimary,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isHindi) {
                                        "SONIC AI से अपनी पहली बातचीत शुरू करें।"
                                    } else {
                                        "Start speaking or chatting with SONIC AI and your threads will appear here."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SonicTextSecondary,
                                    textAlign = TextAlign.Center,
                                )
                                if (searchQuery.isBlank()) {
                                    Spacer(modifier = Modifier.height(22.dp))
                                    NeonPrimaryButton(
                                        text = if (isHindi) "नई चैट शुरू करें" else "Start New Chat",
                                        onClick = onStartNewChat,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.data, key = { it.id }) { conv ->
                                    ConversationHistoryCard(
                                        conversation = conv,
                                        isActive = conv.id == activeConversationId,
                                        onClick = { onOpenConversation(conv.id) },
                                        onPinClick = { onTogglePin(conv) },
                                        onDeleteClick = { pendingDelete = conv },
                                    )
                                }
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
private fun ConversationHistoryCard(
    conversation: Conversation,
    isActive: Boolean,
    onClick: () -> Unit,
    onPinClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val relativeTime = remember(conversation.updatedAt) {
        val millis = conversation.updatedAt?.toDate()?.time
        if (millis != null) {
            DateUtils.getRelativeTimeSpanString(
                millis,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
            ).toString()
        } else {
            "Just now"
        }
    }

    GlassCard(
        shape = RoundedCornerShape(22.dp),
        borderBrush = if (isActive) {
            Brush.horizontalGradient(colors = listOf(SonicNeonPink, SonicLavenderGlow))
        } else {
            Brush.linearGradient(colors = listOf(GlassBorderViolet, GlassBorderSubtle))
        },
        borderWidth = if (isActive) 1.5.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("history_item_${conversation.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SonicTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = conversation.languageEnum.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = SonicLavenderGlow,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x559D4EDD))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = conversation.preview.ifBlank { "No preview yet" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SonicTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "$relativeTime • ${conversation.messageCount} msgs",
                    style = MaterialTheme.typography.labelSmall,
                    color = SonicTextMuted,
                )
            }

            Column {
                IconButton(onClick = onPinClick) {
                    Icon(
                        imageVector = if (conversation.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (conversation.pinned) "Unpin chat" else "Pin chat",
                        tint = if (conversation.pinned) SonicNeonPink else SonicTextMuted,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete chat",
                        tint = SonicTextMuted,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}
