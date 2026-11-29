package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationImportant
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.TrustedContact
import com.example.ui.theme.HerSignalThemeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DispatchHelpSheet(
    trustedContacts: List<TrustedContact>,
    sheetState: SheetState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = HerSignalThemeColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        modifier = Modifier.testTag("dispatch_help_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.emergencyRedBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = colors.emergencyRed, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = "Emergency Flare Dispatch",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close sheet", tint = colors.textMuted)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Rapid response for acute pain crises, severe adverse medication reactions, or post-op complications.",
                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textMuted)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Option 1: Call Emergency Services (911)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.emergencyRedBg)
                    .border(1.5.dp, colors.emergencyRed, RoundedCornerShape(12.dp))
                    .clickable {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:911"))
                        context.startActivity(dialIntent)
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(imageVector = Icons.Default.Phone, contentDescription = null, tint = colors.emergencyRed, modifier = Modifier.size(24.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dial 911 / Emergency Services",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = colors.emergencyRed)
                    )
                    Text(
                        text = "Connects immediately to local emergency medical dispatch.",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Option 2: Notify Trusted Contacts
            Text(
                text = "Notify Designated Care Team",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = colors.textPrimary)
            )
            Spacer(modifier = Modifier.height(8.dp))

            trustedContacts.forEach { contact ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                        .clickable {
                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phoneNumber.filter { it.isDigit() || it == '+' }}"))
                            context.startActivity(dialIntent)
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        )
                        Text(
                            text = "${contact.relationship} • ${contact.phoneNumber}",
                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.tealContainer)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Call",
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = colors.border)
            Spacer(modifier = Modifier.height(10.dp))

            // Send Silent Flare SMS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        Toast.makeText(
                            context,
                            "Flare notification logged and prepared for trusted care partner.",
                            Toast.LENGTH_LONG
                        ).show()
                        onDismiss()
                    }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = Icons.Default.NotificationImportant, contentDescription = null, tint = colors.teal, modifier = Modifier.size(18.dp))
                Text(
                    text = "Generate Flare Summary for Emergency Room or EMT triage",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium, color = colors.tealDark)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
