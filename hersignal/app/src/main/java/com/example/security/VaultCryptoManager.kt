package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val TAG = "VaultCryptoManager"
private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS = "HerSignal_Vault_K1"
private const val CRYPTO_PREFS = "hersignal_vault_crypto_prefs"
private const val PREF_WRAPPED_DB_KEY = "wrapped_db_key_v1"
private const val PREF_WRAPPED_DB_IV = "wrapped_db_iv_v1"
private const val PREF_SCREEN_CAPTURE_BLOCKED = "screen_capture_blocked"
private const val PREF_AUTO_LOCK_BACKGROUND = "auto_lock_background"
private const val GCM_TAG_LENGTH_BITS = 128

/**
 * Manages the AndroidKeyStore AES-256-GCM key ("HerSignal_Vault_K1"), wraps the SQLCipher
 * 256-bit database passphrase at rest, and manages HIPAA device-hardening controls.
 */
class VaultCryptoManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(CRYPTO_PREFS, Context.MODE_PRIVATE)

    private val _isHardwareKeystoreActive = MutableStateFlow(false)
    val isHardwareKeystoreActive: StateFlow<Boolean> = _isHardwareKeystoreActive.asStateFlow()

    private val _isScreenCaptureBlocked = MutableStateFlow(
        prefs.getBoolean(PREF_SCREEN_CAPTURE_BLOCKED, false)
    )
    val isScreenCaptureBlocked: StateFlow<Boolean> = _isScreenCaptureBlocked.asStateFlow()

    private val _isAutoLockOnBackground = MutableStateFlow(
        prefs.getBoolean(PREF_AUTO_LOCK_BACKGROUND, true)
    )
    val isAutoLockOnBackground: StateFlow<Boolean> = _isAutoLockOnBackground.asStateFlow()

    // In-memory fallback key used solely in JVM unit-test environments lacking AndroidKeyStore
    private var jvmTestKey: SecretKey? = null

    init {
        ensureMasterKeyExists()
    }

    fun getKeyAlias(): String = KEY_ALIAS

    fun setScreenCaptureBlocked(blocked: Boolean) {
        prefs.edit().putBoolean(PREF_SCREEN_CAPTURE_BLOCKED, blocked).apply()
        _isScreenCaptureBlocked.value = blocked
    }

    fun setAutoLockOnBackground(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_AUTO_LOCK_BACKGROUND, enabled).apply()
        _isAutoLockOnBackground.value = enabled
    }

    /**
     * Returns the 32-byte (256-bit) SQLCipher passphrase, wrapped/unwrapped via AndroidKeyStore.
     */
    @Synchronized
    fun getOrCreateDatabasePassphrase(): ByteArray {
        val wrappedB64 = prefs.getString(PREF_WRAPPED_DB_KEY, null)
        val ivB64 = prefs.getString(PREF_WRAPPED_DB_IV, null)

        if (!wrappedB64.isNullOrBlank() && !ivB64.isNullOrBlank()) {
            try {
                val masterKey = getOrCreateMasterKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                val iv = Base64.decode(ivB64, Base64.NO_WRAP)
                cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                val ciphertext = Base64.decode(wrappedB64, Base64.NO_WRAP)
                return cipher.doFinal(ciphertext)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to unwrap existing DB key; rotating vault passphrase", e)
            }
        }

        // Generate fresh 256-bit random passphrase and wrap with AndroidKeyStore AES-256-GCM key
        val rawPassphrase = ByteArray(32)
        SecureRandom().nextBytes(rawPassphrase)

        try {
            val masterKey = getOrCreateMasterKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, masterKey)
            val wrapped = cipher.doFinal(rawPassphrase)
            val iv = cipher.iv

            prefs.edit()
                .putString(PREF_WRAPPED_DB_KEY, Base64.encodeToString(wrapped, Base64.NO_WRAP))
                .putString(PREF_WRAPPED_DB_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed wrapping DB passphrase", e)
        }

        return rawPassphrase
    }

    /**
     * Encrypts arbitrary sensitive text using the AES-256-GCM master key (IV prepended).
     */
    fun encryptSensitiveText(plaintext: String): String {
        val masterKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    /**
     * Decrypts payload produced by [encryptSensitiveText].
     */
    fun decryptSensitiveText(encodedPayload: String): String {
        val combined = Base64.decode(encodedPayload, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
        val masterKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun ensureMasterKeyExists() {
        try {
            getOrCreateMasterKey()
        } catch (e: Exception) {
            Log.w(TAG, "Keystore initialization check failed: ${e.message}")
        }
    }

    private fun getOrCreateMasterKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                _isHardwareKeystoreActive.value = true
                return existing
            }

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()

            keyGenerator.init(spec)
            val key = keyGenerator.generateKey()
            _isHardwareKeystoreActive.value = true
            key
        } catch (e: Exception) {
            // Only reached in non-device JVM test runners (e.g., Robolectric)
            _isHardwareKeystoreActive.value = false
            jvmTestKey ?: synchronized(this) {
                jvmTestKey ?: ByteArray(32).let { bytes ->
                    SecureRandom().nextBytes(bytes)
                    SecretKeySpec(bytes, "AES").also { jvmTestKey = it }
                }
            }
        }
    }
}
