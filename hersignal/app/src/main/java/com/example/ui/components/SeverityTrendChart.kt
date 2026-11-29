package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SymptomLog
import com.example.ui.theme.HerSignalThemeColors
import kotlin.math.roundToInt

@Composable
fun SeverityTrendChartCard(
    logs: List<SymptomLog>,
    title: String = "Severity Pattern & Trend",
    modifier: Modifier = Modifier
) {
    val colors = HerSignalThemeColors.current
    val chronological = remember(logs) { logs.sortedBy { it.timestamp }.takeLast(14) }

    val avgSeverity = remember(chronological) {
        if (chronological.isEmpty()) 0f else chronological.map { it.severity }.average().toFloat()
    }
    val peakSeverity = remember(chronological) {
        chronological.maxOfOrNull { it.severity } ?: 0
    }
    val severeCount = remember(chronological) {
        chronological.count { it.severity >= 7 }
    }
    val trendDelta = remember(chronological) {
        if (chronological.size < 2) 0f
        else {
            val mid = chronological.size / 2
            val firstHalf = chronological.take(mid).map { it.severity }.average()
            val secondHalf = chronological.drop(mid).map { it.severity }.average()
            (secondHalf - firstHalf).toFloat()
        }
    }

    val (trendLabel, trendColor, trendBg) = when {
        chronological.size < 2 -> Triple("Baseline", colors.tealDark, colors.tealContainer)
        trendDelta <= -0.5f -> Triple("Improving", colors.shieldGreen, colors.shieldGreenBg)
        trendDelta >= 0.5f -> Triple("Escalating", colors.emergencyRed, colors.emergencyRedBg)
        else -> Triple("Stable", colors.citationBlue, colors.citationBlueBg)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("severity_trend_chart_card"),
        shape = RoundedCornerShape(16.dp),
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
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                    )
                    Text(
                        text = "Last ${chronological.size} chronological entries (1–10 scale)",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textMuted)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(trendBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = trendLabel,
                        color = trendColor,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (chronological.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Log at least 1 symptom to visualize severity trends.",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                    )
                }
            } else {
                val lineColor = colors.teal
                val severeLineColor = colors.severitySevere.copy(alpha = 0.45f)
                val moderateLineColor = colors.severityModerate.copy(alpha = 0.35f)
                val surfaceFill = colors.surface

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                ) {
                    val padX = 14.dp.toPx()
                    val padY = 12.dp.toPx()
                    val chartW = (size.width - padX * 2).coerceAtLeast(1f)
                    val chartH = (size.height - padY * 2).coerceAtLeast(1f)

                    fun yForSeverity(sev: Int): Float {
                        val norm = ((sev - 1) / 9f).coerceIn(0f, 1f)
                        return padY + chartH * (1f - norm)
                    }

                    // Reference dashed thresholds: Severe (7/10) & Moderate (4/10)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    val y7 = yForSeverity(7)
                    val y4 = yForSeverity(4)
                    drawLine(
                        color = severeLineColor,
                        start = Offset(padX, y7),
                        end = Offset(size.width - padX, y7),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dash
                    )
                    drawLine(
                        color = moderateLineColor,
                        start = Offset(padX, y4),
                        end = Offset(size.width - padX, y4),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )

                    val points = chronological.mapIndexed { idx, log ->
                        val x = if (chronological.size == 1) {
                            padX + chartW / 2f
                        } else {
                            padX + (idx.toFloat() / (chronological.size - 1)) * chartW
                        }
                        Offset(x, yForSeverity(log.severity))
                    }

                    if (points.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 1 until points.size) {
                                val prev = points[i - 1]
                                val curr = points[i]
                                val midX = (prev.x + curr.x) / 2f
                                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, padY + chartH)
                            lineTo(points.first().x, padY + chartH)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent),
                                startY = padY,
                                endY = padY + chartH
                            )
                        )

                        drawPath(
                            path = linePath,
                            color = lineColor,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Draw individual severity-colored nodes
                    points.forEachIndexed { idx, pt ->
                        val sev = chronological[idx].severity
                        val nodeColor = when {
                            sev >= 7 -> colors.severitySevere
                            sev >= 4 -> colors.severityModerate
                            else -> colors.severityMild
                        }
                        drawCircle(
                            color = surfaceFill,
                            radius = 6.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = nodeColor,
                            radius = 4.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Metrics strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricChip(
                    label = "Avg Score",
                    value = String.format("%.1f/10", avgSeverity),
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = "Peak Flare",
                    value = "$peakSeverity/10",
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = "Severe (≥7)",
                    value = "${(severeCount.toFloat() * 1f).roundToInt()} logs",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = HerSignalThemeColors.current

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceVariant)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = colors.textMuted,
                fontSize = 10.5.sp
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
