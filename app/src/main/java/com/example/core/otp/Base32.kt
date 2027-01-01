package com.example.core.otp

/**
 * RFC 4648 Base32 decoder and strict validator for OTP secret keys.
 * Strips whitespace, hyphens, and optional padding before decoding.
 */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private val LOOKUP = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { index, ch ->
            this[ch.code] = index
        }
    }

    fun normalize(input: String): String {
        return input
            .uppercase()
            .replace(" ", "")
            .replace("\t", "")
            .replace("\n", "")
            .replace("\r", "")
            .replace("-", "")
            .trimEnd('=')
    }

    fun validateAndDecode(input: String): SecretValidationResult {
        if (input.isBlank()) {
            return SecretValidationResult.Invalid(SecretValidationError.EMPTY)
        }
        val normalized = normalize(input)
        if (normalized.isEmpty()) {
            return SecretValidationResult.Invalid(SecretValidationError.EMPTY)
        }
        for (ch in normalized) {
            if (ch.code >= LOOKUP.size || LOOKUP[ch.code] == -1) {
                return SecretValidationResult.Invalid(SecretValidationError.INVALID_CHARACTERS)
            }
        }
        if (normalized.length < 8) {
            return SecretValidationResult.Invalid(SecretValidationError.TOO_SHORT)
        }
        val decoded = decodeNormalized(normalized)
            ?: return SecretValidationResult.Invalid(SecretValidationError.INVALID_ENCODING)
        if (decoded.isEmpty()) {
            return SecretValidationResult.Invalid(SecretValidationError.INVALID_ENCODING)
        }
        return SecretValidationResult.Valid(normalized, decoded)
    }

    fun decode(input: String): ByteArray {
        val result = validateAndDecode(input)
        return when (result) {
            is SecretValidationResult.Valid -> result.decodedBytes
            is SecretValidationResult.Invalid -> throw IllegalArgumentException("Invalid Base32 secret: ${result.error}")
        }
    }

    private fun decodeNormalized(clean: String): ByteArray? {
        val outputLength = (clean.length * 5) / 8
        if (outputLength == 0) return null
        val out = ByteArray(outputLength)
        var buffer = 0
        var bitsLeft = 0
        var count = 0
        for (ch in clean) {
            val value = if (ch.code < LOOKUP.size) LOOKUP[ch.code] else -1
            if (value == -1) return null
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out[count++] = ((buffer shr (bitsLeft - 8)) and 0xFF).toByte()
                bitsLeft -= 8
            }
        }
        return if (count == outputLength) out else out.copyOf(count)
    }
}
