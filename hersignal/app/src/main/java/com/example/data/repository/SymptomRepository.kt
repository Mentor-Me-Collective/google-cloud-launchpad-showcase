package com.example.data.repository

import com.example.data.local.HerSignalDatabase
import com.example.data.local.SymptomEntity
import com.example.data.local.TrustedContactEntity
import com.example.data.model.MedicationItem
import com.example.data.model.SymptomLog
import com.example.data.model.TrustedContact
import com.example.firebase.FirestoreSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale

class SymptomRepository(
    private val database: HerSignalDatabase,
    private val syncManager: FirestoreSyncManager,
    private val externalScope: CoroutineScope
) {
    private val symptomDao = database.symptomDao()
    private val contactDao = database.trustedContactDao()

    // Bias control setting: "Default set to ON/Redacted" per requirements
    private val _anonymizeDemographics = MutableStateFlow(true)
    val anonymizeDemographics: StateFlow<Boolean> = _anonymizeDemographics.asStateFlow()

    // Structured active medications & reported patient efficacy (empty until added or Demo Mode enabled)
    private val _medications = MutableStateFlow<List<MedicationItem>>(emptyList())
    val medications: StateFlow<List<MedicationItem>> = _medications.asStateFlow()

    val allLogs: Flow<List<SymptomLog>> = symptomDao.getAllLogs().map { list ->
        list.map { it.toDomain() }
    }

    val recentLogs: Flow<List<SymptomLog>> = symptomDao.getRecentLogs(2).map { list ->
        list.map { it.toDomain() }
    }

    val trustedContacts: Flow<List<TrustedContact>> = contactDao.getAllContacts().map { list ->
        list.map { it.toDomain() }
    }

    private val suppressedRemoteLogIds: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    val isElenaDemoDataActive: Flow<Boolean> = combine(allLogs, _medications) { logs, meds ->
        logs.any { it.id in HerSignalDatabase.DEMO_LOG_IDS } ||
            meds.any { it.id in DEMO_MED_IDS }
    }

    val isDemoDataActive: Flow<Boolean> = combine(allLogs, _medications) { logs, meds ->
        logs.any { HerSignalDatabase.isDemoFixture(it.id, it.transcript) } ||
            meds.any { it.id in DEMO_MED_IDS }
    }

    fun startSyncObservation() {
        syncManager.startRemoteSync(externalScope) { remoteLogs ->
            val remoteIdSet = remoteLogs.map { it.id }.toSet()
            val filteredLogs = synchronized(suppressedRemoteLogIds) {
                suppressedRemoteLogIds.retainAll(remoteIdSet)
                remoteLogs.filterNot { it.id in suppressedRemoteLogIds }
            }
            if (filteredLogs.isNotEmpty()) {
                val entities = filteredLogs.map { SymptomEntity.fromDomain(it) }
                symptomDao.insertAllLogs(entities)
            }
        }
    }

    fun stopSyncObservation() {
        syncManager.stopRemoteSync()
    }

    fun setAnonymizeDemographics(anonymize: Boolean) {
        _anonymizeDemographics.value = anonymize
        externalScope.launch {
            syncManager.syncPrivacySettings(anonymize)
        }
    }

    suspend fun getLogById(id: String): SymptomLog? = withContext(Dispatchers.IO) {
        symptomDao.getLogById(id)?.toDomain()
    }

    suspend fun saveSymptomLog(
        category: String,
        tags: List<String>,
        severity: Int,
        transcript: String,
        clinicalSummary: String? = null,
        medicationTaken: String? = null,
        customIdPrefix: String? = null
    ): String = withContext(Dispatchers.IO) {
        val prefix = customIdPrefix ?: "LOG_"
        val existingIds = symptomDao.getAllLogs().first().map { it.id }.toSet()
        var nextNumber = existingIds.count { it.startsWith(prefix) } + 1
        var logId = String.format(Locale.US, "%s%03d", prefix, nextNumber)
        while (logId in existingIds) {
            nextNumber++
            logId = String.format(Locale.US, "%s%03d", prefix, nextNumber)
        }
        val now = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
        val formattedDate = dateFormat.format(Date(now))

        val finalSummary = clinicalSummary ?: synthesizeClinicalSummary(category, severity, transcript)

        val log = SymptomLog(
            id = logId,
            timestamp = now,
            formattedDate = formattedDate,
            category = category,
            tags = tags,
            severity = severity,
            transcript = transcript,
            clinicalSummary = finalSummary,
            medicationTaken = medicationTaken
        )

        // 1. Ensure ID is unsuppressed and save locally to Room
        synchronized(suppressedRemoteLogIds) {
            suppressedRemoteLogIds.remove(logId)
        }
        symptomDao.insertLog(SymptomEntity.fromDomain(log))

        // 2. Seamlessly sync to Firestore backend
        syncManager.syncSymptomLog(log)

        logId
    }

    suspend fun deleteLog(id: String) = withContext(Dispatchers.IO) {
        synchronized(suppressedRemoteLogIds) {
            suppressedRemoteLogIds.add(id)
        }
        symptomDao.deleteLogById(id)
        syncManager.deleteRemoteSymptom(id)
    }

    suspend fun addTrustedContact(contact: TrustedContact) = withContext(Dispatchers.IO) {
        contactDao.insertContact(TrustedContactEntity.fromDomain(contact))
        syncManager.syncContact(contact)
    }

    suspend fun deleteTrustedContact(id: String) = withContext(Dispatchers.IO) {
        contactDao.deleteContact(id)
    }

    fun addMedication(med: MedicationItem) {
        _medications.value = _medications.value + med
    }

    suspend fun loadDemoData() = withContext(Dispatchers.IO) {
        synchronized(suppressedRemoteLogIds) {
            suppressedRemoteLogIds.removeAll(HerSignalDatabase.DEMO_LOG_IDS)
        }
        HerSignalDatabase.populateDemoData(symptomDao, contactDao)
        val existingIds = _medications.value.map { it.id }.toSet()
        val missingDemoMeds = DEMO_MEDICATIONS.filter { it.id !in existingIds }
        if (missingDemoMeds.isNotEmpty()) {
            _medications.value = _medications.value + missingDemoMeds
        }
    }

    suspend fun clearDemoData(): Set<String> = withContext(Dispatchers.IO) {
        val currentLogs = symptomDao.getAllLogs().first()
        val matchedDemoIds = currentLogs
            .filter { HerSignalDatabase.isDemoFixture(it.id, it.transcript) }
            .map { it.id }
        val allIdsToDelete = HerSignalDatabase.DEMO_LOG_IDS + matchedDemoIds

        synchronized(suppressedRemoteLogIds) {
            suppressedRemoteLogIds.addAll(allIdsToDelete)
        }

        symptomDao.deleteLogsByIds(allIdsToDelete.toList())
        HerSignalDatabase.DEMO_CONTACT_IDS.forEach { contactDao.deleteContact(it) }
        syncManager.deleteRemoteSymptomsBatch(allIdsToDelete)
        _medications.value = _medications.value.filterNot { it.id in DEMO_MED_IDS }
        allIdsToDelete
    }

    private fun synthesizeClinicalSummary(category: String, severity: Int, text: String): String {
        val trimmed = text.trim()
        val firstSentence = trimmed.split(".").firstOrNull { it.isNotBlank() } ?: trimmed
        return "Patient reported $category flare (Severity $severity/10): \"$firstSentence\"."
    }

    companion object {
        val DEMO_MED_IDS = setOf("MED_01", "MED_02", "MED_03")

        private val DEMO_MEDICATIONS = listOf(
            MedicationItem(
                id = "MED_01",
                name = "Methotrexate",
                dosage = "15 mg weekly (oral)",
                schedule = "Every Sunday with meal",
                reportedEffect = "Reported morning nausea subsided by Day 2; peripheral joint stiffness reduced, mild fatigue post-dose.",
                status = "Efficacious",
                correlationLogId = "LOG_ELENA_001"
            ),
            MedicationItem(
                id = "MED_02",
                name = "Hydroxychloroquine",
                dosage = "200 mg daily",
                schedule = "Evenings with dinner",
                reportedEffect = "Noted reduced joint inflammation and decreased flare frequency; dry eye symptoms monitored quarterly.",
                status = "Efficacious",
                correlationLogId = "LOG_ELENA_004"
            ),
            MedicationItem(
                id = "MED_03",
                name = "Ibuprofen",
                dosage = "400 mg PRN (as needed)",
                schedule = "During acute morning or nocturnal flares",
                reportedEffect = "Effective for acute flare-ups within 45 min; reduces bedtime sleep interruption.",
                status = "Moderate Relief",
                correlationLogId = "LOG_ELENA_004"
            )
        )
    }
}
