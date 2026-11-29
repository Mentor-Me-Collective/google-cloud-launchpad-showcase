package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.data.model.SymptomLog
import com.example.data.model.TrustedContact

@Entity(tableName = "symptom_logs")
data class SymptomEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val formattedDate: String,
    val category: String,
    val tagsString: String, // Comma-delimited
    val severity: Int,
    val transcript: String,
    val clinicalSummary: String,
    val medicationTaken: String?
) {
    fun toDomain(): SymptomLog {
        val tagsList = if (tagsString.isBlank()) emptyList() else tagsString.split(",").map { it.trim() }
        return SymptomLog(
            id = id,
            timestamp = timestamp,
            formattedDate = formattedDate,
            category = category,
            tags = tagsList,
            severity = severity,
            transcript = transcript,
            clinicalSummary = clinicalSummary,
            medicationTaken = medicationTaken
        )
    }

    companion object {
        fun fromDomain(log: SymptomLog): SymptomEntity {
            return SymptomEntity(
                id = log.id,
                timestamp = log.timestamp,
                formattedDate = log.formattedDate,
                category = log.category,
                tagsString = log.tags.joinToString(","),
                severity = log.severity,
                transcript = log.transcript,
                clinicalSummary = log.clinicalSummary,
                medicationTaken = log.medicationTaken
            )
        }
    }
}

@Entity(tableName = "trusted_contacts")
data class TrustedContactEntity(
    @PrimaryKey val id: String,
    val name: String,
    val relationship: String,
    val phoneNumber: String,
    val notifyOnSevereFlare: Boolean
) {
    fun toDomain(): TrustedContact = TrustedContact(
        id = id,
        name = name,
        relationship = relationship,
        phoneNumber = phoneNumber,
        notifyOnSevereFlare = notifyOnSevereFlare
    )

    companion object {
        fun fromDomain(contact: TrustedContact): TrustedContactEntity = TrustedContactEntity(
            id = contact.id,
            name = contact.name,
            relationship = contact.relationship,
            phoneNumber = contact.phoneNumber,
            notifyOnSevereFlare = contact.notifyOnSevereFlare
        )
    }
}
