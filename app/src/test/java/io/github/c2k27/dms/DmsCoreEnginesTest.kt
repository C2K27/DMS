package io.github.c2k27.dms

import io.github.c2k27.dms.core.crypto.KeyBackingType
import io.github.c2k27.dms.core.crypto.MetadataSanitizer
import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import io.github.c2k27.dms.core.crypto.VaultKeyProvider
import io.github.c2k27.dms.core.policy.PolicyAction
import io.github.c2k27.dms.core.policy.PolicyEngine
import io.github.c2k27.dms.core.risk.RiskAssessmentEngine
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.RiskLevel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class DmsCoreEnginesTest {

    private val riskEngine = RiskAssessmentEngine()
    private val policyEngine = PolicyEngine()

    private class InMemoryTestKeyProvider : VaultKeyProvider {
        private var masterKey: SecretKey? = null
        private var auditKey: SecretKey? = null

        private fun generateKey(): SecretKey =
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

        override fun getOrCreateVaultMasterKey(): SecretKey =
            masterKey ?: generateKey().also { masterKey = it }

        override fun getVaultMasterKeyOrNull(): SecretKey? = masterKey

        override fun getOrCreateAuditKey(): SecretKey =
            auditKey ?: generateKey().also { auditKey = it }

        override fun hasVaultMasterKey(): Boolean = masterKey != null

        override fun destroyVaultMasterKey(): Boolean {
            masterKey = null
            return true
        }

        override fun getKeyBackingType(): KeyBackingType =
            if (masterKey != null) KeyBackingType.TEE else KeyBackingType.UNINITIALIZED

        override fun computeFingerprintHex(seed: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(seed)
            return digest.take(12).joinToString(":") { "%02X".format(it) }
        }
    }

    @Test
    fun vaultCryptoRoundTripAndCryptographicErasure() {
        val keyProvider = InMemoryTestKeyProvider()
        val crypto = VaultCryptoEngine(keyProvider)
        val tempFile = File.createTempFile("dms_test_vault_", ".dmsenc")
        try {
            val plaintext = "Confidential offline DMS payload — 0123456789ABCDEF".repeat(64).toByteArray(Charsets.UTF_8)
            val encrypted = crypto.encryptFileToVault(ByteArrayInputStream(plaintext), tempFile)

            assertEquals(plaintext.size.toLong(), encrypted.sizeBytes)
            assertTrue(tempFile.exists() && tempFile.length() > plaintext.size)
            assertFalse(tempFile.readBytes().contentEquals(plaintext))

            // Decrypt and confirm byte-for-byte identity
            val out = ByteArrayOutputStream()
            crypto.decryptVaultFile(
                sourceFile = tempFile,
                wrappedKeyBase64 = encrypted.wrappedKeyBase64,
                keyIvBase64 = encrypted.keyIvBase64,
                fileIvBase64 = encrypted.fileIvBase64,
                outputStream = out
            )
            assertArrayEquals(plaintext, out.toByteArray())

            // Encrypt & decrypt vault metadata
            val metaBlob = crypto.encryptVaultMetadata("""{"label":"passport.pdf","mimeType":"application/pdf"}""")
            assertEquals(
                """{"label":"passport.pdf","mimeType":"application/pdf"}""",
                crypto.decryptVaultMetadata(metaBlob.ciphertextBase64, metaBlob.ivBase64)
            )

            // Cryptographic erasure destroys master key -> file & metadata become permanently undecryptable
            assertTrue(crypto.destroyMasterKey())
            assertFalse(crypto.hasMasterKey())
            assertNull(crypto.decryptVaultMetadata(metaBlob.ciphertextBase64, metaBlob.ivBase64))

            try {
                crypto.decryptVaultFile(
                    sourceFile = tempFile,
                    wrappedKeyBase64 = encrypted.wrappedKeyBase64,
                    keyIvBase64 = encrypted.keyIvBase64,
                    fileIvBase64 = encrypted.fileIvBase64,
                    outputStream = ByteArrayOutputStream()
                )
                fail("Expected decryption to fail permanently after master key destruction")
            } catch (_: IllegalStateException) {
                // Expected
            }
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun vaultCryptoDetectsCiphertextTampering() {
        val crypto = VaultCryptoEngine(InMemoryTestKeyProvider())
        val tempFile = File.createTempFile("dms_tamper_test_", ".dmsenc")
        try {
            val plaintext = "Authenticated AES-256-GCM test data".toByteArray(Charsets.UTF_8)
            val encrypted = crypto.encryptFileToVault(ByteArrayInputStream(plaintext), tempFile)

            // Flip 1 bit in ciphertext
            val tampered = tempFile.readBytes()
            tampered[0] = (tampered[0].toInt() xor 0x01).toByte()
            tempFile.writeBytes(tampered)

            try {
                crypto.decryptVaultFile(
                    sourceFile = tempFile,
                    wrappedKeyBase64 = encrypted.wrappedKeyBase64,
                    keyIvBase64 = encrypted.keyIvBase64,
                    fileIvBase64 = encrypted.fileIvBase64,
                    outputStream = ByteArrayOutputStream()
                )
                fail("Expected AES-GCM authentication failure on tampered ciphertext")
            } catch (_: Exception) {
                // Expected AEADBadTagException / IOException
            }
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun pinHashingAndSessionKeyZeroizationWorkCorrectly() {
        val crypto = VaultCryptoEngine(InMemoryTestKeyProvider())

        val cred1 = crypto.hashPin("849201")
        val cred2 = crypto.hashPin("849201")
        assertNotEquals(cred1.saltBase64, cred2.saltBase64)
        assertNotEquals(cred1.hashBase64, cred2.hashBase64)

        assertTrue(crypto.verifyPin("849201", cred1.saltBase64, cred1.hashBase64))
        assertFalse(crypto.verifyPin("849200", cred1.saltBase64, cred1.hashBase64))
        assertFalse(crypto.verifyPin("", cred1.saltBase64, cred1.hashBase64))

        assertFalse(crypto.isSessionActive())
        val sid = crypto.startAuthenticatedSession()
        assertTrue(sid.length == 16)
        assertTrue(crypto.isSessionActive())
        assertEquals(sid, crypto.currentSessionId())

        crypto.clearSessionKeys()
        assertFalse(crypto.isSessionActive())
        assertNull(crypto.currentSessionId())

        val auditBlob = crypto.encryptAuditDetail("VAULT_LOCKED · REASON=TIMEOUT")
        assertEquals(
            "VAULT_LOCKED · REASON=TIMEOUT",
            crypto.decryptAuditDetail(auditBlob.ciphertextBase64, auditBlob.ivBase64)
        )
        assertNotNull(crypto.generateKeyFingerprint())
    }

    @Test
    fun benignWallChargingProducesZeroAlertsOrLockdown() {
        val event = SignalEvent(SignalType.USB_CHARGING_ONLY, isSimulated = true)
        val risk = riskEngine.evaluateSignals(listOf(event), event)
        val decision = policyEngine.evaluate(DmsPolicyConfig(), event, risk)

        assertEquals(RiskLevel.LOW, risk.level)
        assertTrue(risk.falsePositiveSuppressed)
        assertTrue(decision.actions.isEmpty())
    }

    @Test
    fun isolatedNetworkDropIsFalsePositiveSuppressed() {
        val event = SignalEvent(SignalType.NETWORK_DISCONNECTED, isSimulated = true)
        val risk = riskEngine.evaluateSignals(listOf(event), event)
        val decision = policyEngine.evaluate(DmsPolicyConfig(), event, risk)

        assertEquals(RiskLevel.LOW, risk.level)
        assertTrue(risk.falsePositiveSuppressed)
        assertFalse(decision.actions.contains(PolicyAction.LOCK_VAULT))
        assertFalse(decision.actions.contains(PolicyAction.CRYPTOGRAPHIC_VAULT_ERASE))
    }

    @Test
    fun lowBatteryAloneIsFalsePositiveSuppressed() {
        val event = SignalEvent(SignalType.LOW_BATTERY, isSimulated = true)
        val risk = riskEngine.evaluateSignals(listOf(event), event)
        val decision = policyEngine.evaluate(DmsPolicyConfig(), event, risk)

        assertEquals(RiskLevel.LOW, risk.level)
        assertTrue(risk.falsePositiveSuppressed)
        assertFalse(decision.actions.contains(PolicyAction.LOCK_VAULT))
    }

    @Test
    fun airplaneModeThresholdNeverDispatchesCryptographicErasure() {
        val signals = listOf(
            SignalEvent(SignalType.AIRPLANE_MODE_ON, isSimulated = true),
            SignalEvent(SignalType.AIRPLANE_THRESHOLD_EXCEEDED, isSimulated = true)
        )
        val risk = riskEngine.evaluateSignals(signals, signals.last())
        val decision = policyEngine.evaluate(DmsPolicyConfig(), signals.last(), risk)

        assertTrue(decision.actions.contains(PolicyAction.LOCK_VAULT))
        assertFalse(decision.actions.contains(PolicyAction.CRYPTOGRAPHIC_VAULT_ERASE))
    }

    @Test
    fun airplanePlusUsbDataCorrelatesToHighRisk() {
        val signals = listOf(
            SignalEvent(SignalType.AIRPLANE_MODE_ON, isSimulated = true),
            SignalEvent(SignalType.USB_DATA_CONNECTED, isSimulated = true)
        )
        val risk = riskEngine.evaluateSignals(signals, signals.last())
        val decision = policyEngine.evaluate(DmsPolicyConfig(), signals.last(), risk)

        assertEquals(RiskLevel.HIGH, risk.level)
        assertTrue(risk.score >= 70)
        assertTrue(decision.actions.contains(PolicyAction.LOCK_VAULT))
        assertTrue(decision.actions.contains(PolicyAction.INVALIDATE_SESSIONS))
    }

    @Test
    fun inactivityEraseRequiresExplicitOptIn() {
        val event = SignalEvent(SignalType.INACTIVITY_ERASE_EXPIRED, isSimulated = true)
        val risk = riskEngine.evaluateSignals(listOf(event), event)

        val disabledDecision = policyEngine.evaluate(
            DmsPolicyConfig(inactivityEraseEnabled = false),
            event,
            risk
        )
        assertFalse(disabledDecision.actions.contains(PolicyAction.CRYPTOGRAPHIC_VAULT_ERASE))

        val enabledDecision = policyEngine.evaluate(
            DmsPolicyConfig(inactivityEraseEnabled = true),
            event,
            risk
        )
        assertTrue(enabledDecision.actions.contains(PolicyAction.CRYPTOGRAPHIC_VAULT_ERASE))
    }

    @Test
    fun metadataSanitizerScrubsPdfAuthorAndPreservesByteLength() {
        val samplePdf = "%PDF-1.4\n1 0 obj << /Author (Sensitive Name) /Creator (CameraApp) >> endobj\n".toByteArray(Charsets.ISO_8859_1)
        val scrubbed = MetadataSanitizer.scrubPdfInfoStrings(samplePdf)
        val resultText = String(scrubbed, Charsets.ISO_8859_1)

        assertEquals(samplePdf.size, scrubbed.size)
        assertFalse(resultText.contains("Sensitive Name"))
        assertFalse(resultText.contains("CameraApp"))
    }

    @Test
    fun metadataSanitizerScrubsMp4UdtaBoxToFreeAndZeroesPayload() {
        // Construct minimal 16-byte ISO-BMFF 'udta' box containing "GPS_LOC!"
        val box = ByteArray(16)
        box[3] = 16
        "udta".toByteArray(Charsets.US_ASCII).copyInto(box, 4)
        "GPS_LOC!".toByteArray(Charsets.US_ASCII).copyInto(box, 8)

        val scrubbed = MetadataSanitizer.scrubIsoBmffUserDataBoxes(box)
        assertEquals("free", String(scrubbed, 4, 4, Charsets.US_ASCII))
        for (i in 8 until 16) {
            assertEquals(0.toByte(), scrubbed[i])
        }
    }
}
