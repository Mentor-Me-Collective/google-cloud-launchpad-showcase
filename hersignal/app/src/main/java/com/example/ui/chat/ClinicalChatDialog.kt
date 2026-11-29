package com.example.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ChatMessage
import com.example.ui.HerSignalViewModel
import com.example.ui.components.CitationChip
import com.example.ui.components.RedFlagEmergencyBanner
import com.example.ui.navigation.Screen
import com.example.ui.theme.HerSignalThemeColors

private enum class NavigatorAction(
    val token: String,
    val label: String,
    val icon: ImageVector
) {
    TIMELINE("[NAV:TIMELINE]", "Open Timeline", Icons.Default.Timeline),
    CALENDAR("[NAV:CALENDAR]", "Open Calendar", Icons.Default.CalendarMonth),
    BRIEF("[NAV:BRIEF]", "Visit Brief & PDF", Icons.Default.Description),
    SECURITY("[NAV:SECURITY]", "Privacy Vault", Icons.Default.Shield),
    MIC("[NAV:MIC]", "Record Voice Note", Icons.Default.Mic)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicalChatDialog(
    viewModel: HerSignalViewModel,
    sheetState: SheetState,
    onDismiss: () -> Unit
) {
    val colors = HerSignalThemeColors.current
    val chatMessages by viewModel.chatMessages.collectAsState()
    val isGenerating by viewModel.isChatGenerating.collectAsState()
    val allLogs by viewModel.allLogs.collectAsState()
    val medications by viewModel.medications.collectAsState()
    val activeRedFlagAlert by viewModel.activeRedFlagAlert.collectAsState()
    val lastMaskedCategories by viewModel.lastMaskedCategories.collectAsState()
    var inputMessage by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val dynamicPrompts = remember(allLogs, medications) {
        val latest = allLogs.maxByOrNull { it.timestamp }
        val med = medications.firstOrNull()
        buildList {
            if (latest != null) {
                add("Analyze my ${latest.severity}/10 ${latest.category} pattern")
            } else {
                add("How should I start logging symptoms?")
            }
            add("Prepare 3 questions for my doctor visit")
            if (med != null) {
                add("How does ${med.name} correlate with my flares?")
            }
            add("When is my next recovery check-in?")
        }
    }

    LaunchedEffect(chatMessages.size) {
        if (chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatMessages.size - 1)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        modifier = Modifier.testTag("clinical_ai_chat_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.tealContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.tealDark,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Clinical AI Navigator",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        )
                        Text(
                            text = "Gemini Flash • Grounded in ${allLogs.size} logs",
                            style = MaterialTheme.typography.labelSmall.copy(color = colors.textMuted)
                        )
                    }
                }

                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_chat_button")) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close chat", tint = colors.textMuted)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Privacy Notice Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.shieldGreenBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = colors.shieldGreen,
                    modifier = Modifier.size(14.dp)
                )
                val privacyStripText = if (lastMaskedCategories.isNotEmpty()) {
                    "PII Scrubbed (${lastMaskedCategories.joinToString(", ")}) • De-identified context (${allLogs.size} logs)"
                } else {
                    "De-identified clinical context (${allLogs.size} logs) • Zero PII sent to AI"
                }
                Text(
                    text = privacyStripText,
                    color = colors.shieldGreen,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                )
            }

            activeRedFlagAlert?.let { alert ->
                Spacer(modifier = Modifier.height(8.dp))
                RedFlagEmergencyBanner(
                    alert = alert,
                    onOpenDispatchSheet = {
                        onDismiss()
                        viewModel.openDispatchSheet()
                    },
                    onDismiss = { viewModel.dismissRedFlagAlert() }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick App Navigation Bar inside AI Navigator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("navigator_quick_jump_bar"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    NavigatorAction.TIMELINE,
                    NavigatorAction.CALENDAR,
                    NavigatorAction.BRIEF,
                    NavigatorAction.SECURITY,
                    NavigatorAction.MIC
                ).forEach { action ->
                    AssistChip(
                        onClick = {
                            executeNavigatorAction(action, viewModel, onDismiss)
                        },
                        label = {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                tint = colors.tealDark,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = colors.surfaceVariant,
                            labelColor = colors.textPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = colors.border)
            Spacer(modifier = Modifier.height(8.dp))

            // Scrollable Chat Thread
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("chat_messages_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(chatMessages, key = { it.id }) { msg ->
                    ChatBubble(
                        message = msg,
                        onNavigateAction = { action ->
                            executeNavigatorAction(action, viewModel, onDismiss)
                        },
                        onInspectLog = { logId ->
                            onDismiss()
                            viewModel.inspectLogById(logId)
                        }
                    )
                }

                if (isGenerating) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = colors.teal,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Synthesizing de-identified clinical context...",
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Dynamic context-aware suggestion chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                dynamicPrompts.forEach { prompt ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.tealSubtle)
                            .border(1.dp, colors.tealContainer, RoundedCornerShape(8.dp))
                            .clickable {
                                if (!isGenerating) viewModel.sendChatMessage(prompt)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = prompt,
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Input Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputMessage,
                    onValueChange = { inputMessage = it },
                    placeholder = { Text("Ask about patterns, visit prep, or medications...") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_text_input"),
                    shape = RoundedCornerShape(14.dp),
                    maxLines = 3
                )

                IconButton(
                    onClick = {
                        val trimmed = inputMessage.trim()
                        if (trimmed.isNotBlank() && !isGenerating) {
                            inputMessage = ""
                            viewModel.sendChatMessage(trimmed)
                        }
                    },
                    enabled = inputMessage.isNotBlank() && !isGenerating,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (inputMessage.isNotBlank() && !isGenerating) colors.teal else colors.border)
                        .testTag("send_chat_message_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun executeNavigatorAction(
    action: NavigatorAction,
    viewModel: HerSignalViewModel,
    onDismiss: () -> Unit
) {
    onDismiss()
    when (action) {
        NavigatorAction.TIMELINE -> viewModel.navigateTo(Screen.Timeline)
        NavigatorAction.CALENDAR -> viewModel.navigateTo(Screen.Calendar)
        NavigatorAction.BRIEF -> viewModel.navigateTo(Screen.Brief)
        NavigatorAction.SECURITY -> viewModel.navigateTo(Screen.Security)
        NavigatorAction.MIC -> viewModel.openMicrophonePopup(autoStart = false)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatBubble(
    message: ChatMessage,
    onNavigateAction: (NavigatorAction) -> Unit,
    onInspectLog: (String) -> Unit
) {
    val colors = HerSignalThemeColors.current
    val isUser = message.role == "user"

    val detectedActions = remember(message.content) {
        if (isUser) emptyList()
        else NavigatorAction.entries.filter { message.content.contains(it.token) }
    }

    val detectedCitations = remember(message.content) {
        if (isUser) emptyList()
        else Regex("\\[(LOG_[A-Z0-9_]+)]")
            .findAll(message.content)
            .map { it.groupValues[1] }
            .distinct()
            .toList()
    }

    val cleanedText = remember(message.content) {
        var text = message.content
        NavigatorAction.entries.forEach { action ->
            text = text.replace(action.token, "")
        }
        text.trim()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    )
                )
                .background(if (isUser) colors.teal else colors.surfaceVariant)
                .border(
                    1.dp,
                    if (isUser) colors.tealDark else colors.border,
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    )
                )
                .padding(14.dp)
        ) {
            Text(
                text = cleanedText,
                color = if (isUser) Color.White else colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = 21.sp
                )
            )
        }

        if (!isUser && (detectedActions.isNotEmpty() || detectedCitations.isNotEmpty())) {
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                detectedCitations.forEach { logId ->
                    CitationChip(
                        citationLabel = "[$logId]",
                        onClick = { onInspectLog(logId) }
                    )
                }
                detectedActions.forEach { action ->
                    AssistChip(
                        onClick = { onNavigateAction(action) },
                        label = {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                tint = colors.tealDark,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = colors.tealDark,
                                modifier = Modifier.size(13.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = colors.tealSubtle,
                            labelColor = colors.tealDark
                        )
                    )
                }
            }
        }
    }
}
