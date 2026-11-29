package com.example.ai

import android.util.Log
import com.example.calendar.RecoveryCheckInReminder
import com.example.data.model.BriefBulletPoint
import com.example.data.model.ClinicalVisitSynthesis
import com.example.data.model.MedicationItem
import com.example.data.model.SymptomLog
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private const val TAG = "GeminiService"

data class ParsedTranscriptResult(
    val category: String,
    val severity: Int,
    val tags: List<String>,
    val clinicalSummary: String,
    val extractedMedication: String?
)

data class TriageRecommendation(
    val riskLevel: String, // Low, Moderate, High
    val headline: String,
    val guidance: String,
    val actionableSteps: List<String>
)

data class ChatMessage(
    val id: String,
    val role: String, // "user" or "model"
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

class GeminiService {

    private val clinicalSafetySettings = listOf(
        SafetySetting(HarmCategory.HARASSMENT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.HATE_SPEECH, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.MEDIUM_AND_ABOVE)
    )

    // General purpose clinical care & intuitive navigator model (de-identified context only)
    private val generalModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            safetySettings = clinicalSafetySettings,
            systemInstruction = content {
                text(
                    "You are the HerSignal Clinical AI Care Navigator. " +
                        "You help patients with chronic symptoms, autoimmune conditions, and post-op recovery " +
                        "spot symptom patterns, prepare clinician-ready questions, and navigate the app cleanly. " +
                        "Maintain high clinical rigor, objective language, and a calm, supportive tone. " +
                        "Never hallucinate diagnoses, prescribe or change medication doses, or request personal demographic identifiers. " +
                        "When referencing specific logged episodes from the patient's de-identified context, cite them using [LOG_ID]. " +
                        "When helpful to guide the patient to the right tool in HerSignal, append concise action tags on a new line at the end of your reply using ONLY these exact tokens: " +
                        "[NAV:TIMELINE] (symptom history & trends), [NAV:CALENDAR] (schedule or inspect recovery check-ins), " +
                        "[NAV:BRIEF] (clinician executive summary & PDF export), [NAV:SECURITY] (privacy vault & bias controls), [NAV:MIC] (record a voice symptom note)."
                )
            }
        )
    }

    // Fast model for quick transcript parsing
    private val transcriptParserModel by lazy {
        val parserSchema = Schema.obj(
            properties = mapOf(
                "category" to Schema.enumeration(listOf("Pain", "Fatigue", "Cognitive", "Post-Op", "Joint Stiffness")),
                "severity" to Schema.integer(description = "Severity from 1 to 10 based on patient description"),
                "tags" to Schema.array(items = Schema.string(), description = "Key symptom and anatomical tags"),
                "clinicalSummary" to Schema.string(description = "Concise, professional medical summary sentence"),
                "extractedMedication" to Schema.string(description = "Any medication mentioned by patient or null", nullable = true)
            ),
            optionalProperties = listOf("extractedMedication")
        )

        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            safetySettings = clinicalSafetySettings,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = parserSchema
            }
        )
    }

    // Model for clinical-grade multi-entry visit brief synthesis with citations
    private val visitBriefSynthesisModel by lazy {
        val bulletSchema = Schema.obj(
            properties = mapOf(
                "citationId" to Schema.string(description = "Exact log ID referenced, e.g. LOG_001"),
                "finding" to Schema.string(description = "Longitudinal clinical finding sentence describing trend, latency, or treatment response")
            )
        )

        val synthesisSchema = Schema.obj(
            properties = mapOf(
                "executiveOverview" to Schema.string(description = "Concise 2-3 sentence clinical executive summary synthesizing all entries without patient PII"),
                "severityTrendSummary" to Schema.string(description = "1 sentence describing longitudinal severity trajectory, baseline vs recent scores, and peak flares"),
                "recurringPatterns" to Schema.array(
                    items = Schema.string(),
                    description = "2-4 short bullets highlighting recurring temporal, anatomical, or trigger patterns"
                ),
                "reportedIssues" to Schema.array(
                    items = Schema.string(),
                    description = "2-4 short bullets bringing up specific patient-reported functional, sleep, or pain issues"
                ),
                "executiveBullets" to Schema.array(
                    items = bulletSchema,
                    description = "3-4 synthesized evidence-grounded clinical findings tied to exact log IDs"
                )
            )
        )

        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            safetySettings = clinicalSafetySettings,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = synthesisSchema
            }
        )
    }

    /**
     * Parses masked patient voice audio transcript into structured medical attributes.
     */
    suspend fun parseAudioTranscript(
        rawTranscript: String,
        extraProtectedNames: List<String> = emptyList()
    ): ParsedTranscriptResult {
        val (maskedTranscript, _) = ClinicalGuardrails.scrubPii(rawTranscript, extraProtectedNames)
        return try {
            withTimeout(35_000L) {
                val prompt = "Extract structured clinical attributes from this de-identified patient voice log transcript:\n\"$maskedTranscript\""
                val response = transcriptParserModel.generateContent(prompt)
                val jsonText = response.text ?: throw IllegalStateException("Empty response from AI parser")
                val json = JSONObject(jsonText)

                val category = json.optString("category", "Pain")
                val severity = json.optInt("severity", 5).coerceIn(1, 10)
                val clinicalSummary = json.optString("clinicalSummary", "Patient reported $category flare.")
                val extractedMed = if (json.has("extractedMedication") && !json.isNull("extractedMedication")) {
                    json.getString("extractedMedication")
                } else null

                val tagsArray = json.optJSONArray("tags")
                val tags = mutableListOf<String>()
                if (tagsArray != null) {
                    for (i in 0 until tagsArray.length()) {
                        tags.add(tagsArray.getString(i))
                    }
                }
                if (tags.isEmpty()) tags.add(category)

                ParsedTranscriptResult(
                    category = category,
                    severity = severity,
                    tags = tags,
                    clinicalSummary = clinicalSummary,
                    extractedMedication = extractedMed
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Transcript parsing fallback invoked", e)
            ParsedTranscriptResult(
                category = "Pain",
                severity = 5,
                tags = listOf("Voice Capture", "Self-Reported"),
                clinicalSummary = "Patient voice note: \"${rawTranscript.take(80)}\"",
                extractedMedication = null
            )
        }
    }

    /**
     * Synthesizes a multi-entry clinical-grade visit brief citing exact log IDs,
     * highlighting recurring patterns, reported issues, and longitudinal severity trends.
     * Strictly de-identified: no patient demographics are included in the prompt.
     */
    suspend fun synthesizeClinicalVisitBrief(
        logs: List<SymptomLog>,
        medications: List<MedicationItem>,
        extraProtectedNames: List<String> = emptyList()
    ): ClinicalVisitSynthesis {
        if (logs.isEmpty()) {
            return ClinicalVisitSynthesis(
                executiveOverview = "No symptom entries recorded yet. Capture voice or text symptom logs to generate a citation-backed clinical brief.",
                severityTrendSummary = "Baseline awaiting first recorded symptom entry.",
                recurringPatterns = emptyList(),
                reportedIssues = emptyList(),
                bullets = emptyList(),
                entryCountSynthesized = 0
            )
        }

        val orderedLogs = logs.sortedBy { it.timestamp }
        val windowedLogs = orderedLogs.takeLast(30)
        val validLogIds = logs.map { it.id }.toSet()
        val avgSeverity = windowedLogs.map { it.severity }.average()
        val peakLog = windowedLogs.maxByOrNull { it.severity }
        val severeCount = windowedLogs.count { it.severity >= 7 }
        val categoryBreakdown = windowedLogs.groupingBy { it.category }.eachCount()
            .entries.sortedByDescending { it.value }
            .joinToString(", ") { "${it.key}: ${it.value}" }

        return try {
            withTimeout(45_000L) {
                val logsSummary = windowedLogs.joinToString("\n") { log ->
                    val (maskedTranscript, _) = ClinicalGuardrails.scrubPii(log.transcript, extraProtectedNames)
                    val medNote = log.medicationTaken?.takeIf { it.isNotBlank() }?.let { " | Med: $it" }.orEmpty()
                    val tagsNote = if (log.tags.isNotEmpty()) " | Tags: ${log.tags.joinToString(", ")}" else ""
                    "- [${log.id}] ${log.formattedDate} | Category: ${log.category} | Severity: ${log.severity}/10$medNote$tagsNote\n" +
                        "  Verbatim: \"$maskedTranscript\""
                }

                val medSummary = medications.joinToString("\n") { med ->
                    val (maskedEffect, _) = ClinicalGuardrails.scrubPii(med.reportedEffect, extraProtectedNames)
                    "- ${med.name} (${med.dosage}, ${med.schedule}): ${med.status} — $maskedEffect"
                }

                val prompt = buildString {
                    appendLine("Generate a clinical-grade, strictly de-identified clinician visit synthesis across ALL ${windowedLogs.size} chronological patient logs below.")
                    appendLine(String.format(Locale.US, "Aggregate Metrics: Avg Severity %.1f/10, Peak %d/10 (%s), Severe Flares (>=7/10): %d, Categories: %s.",
                        avgSeverity, peakLog?.severity ?: 0, peakLog?.id ?: "N/A", severeCount, categoryBreakdown))
                    appendLine()
                    appendLine("CHRONOLOGICAL SYMPTOM LOGS:")
                    appendLine(logsSummary)
                    if (medSummary.isNotBlank()) {
                        appendLine()
                        appendLine("ACTIVE MEDICATIONS:")
                        appendLine(medSummary)
                    }
                    appendLine()
                    appendLine("Requirements: Highlight longitudinal trends, recurring patterns (time of day, triggers, anatomical clusters), specific patient-reported issues, and cite exact [LOG_ID] strings.")
                }

                val response = visitBriefSynthesisModel.generateContent(prompt)
                val jsonText = response.text ?: throw IllegalStateException("Empty response from synthesis model")
                val json = JSONObject(jsonText)

                val executiveOverview = json.optString("executiveOverview", "").trim()
                val severityTrendSummary = json.optString("severityTrendSummary", "").trim()
                val recurringPatterns = parseStringArray(json.optJSONArray("recurringPatterns"))
                val reportedIssues = parseStringArray(json.optJSONArray("reportedIssues"))

                val bulletsArray = json.optJSONArray("executiveBullets") ?: JSONArray()
                val resultBullets = mutableListOf<BriefBulletPoint>()
                for (i in 0 until bulletsArray.length()) {
                    val obj = bulletsArray.getJSONObject(i)
                    val citationId = obj.optString("citationId", windowedLogs.last().id)
                        .removePrefix("[").removeSuffix("]")
                    val finding = obj.optString("finding", "").trim()
                    if (finding.isNotBlank()) {
                        resultBullets.add(
                            BriefBulletPoint(
                                id = "AI_BULLET_$i",
                                text = finding,
                                citationLogId = citationId,
                                citationLabel = "[$citationId]"
                            )
                        )
                    }
                }

                val fallback = buildDeterministicSynthesis(logs, medications)
                val rawSynthesis = ClinicalVisitSynthesis(
                    executiveOverview = executiveOverview.ifBlank { fallback.executiveOverview },
                    severityTrendSummary = severityTrendSummary.ifBlank { fallback.severityTrendSummary },
                    recurringPatterns = recurringPatterns.ifEmpty { fallback.recurringPatterns },
                    reportedIssues = reportedIssues.ifEmpty { fallback.reportedIssues },
                    bullets = resultBullets.ifEmpty { fallback.bullets },
                    entryCountSynthesized = windowedLogs.size
                )
                val validated = ClinicalGuardrails.validateVisitBriefSynthesis(rawSynthesis, validLogIds)
                if (validated.synthesis.bullets.isEmpty() && fallback.bullets.isNotEmpty()) {
                    validated.synthesis.copy(bullets = fallback.bullets)
                } else {
                    validated.synthesis
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Visit brief synthesis fallback", e)
            buildDeterministicSynthesis(logs, medications)
        }
    }

    /**
     * Deterministic multi-entry synthesis computed directly from live patient logs
     * so the Brief screen always reflects the full current dataset even offline.
     */
    fun buildDeterministicSynthesis(
        logs: List<SymptomLog>,
        medications: List<MedicationItem>
    ): ClinicalVisitSynthesis {
        if (logs.isEmpty()) {
            return ClinicalVisitSynthesis(
                executiveOverview = "No symptom entries recorded yet. Capture voice or text logs to generate a longitudinal clinician brief.",
                severityTrendSummary = "Awaiting baseline symptom entries.",
                recurringPatterns = emptyList(),
                reportedIssues = emptyList(),
                bullets = emptyList(),
                entryCountSynthesized = 0
            )
        }

        val chronological = logs.sortedBy { it.timestamp }
        val avgSeverity = chronological.map { it.severity }.average()
        val peakLog = chronological.maxByOrNull { it.severity } ?: chronological.last()
        val severeLogs = chronological.filter { it.severity >= 7 }
        val topCategory = chronological.groupingBy { it.category }.eachCount().maxByOrNull { it.value }?.key ?: "Pain"

        val splitIndex = (chronological.size / 2).coerceAtLeast(1)
        val earlyAvg = chronological.take(splitIndex).map { it.severity }.average()
        val recentAvg = chronological.drop(splitIndex).ifEmpty { chronological }.map { it.severity }.average()
        val delta = recentAvg - earlyAvg
        val trendText = when {
            chronological.size < 2 -> "Single baseline entry recorded at ${chronological.first().severity}/10 (${chronological.first().category})."
            delta <= -0.8 -> String.format(Locale.US, "Downward trend: recent mean severity improved from %.1f to %.1f/10.", earlyAvg, recentAvg)
            delta >= 0.8 -> String.format(Locale.US, "Escalating trend: recent mean severity increased from %.1f to %.1f/10.", earlyAvg, recentAvg)
            else -> String.format(Locale.US, "Stable pattern: mean severity holding near %.1f/10 across %d entries.", avgSeverity, chronological.size)
        }

        val topTags = chronological.flatMap { it.tags }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(3)
            .joinToString(", ") { "${it.key} (${it.value}x)" }

        val patterns = buildList {
            add("Primary symptom domain: $topCategory across ${chronological.count { it.category == topCategory }} of ${chronological.size} logged episodes.")
            if (topTags.isNotBlank()) add("Frequent clinical tags & anatomical clusters: $topTags.")
            if (severeLogs.isNotEmpty()) {
                add("${severeLogs.size} severe flare(s) ≥7/10 peaked at ${peakLog.severity}/10 on ${peakLog.formattedDate}.")
            }
        }

        val issues = chronological.sortedByDescending { it.severity }
            .take(3)
            .map { "${it.category} (${it.severity}/10, ${it.formattedDate}): ${it.clinicalSummary.ifBlank { it.transcript.take(90) }}" }

        val bullets = chronological.sortedByDescending { it.severity }
            .take(4)
            .mapIndexed { idx, log ->
                val medPart = log.medicationTaken?.takeIf { it.isNotBlank() }?.let { " Associated treatment: $it." }.orEmpty()
                BriefBulletPoint(
                    id = "SYNTH_BULLET_$idx",
                    text = "${log.category} episode scored ${log.severity}/10 (${log.formattedDate}): ${log.clinicalSummary.ifBlank { log.transcript }}$medPart",
                    citationLogId = log.id,
                    citationLabel = "[${log.id}]"
                )
            }

        val medSummaryClause = if (medications.isNotEmpty()) {
            " Active therapy includes ${medications.joinToString(", ") { it.name }}."
        } else ""

        val overview = String.format(
            Locale.US,
            "Synthesizing %d timestamped entries shows an average severity of %.1f/10 (peak %d/10 in %s). %s%s",
            chronological.size,
            avgSeverity,
            peakLog.severity,
            peakLog.category,
            trendText,
            medSummaryClause
        )

        return ClinicalVisitSynthesis(
            executiveOverview = overview,
            severityTrendSummary = trendText,
            recurringPatterns = patterns,
            reportedIssues = issues,
            bullets = bullets,
            entryCountSynthesized = chronological.size
        )
    }

    /**
     * Triage recommendations based on patient's current flare level.
     */
    suspend fun generateTriageRecommendation(
        category: String,
        severity: Int,
        notes: String,
        extraProtectedNames: List<String> = emptyList()
    ): TriageRecommendation {
        val (maskedNotes, _) = ClinicalGuardrails.scrubPii(notes, extraProtectedNames)
        return try {
            withTimeout(30_000L) {
                val prompt = "Patient reports: Category: $category, Severity: $severity/10, De-identified Context: \"$maskedNotes\". " +
                    "Provide a concise triage assessment with riskLevel ('Low', 'Moderate', or 'High'), headline, clinical guidance, and 3 bullet steps."

                val response = generalModel.generateContent(prompt)
                val text = response.text.orEmpty()
                val risk = when {
                    severity >= 7 -> "High"
                    severity >= 4 -> "Moderate"
                    else -> "Low"
                }

                TriageRecommendation(
                    riskLevel = risk,
                    headline = "$category Flare Guidance (Severity $severity/10)",
                    guidance = text.lines().firstOrNull { it.isNotBlank() } ?: "Monitor symptoms closely and maintain recommended pacing.",
                    actionableSteps = text.lines().filter { it.trim().startsWith("•") || it.trim().startsWith("-") || it.trim().startsWith("*") }
                        .map { it.replace(Regex("^[-*•]\\s*"), "").trim() }
                        .take(3)
                        .ifEmpty {
                            listOf(
                                "Apply prescribed comfort measures (heat/cold or resting position).",
                                "Record another check-in in 2 hours to track trajectory.",
                                "Alert designated care team if symptoms escalate above 7/10."
                            )
                        }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Triage generation error", e)
            TriageRecommendation(
                riskLevel = if (severity >= 7) "High" else "Moderate",
                headline = "$category Management Recommendation",
                guidance = "Take note of symptom duration and follow resting protocol.",
                actionableSteps = listOf(
                    "Engage gentle resting posture and deep breathing.",
                    "Review active PRN medication timing.",
                    "If pain persists, prepare visit summary for specialist clinic."
                )
            )
        }
    }

    /**
     * Context-aware multi-turn AI Navigator streaming grounded in the patient's
     * de-identified symptom logs, medications, and scheduled recovery check-ins.
     */
    fun sendChatMessageStream(
        history: List<ChatMessage>,
        userMessage: String,
        logs: List<SymptomLog> = emptyList(),
        medications: List<MedicationItem> = emptyList(),
        reminders: List<RecoveryCheckInReminder> = emptyList(),
        extraProtectedNames: List<String> = emptyList()
    ): Flow<String> = flow {
        val contextCard = buildDeidentifiedNavigatorContext(logs, medications, reminders, extraProtectedNames)
        val (maskedUserMsg, _) = ClinicalGuardrails.scrubPii(userMessage, extraProtectedNames)
        val historyContents = buildList {
            add(content("user") { text("DE-IDENTIFIED PATIENT CONTEXT (NO PII):\n$contextCard") })
            add(content("model") { text("Understood. I have reviewed the de-identified symptom chronology, medications, and scheduled check-ins without personal demographic identifiers.") })
            history.forEach { msg ->
                val (maskedHistoryMsg, _) = ClinicalGuardrails.scrubPii(msg.content, extraProtectedNames)
                add(content(if (msg.role == "user") "user" else "model") { text(maskedHistoryMsg) })
            }
        }

        val session = generalModel.startChat(history = historyContents)

        withTimeout(60_000L) {
            session.sendMessageStream(maskedUserMsg).collect { chunk ->
                val chunkText = chunk.text.orEmpty()
                if (chunkText.isNotEmpty()) {
                    emit(chunkText)
                }
            }
        }
    }

    private fun buildDeidentifiedNavigatorContext(
        logs: List<SymptomLog>,
        medications: List<MedicationItem>,
        reminders: List<RecoveryCheckInReminder>,
        extraProtectedNames: List<String>
    ): String {
        val recent = logs.sortedByDescending { it.timestamp }.take(10)
        val avg = if (logs.isNotEmpty()) String.format(Locale.US, "%.1f", logs.map { it.severity }.average()) else "N/A"
        return buildString {
            appendLine("Total Logs: ${logs.size} | Average Severity: $avg/10")
            if (recent.isNotEmpty()) {
                appendLine("Recent Symptom Entries:")
                recent.forEach { log ->
                    val med = log.medicationTaken?.takeIf { it.isNotBlank() }?.let { " | Med: $it" }.orEmpty()
                    val snippet = log.clinicalSummary.ifBlank { log.transcript.take(100) }
                    val (maskedSnippet, _) = ClinicalGuardrails.scrubPii(snippet, extraProtectedNames)
                    appendLine("- [${log.id}] ${log.formattedDate} | ${log.category} | Severity ${log.severity}/10$med | \"$maskedSnippet\"")
                }
            }
            if (medications.isNotEmpty()) {
                appendLine("Active Medications:")
                medications.forEach { med ->
                    appendLine("- ${med.name} (${med.dosage}, ${med.schedule}) — ${med.status}: ${med.reportedEffect}")
                }
            }
            if (reminders.isNotEmpty()) {
                appendLine("Upcoming Recovery Check-ins:")
                reminders.take(5).forEach { rem ->
                    appendLine("- ${rem.formattedDate}: ${rem.title} (${rem.reason})")
                }
            }
        }
    }

    private fun parseStringArray(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val item = array.optString(i, "").trim()
            if (item.isNotBlank()) list.add(item)
        }
        return list
    }
}
