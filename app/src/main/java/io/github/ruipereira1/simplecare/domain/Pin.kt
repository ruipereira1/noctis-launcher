package io.github.ruipereira1.simplecare.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PinRules {
    const val LENGTH = 6

    fun isAcceptable(pin: String): Boolean {
        if (pin.length != LENGTH || pin.any { it !in '0'..'9' }) return false
        if (pin.toSet().size < 3) return false
        val steps = pin.zipWithNext { a, b -> b - a }.toSet()
        return steps != setOf(1) && steps != setOf(-1)
    }
}

/** Guarda apenas um resumo PBKDF2 com sal. O segredo original nunca é escrito em disco. */
object SecretHasher {
    private const val ITERATIONS = 150_000
    private const val KEY_BITS = 256

    fun hash(secret: String, random: SecureRandom = SecureRandom()): String {
        val salt = ByteArray(16).also(random::nextBytes)
        val encoder = Base64.getEncoder()
        val digest = derive(secret, salt, ITERATIONS)
        return "$ITERATIONS:${encoder.encodeToString(salt)}:${encoder.encodeToString(digest)}"
    }

    fun verify(secret: String, stored: String): Boolean {
        val parts = stored.split(":")
        if (secret.isEmpty() || parts.size != 3) return false
        return try {
            val salt = Base64.getDecoder().decode(parts[1])
            val expected = Base64.getDecoder().decode(parts[2])
            MessageDigest.isEqual(expected, derive(secret, salt, parts[0].toInt()))
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun derive(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/** Espera crescente após PIN errados. É sempre temporária: nunca bloqueia a família de vez. */
data class PinLockout(val failures: Int = 0, val lockedUntil: Long = 0) {

    fun remainingMillis(now: Long): Long =
        // O limite evita uma espera enorme se o relógio do telemóvel recuar.
        (lockedUntil - now).coerceIn(0, delayFor(failures))

    fun failed(now: Long): PinLockout {
        val count = failures + 1
        return PinLockout(count, now + delayFor(count))
    }

    private fun delayFor(count: Int): Long = when {
        count < 5 -> 0L
        count < 8 -> 30_000L
        count < 10 -> 120_000L
        else -> 600_000L
    }
}

/** Código offline para recuperar o controlo. Alfabeto sem caracteres que se confundem. */
object RecoveryCode {
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    private const val LENGTH = 12

    fun generate(random: SecureRandom = SecureRandom()): String =
        (1..LENGTH).map { ALPHABET[random.nextInt(ALPHABET.length)] }
            .chunked(4)
            .joinToString("-") { it.joinToString("") }

    fun normalize(input: String): String = input.uppercase().filter { it.isLetterOrDigit() }
}
