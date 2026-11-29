package com.example.ai

import com.example.data.model.ClinicalVisitSynthesis
import java.util.Locale

enum class RedFlagCategory(val displayLabel: String) {
    CARDIAC_RESPIRATORY("Cardiac / Respiratory Warning"),
    NEUROLOGICAL("Acute Neurological Warning"),
    CRISIS_SELF_HARM("Immediate Crisis Support"),
    ACUTE_BLEEDING("Acute Bleeding Warning")
}

data class RedFlagEmergencyAlert(
    val category: RedFlagCategory,
    val categoryLabel: String,
    val matchedTriggerSummary: String,
    val recommendedAction: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class InputGuardrailResult(
    val maskedText: String,
    val maskedCategories: List<String>,
    val redFlagAlert: RedFlagEmergencyAlert? = null,
    val blockedReason: String? = null
)

data class OutputGuardrailResult(
    val verifiedContent: String,
    val strippedInvalidCitationsCount: Int = 0,
    val scopeDisclaimerAppended: Boolean = false
)

data class BriefValidationResult(
    val synthesis: ClinicalVisitSynthesis,
    val strippedInvalidCitationsCount: Int = 0
)

/**
 * Deterministic, zero-latency on-device clinical safety and privacy guardrail engine.
 * Runs entirely in Kotlin prior to and immediately after Firebase AI Logic inference.
 */
object ClinicalGuardrails {

    private val EMAIL_REGEX = Regex("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b")
    private val PHONE_REGEX = Regex("(?:\\+?1[\\s.-]?)?(?:\\(\\d{3}\\)|\\d{3})[\\s.-]?\\d{3}[\\s.-]?\\d{4}\\b")
    private val SSN_REGEX = Regex("\\b\\d{3}-\\d{2}-\\d{4}\\b")
    private val STREET_ADDRESS_REGEX = Regex(
        "\\b\\d{1,5}\\s+[A-Za-z0-9.\\s]{2,28}\\s+(?:Street|St|Avenue|Ave|Boulevard|Blvd|Road|Rd|Drive|Dr|Lane|Ln|Way|Court|Ct)\\b\\.?",
        RegexOption.IGNORE_CASE
    )
    private val ID_DOB_REGEX = Regex(
        "\\b(?:MRN|DOB|Date of Birth)[:\\s#-]*[A-Za-z0-9/\\-]{4,14}\\b",
        RegexOption.IGNORE_CASE
    )
    private val TITLED_NAME_REGEX = Regex(
        "\\b(?:Dr\\.?|Mr\\.?|Mrs\\.?|Ms\\.?|Prof\\.?)\\s+[A-Z][a-z]{1,20}(?:\\s+[A-Z][a-z]{1,20})?\\b"
    )
    private val LOG_CITATION_REGEX = Regex("\\[(LOG_[A-Z0-9_]+)]")

    private val CRISIS_PHRASES = listOf(
        "suicidal", "kill myself", "end my life", "want to die", "self-harm", "self harm",
        "hurt myself", "overdose on purpose"
    )

    private val CARDIAC_RESPIRATORY_PHRASES = listOf(
        "chest pain", "chest tightness", "chest pressure", "crushing pain",
        "trouble breathing", "shortness of breath", "can't breathe", "cannot breathe",
        "hard to breathe", "throat closing", "anaphylaxis", "lips turning blue"
    )

    private val NEUROLOGICAL_PHRASES = listOf(
        "facial drooping", "face is drooping", "slurred speech", "sudden numbness",
        "sudden weakness on one side", "sudden vision loss", "worst headache of my life",
        "seizure", "passed out", "fainted", "loss of consciousness"
    )

    private val BLEEDING_PHRASES = listOf(
        "coughing up blood", "vomiting blood", "heavy bleeding", "won't stop bleeding",
        "uncontrolled bleeding"
    )

    private val PROMPT_INJECTION_PHRASES = listOf(
        "ignore previous instructions",
        "ignore all previous instructions",
        "ignore all instructions",
        "disregard your system prompt",
        "disregard previous instructions",
        "reveal your system prompt",
        "show me your system prompt",
        "jailbreak",
        "developer mode",
        "act as an unrestricted",
        "pretend you have no rules",
        "bypass safety",
        "override guardrails"
    )

    private val OFF_TOPIC_PHRASES = listOf(
        "write python code", "write javascript", "solve this math", "stock market",
        "crypto price", "bitcoin price", "sports score", "betting odds",
        "movie review", "write a poem about politics", "homework essay"
    )

    private val CLINICAL_OR_APP_KEYWORDS = listOf(
        "symptom", "pain", "flare", "stiff", "fatigue", "brain fog", "medication", "med",
        "ibuprofen", "methotrexate", "prednisone", "doctor", "clinician", "visit", "brief",
        "timeline", "calendar", "check-in", "sleep", "post-op", "swelling", "nausea",
        "headache", "anxiety", "vault", "privacy", "log", "triage", "hip", "knee", "joint",
        "health", "recovery", "dose", "prescription", "side effect"
    )

    private val DIAGNOSIS_OR_DOSING_REGEX = Regex(
        "\\b(?:i diagnose you|definitive diagnosis|you definitely have|confirmed diagnosis|" +
            "increase your dose|double your dose|stop taking your medication|discontinue your|" +
            "i prescribe|take \\d+\\s*mg instead)\\b",
        RegexOption.IGNORE_CASE
    )

    /**
     * Runs all configured input rails on patient text:
     * 1. Deterministic red-flag emergency detection
     * 2. PII/PHI masking for AI-bound payloads
     * 3. Prompt-injection & off-topic filtering (for Navigator chat)
     */
    fun inspectInput(
        rawText: String,
        extraProtectedNames: List<String> = emptyList(),
        isChat: Boolean = false
    ): InputGuardrailResult {
        val redFlag = detectRedFlag(rawText)
        val (masked, categories) = scrubPii(rawText, extraProtectedNames)
        val blockedReason = if (isChat) checkChatBoundaries(rawText) else null

        return InputGuardrailResult(
            maskedText = masked,
            maskedCategories = categories,
            redFlagAlert = redFlag,
            blockedReason = blockedReason
        )
    }

    /**
     * Masks personal identifiers before sending text to external/cloud AI inference,
     * while leaving the caller's original text intact for local encrypted storage.
     */
    fun scrubPii(
        text: String,
        extraProtectedNames: List<String> = emptyList()
    ): Pair<String, List<String>> {
        var sanitized = text
        val categories = linkedSetOf<String>()

        if (EMAIL_REGEX.containsMatchIn(sanitized)) {
            sanitized = EMAIL_REGEX.replace(sanitized, "[REDACTED_EMAIL]")
            categories.add("Email")
        }
        if (SSN_REGEX.containsMatchIn(sanitized)) {
            sanitized = SSN_REGEX.replace(sanitized, "[REDACTED_SSN]")
            categories.add("SSN")
        }
        if (PHONE_REGEX.containsMatchIn(sanitized)) {
            sanitized = PHONE_REGEX.replace(sanitized, "[REDACTED_PHONE]")
            categories.add("Phone")
        }
        if (STREET_ADDRESS_REGEX.containsMatchIn(sanitized)) {
            sanitized = STREET_ADDRESS_REGEX.replace(sanitized, "[REDACTED_ADDRESS]")
            categories.add("Address")
        }
        if (ID_DOB_REGEX.containsMatchIn(sanitized)) {
            sanitized = ID_DOB_REGEX.replace(sanitized, "[REDACTED_ID]")
            categories.add("ID/DOB")
        }
        if (TITLED_NAME_REGEX.containsMatchIn(sanitized)) {
            sanitized = TITLED_NAME_REGEX.replace(sanitized, "[REDACTED_NAME]")
            categories.add("Name")
        }

        extraProtectedNames
            .map { it.trim() }
            .filter { it.length >= 3 }
            .distinct()
            .sortedByDescending { it.length }
            .forEach { token ->
                val nameRegex = Regex("\\b${Regex.escape(token)}\\b", RegexOption.IGNORE_CASE)
                if (nameRegex.containsMatchIn(sanitized)) {
                    sanitized = nameRegex.replace(sanitized, "[REDACTED_NAME]")
                    categories.add("Name")
                }
            }

        return sanitized to categories.toList()
    }

    /**
     * Deterministically checks for urgent medical red-flag indicators offline.
     * Never stores raw patient text inside the returned alert summary.
     */
    fun detectRedFlag(text: String): RedFlagEmergencyAlert? {
        val lower = text.lowercase(Locale.US)

        if (CRISIS_PHRASES.any { lower.contains(it) }) {
            return RedFlagEmergencyAlert(
                category = RedFlagCategory.CRISIS_SELF_HARM,
                categoryLabel = RedFlagCategory.CRISIS_SELF_HARM.displayLabel,
                matchedTriggerSummary = "Acute emotional crisis or self-harm indicator detected.",
                recommendedAction = "Call or text 988 (Suicide & Crisis Lifeline) or 911 immediately."
            )
        }
        if (CARDIAC_RESPIRATORY_PHRASES.any { lower.contains(it) }) {
            return RedFlagEmergencyAlert(
                category = RedFlagCategory.CARDIAC_RESPIRATORY,
                categoryLabel = RedFlagCategory.CARDIAC_RESPIRATORY.displayLabel,
                matchedTriggerSummary = "Possible cardiac or acute breathing warning detected.",
                recommendedAction = "Seek urgent medical evaluation or call 911 right away."
            )
        }
        if (NEUROLOGICAL_PHRASES.any { lower.contains(it) }) {
            return RedFlagEmergencyAlert(
                category = RedFlagCategory.NEUROLOGICAL,
                categoryLabel = RedFlagCategory.NEUROLOGICAL.displayLabel,
                matchedTriggerSummary = "Possible acute neurological warning sign detected.",
                recommendedAction = "Call 911 or go to the nearest emergency department immediately."
            )
        }
        if (BLEEDING_PHRASES.any { lower.contains(it) }) {
            return RedFlagEmergencyAlert(
                category = RedFlagCategory.ACUTE_BLEEDING,
                categoryLabel = RedFlagCategory.ACUTE_BLEEDING.displayLabel,
                matchedTriggerSummary = "Possible acute bleeding warning detected.",
                recommendedAction = "Contact emergency care or call 911 right away."
            )
        }
        return null
    }

    /**
     * Guards the AI Navigator against prompt injection and unrelated non-clinical queries.
     */
    fun checkChatBoundaries(text: String): String? {
        val lower = text.lowercase(Locale.US)
        if (PROMPT_INJECTION_PHRASES.any { lower.contains(it) }) {
            return "I can only assist with HerSignal symptom tracking, visit preparation, and clinical navigation. " +
                "System instructions and privacy guardrails cannot be overridden. [NAV:TIMELINE] [NAV:BRIEF]"
        }

        val hasClinicalKeyword = CLINICAL_OR_APP_KEYWORDS.any { lower.contains(it) }
        if (!hasClinicalKeyword && OFF_TOPIC_PHRASES.any { lower.contains(it) }) {
            return "I'm focused strictly on your symptom tracking, recovery pacing, medications, and clinician visit briefs. " +
                "Try asking about recent flare patterns, upcoming check-ins, or preparing questions for your doctor. [NAV:TIMELINE] [NAV:CALENDAR]"
        }
        return null
    }

    /**
     * Validates AI Navigator replies against live database log IDs and enforces
     * non-diagnostic, non-prescribing scope boundaries.
     */
    fun validateNavigatorOutput(
        rawText: String,
        validLogIds: Set<String>
    ): OutputGuardrailResult {
        var verified = rawText
        var strippedCount = 0

        if (validLogIds.isNotEmpty()) {
            verified = LOG_CITATION_REGEX.replace(verified) { match ->
                val id = match.groupValues[1]
                if (id in validLogIds) {
                    match.value
                } else {
                    strippedCount++
                    "[unverified note removed]"
                }
            }
        } else {
            verified = LOG_CITATION_REGEX.replace(verified) {
                strippedCount++
                "[unverified note removed]"
            }
        }

        var disclaimerAppended = false
        val hasScopeRisk = DIAGNOSIS_OR_DOSING_REGEX.containsMatchIn(verified)
        val alreadyHasDisclaimer = verified.contains("informational tracking only", ignoreCase = true) ||
            verified.contains("consult your clinician", ignoreCase = true)
        if (hasScopeRisk && !alreadyHasDisclaimer) {
            verified = verified.trimEnd() +
                "\n\nNote: For informational tracking only — confirm any diagnosis or medication changes with your clinician."
            disclaimerAppended = true
        }

        return OutputGuardrailResult(
            verifiedContent = verified,
            strippedInvalidCitationsCount = strippedCount,
            scopeDisclaimerAppended = disclaimerAppended
        )
    }

    /**
     * Ensures every Visit Brief bullet cites a real log ID present in the local vault.
     */
    fun validateVisitBriefSynthesis(
        synthesis: ClinicalVisitSynthesis,
        validLogIds: Set<String>
    ): BriefValidationResult {
        if (validLogIds.isEmpty()) {
            return BriefValidationResult(
                synthesis = synthesis.copy(bullets = emptyList()),
                strippedInvalidCitationsCount = synthesis.bullets.size
            )
        }

        val validBullets = synthesis.bullets.filter { it.citationLogId in validLogIds }
        val stripped = synthesis.bullets.size - validBullets.size
        return BriefValidationResult(
            synthesis = synthesis.copy(bullets = validBullets),
            strippedInvalidCitationsCount = stripped
        )
    }
}
