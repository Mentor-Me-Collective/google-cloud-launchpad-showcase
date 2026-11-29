package com.example.data.model

data class SymptomLog(
    val id: String,
    val timestamp: Long,
    val formattedDate: String,
    val category: String, // Pain, Fatigue, Cognitive, Post-Op, Joint Stiffness
    val tags: List<String>,
    val severity: Int, // 1 to 10
    val transcript: String,
    val clinicalSummary: String,
    val medicationTaken: String? = null
)

data class MedicationItem(
    val id: String,
    val name: String,
    val dosage: String,
    val schedule: String,
    val reportedEffect: String,
    val status: String, // Efficacious, Moderate Relief, Side Effect Monitored
    val correlationLogId: String? = null
)

data class TrustedContact(
    val id: String,
    val name: String,
    val relationship: String,
    val phoneNumber: String,
    val notifyOnSevereFlare: Boolean
)

data class BriefBulletPoint(
    val id: String,
    val text: String,
    val citationLogId: String,
    val citationLabel: String // e.g. "[LOG_ELENA_001]"
)

/**
 * Isolated patient demographics record stored encrypted on-device only.
 * Never persisted inside symptom logs, Firestore symptom collections, or AI prompts.
 */
data class PatientDemographics(
    val fullName: String = "",
    val age: String = "",
    val biologicalSex: String = "",
    val pronouns: String = "",
    val medicalRecordToken: String = "#HS-PT-772"
) {
    val hasEnteredProfile: Boolean
        get() = fullName.isNotBlank() ||
            age.isNotBlank() ||
            biologicalSex.isNotBlank() ||
            pronouns.isNotBlank()

    fun formattedIdentityLine(): String {
        val parts = buildList {
            if (fullName.isNotBlank()) add("Patient: ${fullName.trim()}")
            if (age.isNotBlank()) add("Age: ${age.trim()}")
            if (biologicalSex.isNotBlank()) add("Sex: ${biologicalSex.trim()}")
            if (pronouns.isNotBlank()) add("Pronouns: ${pronouns.trim()}")
            add("Token: $medicalRecordToken")
        }
        return parts.joinToString(" • ")
    }
}

/**
 * Multi-entry clinical visit synthesis produced by Gemini Flash or computed locally
 * from the longitudinal symptom record.
 */
data class ClinicalVisitSynthesis(
    val executiveOverview: String,
    val severityTrendSummary: String,
    val recurringPatterns: List<String>,
    val reportedIssues: List<String>,
    val bullets: List<BriefBulletPoint>,
    val entryCountSynthesized: Int = 0
)
