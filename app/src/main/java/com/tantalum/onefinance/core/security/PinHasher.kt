package com.tantalum.onefinance.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Salted, iterated SHA-256 for the app-lock PIN. 1.x stored the PIN in plain text. A 4–6 digit PIN
 * can't resist offline brute force anyway; this only keeps it out of plain sight in backups.
 */
object PinHasher {
    data class Hashed(val hash: String, val salt: String)

    private const val ITERATIONS = 20_000

    fun hash(pin: String, salt: ByteArray = randomSalt()): Hashed =
        Hashed(encode(digest(pin, salt)), encode(salt))

    fun verify(pin: String, hash: String, salt: String): Boolean =
        MessageDigest.isEqual(digest(pin, decode(salt)), decode(hash))

    private fun digest(pin: String, salt: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        var bytes = salt + pin.toByteArray()
        repeat(ITERATIONS) { bytes = md.digest(bytes + salt) }
        return bytes
    }

    private fun randomSalt() = ByteArray(16).also { SecureRandom().nextBytes(it) }
    private fun encode(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
    private fun decode(s: String): ByteArray = Base64.getDecoder().decode(s)
}
