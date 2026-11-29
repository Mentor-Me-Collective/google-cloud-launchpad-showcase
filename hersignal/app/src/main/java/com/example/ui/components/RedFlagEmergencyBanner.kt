package com.example.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.RedFlagCategory
import com.example.ai.RedFlagEmergencyAlert
import com.example.ui.theme.HerSignalThemeColors

@Composable
fun RedFlagEmergencyBanner(
    alert: RedFlagEmergencyAlert,
    onOpenDispatchSheet: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HerSignalThemeColors.current
    val context = LocalContext.current
    val dialNumber = if (alert.category == RedFlagCategory.CRISIS_SELF_HARM) "988" else "911"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("red_flag_emergency_banner"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.emergencyRedBg),
        border = BorderStroke(1.5.dp, colors.emergencyRed),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Urgent medical warning",
                        tint = colors.emergencyRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = alert.categoryLabel,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.emergencyRed
                        )
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dismiss_red_flag_banner_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss emergency banner",
                        tint = colors.emergencyRed
                    )
                }
            }

            Text(
                text = "${alert.matchedTriggerSummary} ${alert.recommendedAction}",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.errorText,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 19.sp
                )
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Your symptom entry was saved to your encrypted timeline. HerSignal cannot evaluate medical emergencies.",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.errorText.copy(alpha = 0.85f)
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialNumber")))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emergencyRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("red_flag_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Call $dialNumber",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                OutlinedButton(
                    onClick = onOpenDispatchSheet,
                    border = BorderStroke(1.dp, colors.emergencyRed),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.emergencyRed),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("red_flag_dispatch_button")
                ) {
                    Text(
                        text = "Dispatch Contacts",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
fun PiiMaskedTrustBadge(
    maskedCategories: List<String>,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    if (maskedCategories.isEmpty()) return
    val colors = HerSignalThemeColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.shieldGreenBg)
            .border(1.dp, colors.shieldGreen.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = if (onDismiss != null) 4.dp else 12.dp)
            .testTag("pii_masked_trust_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Security,
            contentDescription = "Personal identifiers masked before AI",
            tint = colors.shieldGreen,
            modifier = Modifier.size(16.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = "PII Masked Before AI (${maskedCategories.joinToString(", ")}) • Verbatim note kept encrypted locally",
                color = colors.shieldGreen,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 16.sp
                )
            )
        }
        if (onDismiss != null) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("dismiss_pii_masked_badge_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss PII masked notice",
                    tint = colors.shieldGreen,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
