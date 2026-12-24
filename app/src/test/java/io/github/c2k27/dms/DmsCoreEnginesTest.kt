package io.github.c2k27.dms

import io.github.c2k27.dms.core.crypto.KeyBackingType
import io.github.c2k27.dms.core.crypto.MetadataSanitizer
import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import io.github.c2k27.dms.core.crypto.VaultKeyProvider
import io.github.c2k27.dms.core.policy.PolicyAction
import io.github.c2k27.dms.core.policy.PolicyEngine
import io.github.c2k27.dms.core.protection.DuressShakeDetector
import io.github.c2k27.dms.core.protection.ShakeSampleOutcome
import io.github.c2k27.dms.core.protection.StealthMultiTapDetector
import io.github.c2k27.dms.core.risk.RiskAssessmentEngine
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.BackupHealthStatus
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
        private val masterKeysByEpoch = mutableMapOf<Int, SecretKey>()
        private var activeEpoch: Int = 1
        private var auditKey: SecretKey? = null

        private fun generateKey(): SecretKey =
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

        override fun getActiveMasterKeyEpoch(): Int = activeEpoch

        override fun setActiveMasterKeyEpoch(epoch: Int) {
            activeEpoch = epoch.coerceAtLeast(1)
        }

        override fun getOrCreateVaultMasterKey(): SecretKey =
            getOrCreateVaultMasterKeyForEpoch(activeEpoch)

        override fun getVaultMasterKeyOrNull(): SecretKey? =
            getVaultMasterKeyForEpochOrNull(activeEpoch)

        override fun getOrCreateVaultMasterKeyForEpoch(epoch: Int): SecretKey =
            masterKeysByEpoch.getOrPut(epoch.coerceAtLeast(1)) { generateKey() }

        override fun getVaultMasterKeyForEpochOrNull(epoch: Int): SecretKey? =
            masterKeysByEpoch[epoch.coerceAtLeast(1)]

        override fun destroyVaultMasterKeyForEpoch(epoch: Int): Boolean {
            masterKeysByEpoch.remove(epoch.coerceAtLeast(1))
            return true
        }

        override fun getOrCreateAuditKey(): SecretKey =
            auditKey ?: generateKey().also { auditKey = it }

        override fun destroyAuditKey(): Boolean {
            auditKey = null
            return true
        }

        override fun hasVaultMasterKey(): Boolean = masterKeysByEpoch.containsKey(activeEpoch)

        override fun destroyVaultMasterKey(): Boolean {
            masterKeysByEpoch.clear()
            return true
        }

        override fun getKeyBackingType(): KeyBackingType =
            if (hasVaultMasterKey()) KeyBackingType.TEE else KeyBackingType.UNINITIALIZED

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
            val plaintext = "Confidential offline DMS payload - 0123456789ABCDEF".repeat(64).toByteArray(Charsets.UTF_8)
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
    fun vaultCryptoV2AadBindsItemIdAndBlocksCrossRecordSwap() {
        val crypto = VaultCryptoEngine(InMemoryTestKeyProvider())
        val tempFile = File.createTempFile("dms_aad_v2_", ".dmsenc")
        try {
            val itemId = "item-alpha-001"
            val otherItemId = "item-beta-002"
            val plaintext = "Strictly bound to item-alpha-001".toByteArray(Charsets.UTF_8)

            val enc = crypto.encryptFileToVault(ByteArrayInputStream(plaintext), tempFile, itemId = itemId)
            assertEquals(VaultCryptoEngine.FORMAT_V2_AAD, enc.cryptoFormatVersion)

            // Valid decrypt with matching itemId succeeds
            val out = ByteArrayOutputStream()
            crypto.decryptVaultFile(
                sourceFile = tempFile,
                wrappedKeyBase64 = enc.wrappedKeyBase64,
                keyIvBase64 = enc.keyIvBase64,
                fileIvBase64 = enc.fileIvBase64,
                outputStream = out,
                itemId = itemId,
                cryptoFormatVersion = enc.cryptoFormatVersion
            )
            assertArrayEquals(plaintext, out.toByteArray())

            // Swapping itemId on wrapped DEK or file body must fail AEAD authentication
            try {
                crypto.decryptVaultFile(
                    sourceFile = tempFile,
                    wrappedKeyBase64 = enc.wrappedKeyBase64,
                    keyIvBase64 = enc.keyIvBase64,
                    fileIvBase64 = enc.fileIvBase64,
                    outputStream = ByteArrayOutputStream(),
                    itemId = otherItemId,
                    cryptoFormatVersion = enc.cryptoFormatVersion
                )
                fail("Expected AAD mismatch failure when swapping item ID")
            } catch (_: Exception) {
                // Expected AEADBadTagException
            }

            // Metadata AAD rejects swapped item ID and downgrade to v1 no-AAD
            val meta = crypto.encryptVaultMetadata("""{"label":"secret.txt","folder":"IDs"}""", itemId = itemId)
            assertEquals(
                """{"label":"secret.txt","folder":"IDs"}""",
                crypto.decryptVaultMetadata(meta.ciphertextBase64, meta.ivBase64, itemId, VaultCryptoEngine.FORMAT_V2_AAD)
            )
            assertNull(
                crypto.decryptVaultMetadata(meta.ciphertextBase64, meta.ivBase64, otherItemId, VaultCryptoEngine.FORMAT_V2_AAD)
            )
            assertNull(
                crypto.decryptVaultMetadata(meta.ciphertextBase64, meta.ivBase64, itemId, VaultCryptoEngine.FORMAT_V1_LEGACY)
            )
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun masterKeyEpochRotationRewrapsV1AndV2WithoutTouchingDiskBlobs() {
        val keyProvider = InMemoryTestKeyProvider()
        val crypto = VaultCryptoEngine(keyProvider)
        val v1File = File.createTempFile("dms_rot_v1_", ".dmsenc")
        val v2File = File.createTempFile("dms_rot_v2_", ".dmsenc")
        try {
            val v1Plain = "Legacy v1 payload before rotation".toByteArray(Charsets.UTF_8)
            val v2Plain = "Modern v2 AAD payload before rotation".toByteArray(Charsets.UTF_8)

            // Encrypt v1 legacy item (no AAD) and v2 AAD item under epoch 1
            val v1Enc = crypto.encryptFileToVault(ByteArrayInputStream(v1Plain), v1File, itemId = null)
            val v1Meta = crypto.encryptVaultMetadata("""{"label":"legacy.txt"}""", itemId = null)
            val v2Enc = crypto.encryptFileToVault(ByteArrayInputStream(v2Plain), v2File, itemId = "id-v2")
            val v2Meta = crypto.encryptVaultMetadata("""{"label":"modern.txt","folder":"Work"}""", itemId = "id-v2")

            // Rotate epoch 1 -> epoch 2
            crypto.prepareMasterKeyForEpoch(2)
            val v1RotKey = crypto.rewrapDekBetweenEpochs(
                v1Enc.wrappedKeyBase64, v1Enc.keyIvBase64, "id-v1", VaultCryptoEngine.FORMAT_V1_LEGACY, 1, 2
            )
            val v1RotMeta = crypto.reencryptMetadataBetweenEpochs(
                v1Meta.ciphertextBase64, v1Meta.ivBase64, "id-v1", VaultCryptoEngine.FORMAT_V1_LEGACY, 1, 2
            )
            val v2RotKey = crypto.rewrapDekBetweenEpochs(
                v2Enc.wrappedKeyBase64, v2Enc.keyIvBase64, "id-v2", VaultCryptoEngine.FORMAT_V2_AAD, 1, 2
            )
            val v2RotMeta = crypto.reencryptMetadataBetweenEpochs(
                v2Meta.ciphertextBase64, v2Meta.ivBase64, "id-v2", VaultCryptoEngine.FORMAT_V2_AAD, 1, 2
            )

            assertEquals(VaultCryptoEngine.FORMAT_V3_ROTATED_V1_BODY, v1RotKey.nextCryptoFormatVersion)
            assertEquals(VaultCryptoEngine.FORMAT_V2_AAD, v2RotKey.nextCryptoFormatVersion)

            // Activate epoch 2 and destroy epoch 1
            crypto.setActiveMasterKeyEpoch(2)
            assertTrue(crypto.destroyMasterKeyForEpoch(1))
            assertNull(keyProvider.getVaultMasterKeyForEpochOrNull(1))

            // Both items decrypt cleanly under epoch 2 without rewriting disk blobs
            val outV1 = ByteArrayOutputStream()
            crypto.decryptVaultFile(
                v1File, v1RotKey.wrappedKeyBase64, v1RotKey.keyIvBase64, v1Enc.fileIvBase64,
                outV1, itemId = "id-v1", cryptoFormatVersion = v1RotKey.nextCryptoFormatVersion
            )
            assertArrayEquals(v1Plain, outV1.toByteArray())
            assertEquals(
                """{"label":"legacy.txt"}""",
                crypto.decryptVaultMetadata(v1RotMeta.ciphertextBase64, v1RotMeta.ivBase64, "id-v1", v1RotKey.nextCryptoFormatVersion)
            )

            val outV2 = ByteArrayOutputStream()
            crypto.decryptVaultFile(
                v2File, v2RotKey.wrappedKeyBase64, v2RotKey.keyIvBase64, v2Enc.fileIvBase64,
                outV2, itemId = "id-v2", cryptoFormatVersion = v2RotKey.nextCryptoFormatVersion
            )
            assertArrayEquals(v2Plain, outV2.toByteArray())
            assertEquals(
                """{"label":"modern.txt","folder":"Work"}""",
                crypto.decryptVaultMetadata(v2RotMeta.ciphertextBase64, v2RotMeta.ivBase64, "id-v2", v2RotKey.nextCryptoFormatVersion)
            )

            // Old wrapped keys from epoch 1 can no longer be unwrapped under epoch 2
            try {
                crypto.decryptVaultFile(
                    v2File, v2Enc.wrappedKeyBase64, v2Enc.keyIvBase64, v2Enc.fileIvBase64,
                    ByteArrayOutputStream(), itemId = "id-v2", cryptoFormatVersion = VaultCryptoEngine.FORMAT_V2_AAD
                )
                fail("Expected old epoch 1 wrapped key to fail under epoch 2 master key")
            } catch (_: Exception) {
                // Expected
            }
        } finally {
            v1File.delete()
            v2File.delete()
        }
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

    @Test
    fun stealthMultiTapDetectorTriggersOnSevenRapidTapsAndRejectsSlowInput() {
        val detector = StealthMultiTapDetector(requiredTaps = 7, windowMillis = 2_500L, cooldownMillis = 3_000L)

        // Slow taps (1 second apart) never accumulate 7 inside 2.5s
        for (i in 0 until 10) {
            assertFalse(detector.recordTap(1_000L + i * 1_000L))
        }

        // 6 rapid taps do not trigger yet
        val start = 20_000L
        for (i in 0 until 6) {
            assertFalse(detector.recordTap(start + i * 200L))
        }
        assertEquals(6, detector.currentTapCount(start + 1_100L))

        // 7th rapid tap triggers
        assertTrue(detector.recordTap(start + 1_200L))
        assertEquals(0, detector.currentTapCount(start + 1_250L))

        // Cooldown suppresses immediate re-trigger
        for (i in 0 until 8) {
            assertFalse(detector.recordTap(start + 1_300L + i * 100L))
        }
    }

    @Test
    fun duressShakeDetectorRejectsDropsCarBumpsAndTriggersOnlyOnAlternatingRhythmicShake() {
        val detector = DuressShakeDetector()

        // 1. Resting 1g gravity and light walking (~1.5g net) must never trigger
        for (i in 0 until 20) {
            assertFalse(detector.recordAcceleration(0f, 9.81f, 0f, 1_000L + i * 50L))
            assertFalse(detector.recordAcceleration(0f, 24.0f, 0f, 3_000L + i * 200L))
        }

        // 2. Repeated vertical car bumps in the same direction (+Z) must be rejected
        val tBump = 10_000L
        assertEquals(
            ShakeSampleOutcome.PeakRecorded(1, 4),
            detector.recordAccelerationDetailed(0f, 0f, 44f, tBump)
        )
        assertEquals(
            ShakeSampleOutcome.SameDirectionRejected,
            detector.recordAccelerationDetailed(0f, 0f, 46f, tBump + 200L)
        )
        assertEquals(
            ShakeSampleOutcome.SameDirectionRejected,
            detector.recordAccelerationDetailed(0f, 0f, 45f, tBump + 400L)
        )
        assertEquals(1, detector.currentPeakCount(tBump + 420L))

        // 3. Free-fall drop followed by floor impact and bounces must be suppressed
        val tDrop = 20_000L
        assertEquals(
            ShakeSampleOutcome.DropSuppressed,
            detector.recordAccelerationDetailed(0.5f, 0.4f, 0.2f, tDrop) // < 3.5 m/s^2 free fall
        )
        assertTrue(detector.isDropSuppressed(tDrop + 200L))
        assertEquals(
            ShakeSampleOutcome.DropSuppressed,
            detector.recordAccelerationDetailed(50f, 0f, 0f, tDrop + 180L)
        )
        assertEquals(
            ShakeSampleOutcome.DropSuppressed,
            detector.recordAccelerationDetailed(-50f, 0f, 0f, tDrop + 360L)
        )
        assertEquals(0, detector.currentPeakCount(tDrop + 400L))

        // 4. Hard concrete impact (> 12g) without free-fall also triggers drop suppression
        val tImpact = 30_000L
        assertEquals(
            ShakeSampleOutcome.DropSuppressed,
            detector.recordAccelerationDetailed(150f, 0f, 0f, tImpact)
        )
        assertTrue(detector.isDropSuppressed(tImpact + 300L))

        // 5. Slow separate bumps (> 450ms apart) break chain and never trigger
        val tSlow = 40_000L
        assertFalse(detector.recordAcceleration(44f, 0f, 0f, tSlow))
        assertFalse(detector.recordAcceleration(-44f, 0f, 0f, tSlow + 600L))
        assertEquals(1, detector.currentPeakCount(tSlow + 620L))

        // 6. True 4-peak alternating back-and-forth wrist shake within cadence triggers cleanly
        val tShake = 50_000L
        assertEquals(
            ShakeSampleOutcome.PeakRecorded(1, 4),
            detector.recordAccelerationDetailed(44f, 0f, 0f, tShake)
        )
        // Ringing < 120ms is ignored
        assertEquals(
            ShakeSampleOutcome.Ignored,
            detector.recordAccelerationDetailed(-44f, 0f, 0f, tShake + 60L)
        )
        assertEquals(
            ShakeSampleOutcome.PeakRecorded(2, 4),
            detector.recordAccelerationDetailed(-45f, 0f, 0f, tShake + 200L)
        )
        assertEquals(
            ShakeSampleOutcome.PeakRecorded(3, 4),
            detector.recordAccelerationDetailed(45f, 0f, 0f, tShake + 400L)
        )
        assertEquals(
            ShakeSampleOutcome.Triggered,
            detector.recordAccelerationDetailed(-46f, 0f, 0f, tShake + 600L)
        )

        // 7. Cooldown prevents immediate second fire
        assertFalse(detector.recordAcceleration(45f, 0f, 0f, tShake + 850L))
        assertFalse(detector.recordAcceleration(-45f, 0f, 0f, tShake + 1_050L))
        assertFalse(detector.recordAcceleration(45f, 0f, 0f, tShake + 1_250L))
        assertFalse(detector.recordAcceleration(-45f, 0f, 0f, tShake + 1_450L))
    }

    @Test
    fun backupHealthStatusAccuratelyTracksUntestedHealthyAndFailedStates() {
        val now = System.currentTimeMillis()
        assertEquals(BackupHealthStatus.NEEDS_BACKUP, DmsPolicyConfig().backupHealthStatus)

        val exportedOnly = DmsPolicyConfig(lastBackupTimestamp = now)
        assertEquals(BackupHealthStatus.UNTESTED, exportedOnly.backupHealthStatus)

        val verified = exportedOnly.copy(
            lastBackupVerifiedTimestamp = now + 5_000L,
            lastBackupHealthPassed = true
        )
        assertEquals(BackupHealthStatus.HEALTHY, verified.backupHealthStatus)

        val newerBackupUntested = verified.copy(lastBackupTimestamp = now + 10_000L)
        assertEquals(BackupHealthStatus.UNTESTED, newerBackupUntested.backupHealthStatus)

        val failedCheck = verified.copy(
            lastBackupVerifiedTimestamp = now + 15_000L,
            lastBackupHealthPassed = false
        )
        assertEquals(BackupHealthStatus.FAILED, failedCheck.backupHealthStatus)
    }

    @Test
    fun vaultCryptoDestroysAuditKeyAndProvisionsFreshReplacement() {
        val provider = InMemoryTestKeyProvider()
        val crypto = VaultCryptoEngine(provider)

        val blob = crypto.encryptAuditDetail("SENSITIVE_EVENT")
        assertEquals("SENSITIVE_EVENT", crypto.decryptAuditDetail(blob.ciphertextBase64, blob.ivBase64))

        assertTrue(crypto.destroyAuditKey())
        crypto.ensureAuditKey()

        // New audit key cannot decrypt old audit ciphertext
        assertEquals(
            "[ENCRYPTED RECORD UNAVAILABLE]",
            crypto.decryptAuditDetail(blob.ciphertextBase64, blob.ivBase64),
        )
    }
}
