package com.example.core.otp

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

sealed interface OtpUriParseResult {
    data class Success(val account: ParsedOtpUri) : OtpUriParseResult
    data class Failure(val reason: Reason) : OtpUriParseResult

    enum class Reason {
        INVALID_SCHEME,
        UNSUPPORTED_TYPE,
        MISSING_SECRET,
        INVALID_SECRET,
        MALFORMED_URI
    }
}

/**
 * Pure Kotlin parser for standard Key URI Format: otpauth://totp/... and otpauth://hotp/...
 * Does not depend on android.net.Uri so it can be unit-tested on the JVM directly.
 */
object OtpAuthUriParser {

    fun parse(rawUri: String): OtpUriParseResult {
        val trimmed = rawUri.trim()
        if (!trimmed.startsWith("otpauth://", ignoreCase = true)) {
            return OtpUriParseResult.Failure(OtpUriParseResult.Reason.INVALID_SCHEME)
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return OtpUriParseResult.Failure(OtpUriParseResult.Reason.MALFORMED_URI)
        }

        if (!uri.scheme.equals("otpauth", ignoreCase = true)) {
            return OtpUriParseResult.Failure(OtpUriParseResult.Reason.INVALID_SCHEME)
        }

        val hostType = OtpType.fromString(uri.host)
            ?: return OtpUriParseResult.Failure(OtpUriParseResult.Reason.UNSUPPORTED_TYPE)

        val queryParams = parseQuery(uri.rawQuery)
        val rawSecret = queryParams["secret"]
            ?: return OtpUriParseResult.Failure(OtpUriParseResult.Reason.MISSING_SECRET)

        val secretValidation = Base32.validateAndDecode(rawSecret)
        if (secretValidation !is SecretValidationResult.Valid) {
            return OtpUriParseResult.Failure(OtpUriParseResult.Reason.INVALID_SECRET)
        }

        val decodedPath = decodeSegment(uri.rawPath?.removePrefix("/") ?: "")
        val (labelIssuer, labelAccount) = if (decodedPath.contains(":")) {
            val idx = decodedPath.indexOf(':')
            decodedPath.substring(0, idx).trim() to decodedPath.substring(idx + 1).trim()
        } else {
            "" to decodedPath.trim()
        }

        val issuerParam = queryParams["issuer"]?.trim().orEmpty()
        val finalIssuer = when {
            issuerParam.isNotEmpty() -> issuerParam
            labelIssuer.isNotEmpty() -> labelIssuer
            labelAccount.isNotEmpty() -> labelAccount
            else -> "Account"
        }

        val algorithm = OtpAlgorithm.fromString(queryParams["algorithm"])
        val digitsRaw = queryParams["digits"]?.toIntOrNull()
        val digits = if (digitsRaw == 8) 8 else 6

        val periodRaw = queryParams["period"]?.toIntOrNull()
        val period = if (periodRaw == 60) 60 else 30

        val counter = queryParams["counter"]?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L

        return OtpUriParseResult.Success(
            ParsedOtpUri(
                issuer = finalIssuer,
                accountName = labelAccount,
                secret = secretValidation.normalized,
                type = hostType,
                algorithm = algorithm,
                digits = digits,
                period = period,
                counter = counter
            )
        )
    }

    fun toOtpAuthUri(account: OtpAccount): String {
        val label = if (account.accountName.isNotBlank()) {
            "${encode(account.issuer)}:${encode(account.accountName)}"
        } else {
            encode(account.issuer)
        }
        val params = mutableListOf(
            "secret=${encode(Base32.normalize(account.secret))}",
            "issuer=${encode(account.issuer)}",
            "algorithm=${account.algorithm.label}",
            "digits=${account.digits}"
        )
        if (account.type == OtpType.TOTP) {
            params.add("period=${account.period}")
        } else {
            params.add("counter=${account.counter}")
        }
        return "otpauth://${account.type.schemeValue}/$label?${params.joinToString("&")}"
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = linkedMapOf<String, String>()
        for (pair in rawQuery.split("&")) {
            val eqIndex = pair.indexOf('=')
            if (eqIndex <= 0) continue
            val key = decodeSegment(pair.substring(0, eqIndex)).lowercase()
            val value = decodeSegment(pair.substring(eqIndex + 1))
            if (key.isNotEmpty() && !map.containsKey(key)) {
                map[key] = value
            }
        }
        return map
    }

    private fun decodeSegment(raw: String): String {
        return try {
            URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            raw
        }
    }

    private fun encode(raw: String): String {
        return java.net.URLEncoder.encode(raw, StandardCharsets.UTF_8.name()).replace("+", "%20")
    }
}
