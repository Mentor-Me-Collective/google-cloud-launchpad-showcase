package com.example.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.SymptomEntity
import com.example.data.local.TrustedContactEntity
import com.example.data.model.SymptomLog
import com.example.data.model.TrustedContact
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "FirestoreSyncManager"

enum class SyncState {
    OFFLINE_LOCAL,
    SYNCING,
    SYNCED,
    ERROR
}

class FirestoreSyncManager(private val context: Context) {

    private val firestore: FirebaseFirestore by lazy {
        val dbId = context.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private val _syncState = MutableStateFlow(SyncState.OFFLINE_LOCAL)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _syncMessage = MutableStateFlow("Local Vault Active (Device-Level)")
    val syncMessage: StateFlow<String> = _syncMessage.asStateFlow()

    private var symptomsListenerRegistration: ListenerRegistration? = null

    private fun getCurrentUserId(): String? = Firebase.auth.currentUser?.uid

    /**
     * Push a newly created local symptom log to Firestore
     */
    suspend fun syncSymptomLog(log: SymptomLog) = withContext(Dispatchers.IO) {
        val uid = getCurrentUserId() ?: run {
            _syncState.value = SyncState.OFFLINE_LOCAL
            _syncMessage.value = "Saved to On-Device Vault (Sign in to sync)"
            return@withContext
        }

        _syncState.value = SyncState.SYNCING
        _syncMessage.value = "Encrypting & syncing to cloud..."

        try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("symptoms")
                .document(log.id)

            val payload = mapOf(
                "userId" to uid,
                "timestamp" to log.timestamp,
                "formattedDate" to log.formattedDate,
                "category" to log.category,
                "tags" to log.tags,
                "severity" to log.severity,
                "transcript" to log.transcript,
                "clinicalSummary" to log.clinicalSummary,
                "medicationTaken" to log.medicationTaken,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            docRef.set(payload, SetOptions.merge()).await()
            _syncState.value = SyncState.SYNCED
            _syncMessage.value = "Synced with secure Firestore vault"
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync symptom to Firestore", e)
            _syncState.value = SyncState.ERROR
            _syncMessage.value = "Local saved (Cloud sync error: ${e.localizedMessage})"
        }
    }

    /**
     * Push a trusted contact to Firestore
     */
    suspend fun syncContact(contact: TrustedContact) = withContext(Dispatchers.IO) {
        val uid = getCurrentUserId() ?: return@withContext

        try {
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("contacts")
                .document(contact.id)

            val payload = mapOf(
                "userId" to uid,
                "name" to contact.name,
                "relationship" to contact.relationship,
                "phoneNumber" to contact.phoneNumber,
                "notifyOnSevereFlare" to contact.notifyOnSevereFlare,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            docRef.set(payload, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.e(TAG, "Failed syncing contact to Firestore", e)
        }
    }

    /**
     * Delete symptom from Firestore
     */
    suspend fun deleteRemoteSymptom(logId: String) = withContext(Dispatchers.IO) {
        val uid = getCurrentUserId() ?: return@withContext
        try {
            firestore.collection("users")
                .document(uid)
                .collection("symptoms")
                .document(logId)
                .delete()
                .await()
        } catch (e: Exception) {
            Log.e(TAG, "Failed deleting remote symptom", e)
        }
    }

    /**
     * Atomically batch-delete multiple symptom logs from Firestore so snapshot listeners
     * do not emit intermediate states re-inserting sibling demo logs.
     */
    suspend fun deleteRemoteSymptomsBatch(logIds: Collection<String>) = withContext(Dispatchers.IO) {
        if (logIds.isEmpty()) return@withContext
        val uid = getCurrentUserId() ?: return@withContext
        try {
            val symptomsCollection = firestore.collection("users")
                .document(uid)
                .collection("symptoms")
            logIds.chunked(450).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { logId ->
                    batch.delete(symptomsCollection.document(logId))
                }
                batch.commit().await()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed batch-deleting remote symptoms", e)
        }
    }

    /**
     * Push user privacy settings (demographics anonymization) to Firestore
     */
    suspend fun syncPrivacySettings(anonymizeDemographics: Boolean) = withContext(Dispatchers.IO) {
        val uid = getCurrentUserId() ?: return@withContext
        try {
            val docRef = firestore.collection("users").document(uid)
            val payload = mapOf(
                "userId" to uid,
                "anonymizeDemographics" to anonymizeDemographics,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.e(TAG, "Failed syncing privacy settings", e)
        }
    }

    /**
     * Start observing remote updates when authenticated
     */
    fun startRemoteSync(
        scope: CoroutineScope,
        onRemoteSymptomsReceived: suspend (List<SymptomLog>) -> Unit
    ) {
        val uid = getCurrentUserId()
        if (uid == null) {
            _syncState.value = SyncState.OFFLINE_LOCAL
            _syncMessage.value = "Local Vault Active (Device-Level)"
            return
        }

        _syncState.value = SyncState.SYNCING
        symptomsListenerRegistration?.remove()

        symptomsListenerRegistration = firestore.collection("users")
            .document(uid)
            .collection("symptoms")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Firestore listen failed", error)
                    _syncState.value = SyncState.ERROR
                    _syncMessage.value = "Sync paused (${error.localizedMessage})"
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val remoteLogs = snapshot.documents.mapNotNull { doc ->
                        try {
                            val id = doc.id
                            val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                            val date = doc.getString("formattedDate") ?: ""
                            val cat = doc.getString("category") ?: "Pain"
                            val tagsList = (doc.get("tags") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                            val severity = (doc.getLong("severity") ?: 5L).toInt()
                            val transcript = doc.getString("transcript") ?: ""
                            val summary = doc.getString("clinicalSummary") ?: ""
                            val med = doc.getString("medicationTaken")
                            SymptomLog(
                                id = id,
                                timestamp = timestamp,
                                formattedDate = date,
                                category = cat,
                                tags = tagsList,
                                severity = severity,
                                transcript = transcript,
                                clinicalSummary = summary,
                                medicationTaken = med
                            )
                        } catch (e: Exception) {
                            null
                        }
                    }

                    scope.launch(Dispatchers.IO) {
                        onRemoteSymptomsReceived(remoteLogs)
                        _syncState.value = SyncState.SYNCED
                        _syncMessage.value = "Synced with Firestore (${remoteLogs.size} logs)"
                    }
                }
            }
    }

    fun stopRemoteSync() {
        symptomsListenerRegistration?.remove()
        symptomsListenerRegistration = null
        _syncState.value = SyncState.OFFLINE_LOCAL
        _syncMessage.value = "Local Vault Active (Device-Level)"
    }
}
