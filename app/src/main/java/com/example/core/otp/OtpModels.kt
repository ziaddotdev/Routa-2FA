package com.example.core.otp

enum class OtpType(val schemeValue: String) {
    TOTP("totp"),
    HOTP("hotp");

    companion object {
        fun fromString(raw: String?): OtpType? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.schemeValue.equals(raw, ignoreCase = true) }
    }
}

enum class OtpAlgorithm(val jcaName: String, val label: String) {
    SHA1("HmacSHA1", "SHA1"),
    SHA256("HmacSHA256", "SHA256"),
    SHA512("HmacSHA512", "SHA512");

    companion object {
        fun fromString(raw: String?): OtpAlgorithm {
            val normalized = raw?.replace("-", "")?.uppercase()?.trim()
            return entries.firstOrNull { it.name == normalized } ?: SHA1
        }
    }
}

data class OtpAccount(
    val id: String,
    val issuer: String,
    val accountName: String,
    val secret: String,
    val groupName: String = "",
    val type: OtpType = OtpType.TOTP,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = 6,
    val period: Int = 30,
    val counter: Long = 0L,
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val lastUsedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
    val accentIndex: Int = 0
)

data class ParsedOtpUri(
    val issuer: String,
    val accountName: String,
    val secret: String,
    val type: OtpType,
    val algorithm: OtpAlgorithm,
    val digits: Int,
    val period: Int,
    val counter: Long
)

enum class SecretValidationError {
    EMPTY,
    INVALID_CHARACTERS,
    TOO_SHORT,
    INVALID_ENCODING
}

sealed interface SecretValidationResult {
    data class Valid(val normalized: String, val decodedBytes: ByteArray) : SecretValidationResult {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Valid) return false
            return normalized == other.normalized && decodedBytes.contentEquals(other.decodedBytes)
        }
        override fun hashCode(): Int = 31 * normalized.hashCode() + decodedBytes.contentHashCode()
    }
    data class Invalid(val error: SecretValidationError) : SecretValidationResult
}
