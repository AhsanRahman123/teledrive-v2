package com.drdisagree.teledrive.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Desktop app-lock PIN/password storage: a salted, iterated SHA-256 hash
 * ("v1:<salt>:<hash>", Base64). The PIN itself is never stored. This gates
 * the app's own window; it is not encryption of the data behind it.
 */
object AppLockPin {

    const val MIN_LENGTH = 4

    private const val ITERATIONS = 60_000
    private const val SALT_BYTES = 16

    fun isAcceptable(pin: String): Boolean = pin.length >= MIN_LENGTH

    fun hash(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val digest = digest(pin, salt)
        val encoder = Base64.getEncoder()
        return "v1:${encoder.encodeToString(salt)}:${encoder.encodeToString(digest)}"
    }

    fun verify(pin: String, stored: String): Boolean {
        val parts = stored.split(":")
        if (parts.size != 3 || parts[0] != "v1") return false
        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(parts[1]) }.getOrNull() ?: return false
        val expected = runCatching { decoder.decode(parts[2]) }.getOrNull() ?: return false
        return MessageDigest.isEqual(digest(pin, salt), expected)
    }

    private fun digest(pin: String, salt: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        var value = salt + pin.toByteArray(Charsets.UTF_8)
        repeat(ITERATIONS) { value = md.digest(value) }
        return value
    }
}
