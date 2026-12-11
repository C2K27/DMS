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

    @Test
    fun pinLockoutPolicyAppliesExponentialBackoffTiers() {
        assertEquals(0L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.computeLockoutDurationMs(0))
        assertEquals(0L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.computeLockoutDurationMs(4))
        assertEquals(30_000L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.computeLockoutDurationMs(5))
        assertEquals(30_000L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.computeLockoutDurationMs(7))
        assertEquals(120_000L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.computeLockoutDurationMs(8))
        assertEquals(120_000L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.computeLockoutDurationMs(9))
        assertEquals(600_000L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.computeLockoutDurationMs(10))
        assertEquals(600_000L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.computeLockoutDurationMs(25))

        assertEquals(0L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.remainingLockoutMs(1_000L, 1_500L))
        assertEquals(5_000L, io.github.c2k27.dms.core.storage.PinLockoutPolicy.remainingLockoutMs(10_000L, 5_000L))
    }

    @Test
    fun vaultCategoryFilterMatchesMimeTypesAccurately() {
        val all = io.github.c2k27.dms.core.storage.VaultCategoryFilter.ALL
        val photos = io.github.c2k27.dms.core.storage.VaultCategoryFilter.PHOTOS
        val notes = io.github.c2k27.dms.core.storage.VaultCategoryFilter.NOTES
        val docs = io.github.c2k27.dms.core.storage.VaultCategoryFilter.DOCS
        val video = io.github.c2k27.dms.core.storage.VaultCategoryFilter.VIDEO

        assertTrue(all.matches("application/octet-stream"))
        assertTrue(photos.matches("image/jpeg"))
        assertTrue(photos.matches("image/webp"))
        assertFalse(photos.matches("video/mp4"))
        assertTrue(notes.matches("text/plain"))
        assertTrue(notes.matches("text/markdown"))
        assertFalse(notes.matches("application/pdf"))
        assertTrue(docs.matches("application/pdf"))
        assertTrue(docs.matches("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
        assertFalse(docs.matches("image/png"))
        assertTrue(video.matches("video/mp4"))
        assertFalse(video.matches("text/plain"))
    }

    @Test
    fun primaryAndDuressPinHashesRemainDistinctAndVerifiable() {
        val crypto = VaultCryptoEngine(InMemoryTestKeyProvider())
        val primary = crypto.hashPin("135790")
        val duress = crypto.hashPin("246801")

        assertTrue(crypto.verifyPin("135790", primary.saltBase64, primary.hashBase64))
        assertFalse(crypto.verifyPin("135790", duress.saltBase64, duress.hashBase64))
        assertTrue(crypto.verifyPin("246801", duress.saltBase64, duress.hashBase64))
        assertFalse(crypto.verifyPin("246801", primary.saltBase64, primary.hashBase64))
    }

    @Test
    fun usbHidGuardDistinguishesBenignAudioFromCompositeSpoofAndTrustedHardware() {
        assertEquals(
            io.github.c2k27.dms.core.monitor.UsbHidThreatClass.BENIGN_AUDIO,
            io.github.c2k27.dms.core.monitor.UsbHidGuard.classifyUsbInterfaces(
                hasAudioInterface = true,
                hasHidKeyboardInterface = false,
                isTrusted = false
            )
        )
        assertEquals(
            io.github.c2k27.dms.core.monitor.UsbHidThreatClass.COMPOSITE_AUDIO_HID_SPOOF,
            io.github.c2k27.dms.core.monitor.UsbHidGuard.classifyUsbInterfaces(
                hasAudioInterface = true,
                hasHidKeyboardInterface = true,
                isTrusted = false
            )
        )
        assertEquals(
            io.github.c2k27.dms.core.monitor.UsbHidThreatClass.UNTRUSTED_HID_KEYBOARD,
            io.github.c2k27.dms.core.monitor.UsbHidGuard.classifyUsbInterfaces(
                hasAudioInterface = false,
                hasHidKeyboardInterface = true,
                isTrusted = false
            )
        )
        assertEquals(
            io.github.c2k27.dms.core.monitor.UsbHidThreatClass.TRUSTED_HARDWARE,
            io.github.c2k27.dms.core.monitor.UsbHidGuard.classifyUsbInterfaces(
                hasAudioInterface = true,
                hasHidKeyboardInterface = true,
                isTrusted = true
            )
        )
    }

    @Test
    fun keystrokeBurstDetectorIgnoresHumanTypingAndCatchesRubberDuckyInjection() {
        val detector = io.github.c2k27.dms.core.monitor.KeystrokeBurstDetector()

        // Software IME / virtual keyboard (deviceId <= 0) must never trigger
        for (i in 0 until 20) {
            assertFalse(detector.recordHardwareKeyDown(timestampMillis = 1000L + i * 5L, deviceId = -1))
        }

        // Fast human typing (~100ms per key = ~120 WPM) must never trigger
        for (i in 0 until 15) {
            assertFalse(detector.recordHardwareKeyDown(timestampMillis = 5000L + i * 100L, deviceId = 7))
        }

        // Automated Rubber Ducky burst (10 keys at 10ms intervals = 100 keys/sec) must trigger
        var triggered = false
        for (i in 0 until 10) {
            if (detector.recordHardwareKeyDown(timestampMillis = 20_000L + i * 10L, deviceId = 9)) {
                triggered = true
            }
        }
        assertTrue(triggered)
    }

    @Test
    fun badUsbPolicyRespectsAutoLockVsAlertOnlyAndNeverAutoErases() {
        val spoofEvent = SignalEvent(SignalType.BADUSB_COMPOSITE_SPOOF, isSimulated = true)
        val risk = riskEngine.evaluateSignals(listOf(spoofEvent), spoofEvent)
        assertEquals(RiskLevel.HIGH, risk.level)

        val autoLockDecision = policyEngine.evaluate(
            DmsPolicyConfig(badUsbGuardEnabled = true, badUsbAutoLockEnabled = true),
            spoofEvent,
            risk
        )
        assertTrue(autoLockDecision.actions.contains(PolicyAction.LOCK_VAULT))
        assertTrue(autoLockDecision.actions.contains(PolicyAction.GENERATE_LOCAL_ALERT))
        assertFalse(autoLockDecision.actions.contains(PolicyAction.CRYPTOGRAPHIC_VAULT_ERASE))

        val alertOnlyDecision = policyEngine.evaluate(
            DmsPolicyConfig(badUsbGuardEnabled = true, badUsbAutoLockEnabled = false),
            spoofEvent,
            risk
        )
        assertFalse(alertOnlyDecision.actions.contains(PolicyAction.LOCK_VAULT))
        assertTrue(alertOnlyDecision.actions.contains(PolicyAction.GENERATE_LOCAL_ALERT))
        assertFalse(alertOnlyDecision.actions.contains(PolicyAction.CRYPTOGRAPHIC_VAULT_ERASE))
    }
}
