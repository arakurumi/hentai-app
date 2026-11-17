package com.kurumi.hentai.core.preferences

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** How the app lock is entered. [NONE] means no lock is configured. */
enum class LockType {
    NONE,
    PIN,
    PATTERN,
}

/**
 * A stored app-lock secret. The secret itself is never saved: only a salted PBKDF2 hash.
 * Records written by an older version without a type are treated as disabled.
 */
data class AppLockCredential(
    val type: LockType = LockType.NONE,
    val salt: String = "",
    val hash: String = "",
) {
    val isEnabled: Boolean get() = type != LockType.NONE && hash.isNotEmpty() && salt.isNotEmpty()

    companion object {
        val None = AppLockCredential()
    }
}

/** PBKDF2 hashing shared by the setup screen and the unlock gate. */
object AppLockHasher {

    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    private val random = SecureRandom()

    /** Fresh random salt, base64 encoded for DataStore. */
    fun newSalt(): String = ByteArray(SALT_BYTES).also(random::nextBytes).let { salt ->
        Base64.getEncoder().encodeToString(salt)
    }

    fun hash(secret: String, salt: String): String {
        val spec = PBEKeySpec(
            secret.toCharArray(),
            Base64.getDecoder().decode(salt),
            ITERATIONS,
            KEY_BITS,
        )
        return try {
            val derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
            Base64.getEncoder().encodeToString(derived)
        } finally {
            spec.clearPassword()
        }
    }

    /** Builds a credential for a new PIN or pattern. */
    fun create(type: LockType, secret: String): AppLockCredential {
        val salt = newSalt()
        return AppLockCredential(type = type, salt = salt, hash = hash(secret, salt))
    }

    /** Constant-time comparison, so a wrong attempt cannot be timed. */
    fun verify(secret: String, credential: AppLockCredential): Boolean {
        if (!credential.isEnabled || secret.isEmpty()) return false
        return runCatching {
            val expected = Base64.getDecoder().decode(credential.hash)
            val actual = Base64.getDecoder().decode(hash(secret, credential.salt))
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }
}
