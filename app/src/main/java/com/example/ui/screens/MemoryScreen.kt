package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import com.example.data.AiMemory
import com.example.data.AppLanguage
import com.example.data.Conversation
import com.example.data.MemoryCategory
import com.example.data.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.SonicElectricViolet
import com.example.ui.theme.SonicError
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicSurfaceElevated
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary

@Composable
fun MemoryScreen(
    memoriesState: UiState<List<AiMemory>>,
    memorySearchQuery: String,
    conversationsState: UiState<List<Conversation>>,
    activeConversationId: String?,
    historySearchQuery: String,
    language: AppLanguage,
    onMemorySearchChange: (String) -> Unit,
    onAddMemory: (content: String, category: MemoryCategory) -> Unit,
    onTogglePinMemory: (AiMemory) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAllMemories: () -> Unit,
    onHistorySearchChange: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onStartNewChat: () -> Unit,
    onTogglePinConversation: (Conversation) -> Unit,
    onDeleteConversation: (String) -> Unit,
    bottomBarSpacer: @Composable () -> Unit = {},
) {
    val isHindi = language == AppLanguage.HI
    var selectedSegment by remember { mutableIntStateOf(0) } // 0 = Memories, 1 = History

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
        ) {
            // Segmented glass switcher
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                fillColor = Color(0xAA140926),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val segments = listOf(
                        Triple(0, if (isHindi) "AI मेमोरी" else "AI Memory", Icons.Filled.Psychology),
                        Triple(1, if (isHindi) "चैट इतिहास" else "Chat History", Icons.Filled.History),
                    )
                    segments.forEach { (index, label, icon) ->
                        val selected = selectedSegment == index
                        Surface(
                            onClick = { selectedSegment = index },
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Transparent,
                            border = if (selected) {
                                BorderStroke(1.dp, Brush.horizontalGradient(listOf(SonicNeonPink, SonicLavenderGlow)))
                            } else null,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    if (selected) {
                                        Brush.horizontalGradient(
                                            listOf(
                                                SonicNeonPink.copy(alpha = 0.28f),
                                                SonicElectricViolet.copy(alpha = 0.28f),
                                            )
                                        )
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    }
                                )
                                .testTag(if (index == 0) "memory_tab_memories" else "memory_tab_history"),
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) SonicLavenderGlow else SonicTextMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) SonicTextPrimary else SonicTextSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            if (selectedSegment == 0) {
                MemoriesTabContent(
                    state = memoriesState,
                    searchQuery = memorySearchQuery,
                    language = language,
                    onSearchChange = onMemorySearchChange,
                    onAddMemory = onAddMemory,
                    onTogglePin = onTogglePinMemory,
                    onDeleteMemory = onDeleteMemory,
                    onClearAll = onClearAllMemories,
                    bottomBarSpacer = bottomBarSpacer,
                )
            } else {
                HistoryScreen(
                    state = conversationsState,
                    activeConversationId = activeConversationId,
                    searchQuery = historySearchQuery,
                    language = language,
                    onSearchQueryChange = onHistorySearchChange,
                    onOpenConversation = onOpenConversation,
                    onStartNewChat = onStartNewChat,
                    onTogglePin = onTogglePinConversation,
                    onDeleteConversation = onDeleteConversation,
                    bottomBarSpacer = bottomBarSpacer,
                )
            }
        }
    }
}

@Composable
private fun MemoriesTabContent(
    state: UiState<List<AiMemory>>,
    searchQuery: String,
    language: AppLanguage,
    onSearchChange: (String) -> Unit,
    onAddMemory: (content: String, category: MemoryCategory) -> Unit,
    onTogglePin: (AiMemory) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAll: () -> Unit,
    bottomBarSpacer: @Composable () -> Unit,
) {
    val isHindi = language == AppLanguage.HI
    var showAddDialog by remember { mutableStateOf(false) }
    var draftContent by remember { mutableStateOf("") }
    var draftCategory by remember { mutableStateOf(MemoryCategory.FACT) }
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = SonicSurfaceElevated,
            title = {
                Text(
                    text = if (isHindi) "नई मेमोरी जोड़ें" else "Add AI Memory",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MemoryCategory.entries.forEach { cat ->
                            val selected = draftCategory == cat
                            Surface(
                                onClick = { draftCategory = cat },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) Color(0x55FF2E93) else Color(0x441A102E),
                                border = BorderStroke(1.dp, if (selected) SonicNeonPink else GlassBorderSubtle),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text(
                                    text = if (isHindi) cat.labelHi else cat.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) SonicTextPrimary else SonicTextSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draftContent,
                        onValueChange = { if (it.length <= 500) draftContent = it },
                        minLines = 3,
                        maxLines = 5,
                        placeholder = {
                            Text(
                                text = if (isHindi) "जैसे: मुझे सुबह 7 बजे कॉफ़ी पसंद है" else "e.g., I prefer concise replies in Hindi",
                                color = SonicTextMuted,
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = SonicTextPrimary,
                            unfocusedTextColor = SonicTextPrimary,
                            focusedBorderColor = SonicNeonPink,
                            unfocusedBorderColor = GlassBorderViolet,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_memory_input"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (draftContent.isNotBlank()) {
                            onAddMemory(draftContent, draftCategory)
                            draftContent = ""
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_memory_button"),
                ) {
                    Text(if (isHindi) "सेव करें" else "Save", color = SonicNeonPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel", color = SonicTextSecondary)
                }
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = SonicSurfaceElevated,
            title = {
                Text(
                    text = if (isHindi) "सभी मेमोरी साफ करें?" else "Clear all memories?",
                    color = SonicTextPrimary,
                )
            },
            text = {
                Text(
                    text = if (isHindi) {
                        "यह आपकी सभी सहेजी गई AI यादें मिटा देगा।"
                    } else {
                        "This permanently deletes all long-term memories SONIC AI uses for personalization."
                    },
                    color = SonicTextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    }
                ) {
                    Text(if (isHindi) "सब हटाएँ" else "Clear All", color = SonicError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel", color = SonicTextSecondary)
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHindi) "लॉन्ग-टर्म मेमोरी" else "Long-Term Memory",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = SonicTextPrimary,
                )
                Text(
                    text = if (isHindi) "सिर्फ़ सत्यापित ओनर के लिए उपलब्ध" else "Injected only when owner is verified",
                    style = MaterialTheme.typography.bodySmall,
                    color = SonicTextSecondary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.testTag("clear_memories_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = "Clear all memories",
                        tint = SonicError.copy(alpha = 0.85f),
                    )
                }
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(0x66FF2E93), Color(0x669D4EDD))))
                        .border(1.dp, GlassBorderPink, RoundedCornerShape(14.dp))
                        .testTag("add_memory_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add memory",
                        tint = SonicTextPrimary,
                    )
                }
            }
        }

        // Search input
        GlassCard(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search memories",
                    tint = SonicLavenderGlow,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (isHindi) "मेमोरी खोजें..." else "Search memories...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SonicTextMuted,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = SonicTextPrimary),
                        cursorBrush = SolidColor(SonicNeonPink),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_search_field"),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear memory search",
                            tint = SonicTextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (state) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SonicNeonPink)
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = state.message,
                        color = SonicError,
                        textAlign = TextAlign.Center,
                    )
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
                                imageVector = Icons.Filled.Psychology,
                                contentDescription = null,
                                tint = SonicLavenderGlow.copy(alpha = 0.7f),
                                modifier = Modifier.size(56.dp),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (isHindi) "अभी कोई मेमोरी नहीं" else "No AI memories yet",
                                style = MaterialTheme.typography.titleLarge,
                                color = SonicTextPrimary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isHindi) {
                                    "कहें \"याद रखना कि...\" या ऊपर + बटन दबाएँ।"
                                } else {
                                    "Say \"Remember that...\" in chat or tap + to save personal facts & goals."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonicTextSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            NeonPrimaryButton(
                                text = if (isHindi) "मेमोरी जोड़ें" else "Add First Memory",
                                onClick = { showAddDialog = true },
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.data, key = { it.id }) { mem ->
                                MemoryItemCard(
                                    memory = mem,
                                    isHindi = isHindi,
                                    onPinClick = { onTogglePin(mem) },
                                    onDeleteClick = { onDeleteMemory(mem.id) },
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

@Composable
private fun MemoryItemCard(
    memory: AiMemory,
    isHindi: Boolean,
    onPinClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    GlassCard(
        shape = RoundedCornerShape(20.dp),
        borderBrush = if (memory.pinned) {
            Brush.horizontalGradient(listOf(SonicNeonPink, SonicLavenderGlow))
        } else {
            Brush.linearGradient(listOf(GlassBorderViolet, GlassBorderSubtle))
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_item_${memory.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHindi) memory.categoryEnum.labelHi else memory.categoryEnum.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = SonicLavenderGlow,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x559D4EDD))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = memory.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SonicTextPrimary,
                )
            }
            Column {
                IconButton(onClick = onPinClick) {
                    Icon(
                        imageVector = if (memory.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (memory.pinned) "Unpin memory" else "Pin memory",
                        tint = if (memory.pinned) SonicNeonPink else SonicTextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete memory",
                        tint = SonicTextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
