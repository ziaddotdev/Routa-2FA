package com.example.core.otp

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/**
 * Pure RFC 4226 (HOTP) and RFC 6238 (TOTP) generation engine.
 * Completely decoupled from Android UI layer. Never logs secrets or codes.
 */
object OtpEngine {

    /**
     * Generates an HOTP code per RFC 4226.
     */
    fun generateHotp(
        secretBase32: String,
        counter: Long,
        digits: Int = 6,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1
    ): String {
        val keyBytes = Base32.decode(secretBase32)
        try {
            return generateHotpFromBytes(keyBytes, counter, digits, algorithm)
        } finally {
            keyBytes.fill(0)
        }
    }

    fun generateHotpFromBytes(
        keyBytes: ByteArray,
        counter: Long,
        digits: Int = 6,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1
    ): String {
        require(digits == 6 || digits == 8) { "Supported OTP digit lengths are 6 and 8" }
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance(algorithm.jcaName)
        mac.init(SecretKeySpec(keyBytes, algorithm.jcaName))
        val hash = mac.doFinal(counterBytes)

        val offset = hash[hash.lastIndex].toInt() and 0x0F
        val binary =
            ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)

        val modulus = 10.0.pow(digits).toInt()
        val otp = binary % modulus
        return otp.toString().padStart(digits, '0')
    }

    /**
     * Generates a TOTP code per RFC 6238.
     */
    fun generateTotp(
        secretBase32: String,
        epochMillis: Long = System.currentTimeMillis(),
        periodSeconds: Int = 30,
        digits: Int = 6,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1
    ): String {
        val safePeriod = if (periodSeconds > 0) periodSeconds else 30
        val timeStep = Math.floorDiv(epochMillis / 1000L, safePeriod.toLong())
        return generateHotp(secretBase32, timeStep, digits, algorithm)
    }

    /**
     * Safely computes current code for an account, returning null if secret is corrupted.
     */
    fun generateCodeSafely(
        account: OtpAccount,
        epochMillis: Long = System.currentTimeMillis()
    ): String? {
        return try {
            when (account.type) {
                OtpType.TOTP -> generateTotp(
                    secretBase32 = account.secret,
                    epochMillis = epochMillis,
                    periodSeconds = account.period,
                    digits = account.digits,
                    algorithm = account.algorithm
                )
                OtpType.HOTP -> generateHotp(
                    secretBase32 = account.secret,
                    counter = account.counter,
                    digits = account.digits,
                    algorithm = account.algorithm
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns remaining whole seconds in the current TOTP window (1..periodSeconds).
     */
    fun remainingSeconds(epochMillis: Long, periodSeconds: Int): Int {
        val safePeriod = if (periodSeconds > 0) periodSeconds else 30
        val periodMs = safePeriod * 1000L
        val elapsedMs = Math.floorMod(epochMillis, periodMs)
        val remainingMs = periodMs - elapsedMs
        return ((remainingMs + 999L) / 1000L).toInt().coerceIn(1, safePeriod)
    }

    /**
     * Returns smooth remaining progress fraction in [0f, 1f] for countdown rings.
     */
    fun remainingProgress(epochMillis: Long, periodSeconds: Int): Float {
        val safePeriod = if (periodSeconds > 0) periodSeconds else 30
        val periodMs = safePeriod * 1000L
        val elapsedMs = Math.floorMod(epochMillis, periodMs)
        return ((periodMs - elapsedMs).toFloat() / periodMs.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Formats 6-digit codes as "123 456" and 8-digit codes as "1234 5678".
     */
    fun formatCode(code: String): String {
        return when (code.length) {
            6 -> "${code.substring(0, 3)} ${code.substring(3)}"
            8 -> "${code.substring(0, 4)} ${code.substring(4)}"
            else -> code
        }
    }
}
