package com.kurumi.hentai.core.preferences

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class LockType {
    NONE,
    PIN,
    PATTERN,
}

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

object AppLockHasher {

    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    private val random = SecureRandom()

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

    fun create(type: LockType, secret: String): AppLockCredential {
        val salt = newSalt()
        return AppLockCredential(type = type, salt = salt, hash = hash(secret, salt))
    }

    fun verify(secret: String, credential: AppLockCredential): Boolean {
        if (!credential.isEnabled || secret.isEmpty()) return false
        return runCatching {
            val expected = Base64.getDecoder().decode(credential.hash)
            val actual = Base64.getDecoder().decode(hash(secret, credential.salt))
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }
}
