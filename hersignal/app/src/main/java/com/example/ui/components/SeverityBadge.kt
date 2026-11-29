package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HerSignalThemeColors
import com.example.ui.theme.SeverityMild
import com.example.ui.theme.SeverityMildBg
import com.example.ui.theme.SeverityModerate
import com.example.ui.theme.SeverityModerateBg
import com.example.ui.theme.SeveritySevere
import com.example.ui.theme.SeveritySevereBg

object SeverityHelper {
    fun getColors(severity: Int): Pair<Color, Color> {
        return when {
            severity <= 3 -> SeverityMild to SeverityMildBg
            severity <= 6 -> SeverityModerate to SeverityModerateBg
            else -> SeveritySevere to SeveritySevereBg
        }
    }

    @Composable
    fun getThemedColors(severity: Int): Pair<Color, Color> {
        val colors = HerSignalThemeColors.current
        return when {
            severity <= 3 -> colors.severityMild to colors.severityMildBg
            severity <= 6 -> colors.severityModerate to colors.severityModerateBg
            else -> colors.severitySevere to colors.severitySevereBg
        }
    }

    fun getLabel(severity: Int): String {
        return when {
            severity <= 3 -> "Mild ($severity/10)"
            severity <= 6 -> "Moderate ($severity/10)"
            else -> "Severe ($severity/10)"
        }
    }
}

@Composable
fun SeverityBadge(
    severity: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val (textColor, bgColor) = SeverityHelper.getThemedColors(severity)
    val text = if (compact) "$severity/10" else SeverityHelper.getLabel(severity)

    Box(
        modifier = modifier
            .testTag("severity_badge_$severity")
            .background(color = bgColor, shape = RoundedCornerShape(8.dp))
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 11.sp else 12.sp
            )
        )
    }
}
