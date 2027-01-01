package com.example.core.security

import android.os.Build
import com.example.core.otp.Base32
import com.example.core.otp.OtpAccount
import com.example.core.otp.OtpAlgorithm
import com.example.core.otp.OtpAuthUriParser
import com.example.core.otp.OtpType
import com.example.core.otp.OtpUriParseResult
import com.example.core.otp.SecretValidationResult
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class PasswordStrength { WEAK, FAIR, STRONG }

sealed interface ImportParseResult {
    data class RequiresPassword(val rawContent: String) : ImportParseResult
    data class Ready(
        val accounts: List<OtpAccount>,
        val isPlaintextSource: Boolean
    ) : ImportParseResult
    data object WrongPassword : ImportParseResult
    data object InvalidFormat : ImportParseResult
}

/**
 * Handles password-encrypted .routa backup export/restore using
 * PBKDF2-HMAC-SHA256 (210,000 iterations) + AES-256-GCM authenticated encryption
 * with envelope metadata bound as Associated Authenticated Data (AAD).
 * Also imports documented compatible formats (Aegis unencrypted JSON, otpauth:// URI list).
 */
object BackupCryptoManager {

    private const val FORMAT_ID = "routa-encrypted-backup"
    private const val FORMAT_VERSION = 1
    private const val KDF_SHA256 = "PBKDF2WithHmacSHA256"
    private const val KDF_SHA1_LEGACY = "PBKDF2WithHmacSHA1"
    private const val ITERATIONS_SHA256 = 210_000
    private const val ITERATIONS_SHA1 = 310_000
    private const val SALT_BYTES = 32
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"

    private val secureRandom = SecureRandom()

    fun estimatePasswordStrength(password: String): PasswordStrength {
        if (password.length < 8) return PasswordStrength.WEAK
        var score = 0
        if (password.length >= 12) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() }) score++
        return when {
            score >= 3 && password.length >= 10 -> PasswordStrength.STRONG
            score >= 2 -> PasswordStrength.FAIR
            else -> PasswordStrength.WEAK
        }
    }

    fun exportEncrypted(accounts: List<OtpAccount>, passwordChars: CharArray): String {
        val kdfAlgo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) KDF_SHA256 else KDF_SHA1_LEGACY
        val iterations = if (kdfAlgo == KDF_SHA256) ITERATIONS_SHA256 else ITERATIONS_SHA1

        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }

        val keyBytes = deriveKey(passwordChars, salt, iterations, kdfAlgo)
        val payloadJson = serializeAccountsPayload(accounts).toByteArray(StandardCharsets.UTF_8)

        val saltB64 = Base64Compat.encode(salt)
        val ivB64 = Base64Compat.encode(iv)
        val aad = buildAad(FORMAT_ID, FORMAT_VERSION, kdfAlgo, iterations, saltB64, ivB64)

        val ciphertext = try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(TAG_BITS, iv)
            )
            cipher.updateAAD(aad)
            cipher.doFinal(payloadJson)
        } finally {
            keyBytes.fill(0)
            payloadJson.fill(0)
        }

        val envelope = JSONObject().apply {
            put("format", FORMAT_ID)
            put("version", FORMAT_VERSION)
            put("kdf", kdfAlgo)
            put("iterations", iterations)
            put("salt", saltB64)
            put("iv", ivB64)
            put("ciphertext", Base64Compat.encode(ciphertext))
            put("exportedAt", System.currentTimeMillis())
            put("accountCount", accounts.size)
        }
        return envelope.toString(2)
    }

    fun inspectImportContent(rawContent: String): ImportParseResult {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) return ImportParseResult.InvalidFormat

        // Check if encrypted Routa backup envelope
        if (trimmed.startsWith("{")) {
            val json = try {
                JSONObject(trimmed)
            } catch (_: Exception) {
                return ImportParseResult.InvalidFormat
            }
            if (json.optString("format") == FORMAT_ID && json.has("ciphertext") && json.has("salt")) {
                return ImportParseResult.RequiresPassword(trimmed)
            }
            // Try Aegis unencrypted JSON export (documented format)
            parseAegisPlainJson(json)?.let { return ImportParseResult.Ready(it, isPlaintextSource = true) }
            // Try generic Routa/standard JSON array inside object
            parseGenericJsonObject(json)?.let { return ImportParseResult.Ready(it, isPlaintextSource = true) }
            return ImportParseResult.InvalidFormat
        }

        // Try JSON array directly
        if (trimmed.startsWith("[")) {
            return try {
                val arr = JSONArray(trimmed)
                val parsed = parseAccountsJsonArray(arr)
                if (parsed.isEmpty()) ImportParseResult.InvalidFormat
                else ImportParseResult.Ready(parsed, isPlaintextSource = true)
            } catch (_: Exception) {
                ImportParseResult.InvalidFormat
            }
        }

        // Try plain otpauth:// URI list (one per line)
        val uriAccounts = mutableListOf<OtpAccount>()
        for (line in trimmed.lineSequence()) {
            val candidate = line.trim()
            if (candidate.startsWith("otpauth://", ignoreCase = true)) {
                val parsed = OtpAuthUriParser.parse(candidate)
                if (parsed is OtpUriParseResult.Success) {
                    val data = parsed.account
                    uriAccounts.add(
                        OtpAccount(
                            id = UUID.randomUUID().toString(),
                            issuer = data.issuer,
                            accountName = data.accountName,
                            secret = data.secret,
                            type = data.type,
                            algorithm = data.algorithm,
                            digits = data.digits,
                            period = data.period,
                            counter = data.counter,
                            accentIndex = kotlin.math.abs(data.issuer.hashCode()) % 6
                        )
                    )
                }
            }
        }
        return if (uriAccounts.isNotEmpty()) {
            ImportParseResult.Ready(uriAccounts, isPlaintextSource = true)
        } else {
            ImportParseResult.InvalidFormat
        }
    }

    fun decryptBackup(rawContent: String, passwordChars: CharArray): ImportParseResult {
        val json = try {
            JSONObject(rawContent)
        } catch (_: Exception) {
            return ImportParseResult.InvalidFormat
        }
        val format = json.optString("format")
        val version = json.optInt("version", -1)
        val kdf = json.optString("kdf")
        val iterations = json.optInt("iterations", -1)
        val saltB64 = json.optString("salt")
        val ivB64 = json.optString("iv")
        val ciphertextB64 = json.optString("ciphertext")

        if (format != FORMAT_ID || version != FORMAT_VERSION || iterations < 10_000 ||
            saltB64.isBlank() || ivB64.isBlank() || ciphertextB64.isBlank() ||
            (kdf != KDF_SHA256 && kdf != KDF_SHA1_LEGACY)
        ) {
            return ImportParseResult.InvalidFormat
        }

        val salt = Base64Compat.decode(saltB64) ?: return ImportParseResult.InvalidFormat
        val iv = Base64Compat.decode(ivB64) ?: return ImportParseResult.InvalidFormat
        val ciphertext = Base64Compat.decode(ciphertextB64) ?: return ImportParseResult.InvalidFormat
        val aad = buildAad(format, version, kdf, iterations, saltB64, ivB64)

        val keyBytes = try {
            deriveKey(passwordChars, salt, iterations, kdf)
        } catch (_: Exception) {
            return ImportParseResult.InvalidFormat
        }

        val plainBytes = try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(TAG_BITS, iv)
            )
            cipher.updateAAD(aad)
            cipher.doFinal(ciphertext)
        } catch (_: AEADBadTagException) {
            return ImportParseResult.WrongPassword
        } catch (_: Exception) {
            return ImportParseResult.WrongPassword
        } finally {
            keyBytes.fill(0)
        }

        return try {
            val payload = JSONObject(String(plainBytes, StandardCharsets.UTF_8))
            val accountsArray = payload.getJSONArray("accounts")
            val accounts = parseAccountsJsonArray(accountsArray)
            ImportParseResult.Ready(accounts, isPlaintextSource = false)
        } catch (_: Exception) {
            ImportParseResult.InvalidFormat
        } finally {
            plainBytes.fill(0)
        }
    }

    private fun deriveKey(
        passwordChars: CharArray,
        salt: ByteArray,
        iterations: Int,
        kdfAlgorithm: String
    ): ByteArray {
        val spec = PBEKeySpec(passwordChars, salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(kdfAlgorithm)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun buildAad(
        format: String,
        version: Int,
        kdf: String,
        iterations: Int,
        saltB64: String,
        ivB64: String
    ): ByteArray {
        return "$format|$version|$kdf|$iterations|$saltB64|$ivB64".toByteArray(StandardCharsets.UTF_8)
    }

    private fun serializeAccountsPayload(accounts: List<OtpAccount>): String {
        val arr = JSONArray()
        for (account in accounts) {
            arr.put(
                JSONObject().apply {
                    put("id", account.id)
                    put("issuer", account.issuer)
                    put("accountName", account.accountName)
                    put("secret", Base32.normalize(account.secret))
                    put("groupName", account.groupName)
                    put("type", account.type.name)
                    put("algorithm", account.algorithm.name)
                    put("digits", account.digits)
                    put("period", account.period)
                    put("counter", account.counter)
                    put("isFavorite", account.isFavorite)
                    put("isPinned", account.isPinned)
                    put("lastUsedAt", account.lastUsedAt)
                    put("createdAt", account.createdAt)
                    put("sortOrder", account.sortOrder)
                    put("accentIndex", account.accentIndex)
                }
            )
        }
        return JSONObject().apply {
            put("version", FORMAT_VERSION)
            put("accounts", arr)
        }.toString()
    }

    private fun parseAccountsJsonArray(arr: JSONArray): List<OtpAccount> {
        val result = mutableListOf<OtpAccount>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawSecret = obj.optString("secret")
            val validSecret = Base32.validateAndDecode(rawSecret)
            if (validSecret !is SecretValidationResult.Valid) continue

            val issuer = obj.optString("issuer").trim().ifEmpty { "Account" }
            val type = OtpType.fromString(obj.optString("type")) ?: OtpType.TOTP
            val algorithm = OtpAlgorithm.fromString(obj.optString("algorithm"))
            val digits = if (obj.optInt("digits", 6) == 8) 8 else 6
            val period = if (obj.optInt("period", 30) == 60) 60 else 30

            result.add(
                OtpAccount(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    issuer = issuer,
                    accountName = obj.optString("accountName").trim(),
                    secret = validSecret.normalized,
                    groupName = obj.optString("groupName").trim(),
                    type = type,
                    algorithm = algorithm,
                    digits = digits,
                    period = period,
                    counter = obj.optLong("counter", 0L).coerceAtLeast(0L),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    isPinned = obj.optBoolean("isPinned", false),
                    lastUsedAt = obj.optLong("lastUsedAt", 0L),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    sortOrder = obj.optInt("sortOrder", i),
                    accentIndex = obj.optInt("accentIndex", kotlin.math.abs(issuer.hashCode()) % 6)
                )
            )
        }
        return result
    }

    private fun parseGenericJsonObject(json: JSONObject): List<OtpAccount>? {
        val arr = json.optJSONArray("accounts") ?: return null
        val parsed = parseAccountsJsonArray(arr)
        return parsed.takeIf { it.isNotEmpty() }
    }

    /**
     * Parses documented Aegis unencrypted JSON export format:
     * { "db": { "entries": [ { "type": "totp", "name": "...", "issuer": "...", "info": { "secret": "...", ... } } ] } }
     */
    private fun parseAegisPlainJson(json: JSONObject): List<OtpAccount>? {
        val db = json.optJSONObject("db") ?: return null
        val entries = db.optJSONArray("entries") ?: return null
        val out = mutableListOf<OtpAccount>()
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: continue
            val type = OtpType.fromString(entry.optString("type")) ?: continue
            val info = entry.optJSONObject("info") ?: continue
            val rawSecret = info.optString("secret")
            val validSecret = Base32.validateAndDecode(rawSecret)
            if (validSecret !is SecretValidationResult.Valid) continue

            val issuer = entry.optString("issuer").trim().ifEmpty {
                entry.optString("name").trim().ifEmpty { "Account" }
            }
            val accountName = entry.optString("name").trim()
            val algorithm = OtpAlgorithm.fromString(info.optString("algo"))
            val digits = if (info.optInt("digits", 6) == 8) 8 else 6
            val period = if (info.optInt("period", 30) == 60) 60 else 30
            val counter = info.optLong("counter", 0L).coerceAtLeast(0L)

            out.add(
                OtpAccount(
                    id = UUID.randomUUID().toString(),
                    issuer = issuer,
                    accountName = accountName,
                    secret = validSecret.normalized,
                    type = type,
                    algorithm = algorithm,
                    digits = digits,
                    period = period,
                    counter = counter,
                    accentIndex = kotlin.math.abs(issuer.hashCode()) % 6
                )
            )
        }
        return out.takeIf { it.isNotEmpty() }
    }

    /**
     * Minimal RFC 4648 Base64 codec with zero Android framework dependency so crypto
     * round-trips work identically on API 24+, modern Android, and JVM unit tests.
     */
    internal object Base64Compat {
        private const val TABLE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        private val REVERSE = IntArray(128) { -1 }.apply {
            TABLE.forEachIndexed { idx, ch -> this[ch.code] = idx }
        }

        fun encode(data: ByteArray): String {
            if (data.isEmpty()) return ""
            val out = StringBuilder(((data.size + 2) / 3) * 4)
            var i = 0
            while (i < data.size) {
                val b0 = data[i].toInt() and 0xFF
                val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
                val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
                val remaining = data.size - i
                out.append(TABLE[b0 ushr 2])
                out.append(TABLE[((b0 and 0x03) shl 4) or (b1 ushr 4)])
                out.append(if (remaining > 1) TABLE[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
                out.append(if (remaining > 2) TABLE[b2 and 0x3F] else '=')
                i += 3
            }
            return out.toString()
        }

        fun decode(input: String): ByteArray? {
            val clean = input.replace("\n", "").replace("\r", "").replace(" ", "").trim()
            if (clean.isEmpty()) return ByteArray(0)
            if (clean.length % 4 != 0) return null
            val padding = when {
                clean.endsWith("==") -> 2
                clean.endsWith("=") -> 1
                else -> 0
            }
            val outLen = (clean.length / 4) * 3 - padding
            if (outLen < 0) return null
            val out = ByteArray(outLen)
            var i = 0
            var o = 0
            while (i < clean.length) {
                val c0 = decodeChar(clean[i]) ?: return null
                val c1 = decodeChar(clean[i + 1]) ?: return null
                val c2 = if (clean[i + 2] == '=') 0 else decodeChar(clean[i + 2]) ?: return null
                val c3 = if (clean[i + 3] == '=') 0 else decodeChar(clean[i + 3]) ?: return null
                val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
                if (o < outLen) out[o++] = ((triple ushr 16) and 0xFF).toByte()
                if (o < outLen) out[o++] = ((triple ushr 8) and 0xFF).toByte()
                if (o < outLen) out[o++] = (triple and 0xFF).toByte()
                i += 4
            }
            return out
        }

        private fun decodeChar(ch: Char): Int? {
            val code = ch.code
            if (code >= REVERSE.size) return null
            val value = REVERSE[code]
            return if (value >= 0) value else null
        }
    }
}
