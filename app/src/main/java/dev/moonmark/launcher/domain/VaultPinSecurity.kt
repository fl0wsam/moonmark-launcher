package dev.moonmark.launcher.domain

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Pure-Kotlin salted PBKDF2-HMAC-SHA256 vault PIN hashing and brute-force backoff helpers.
 * Never stores or compares plaintext PINs once migrated.
 */
object VaultPinSecurity {
    private const val PREFIX = "pbkdf2v1"
    private const val DEFAULT_ITERATIONS = 12_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    private val secureRandom = SecureRandom()

    fun isValidPinFormat(pin: String): Boolean = pin.length == 4 && pin.all { it in '0'..'9' }

    fun isLegacyPlaintext(stored: String): Boolean = isValidPinFormat(stored)

    fun isHashed(stored: String): Boolean = stored.startsWith("$PREFIX:")

    fun hasConfiguredPin(stored: String): Boolean = isHashed(stored) || isLegacyPlaintext(stored)

    fun hashPin(
        pin: String,
        saltHex: String = generateSaltHex(),
        iterations: Int = DEFAULT_ITERATIONS
    ): String {
        require(isValidPinFormat(pin)) { "Vault PIN must be exactly 4 digits" }
        val salt = hexToBytes(saltHex)
        val derived = derive(pin, salt, iterations)
        return "$PREFIX:$iterations:$saltHex:${bytesToHex(derived)}"
    }

    fun verifyPin(candidate: String, stored: String): Boolean {
        if (!isValidPinFormat(candidate) || stored.isBlank()) return false
        if (isLegacyPlaintext(stored)) {
            return MessageDigest.isEqual(
                candidate.toByteArray(Charsets.UTF_8),
                stored.toByteArray(Charsets.UTF_8)
            )
        }
        val parts = stored.split(':')
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull()?.takeIf { it in 1_000..200_000 } ?: return false
        val salt = runCatching { hexToBytes(parts[2]) }.getOrNull() ?: return false
        val expectedHash = runCatching { hexToBytes(parts[3]) }.getOrNull() ?: return false
        val actualHash = runCatching { derive(candidate, salt, iterations) }.getOrNull() ?: return false
        return MessageDigest.isEqual(expectedHash, actualHash)
    }

    fun lockoutDurationSeconds(failedAttempts: Int): Int = when {
        failedAttempts < 5 -> 0
        failedAttempts == 5 -> 30
        failedAttempts == 6 -> 60
        failedAttempts == 7 -> 120
        else -> 300
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun generateSaltHex(): String {
        val bytes = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(bytes)
        return bytesToHex(bytes)
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        val alphabet = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = alphabet[v ushr 4]
            chars[i * 2 + 1] = alphabet[v and 0x0F]
        }
        return String(chars)
    }

    private fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex length" }
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = hex[i * 2].digitToInt(16)
            val lo = hex[i * 2 + 1].digitToInt(16)
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
