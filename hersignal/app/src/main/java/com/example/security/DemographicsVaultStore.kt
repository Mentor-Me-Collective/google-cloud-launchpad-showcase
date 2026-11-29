package com.example.security

import android.content.Context
import android.util.Log
import com.example.data.model.PatientDemographics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

private const val TAG = "DemographicsVaultStore"
private const val DEMOGRAPHICS_PREFS = "hersignal_demographics_vault_prefs"
private const val KEY_ENCRYPTED_PROFILE = "encrypted_demographics_v1"
private const val KEY_PATIENT_TOKEN = "patient_record_token"

/**
 * Device-local, optional, encrypted store for direct patient identifiers (name, age, sex, pronouns).
 * Isolated from Room/SQLCipher clinical logs, excluded from Firebase Firestore sync,
 * and never included in Gemini AI prompts.
 */
class DemographicsVaultStore(
    context: Context,
    private val cryptoManager: VaultCryptoManager
) {
    private val prefs = context.applicationContext.getSharedPreferences(
        DEMOGRAPHICS_PREFS,
        Context.MODE_PRIVATE
    )

    private val _demographics = MutableStateFlow(loadStoredDemographics())
    val demographics: StateFlow<PatientDemographics> = _demographics.asStateFlow()

    fun saveDemographics(
        fullName: String,
        age: String,
        biologicalSex: String,
        pronouns: String
    ): PatientDemographics {
        val currentToken = getOrCreateToken()
        val updated = PatientDemographics(
            fullName = fullName.trim(),
            age = age.trim(),
            biologicalSex = biologicalSex.trim(),
            pronouns = pronouns.trim(),
            medicalRecordToken = currentToken
        )

        val json = JSONObject().apply {
            put("fullName", updated.fullName)
            put("age", updated.age)
            put("biologicalSex", updated.biologicalSex)
            put("pronouns", updated.pronouns)
            put("medicalRecordToken", updated.medicalRecordToken)
        }.toString()

        val encryptedPayload = cryptoManager.encryptSensitiveText(json)
        prefs.edit()
            .putString(KEY_ENCRYPTED_PROFILE, encryptedPayload)
            .apply()

        _demographics.value = updated
        return updated
    }

    fun clearDemographics(): PatientDemographics {
        val currentToken = getOrCreateToken()
        prefs.edit().remove(KEY_ENCRYPTED_PROFILE).apply()
        val cleared = PatientDemographics(medicalRecordToken = currentToken)
        _demographics.value = cleared
        return cleared
    }

    private fun getOrCreateToken(): String {
        val existing = prefs.getString(KEY_PATIENT_TOKEN, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = "#HS-PT-${(100..999).random()}"
        prefs.edit().putString(KEY_PATIENT_TOKEN, generated).apply()
        return generated
    }

    private fun loadStoredDemographics(): PatientDemographics {
        val token = getOrCreateToken()
        val encrypted = prefs.getString(KEY_ENCRYPTED_PROFILE, null) ?: return PatientDemographics(
            medicalRecordToken = token
        )
        return try {
            val plaintext = cryptoManager.decryptSensitiveText(encrypted)
            val json = JSONObject(plaintext)
            PatientDemographics(
                fullName = json.optString("fullName", ""),
                age = json.optString("age", ""),
                biologicalSex = json.optString("biologicalSex", ""),
                pronouns = json.optString("pronouns", ""),
                medicalRecordToken = json.optString("medicalRecordToken", token)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to decrypt isolated demographics profile; defaulting to blinded token")
            PatientDemographics(medicalRecordToken = token)
        }
    }
}
