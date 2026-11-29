package com.example.ui.brief

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.example.data.model.BriefBulletPoint
import com.example.data.model.MedicationItem
import com.example.ui.HerSignalViewModel
import com.example.ui.components.CitationChip
import com.example.ui.components.SeverityTrendChartCard
import com.example.ui.theme.HerSignalThemeColors

@Composable
fun VisitBriefScreen(
    viewModel: HerSignalViewModel,
    modifier: Modifier = Modifier
) {
    val colors = HerSignalThemeColors.current
    val context = LocalContext.current
    val allLogs by viewModel.allLogs.collectAsState()
    val medications by viewModel.medications.collectAsState()
    val anonymizeDemographics by viewModel.anonymizeDemographics.collectAsState()
    val demographics by viewModel.demographics.collectAsState()
    val clinicalSynthesis by viewModel.clinicalSynthesis.collectAsState()
    val isSynthesizingBrief by viewModel.isSynthesizingBrief.collectAsState()
    val lastBriefStrippedCitations by viewModel.lastBriefStrippedCitations.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Top Banner: Clinician Visit Summary (14-Day Trend) with active "Export PDF"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("visit_brief_top_banner"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Clinician Visit Summary",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )
                Text(
                    text = "14-Day Longitudinal Trend • Grounded Synthesis",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textMuted,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            // Active "Export PDF" action button
            Button(
                onClick = { viewModel.exportVisitBrief(context) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .testTag("export_pdf_button")
                    .height(42.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                    Text(
                        text = "Export PDF",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Demographics Header (Impacted by Bias Control Vault Toggle)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (anonymizeDemographics) colors.tealSubtle else colors.surfaceVariant)
                .border(
                    1.dp,
                    if (anonymizeDemographics) colors.tealContainer else colors.border,
                    RoundedCornerShape(12.dp)
                )
                .padding(14.dp)
                .testTag("demographics_brief_header")
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (anonymizeDemographics) Icons.Default.Security else Icons.Default.Info,
                        contentDescription = null,
                        tint = if (anonymizeDemographics) colors.shieldGreen else colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (anonymizeDemographics)
                            "CLINICAL BIAS MITIGATION: ANONYMIZED EXPORT PROFILE"
                        else
                            "PATIENT IDENTIFICATION PROFILE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (anonymizeDemographics) colors.tealDark else colors.textSecondary,
                            letterSpacing = 0.5.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (anonymizeDemographics || !demographics.hasEnteredProfile) {
                    Text(
                        text = "Patient Token: ${demographics.medicalRecordToken} • Demographic Details: ${if (anonymizeDemographics) "[REDACTED FOR BIAS MITIGATION]" else "[NONE STORED — DE-IDENTIFIED]"}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    )
                    Text(
                        text = "Identifiers remain isolated in the device-local Privacy Vault and are excluded from AI synthesis and cloud symptom records.",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                    )
                } else {
                    Text(
                        text = demographics.formattedIdentityLine(),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    )
                    Text(
                        text = "Attached from isolated local vault for export only; omitted from Gemini AI analysis.",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SeverityTrendChartCard(
            logs = allLogs,
            title = "14-Day Longitudinal Severity Trend"
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Section 1: Executive Summary Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("executive_summary_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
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
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.citationBlueBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.TrendingUp,
                                contentDescription = null,
                                tint = colors.citationBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Executive Summary",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                            )
                            Text(
                                text = "Multi-entry synthesis (${clinicalSynthesis.entryCountSynthesized} logs) • Gemini Flash",
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.regenerateVisitBriefWithGemini() },
                        enabled = !isSynthesizingBrief,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("resynthesize_brief_button")
                    ) {
                        if (isSynthesizingBrief) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = colors.teal)
                        } else {
                            Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = colors.teal, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Re-Synthesize", style = MaterialTheme.typography.labelSmall.copy(color = colors.teal, fontWeight = FontWeight.Bold))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = colors.border)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.shieldGreenBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("brief_citation_verification_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Citations verified against encrypted local logs",
                        tint = colors.shieldGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    val citationStatus = if (lastBriefStrippedCitations > 0) {
                        "Citations verified against ${allLogs.size} encrypted logs • $lastBriefStrippedCitations unverified ref removed"
                    } else {
                        "Citations verified against ${allLogs.size} encrypted local logs"
                    }
                    Text(
                        text = citationStatus,
                        color = colors.shieldGreen,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Executive Overview & Longitudinal Trend
                Text(
                    text = clinicalSynthesis.executiveOverview,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 21.sp
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.tealSubtle)
                        .border(1.dp, colors.tealContainer, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Trend: ${clinicalSynthesis.severityTrendSummary}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.tealDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                if (clinicalSynthesis.recurringPatterns.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Highlighted Patterns",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    clinicalSynthesis.recurringPatterns.forEach { pattern ->
                        Text(
                            text = "• $pattern",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textPrimary,
                                lineHeight = 19.sp
                            ),
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                if (clinicalSynthesis.reportedIssues.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Key Patient-Reported Issues",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    clinicalSynthesis.reportedIssues.forEach { issue ->
                        Text(
                            text = "• $issue",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textPrimary,
                                lineHeight = 19.sp
                            ),
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                if (clinicalSynthesis.bullets.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = colors.border)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Evidence-Grounded Clinical Findings",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                clinicalSynthesis.bullets.forEachIndexed { index, bullet ->
                    ExecutiveBulletRow(
                        bullet = bullet,
                        onCitationClick = { viewModel.inspectLogById(bullet.citationLogId) }
                    )
                    if (index < clinicalSynthesis.bullets.size - 1) {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.citationBlueBg.copy(alpha = 0.65f))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Tip: Tap any blue citation tag (e.g. [LOG_001]) to audit the verbatim raw voice transcript and exact clinical context.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.citationBlue,
                            fontSize = 11.5.sp
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Section 2: Active Medications & Efficacy
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.tealContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Medication,
                    contentDescription = null,
                    tint = colors.tealDark,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = "Active Medications & Efficacy",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Patient-reported response extracted from structured chronological logs.",
            style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
        )

        Spacer(modifier = Modifier.height(12.dp))

        medications.forEach { med ->
            MedicationEfficacyCard(
                medication = med,
                onInspectCorrelation = {
                    med.correlationLogId?.let { id -> viewModel.inspectLogById(id) }
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

@Composable
private fun ExecutiveBulletRow(
    bullet: BriefBulletPoint,
    onCitationClick: () -> Unit
) {
    val colors = HerSignalThemeColors.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(colors.teal)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bullet.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textPrimary,
                    lineHeight = 22.sp
                )
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Source Evidence:",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textLight)
                )
                CitationChip(
                    citationLabel = bullet.citationLabel,
                    onClick = onCitationClick
                )
            }
        }
    }
}

@Composable
private fun MedicationEfficacyCard(
    medication: MedicationItem,
    onInspectCorrelation: () -> Unit
) {
    val colors = HerSignalThemeColors.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("medication_card_${medication.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = medication.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                    )
                    Text(
                        text = "${medication.dosage} • ${medication.schedule}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textMuted,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.tealContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = medication.status,
                        color = colors.tealDark,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Patient-Reported Effect:",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = medication.reportedEffect,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textPrimary,
                    lineHeight = 20.sp
                )
            )

            if (medication.correlationLogId != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Correlated Log:",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textLight)
                    )
                    CitationChip(
                        citationLabel = "[${medication.correlationLogId}]",
                        onClick = onInspectCorrelation
                    )
                }
            }
        }
    }
}
