package com.example

import com.example.core.otp.Base32
import com.example.core.otp.OtpAccount
import com.example.core.otp.OtpAlgorithm
import com.example.core.otp.OtpAuthUriParser
import com.example.core.otp.OtpEngine
import com.example.core.otp.OtpType
import com.example.core.otp.OtpUriParseResult
import com.example.core.otp.SecretValidationError
import com.example.core.otp.SecretValidationResult
import com.example.core.security.BackupCryptoManager
import com.example.core.security.ImportParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Verifies official RFC 4226 (HOTP), RFC 6238 (TOTP), Base32 validation,
 * otpauth:// URI parsing, and encrypted backup round-trip integrity.
 */
@RunWith(RobolectricTestRunner::class)
class OtpAndBackupTest {

    // ASCII "12345678901234567890" in Base32 (RFC 4226 Appendix D)
    private val rfc4226Secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    @Test
    fun hotp_matchesRfc4226Vectors() {
        val expected = listOf(
            "755224", "287082", "359152", "969429", "338314",
            "254676", "287922", "162583", "399871", "520489"
        )
        expected.forEachIndexed { counter, expectedOtp ->
            val actual = OtpEngine.generateHotp(
                secretBase32 = rfc4226Secret,
                counter = counter.toLong(),
                digits = 6,
                algorithm = OtpAlgorithm.SHA1
            )
            assertEquals("Mismatch at counter=$counter", expectedOtp, actual)
        }
    }

    @Test
    fun totp_matchesRfc6238Vectors_sha1_sha256_sha512() {
        val keySha1 = "12345678901234567890".toByteArray(Charsets.US_ASCII)
        val keySha256 = "12345678901234567890123456789012".toByteArray(Charsets.US_ASCII)
        val keySha512 = "1234567890123456789012345678901234567890123456789012345678901234"
            .toByteArray(Charsets.US_ASCII)

        val t59 = 59L / 30L
        assertEquals("94287082", OtpEngine.generateHotpFromBytes(keySha1, t59, 8, OtpAlgorithm.SHA1))
        assertEquals("46119246", OtpEngine.generateHotpFromBytes(keySha256, t59, 8, OtpAlgorithm.SHA256))
        assertEquals("90693936", OtpEngine.generateHotpFromBytes(keySha512, t59, 8, OtpAlgorithm.SHA512))

        val t1111111109 = 1111111109L / 30L
        assertEquals("07081804", OtpEngine.generateHotpFromBytes(keySha1, t1111111109, 8, OtpAlgorithm.SHA1))
        assertEquals("68084774", OtpEngine.generateHotpFromBytes(keySha256, t1111111109, 8, OtpAlgorithm.SHA256))
        assertEquals("25091201", OtpEngine.generateHotpFromBytes(keySha512, t1111111109, 8, OtpAlgorithm.SHA512))
    }

    @Test
    fun base32_validatesCorrectly() {
        val valid = Base32.validateAndDecode("jbsw y3dp-ehpk 3pxp==")
        assertTrue(valid is SecretValidationResult.Valid)
        assertEquals("JBSWY3DPEHPK3PXP", (valid as SecretValidationResult.Valid).normalized)

        val invalidChars = Base32.validateAndDecode("JBSWY3DP1089")
        assertTrue(invalidChars is SecretValidationResult.Invalid)
        assertEquals(
            SecretValidationError.INVALID_CHARACTERS,
            (invalidChars as SecretValidationResult.Invalid).error
        )

        val tooShort = Base32.validateAndDecode("ABCD")
        assertTrue(tooShort is SecretValidationResult.Invalid)
        assertEquals(
            SecretValidationError.TOO_SHORT,
            (tooShort as SecretValidationResult.Invalid).error
        )
    }

    @Test
    fun otpAuthParser_parsesTotpAndHotp() {
        val totpUri = "otpauth://totp/GitHub:dev%40routa.app?secret=JBSWY3DPEHPK3PXP&issuer=GitHub&algorithm=SHA256&digits=8&period=60"
        val totpResult = OtpAuthUriParser.parse(totpUri)
        assertTrue(totpResult is OtpUriParseResult.Success)
        val totp = (totpResult as OtpUriParseResult.Success).account
        assertEquals("GitHub", totp.issuer)
        assertEquals("dev@routa.app", totp.accountName)
        assertEquals(OtpType.TOTP, totp.type)
        assertEquals(OtpAlgorithm.SHA256, totp.algorithm)
        assertEquals(8, totp.digits)
        assertEquals(60, totp.period)

        val hotpUri = "otpauth://hotp/Corp:admin?secret=JBSWY3DPEHPK3PXP&counter=7"
        val hotpResult = OtpAuthUriParser.parse(hotpUri)
        assertTrue(hotpResult is OtpUriParseResult.Success)
        val hotp = (hotpResult as OtpUriParseResult.Success).account
        assertEquals(OtpType.HOTP, hotp.type)
        assertEquals(7L, hotp.counter)
    }

    @Test
    fun backupCrypto_roundTripAndTamperDetection() {
        val sample = listOf(
            OtpAccount(
                id = "1",
                issuer = "Proton",
                accountName = "user@proton.me",
                secret = rfc4226Secret,
                groupName = "Personal",
                isFavorite = true
            )
        )
        val exported = BackupCryptoManager.exportEncrypted(sample, "S3cure!RoutaPass".toCharArray())
        val inspect = BackupCryptoManager.inspectImportContent(exported)
        assertTrue(inspect is ImportParseResult.RequiresPassword)

        val wrong = BackupCryptoManager.decryptBackup(exported, "WrongPass123!".toCharArray())
        assertTrue(wrong is ImportParseResult.WrongPassword)

        val ok = BackupCryptoManager.decryptBackup(exported, "S3cure!RoutaPass".toCharArray())
        assertTrue(ok is ImportParseResult.Ready)
        val restored = (ok as ImportParseResult.Ready).accounts
        assertEquals(1, restored.size)
        assertEquals("Proton", restored.first().issuer)
        assertEquals(rfc4226Secret, restored.first().secret)
        assertTrue(!ok.isPlaintextSource)

        // Tamper with header metadata (AAD) -> must fail integrity check
        val tampered = exported.replace("210000", "210001")
        val tamperedResult = BackupCryptoManager.decryptBackup(tampered, "S3cure!RoutaPass".toCharArray())
        assertTrue(tamperedResult is ImportParseResult.WrongPassword)
    }
}
