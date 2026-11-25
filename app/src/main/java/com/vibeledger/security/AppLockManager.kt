package com.vibeledger.security

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class AppLockState(
    val isPasswordSet: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val isUnlocked: Boolean = true,
)

class AppLockManager(
    context: Context,
    private val clockMillis: () -> Long = { SystemClock.elapsedRealtime() },
    private val autoLockDelayMillis: Long = DEFAULT_AUTO_LOCK_DELAY_MILLIS,
) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    private val secureRandom = SecureRandom()
    private var suppressNextBackgroundLock = false
    private var backgroundedAtMillis: Long? = null

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AppLockState> = _state.asStateFlow()

    fun hasPassword(): Boolean = !prefs.getString(KEY_PASSWORD_HASH, null).isNullOrEmpty()

    fun setPassword(rawPassword: String, enableBiometric: Boolean): Boolean {
        if (rawPassword.length < MIN_PASSWORD_LENGTH) return false
        val encodedHash = hashPassword(rawPassword)
        prefs.edit()
            .putString(KEY_PASSWORD_HASH, encodedHash)
            .putBoolean(KEY_BIOMETRIC_ENABLED, enableBiometric)
            .apply()
        if (enableBiometric) {
            runCatching { BiometricAuthHelper.ensureBiometricKey() }
        } else {
            BiometricAuthHelper.deleteBiometricKey()
        }
        backgroundedAtMillis = null
        _state.value = AppLockState(
            isPasswordSet = true,
            isBiometricEnabled = enableBiometric,
            isUnlocked = true,
        )
        return true
    }

    fun verifyPassword(rawPassword: String): Boolean {
        val stored = prefs.getString(KEY_PASSWORD_HASH, null) ?: return false
        val parts = stored.split(HASH_DELIMITER)
        if (parts.size != 2) return false
        val salt = runCatching { Base64.decode(parts[0], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expectedHash = runCatching { Base64.decode(parts[1], Base64.NO_WRAP) }.getOrNull() ?: return false
        if (salt.isEmpty() || expectedHash.isEmpty()) return false
        val actualHash = deriveKey(rawPassword, salt)
        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    fun verifyAndUnlock(rawPassword: String): Boolean {
        val valid = verifyPassword(rawPassword)
        if (valid) {
            backgroundedAtMillis = null
            _state.value = _state.value.copy(isUnlocked = true)
        }
        return valid
    }

    fun unlockWithBiometrics() {
        if (_state.value.isPasswordSet && _state.value.isBiometricEnabled) {
            backgroundedAtMillis = null
            _state.value = _state.value.copy(isUnlocked = true)
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        if (!hasPassword()) return
        prefs.edit()
            .putBoolean(KEY_BIOMETRIC_ENABLED, enabled)
            .apply()
        if (enabled) {
            runCatching { BiometricAuthHelper.ensureBiometricKey() }
        } else {
            BiometricAuthHelper.deleteBiometricKey()
        }
        _state.value = _state.value.copy(isBiometricEnabled = enabled)
    }

    fun removePassword(currentPassword: String): Boolean {
        if (!verifyPassword(currentPassword)) return false
        prefs.edit()
            .remove(KEY_PASSWORD_HASH)
            .remove(KEY_BIOMETRIC_ENABLED)
            .apply()
        BiometricAuthHelper.deleteBiometricKey()
        backgroundedAtMillis = null
        suppressNextBackgroundLock = false
        _state.value = AppLockState(
            isPasswordSet = false,
            isBiometricEnabled = false,
            isUnlocked = true,
        )
        return true
    }

    fun lockNow() {
        backgroundedAtMillis = null
        suppressNextBackgroundLock = false
        if (_state.value.isPasswordSet) {
            _state.value = _state.value.copy(isUnlocked = false)
        }
    }

    fun suppressNextAutoLock() {
        suppressNextBackgroundLock = true
    }

    fun clearAutoLockSuppression() {
        suppressNextBackgroundLock = false
    }

    fun lockOnBackgroundIfNeeded() {
        if (suppressNextBackgroundLock) {
            suppressNextBackgroundLock = false
            return
        }
        lockNow()
    }

    fun onAppBackgrounded() {
        if (suppressNextBackgroundLock) {
            suppressNextBackgroundLock = false
            backgroundedAtMillis = null
            return
        }
        if (_state.value.isPasswordSet && _state.value.isUnlocked && backgroundedAtMillis == null) {
            backgroundedAtMillis = clockMillis()
        }
    }

    fun onAppForegrounded() {
        suppressNextBackgroundLock = false
        val backgroundedAt = backgroundedAtMillis ?: return
        backgroundedAtMillis = null
        if (_state.value.isPasswordSet && _state.value.isUnlocked) {
            val elapsed = clockMillis() - backgroundedAt
            if (elapsed >= autoLockDelayMillis) {
                lockNow()
            }
        }
    }

    private fun loadInitialState(): AppLockState {
        val passwordSet = hasPassword()
        val biometricEnabled = passwordSet && prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        return AppLockState(
            isPasswordSet = passwordSet,
            isBiometricEnabled = biometricEnabled,
            isUnlocked = !passwordSet,
        )
    }

    private fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val hash = deriveKey(password, salt)
        val saltEncoded = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashEncoded = Base64.encodeToString(hash, Base64.NO_WRAP)
        return "$saltEncoded$HASH_DELIMITER$hashEncoded"
    }

    private fun deriveKey(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 4
        const val DEFAULT_AUTO_LOCK_DELAY_MILLIS = 60_000L
        const val PREFS_NAME = "vibe_ledger_security_prefs"
        const val KEY_PASSWORD_HASH = "password_hash"
        const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val HASH_DELIMITER = ":"
        private const val SALT_BYTES = 16
        private const val PBKDF2_ITERATIONS = 65_536
        private const val KEY_LENGTH_BITS = 256
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"

        @Volatile
        private var instance: AppLockManager? = null

        fun getInstance(context: Context): AppLockManager =
            instance ?: synchronized(this) {
                instance ?: AppLockManager(context.applicationContext).also { instance = it }
            }
    }
}
