package com.example.ui.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.calendar.RecoveryCheckInReminder
import com.example.data.model.SymptomLog
import com.example.firebase.SyncState
import com.example.ui.HerSignalViewModel
import com.example.ui.components.EmergencyStrip
import com.example.ui.components.PiiMaskedTrustBadge
import com.example.ui.components.PulseMicButton
import com.example.ui.components.RedFlagEmergencyBanner
import com.example.ui.components.SeverityBadge
import com.example.ui.components.TriageCard
import com.example.ui.navigation.Screen
import com.example.ui.theme.HerSignalThemeColors
import com.example.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: HerSignalViewModel,
    modifier: Modifier = Modifier
) {
    val colors = HerSignalThemeColors.current
    val context = LocalContext.current
    val recentLogs by viewModel.recentLogs.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val liveTranscription by viewModel.liveTranscription.collectAsState()
    val isParsingTranscript by viewModel.isParsingTranscript.collectAsState()
    val isSavingVoiceLog by viewModel.isSavingVoiceLog.collectAsState()
    val latestSavedVoiceLog by viewModel.latestSavedVoiceLog.collectAsState()
    val rmsDb by viewModel.rmsDb.collectAsState()
    val voiceError by viewModel.voiceError.collectAsState()
    val latestTriage by viewModel.latestTriage.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val scheduledReminders by viewModel.scheduledReminders.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val activeRedFlagAlert by viewModel.activeRedFlagAlert.collectAsState()
    val lastMaskedCategories by viewModel.lastMaskedCategories.collectAsState()
    val demographics by viewModel.demographics.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isElenaDemoDataActive by viewModel.isElenaDemoDataActive.collectAsState()
    val isDemoDataActive by viewModel.isDemoDataActive.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.openMicrophonePopup(autoStart = true)
        } else {
            viewModel.openMicrophonePopup(autoStart = false)
        }
    }

    val currentDateStr = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_top_header"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val greetingName = demographics.fullName.trim()
                    .substringBefore(" ")
                    .takeIf { it.isNotBlank() }
                    ?: currentUser?.displayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotBlank() }
                    ?: if (isElenaDemoDataActive) "Elena" else null
                Text(
                    text = if (greetingName != null) "Welcome back, $greetingName" else "Welcome back",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    ),
                    modifier = Modifier.testTag("home_greeting_text")
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = currentDateStr,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = colors.textMuted,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Text(text = "•", color = colors.textLight)
                    // Firestore Sync Status
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.clickable { viewModel.navigateTo(Screen.Security) }
                    ) {
                        val (icon, label, color) = when (syncState) {
                            SyncState.SYNCED -> Triple(Icons.Default.CloudDone, "Synced", colors.shieldGreen)
                            SyncState.SYNCING -> Triple(Icons.Default.CloudSync, "Syncing...", colors.teal)
                            else -> Triple(Icons.Default.CloudOff, "Local Vault", colors.textMuted)
                        }
                        Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(13.dp))
                        Text(text = label, color = color, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Quick Light/Dark Theme Switch Button
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                        .clickable { viewModel.cycleThemeMode() }
                        .testTag("home_theme_toggle_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (themeMode) {
                            ThemeMode.DARK -> Icons.Default.DarkMode
                            ThemeMode.LIGHT -> Icons.Default.LightMode
                            ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                        },
                        contentDescription = "Cycle Light or Dark theme (${themeMode.label})",
                        tint = colors.tealDark,
                        modifier = Modifier.size(17.dp)
                    )
                }

                // AI Chat Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.tealContainer)
                        .border(1.dp, colors.tealDark.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .clickable { viewModel.openChat() }
                        .padding(horizontal = 9.dp, vertical = 7.dp)
                        .testTag("open_clinical_chat_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Open Clinical AI Navigator",
                            tint = colors.tealDark,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "AI",
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Security Status Shield Icon
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.shieldGreenBg)
                        .border(1.dp, colors.shieldGreen.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .clickable { viewModel.navigateTo(Screen.Security) }
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                        .testTag("security_status_shield_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Security Status: SQLCipher AES-256 Protected",
                        tint = colors.shieldGreen,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedVisibility(
            visible = isDemoDataActive,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.tealSubtle)
                        .border(1.dp, colors.tealContainer, RoundedCornerShape(12.dp))
                        .clickable { viewModel.navigateTo(Screen.Security) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("home_demo_data_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(colors.teal)
                        )
                        Text(
                            text = if (isElenaDemoDataActive) {
                                "Demo Data Active (Elena) • Sample entries loaded"
                            } else {
                                "Demo Data Active • Sample test entries loaded"
                            },
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = "Clear",
                        color = colors.tealDark,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.tealContainer)
                            .clickable { viewModel.clearElenaDemoData() }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("home_clear_demo_button")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // Emergency Strip
        EmergencyStrip(
            onDispatchHelpClick = { viewModel.openDispatchSheet() },
            modifier = Modifier.padding(bottom = 6.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedVisibility(
            visible = activeRedFlagAlert != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            activeRedFlagAlert?.let { alert ->
                Column {
                    RedFlagEmergencyBanner(
                        alert = alert,
                        onOpenDispatchSheet = { viewModel.openDispatchSheet() },
                        onDismiss = { viewModel.dismissRedFlagAlert() }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        // Center Area: Ambient Voice Capture Card (triggers Interactive Microphone Popup)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_capture_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp, horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = when {
                        isSavingVoiceLog -> "Clinical AI Parsing & Syncing..."
                        isListening -> "Listening to your symptoms..."
                        latestSavedVoiceLog != null -> "Zero-Friction Capture Complete!"
                        else -> "Zero-Friction Voice Capture"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (isListening || isSavingVoiceLog) colors.tealDark else colors.textPrimary
                    )
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = colors.shieldGreen,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Tap mic to open voice popup • Gemini transcript parsing",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.shieldGreen,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                PulseMicButton(
                    isListening = isListening,
                    rmsDb = rmsDb,
                    onClick = {
                        val hasPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED

                        if (hasPermission) {
                            viewModel.openMicrophonePopup(autoStart = true)
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (voiceError != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.emergencyRedBg)
                            .border(1.dp, colors.errorBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = colors.emergencyRed, modifier = Modifier.size(16.dp))
                        Text(text = voiceError ?: "", color = colors.errorText, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                AnimatedVisibility(
                    visible = isListening || liveTranscription.isNotBlank() || isSavingVoiceLog || isParsingTranscript,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.tealSubtle)
                            .border(1.dp, colors.tealContainer, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isSavingVoiceLog || isParsingTranscript) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = colors.teal, strokeWidth = 2.dp)
                            } else {
                                Icon(imageVector = Icons.Default.GraphicEq, contentDescription = null, tint = colors.teal, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = when {
                                    isSavingVoiceLog -> "Saving to Encrypted SQLite & Cloud..."
                                    isParsingTranscript -> "Gemini AI Parsing Attributes..."
                                    isListening -> "Live On-Device SpeechRecognizer..."
                                    else -> "Captured Speech"
                                },
                                color = colors.tealDark,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (liveTranscription.isNotBlank()) "\"$liveTranscription\"" else "Speak naturally about your pain, joint stiffness, or medication...",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (liveTranscription.isNotBlank()) FontWeight.Medium else FontWeight.Normal
                            ),
                            modifier = Modifier.testTag("live_transcription_text")
                        )
                    }
                }

                if (latestSavedVoiceLog != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    ZeroFrictionSuccessBanner(
                        log = latestSavedVoiceLog!!,
                        onViewInTimeline = { viewModel.navigateTo(Screen.Timeline) },
                        onEdit = { viewModel.openManualLogSheet() },
                        onDismiss = { viewModel.dismissSavedVoiceCard() }
                    )
                }

                if (lastMaskedCategories.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    PiiMaskedTrustBadge(
                        maskedCategories = lastMaskedCategories,
                        onDismiss = { viewModel.clearLastMaskedCategories() }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = { viewModel.openManualLogSheet() },
                    modifier = Modifier.testTag("type_symptom_note_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = colors.tealDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Or type symptom note",
                        color = colors.tealDark,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Zero-friction test phrases (1-tap simulated speech):",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textLight, fontSize = 11.sp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Morning Stiffness (7/10)",
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.tealContainer.copy(alpha = 0.5f))
                                .clickable {
                                    viewModel.useSimulatedVoicePhrase(
                                        "Severe knee lag and bilateral hand stiffness after waking up. Took 40 minutes before I could hold a cup. Pain is about 7 out of 10. Took Methotrexate 15mg."
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "Nocturnal Flare",
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.tealContainer.copy(alpha = 0.5f))
                                .clickable {
                                    viewModel.useSimulatedVoicePhrase(
                                        "Awakened at 3am with severe sharp lower lumbar burning pain, rating 8 out of 10. Applied ice pack and took Ibuprofen 400mg."
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "PII Masking Demo",
                            color = colors.shieldGreen,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.shieldGreenBg)
                                .clickable {
                                    viewModel.runPiiMaskingDemo(
                                        "Followed up with Dr. Sarah Miller at 420 Maple Avenue about wrist swelling 6 out of 10. Reach me at 555-234-5678 or alex.patient@example.com."
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("home_sample_pii_phrase")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // AI Symptom Triage Recommendations Card
        if (latestTriage != null) {
            TriageCard(
                triage = latestTriage!!,
                onDispatchHelpClick = { viewModel.openDispatchSheet() }
            )
            Spacer(modifier = Modifier.height(18.dp))
        }

        // Automated 48-Hour Recovery Follow-ups via Google Calendar
        if (scheduledReminders.isNotEmpty()) {
            RecoveryCheckInCard(
                reminder = scheduledReminders.first(),
                onOpenCalendar = { reminder -> viewModel.launchGoogleCalendarForReminder(context, reminder) },
                onOpenFullCalendar = { viewModel.navigateTo(Screen.Calendar) }
            )
            Spacer(modifier = Modifier.height(18.dp))
        }

        // Bottom Area: 'Recent Logs'
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Logs",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            )

            Row(
                modifier = Modifier
                    .clickable { viewModel.navigateTo(Screen.Timeline) }
                    .padding(4.dp)
                    .testTag("view_all_timeline_link"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "View all",
                    color = colors.teal,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Navigate to Timeline",
                    tint = colors.teal,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (recentLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No recent logs yet. Tap the mic to record your first symptom.",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            recentLogs.take(2).forEach { log ->
                RecentLogCard(
                    log = log,
                    onClick = { viewModel.inspectLogById(log.id) }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentLogCard(
    log: SymptomLog,
    onClick: () -> Unit
) {
    val colors = HerSignalThemeColors.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("recent_log_card_${log.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.formattedDate,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textMuted,
                        fontWeight = FontWeight.Medium
                    )
                )
                SeverityBadge(severity = log.severity, compact = false)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = log.clinicalSummary,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                ),
                maxLines = 2
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                log.tags.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.tealContainer.copy(alpha = 0.65f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = tag,
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZeroFrictionSuccessBanner(
    log: SymptomLog,
    onViewInTimeline: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = HerSignalThemeColors.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("zero_friction_success_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.shieldGreenBg),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.shieldGreen.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = colors.shieldGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Zero-Friction Capture Complete",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.teal)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "[${log.id}]",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    )
                }
                Text(
                    text = log.category,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                )
                Text(text = "•", color = colors.textLight)
                SeverityBadge(severity = log.severity, compact = true)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = log.clinicalSummary,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary
                )
            )

            if (!log.medicationTaken.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Medication: ${log.medicationTaken}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.tealDark,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = colors.shieldGreen,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Persisted to Encrypted SQLite • Synced to Cloud Firestore",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.shieldGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onViewInTimeline,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("view_in_timeline_from_capture_button"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.teal)
                ) {
                    Text(
                        text = "View in Timeline",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_from_capture_button"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Edit Note",
                        color = colors.tealDark,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun RecoveryCheckInCard(
    reminder: RecoveryCheckInReminder,
    onOpenCalendar: (RecoveryCheckInReminder) -> Unit,
    onOpenFullCalendar: () -> Unit
) {
    val colors = HerSignalThemeColors.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recovery_check_in_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.calendarBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.calendarBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Google Calendar Check-in",
                            tint = colors.citationBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "Automated 48-Hour Recovery Check-in",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        )
                        Text(
                            text = "Google Calendar integration active",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.citationBlue,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.calendarChipBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "48h Post-Flare",
                        color = colors.calendarChipText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = reminder.reason,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Target Check-in: ${reminder.formattedDate}",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.textMuted,
                    fontWeight = FontWeight.Medium
                )
            )

            if (!reminder.medication.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Medication Monitored: ${reminder.medication}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.tealDark,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenFullCalendar,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("view_full_calendar_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.calendarBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.citationBlue)
                ) {
                    Text(
                        text = "Full Calendar",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Button(
                    onClick = { onOpenCalendar(reminder) },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("open_google_calendar_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.citationBlue,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (reminder.isCalendarEventCreated) "Google Cal" else "Sync Google",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
