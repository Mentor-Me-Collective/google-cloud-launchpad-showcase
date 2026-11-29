package com.example.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.RecoveryCheckInReminder
import com.example.data.model.SymptomLog
import com.example.ui.HerSignalViewModel
import com.example.ui.components.CitationChip
import com.example.ui.components.SeverityBadge
import com.example.ui.theme.HerSignalThemeColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CalendarDayKey(val year: Int, val month: Int, val day: Int)

object CalendarDateUtils {
    fun fromMillis(millis: Long): CalendarDayKey {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return CalendarDayKey(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH),
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun toNoonMillis(key: CalendarDayKey): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, key.year)
            set(Calendar.MONTH, key.month)
            set(Calendar.DAY_OF_MONTH, key.day)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun formatMonthYear(year: Int, month: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatFullDay(key: CalendarDayKey): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, key.year)
            set(Calendar.MONTH, key.month)
            set(Calendar.DAY_OF_MONTH, key.day)
        }
        return SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).format(cal.time)
    }
}

@Composable
fun CalendarScreen(
    viewModel: HerSignalViewModel,
    modifier: Modifier = Modifier
) {
    val colors = HerSignalThemeColors.current
    val context = LocalContext.current
    val allLogs by viewModel.allLogs.collectAsState()
    val scheduledReminders by viewModel.scheduledReminders.collectAsState()

    val todayKey = remember { CalendarDateUtils.fromMillis(System.currentTimeMillis()) }
    var displayedYear by remember { mutableIntStateOf(todayKey.year) }
    var displayedMonth by remember { mutableIntStateOf(todayKey.month) }
    var selectedDay by remember { mutableStateOf(todayKey) }
    var showAddCheckInDialog by remember { mutableStateOf(false) }

    // Group logs and reminders by CalendarDayKey
    val logsByDay = remember(allLogs) {
        allLogs.groupBy { CalendarDateUtils.fromMillis(it.timestamp) }
    }
    val remindersByDay = remember(scheduledReminders) {
        scheduledReminders.groupBy { CalendarDateUtils.fromMillis(it.scheduledTimeMillis) }
    }

    val selectedDayLogs = logsByDay[selectedDay].orEmpty()
    val selectedDayReminders = remindersByDay[selectedDay].orEmpty()

    // Compute month grid cells (leading nulls for offset + day numbers 1..daysInMonth)
    val monthCells = remember(displayedYear, displayedMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0..6
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<Int?>()
        repeat(firstDayOfWeek) { cells.add(null) }
        for (d in 1..maxDays) { cells.add(d) }
        while (cells.size % 7 != 0) { cells.add(null) }
        cells.chunked(7)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recovery Calendar",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )
                Text(
                    text = "Flare Dates • 48h Check-ins • Google Calendar",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                )
            }

            Button(
                onClick = { showAddCheckInDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(38.dp)
                    .testTag("calendar_add_checkin_button")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Check-in",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = Color.White)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Interactive Month Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calendar_month_card"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                // Month navigation bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.YEAR, displayedYear)
                                set(Calendar.MONTH, displayedMonth)
                                add(Calendar.MONTH, -1)
                            }
                            displayedYear = cal.get(Calendar.YEAR)
                            displayedMonth = cal.get(Calendar.MONTH)
                        },
                        modifier = Modifier.testTag("calendar_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            tint = colors.textPrimary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = CalendarDateUtils.formatMonthYear(displayedYear, displayedMonth),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            ),
                            modifier = Modifier.testTag("calendar_month_title")
                        )

                        if (displayedYear != todayKey.year || displayedMonth != todayKey.month || selectedDay != todayKey) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.tealContainer)
                                    .clickable {
                                        displayedYear = todayKey.year
                                        displayedMonth = todayKey.month
                                        selectedDay = todayKey
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                    .testTag("calendar_today_button")
                            ) {
                                Text(
                                    text = "Today",
                                    color = colors.tealDark,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.YEAR, displayedYear)
                                set(Calendar.MONTH, displayedMonth)
                                add(Calendar.MONTH, 1)
                            }
                            displayedYear = cal.get(Calendar.YEAR)
                            displayedMonth = cal.get(Calendar.MONTH)
                        },
                        modifier = Modifier.testTag("calendar_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = colors.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Day-of-week header
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.textMuted,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Month Grid
                monthCells.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        week.forEach { dayOfMonth ->
                            if (dayOfMonth == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                )
                            } else {
                                val cellKey = CalendarDayKey(displayedYear, displayedMonth, dayOfMonth)
                                val dayLogs = logsByDay[cellKey].orEmpty()
                                val dayReminders = remindersByDay[cellKey].orEmpty()
                                val isSelected = cellKey == selectedDay
                                val isToday = cellKey == todayKey
                                val maxSeverity = dayLogs.maxOfOrNull { it.severity }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> colors.teal
                                                isToday -> colors.tealSubtle
                                                else -> Color.Transparent
                                            }
                                        )
                                        .border(
                                            width = if (isToday && !isSelected) 1.5.dp else 0.dp,
                                            color = if (isToday && !isSelected) colors.teal else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { selectedDay = cellKey }
                                        .testTag("calendar_day_${cellKey.year}_${cellKey.month}_${cellKey.day}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = dayOfMonth.toString(),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = if (isSelected || isToday || dayLogs.isNotEmpty() || dayReminders.isNotEmpty()) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                                color = when {
                                                    isSelected -> Color.White
                                                    isToday -> colors.tealDark
                                                    else -> colors.textPrimary
                                                }
                                            )
                                        )

                                        if (maxSeverity != null || dayReminders.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (maxSeverity != null) {
                                                    val dotColor = if (isSelected) {
                                                        Color.White
                                                    } else when {
                                                        maxSeverity >= 7 -> colors.severitySevere
                                                        maxSeverity >= 4 -> colors.severityModerate
                                                        else -> colors.severityMild
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(dotColor)
                                                    )
                                                }
                                                if (dayReminders.isNotEmpty()) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) Color.White else colors.citationBlue)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Legend Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = colors.severityMild, label = "Mild")
                    LegendDot(color = colors.severityModerate, label = "Moderate")
                    LegendDot(color = colors.severitySevere, label = "Severe")
                    LegendDot(color = colors.citationBlue, label = "Check-in")
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Selected Date Agenda Section
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calendar_selected_day_agenda"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = CalendarDateUtils.formatFullDay(selectedDay),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )
                Text(
                    text = "${selectedDayLogs.size} symptom log(s) • ${selectedDayReminders.size} check-in(s)",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedDayReminders.isEmpty() && selectedDayLogs.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = colors.textLight,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No flares or check-ins on this date",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Schedule a recovery check-in or tap the microphone button to log symptoms.",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showAddCheckInDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = colors.tealDark, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Schedule Check-in for Day",
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        } else {
            selectedDayReminders.forEach { reminder ->
                CalendarReminderRowCard(
                    reminder = reminder,
                    onSyncGoogleCalendar = { viewModel.launchGoogleCalendarForReminder(context, reminder) }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            selectedDayLogs.forEach { log ->
                CalendarSymptomLogCard(
                    log = log,
                    onInspect = { viewModel.inspectLogById(log.id) }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // All Upcoming Scheduled Check-ins
        if (scheduledReminders.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Upcoming 48h & Scheduled Check-ins",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            scheduledReminders.forEach { reminder ->
                CalendarReminderRowCard(
                    reminder = reminder,
                    onSyncGoogleCalendar = { viewModel.launchGoogleCalendarForReminder(context, reminder) }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    if (showAddCheckInDialog) {
        var title by remember { mutableStateOf("HerSignal Recovery Check-in") }
        var reason by remember { mutableStateOf("") }
        var medication by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddCheckInDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "Schedule Recovery Check-in",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Date: ${CalendarDateUtils.formatFullDay(selectedDay)} • 10:00 AM",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = colors.tealDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Check-in Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkin_title_input")
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Focus / Symptoms to Review") },
                        placeholder = { Text("e.g. Post-flare joint stiffness check") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkin_reason_input")
                    )
                    OutlinedTextField(
                        value = medication,
                        onValueChange = { medication = it },
                        label = { Text("Medication Monitored (Optional)") },
                        placeholder = { Text("e.g. Methotrexate 15mg") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkin_medication_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.scheduleCustomCheckIn(
                            title = title.trim(),
                            scheduledTimeMillis = CalendarDateUtils.toNoonMillis(selectedDay),
                            reason = reason.trim(),
                            medication = medication.trim().ifBlank { null }
                        )
                        showAddCheckInDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                    modifier = Modifier.testTag("confirm_schedule_checkin_button")
                ) {
                    Text("Save Check-in", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCheckInDialog = false }) {
                    Text("Cancel", color = colors.textMuted)
                }
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = HerSignalThemeColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = colors.textSecondary,
                fontSize = 11.sp
            )
        )
    }
}

@Composable
private fun CalendarReminderRowCard(
    reminder: RecoveryCheckInReminder,
    onSyncGoogleCalendar: () -> Unit
) {
    val colors = HerSignalThemeColors.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_reminder_card_${reminder.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.calendarBorder)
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
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.calendarBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (reminder.isCalendarEventCreated) Icons.Default.CheckCircle else Icons.Default.EventAvailable,
                            contentDescription = null,
                            tint = colors.citationBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = reminder.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        )
                        Text(
                            text = reminder.formattedDate,
                            style = MaterialTheme.typography.labelSmall.copy(color = colors.citationBlue)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = reminder.reason,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
            )
            if (!reminder.medication.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Medication: ${reminder.medication}",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.tealDark, fontWeight = FontWeight.SemiBold)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onSyncGoogleCalendar,
                colors = ButtonDefaults.buttonColors(containerColor = colors.citationBlue, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .testTag("calendar_reminder_sync_${reminder.id}")
            ) {
                Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (reminder.isCalendarEventCreated) "Open in Google Calendar" else "Add to Google Calendar",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun CalendarSymptomLogCard(
    log: SymptomLog,
    onInspect: () -> Unit
) {
    val colors = HerSignalThemeColors.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onInspect)
            .testTag("calendar_log_card_${log.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CitationChip(citationLabel = log.id, onClick = onInspect)
                    Text(
                        text = log.category,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = colors.textMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
                SeverityBadge(severity = log.severity, compact = true)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = log.clinicalSummary,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 2
            )
        }
    }
}
