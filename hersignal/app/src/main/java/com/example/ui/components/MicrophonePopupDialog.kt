package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.SymptomLog
import com.example.ui.theme.HerSignalThemeColors
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MicrophonePopupDialog(
    isListening: Boolean,
    isProcessing: Boolean,
    isSaving: Boolean,
    rmsDb: Float,
    liveTranscription: String,
    voiceError: String?,
    latestSavedLog: SymptomLog?,
    onToggleMic: () -> Unit,
    onUseSimulatedPhrase: (String) -> Unit,
    onUsePiiDemoPhrase: (String) -> Unit = onUseSimulatedPhrase,
    onSwitchToType: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = HerSignalThemeColors.current
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onToggleMic()
        }
    }

    val handleMicAction: () -> Unit = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission || isListening) {
            onToggleMic()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 460.dp)
                .testTag("microphone_popup_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
            tonalElevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    latestSavedLog != null -> colors.shieldGreenBg
                                    isListening -> colors.tealContainer
                                    else -> colors.surfaceVariant
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        if (isSaving || isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = colors.teal,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (latestSavedLog != null) Icons.Default.CheckCircle else Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = if (latestSavedLog != null) colors.shieldGreen else colors.tealDark,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = when {
                                isSaving -> "Parsing & Encrypting..."
                                isProcessing -> "Processing Speech..."
                                isListening -> "Listening Live"
                                latestSavedLog != null -> "Saved to Vault"
                                else -> "Voice Capture"
                            },
                            color = if (latestSavedLog != null) colors.shieldGreen else colors.tealDark,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("mic_popup_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close microphone popup",
                            tint = colors.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (isListening) "Describe how you're feeling" else "Zero-Friction Voice Intake",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    ),
                    textAlign = TextAlign.Center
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
                        text = "On-device SpeechRecognizer • SQLCipher AES-256",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colors.shieldGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Interactive Mic Button + Live Audio Equalizer Waveform
                PopupMicVisualizer(
                    isListening = isListening,
                    rmsDb = rmsDb,
                    onClick = handleMicAction
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Voice Error Banner
                AnimatedVisibility(visible = !voiceError.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.emergencyRedBg)
                            .border(1.dp, colors.errorBorder, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = colors.emergencyRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = voiceError.orEmpty(),
                            color = colors.errorText,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Live Transcription Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.tealSubtle)
                        .border(1.dp, colors.tealContainer, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (liveTranscription.isNotBlank()) {
                                "\"$liveTranscription\""
                            } else {
                                "Speak naturally about pain location, severity (1–10), duration, or medication..."
                            },
                            color = if (liveTranscription.isNotBlank()) colors.textPrimary else colors.textMuted,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (liveTranscription.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
                                lineHeight = 20.sp
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("mic_popup_transcript_text")
                        )
                    }
                }

                // Saved Summary Confirmation inside Popup
                if (latestSavedLog != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.shieldGreenBg)
                            .border(1.dp, colors.shieldGreen.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = colors.shieldGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${latestSavedLog.category} • Severity ${latestSavedLog.severity}/10",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                            )
                            Text(
                                text = latestSavedLog.clinicalSummary,
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                                maxLines = 2
                            )
                        }
                    }
                } else {
                    // Quick 1-tap phrases for quiet/emulator testing
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Quick emulator voice sample:",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textLight)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.tealContainer.copy(alpha = 0.65f))
                                .clickable {
                                    onUseSimulatedPhrase(
                                        "Severe knee lag and bilateral hand stiffness after waking up. Pain 7 out of 10. Took Methotrexate 15mg."
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("mic_popup_sample_morning")
                        ) {
                            Text(
                                text = "Morning Stiffness (7/10)",
                                color = colors.tealDark,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.tealContainer.copy(alpha = 0.65f))
                                .clickable {
                                    onUseSimulatedPhrase(
                                        "Awakened at 3am with sharp lumbar ache, rating 8 out of 10. Applied ice and took Ibuprofen 400mg."
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("mic_popup_sample_nocturnal")
                        ) {
                            Text(
                                text = "Nocturnal Flare (8/10)",
                                color = colors.tealDark,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.shieldGreenBg)
                                .clickable {
                                    onUsePiiDemoPhrase(
                                        "Followed up with Dr. Sarah Miller at 420 Maple Avenue about wrist swelling 6 out of 10. Reach me at 555-234-5678 or alex.patient@example.com."
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("mic_popup_sample_pii")
                        ) {
                            Text(
                                text = "PII Masking Demo",
                                color = colors.shieldGreen,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Action Row: Switch to Type + Primary Mic/Done + Cancel
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onSwitchToType,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("mic_popup_type_instead_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = colors.tealDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Type Note",
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Button(
                        onClick = {
                            if (latestSavedLog != null && !isListening) {
                                onDismiss()
                            } else {
                                handleMicAction()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isListening) colors.emergencyRed else colors.teal,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(48.dp)
                            .testTag("mic_popup_primary_button")
                    ) {
                        Icon(
                            imageVector = when {
                                isListening -> Icons.Default.Stop
                                latestSavedLog != null -> Icons.Default.CheckCircle
                                else -> Icons.Default.Mic
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isListening -> "Stop & Save"
                                latestSavedLog != null -> "Done"
                                else -> "Start Mic"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mic_popup_cancel_button")
                ) {
                    Text(
                        text = if (isListening) "Cancel Recording" else "Dismiss",
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun PopupMicVisualizer(
    isListening: Boolean,
    rmsDb: Float,
    onClick: () -> Unit
) {
    val colors = HerSignalThemeColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "popup_mic_wave")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.38f else 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 950 else 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "popup_pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = if (isListening) 0.45f else 0.18f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 950 else 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "popup_pulse_alpha"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .scale(pulseScale * (1f + rmsDb * 0.25f))
                    .background(colors.teal.copy(alpha = pulseAlpha), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .clip(CircleShape)
                    .background(if (isListening) colors.emergencyRed else colors.teal)
                    .clickable(onClick = onClick)
                    .testTag("mic_popup_toggle_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isListening) "Stop voice capture" else "Start voice capture",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // 9-bar animated equalizer synced to RMS dB
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(28.dp)
        ) {
            val weights = listOf(0.35f, 0.55f, 0.8f, 0.95f, 1.0f, 0.95f, 0.8f, 0.55f, 0.35f)
            weights.forEachIndexed { idx, w ->
                val activeLevel = if (isListening) {
                    (0.25f + (rmsDb * 0.75f * w) + abs((idx - 4) * 0.04f)).coerceIn(0.2f, 1f)
                } else {
                    0.2f
                }
                val barHeight by animateDpAsState(
                    targetValue = (8 + (activeLevel * 20)).dp,
                    animationSpec = tween(durationMillis = 120),
                    label = "eq_bar_$idx"
                )
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isListening) colors.teal else colors.border)
                )
            }
        }
    }
}
