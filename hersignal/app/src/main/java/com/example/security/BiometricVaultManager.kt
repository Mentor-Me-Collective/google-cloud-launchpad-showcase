package com.example.security

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "BiometricVaultManager"
private const val PREFS_NAME = "hersignal_vault_prefs"
private const val KEY_BIOMETRIC_LOCK_ENABLED = "biometric_lock_enabled"

enum class BiometricAvailability {
    AVAILABLE,
    NONE_ENROLLED,
    UNAVAILABLE
}

/**
 * Manages BiometricPrompt authentication (fingerprint, facial recognition, and device credential
 * fallback) to protect sensitive patient data on the Patient Privacy Vault screen.
 */
class BiometricVaultManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Allowed authenticators: supports strong/weak biometrics (fingerprint, face) and device PIN/pattern/password
    private val allowedAuthenticators: Int = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    private val _isBiometricLockEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_BIOMETRIC_LOCK_ENABLED, true)
    )
    val isBiometricLockEnabled: StateFlow<Boolean> = _isBiometricLockEnabled.asStateFlow()

    // Vault starts locked whenever biometric lock is enabled
    private val _isVaultUnlocked = MutableStateFlow(!_isBiometricLockEnabled.value)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _biometricError = MutableStateFlow<String?>(null)
    val biometricError: StateFlow<String?> = _biometricError.asStateFlow()

    fun getAvailability(): BiometricAvailability {
        val biometricManager = BiometricManager.from(context)
        return when (biometricManager.canAuthenticate(allowedAuthenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
            else -> BiometricAvailability.UNAVAILABLE
        }
    }

    fun hasStrongBiometricHardware(): Boolean {
        val biometricManager = BiometricManager.from(context)
        return biometricManager.canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK_ENABLED, enabled).apply()
        _isBiometricLockEnabled.value = enabled
        if (!enabled) {
            _isVaultUnlocked.value = true
        }
    }

    fun lockVault() {
        if (_isBiometricLockEnabled.value) {
            _isVaultUnlocked.value = false
            _biometricError.value = null
        }
    }

    fun unlockWithoutBiometricFallback() {
        _biometricError.value = null
        _isVaultUnlocked.value = true
    }

    fun clearError() {
        _biometricError.value = null
    }

    /**
     * Presents the native Android BiometricPrompt dialog for fingerprint, face, or device credential unlock.
     */
    fun authenticateVault(
        activity: FragmentActivity,
        title: String = "Unlock Patient Privacy Vault",
        subtitle: String = "Verify your identity with fingerprint, face recognition, or device PIN",
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        _biometricError.value = null
        val availability = getAvailability()
        if (availability != BiometricAvailability.AVAILABLE) {
            val msg = when (availability) {
                BiometricAvailability.NONE_ENROLLED ->
                    "No fingerprint, face unlock, or screen lock is enrolled on this device."
                BiometricAvailability.UNAVAILABLE ->
                    "Biometric authentication hardware is unavailable on this device."
                else -> "Biometric authentication unavailable."
            }
            _biometricError.value = msg
            onError(msg)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                Log.i(TAG, "BiometricPrompt authentication succeeded (type=${result.authenticationType})")
                _biometricError.value = null
                _isVaultUnlocked.value = true
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                Log.w(TAG, "BiometricPrompt error ($errorCode): $errString")
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                ) {
                    val msg = errString.toString()
                    _biometricError.value = msg
                    onError(msg)
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                Log.w(TAG, "Biometric credential not recognized")
                _biometricError.value = "Biometric not recognized. Please try again."
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(allowedAuthenticators)
            .setConfirmationRequired(false)
            .build()

        try {
            val biometricPrompt = BiometricPrompt(activity, executor, callback)
            biometricPrompt.authenticate(promptInfo)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch BiometricPrompt", e)
            val msg = e.localizedMessage ?: "Unable to launch biometric prompt."
            _biometricError.value = msg
            onError(msg)
        }
    }

    fun buildEnrollBiometricIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, allowedAuthenticators)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }
}
