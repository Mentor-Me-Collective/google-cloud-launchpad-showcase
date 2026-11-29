package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HerSignalThemeColors

@Composable
fun EmergencyStrip(
    onDispatchHelpClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HerSignalThemeColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("emergency_dispatch_strip")
            .clip(RoundedCornerShape(10.dp))
            .background(colors.emergencyRedBg)
            .clickable(onClick = onDispatchHelpClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Urgent Medical Alert",
                tint = colors.emergencyRed,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Dispatch Help",
                color = colors.emergencyRed,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.3.sp
                )
            )
            Text(
                text = "• Urgent flare assistance & contacts",
                color = colors.emergencyRed.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp)
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = "Expand emergency actions",
            tint = colors.emergencyRed,
            modifier = Modifier.size(18.dp)
        )
    }
}
