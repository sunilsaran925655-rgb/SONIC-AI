package com.example.security

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val PREFS_NAME = "sonic_security_pin_store"
private const val KEY_PIN_HASH = "pin_hash_b64"
private const val KEY_PIN_SALT = "pin_salt_b64"
private const val KEY_FAILED_ATTEMPTS = "pin_failed_attempts"
private const val KEY_LOCKOUT_UNTIL = "pin_lockout_until_ms"

private const val PBKDF2_ITERATIONS = 12_000
private const val KEY_LENGTH_BITS = 256
private const val MAX_FAILED_ATTEMPTS = 5
private const val LOCKOUT_DURATION_MS = 30_000L

sealed interface PinVerifyResult {
    data object Verified : PinVerifyResult
    data class Invalid(val attemptsRemaining: Int) : PinVerifyResult
    data class LockedOut(val secondsRemaining: Long) : PinVerifyResult
}

/**
 * Stores only a salted PBKDF2-HMAC-SHA256 hash of the user's PIN locally in private app storage.
 * Raw PIN values are never logged or synced to Firestore.
 */
class PinManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    fun isPinSet(): Boolean =
        !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_PIN_SALT, null).isNullOrBlank()

    fun getLockoutSecondsRemaining(): Long {
        val until = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        val remaining = until - System.currentTimeMillis()
        return if (remaining > 0L) (remaining + 999L) / 1000L else 0L
    }

    fun setPin(pin: String): Boolean {
        if (!pin.matches(Regex("^\\d{4,6}$"))) return false
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hash = deriveHash(pin, salt)
        return prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .commit()
    }

    fun clearPin(): Boolean {
        return prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_FAILED_ATTEMPTS)
            .remove(KEY_LOCKOUT_UNTIL)
            .commit()
    }

    fun verifyPin(candidate: String): PinVerifyResult {
        val lockoutLeft = getLockoutSecondsRemaining()
        if (lockoutLeft > 0L) {
            return PinVerifyResult.LockedOut(lockoutLeft)
        }
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return PinVerifyResult.Invalid(MAX_FAILED_ATTEMPTS)
        val hashB64 = prefs.getString(KEY_PIN_HASH, null) ?: return PinVerifyResult.Invalid(MAX_FAILED_ATTEMPTS)

        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expectedHash = Base64.decode(hashB64, Base64.NO_WRAP)
        val candidateHash = deriveHash(candidate, salt)

        return if (MessageDigest.isEqual(expectedHash, candidateHash)) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .apply()
            PinVerifyResult.Verified
        } else {
            val failed = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            if (failed >= MAX_FAILED_ATTEMPTS) {
                val lockoutUntil = System.currentTimeMillis() + LOCKOUT_DURATION_MS
                prefs.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, 0)
                    .putLong(KEY_LOCKOUT_UNTIL, lockoutUntil)
                    .apply()
                PinVerifyResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
            } else {
                prefs.edit().putInt(KEY_FAILED_ATTEMPTS, failed).apply()
                PinVerifyResult.Invalid(MAX_FAILED_ATTEMPTS - failed)
            }
        }
    }

    private fun deriveHash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } catch (_: Exception) {
            // Fallback for older API levels lacking PBKDF2WithHmacSHA256 provider
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
