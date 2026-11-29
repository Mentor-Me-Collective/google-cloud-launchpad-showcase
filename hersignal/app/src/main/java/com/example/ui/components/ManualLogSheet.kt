package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.sp
import com.example.ai.ParsedTranscriptResult
import com.example.ui.theme.HerSignalThemeColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualLogSheet(
    initialText: String = "",
    parsedResult: ParsedTranscriptResult? = null,
    isParsing: Boolean = false,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onTriggerAiParse: (String) -> Unit = {},
    onSaveLog: (category: String, tags: List<String>, severity: Int, text: String, med: String?) -> Unit
) {
    val colors = HerSignalThemeColors.current
    var text by remember(initialText) { mutableStateOf(initialText) }
    var selectedCategory by remember { mutableStateOf("Pain") }
    var severityFloat by remember { mutableFloatStateOf(5f) }
    var medication by remember { mutableStateOf("") }

    val categories = listOf("Pain", "Fatigue", "Cognitive", "Post-Op", "Joint Stiffness")
    val commonTags = listOf(
        "Joint Stiffness", "Morning Flare", "Bilateral", "Incision Site",
        "Brain Fog", "Sleep Interrupted", "Swelling", "Muscle Spasm"
    )
    val selectedTags = remember {
        mutableStateListOf("Joint Stiffness")
    }

    LaunchedEffect(parsedResult) {
        if (parsedResult != null) {
            selectedCategory = parsedResult.category
            severityFloat = parsedResult.severity.toFloat()
            selectedTags.clear()
            selectedTags.addAll(parsedResult.tags)
            if (!parsedResult.extractedMedication.isNullOrBlank()) {
                medication = parsedResult.extractedMedication
            }
        }
    }

    val currentSeverity = severityFloat.roundToInt().coerceIn(1, 10)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        modifier = Modifier.testTag("manual_log_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Log Symptom Note",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                    )
                    Text(
                        text = "Encrypted on-device • Firestore cloud sync ready",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_manual_log_sheet")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close sheet", tint = colors.textMuted)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // AI Status or Parsing Banner
            if (isParsing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.tealSubtle)
                        .border(1.dp, colors.tealContainer, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = colors.teal,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Gemini AI is parsing speech for categories, severity, and tags...",
                        color = colors.tealDark,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else if (parsedResult != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.tealSubtle)
                        .border(1.dp, colors.tealContainer, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = colors.tealDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Gemini auto-populated category (${parsedResult.category}) and severity (${parsedResult.severity}/10)",
                        color = colors.tealDark,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Verbatim Note Input
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Verbatim Note / Description",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                )
                if (text.isNotBlank() && !isParsing) {
                    Text(
                        text = "AI Auto-Parse",
                        color = colors.teal,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .clickable { onTriggerAiParse(text) }
                            .padding(4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = {
                    Text("e.g. Woke up with sharp ache in left wrist and hip stiffness lasting ~35 mins...")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("symptom_note_input"),
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Category Selection
            Text(
                text = "Primary Category",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    val isSelected = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) colors.teal else colors.surfaceVariant)
                            .border(1.dp, if (isSelected) colors.tealDark else colors.border, RoundedCornerShape(8.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = cat,
                            color = if (isSelected) Color.White else colors.textPrimary,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Severity Slider (1 - 10)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Symptom Severity (1–10)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                )
                SeverityBadge(severity = currentSeverity, compact = false)
            }
            Slider(
                value = severityFloat,
                onValueChange = { severityFloat = it },
                valueRange = 1f..10f,
                steps = 8,
                colors = SliderDefaults.colors(
                    thumbColor = colors.teal,
                    activeTrackColor = colors.teal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("severity_slider")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Common Tags
            Text(
                text = "Select Tags",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                commonTags.forEach { tag ->
                    val isSelected = selectedTags.contains(tag)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) colors.tealContainer else colors.surfaceVariant)
                            .border(1.dp, if (isSelected) colors.tealDark else colors.border, RoundedCornerShape(6.dp))
                            .clickable {
                                if (isSelected) selectedTags.remove(tag) else selectedTags.add(tag)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = tag,
                            color = if (isSelected) colors.tealDark else colors.textMuted,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Medication Taken (Optional)
            Text(
                text = "Associated Medication Taken (Optional)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = medication,
                onValueChange = { medication = it },
                placeholder = { Text("e.g. Ibuprofen 400mg, Methotrexate") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("medication_taken_input"),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Save Button
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        val tagsList = if (selectedTags.isEmpty()) listOf(selectedCategory) else selectedTags.toList()
                        val medValue = if (medication.isBlank()) null else medication.trim()
                        onSaveLog(selectedCategory, tagsList, currentSeverity, text.trim(), medValue)
                    }
                },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_symptom_log_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                    Text(
                        text = "Save & Sync Symptom",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Privacy Notice
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.shieldGreenBg)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = colors.shieldGreen, modifier = Modifier.size(14.dp))
                Text(
                    text = "Encrypted in local SQLCipher vault with AES-256 and synced to Firestore.",
                    color = colors.shieldGreen,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
