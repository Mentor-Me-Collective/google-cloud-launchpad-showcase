package com.example.calendar

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Model representing a 48-hour recovery check-in reminder
 * scheduled following high-severity flares (7-10) or medication changes.
 */
data class RecoveryCheckInReminder(
    val id: String,
    val title: String,
    val scheduledTimeMillis: Long,
    val formattedDate: String,
    val severity: Int,
    val symptomLogId: String,
    val reason: String,
    val medication: String? = null,
    val isCalendarEventCreated: Boolean = false
)

/**
 * Manages automated 48-hour recovery check-ins and Google Calendar event integration.
 */
class CalendarReminderManager(private val context: Context) {

    private val tag = "CalendarReminderMgr"

    private val _scheduledReminders = MutableStateFlow<List<RecoveryCheckInReminder>>(emptyList())
    val scheduledReminders: StateFlow<List<RecoveryCheckInReminder>> = _scheduledReminders.asStateFlow()

    private val _latestScheduledNotice = MutableStateFlow<String?>(null)
    val latestScheduledNotice: StateFlow<String?> = _latestScheduledNotice.asStateFlow()

    /**
     * Automatically triggers a 48-hour recovery check-in reminder
     * whenever a patient logs a high-severity symptom (7-10) or medication adjustment.
     */
    fun scheduleRecoveryCheckIn(
        logId: String,
        severity: Int,
        category: String,
        medication: String? = null
    ): RecoveryCheckInReminder {
        val now = System.currentTimeMillis()
        val checkInTimeMillis = now + (48L * 3600L * 1000L) // 48 hours later
        val dateFormat = SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault())
        val formattedDate = dateFormat.format(Date(checkInTimeMillis))

        val isMedAdjustment = !medication.isNullOrBlank()
        val title = if (isMedAdjustment && severity < 7) {
            "HerSignal 48h Check-in: $medication Efficacy Review"
        } else {
            "HerSignal 48h Recovery Check-in: $category (Severity $severity/10)"
        }

        val reason = if (severity >= 7) {
            "High-severity flare ($severity/10 in $category)"
        } else {
            "Medication adjustment ($medication)"
        }

        val reminderId = "REM_" + (System.currentTimeMillis().toString().takeLast(4))

        val reminder = RecoveryCheckInReminder(
            id = reminderId,
            title = title,
            scheduledTimeMillis = checkInTimeMillis,
            formattedDate = formattedDate,
            severity = severity,
            symptomLogId = logId,
            reason = reason,
            medication = medication,
            isCalendarEventCreated = false
        )

        _scheduledReminders.value = listOf(reminder) + _scheduledReminders.value
        _latestScheduledNotice.value = "Automated 48h recovery check-in scheduled for $formattedDate"
        Log.i(tag, "Scheduled 48-hour recovery check-in for $logId at $formattedDate")

        return reminder
    }

    /**
     * Schedules a custom recovery check-in from the Calendar view on a user-selected date/time.
     */
    fun scheduleCustomCheckIn(
        title: String,
        scheduledTimeMillis: Long,
        reason: String,
        medication: String? = null
    ): RecoveryCheckInReminder {
        val dateFormat = SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault())
        val formattedDate = dateFormat.format(Date(scheduledTimeMillis))
        val reminderId = "REM_" + (System.currentTimeMillis().toString().takeLast(4))

        val reminder = RecoveryCheckInReminder(
            id = reminderId,
            title = title.ifBlank { "HerSignal Recovery Check-in" },
            scheduledTimeMillis = scheduledTimeMillis,
            formattedDate = formattedDate,
            severity = 5,
            symptomLogId = "CUSTOM",
            reason = reason.ifBlank { "Scheduled patient recovery check-in" },
            medication = medication?.takeIf { it.isNotBlank() },
            isCalendarEventCreated = false
        )

        _scheduledReminders.value = (listOf(reminder) + _scheduledReminders.value)
            .sortedBy { it.scheduledTimeMillis }
        _latestScheduledNotice.value = "Check-in scheduled for $formattedDate"
        return reminder
    }

    /**
     * Builds and launches an Android Google Calendar Intent to insert the 48-hour check-in.
     */
    fun launchGoogleCalendarInsert(context: Context, reminder: RecoveryCheckInReminder) {
        try {
            val descriptionBuilder = StringBuilder()
            descriptionBuilder.append("=== HERSIGNAL 48-HOUR PATIENT RECOVERY CHECK-IN ===\n")
            descriptionBuilder.append("Triggered by: ${reminder.reason}\n")
            descriptionBuilder.append("Log Citation ID: ${reminder.symptomLogId}\n")
            descriptionBuilder.append("Previous Flare Severity: ${reminder.severity}/10\n")
            if (!reminder.medication.isNullOrBlank()) {
                descriptionBuilder.append("Associated Medication: ${reminder.medication}\n")
            }
            descriptionBuilder.append("\nObjective Checklist:\n")
            descriptionBuilder.append("1. Has morning joint latency/stiffness subsided below 30 minutes?\n")
            descriptionBuilder.append("2. Has mobility or pain score improved?\n")
            descriptionBuilder.append("3. Any adverse drug reactions or gastrointestinal symptoms?\n\n")
            descriptionBuilder.append("Log quick voice update in HerSignal Patient Vault.")

            val calendarIntent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, reminder.scheduledTimeMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, reminder.scheduledTimeMillis + (30 * 60 * 1000L)) // 30 minutes
                putExtra(CalendarContract.Events.TITLE, reminder.title)
                putExtra(CalendarContract.Events.DESCRIPTION, descriptionBuilder.toString())
                putExtra(CalendarContract.Events.EVENT_LOCATION, "HerSignal Patient Vault")
                putExtra(CalendarContract.Events.ACCESS_LEVEL, CalendarContract.Events.ACCESS_PRIVATE)
                putExtra(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_FREE)
                putExtra(CalendarContract.Reminders.MINUTES, 15)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

            context.startActivity(calendarIntent)

            // Mark as created
            val updated = _scheduledReminders.value.map {
                if (it.id == reminder.id) it.copy(isCalendarEventCreated = true) else it
            }
            _scheduledReminders.value = updated
        } catch (e: Exception) {
            Log.e(tag, "Failed to launch Google Calendar intent", e)
        }
    }

    fun loadDemoReminder() {
        if (_scheduledReminders.value.any { it.id == DEMO_REMINDER_ID }) return
        val scheduledAt = System.currentTimeMillis() + (36 * 3600 * 1000L)
        val demoReminder = RecoveryCheckInReminder(
            id = DEMO_REMINDER_ID,
            title = "HerSignal 48h Recovery Check-in",
            scheduledTimeMillis = scheduledAt,
            formattedDate = SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date(scheduledAt)),
            severity = 7,
            symptomLogId = "LOG_ELENA_004",
            reason = "Severe nocturnal lumbar flare (7/10)",
            medication = "Ibuprofen 400mg",
            isCalendarEventCreated = true
        )
        _scheduledReminders.value = (_scheduledReminders.value + demoReminder).sortedBy { it.scheduledTimeMillis }
    }

    fun clearDemoReminder(clearedLogIds: Set<String> = emptySet()) {
        _scheduledReminders.value = _scheduledReminders.value.filterNot {
            it.id == DEMO_REMINDER_ID ||
                it.symptomLogId.startsWith("LOG_DEMO_PII_") ||
                it.symptomLogId.startsWith("LOG_DEMO_SIM_") ||
                it.symptomLogId in clearedLogIds
        }
    }

    fun dismissNotice() {
        _latestScheduledNotice.value = null
    }

    companion object {
        const val DEMO_REMINDER_ID = "REM_001"
    }
}
