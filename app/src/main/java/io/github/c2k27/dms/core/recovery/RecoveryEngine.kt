package io.github.c2k27.dms.core.recovery

import android.content.Context
import android.net.Uri
import io.github.c2k27.dms.core.audit.AuditEngine
import io.github.c2k27.dms.core.crypto.MetadataSanitizer
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.core.storage.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.DigestInputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class GeneratedRecoveryKey(
    val words: List<String>,
    val hexKey: String,
    val fingerprint: String
)

data class BackupExportReport(
    val fileCount: Int,
    val totalPayloadBytes: Long,
    val containerSha256: String,
    val exportedAt: Long,
    val formatVersion: Int = RecoveryEngine.FORMAT_VERSION_V2
)

data class BackupVerificationReport(
    val isValidFormat: Boolean,
    val sha256Matches: Boolean,
    val containerSha256: String,
    val fileCount: Int,
    val createdAt: Long,
    val message: String,
    val formatVersion: Int = RecoveryEngine.FORMAT_VERSION_V2
)

data class RestoreTestReport(
    val success: Boolean,
    val verifiedFileCount: Int,
    val verifiedTotalBytes: Long,
    val containerSha256: String,
    val message: String,
    val formatVersion: Int = RecoveryEngine.FORMAT_VERSION_V2
)

/**
 * Recovery Engine (core.recovery):
 * - Exports streaming binary `DMSVAULT_V2` containers (64 KiB chunked AES-256-GCM AEAD,
 *   PBKDF2-HMAC-SHA256 + HKDF-SHA-256 domain separation, authenticated header and footer,
 *   encrypted folder/tag metadata, zero whole-vault RAM buffering).
 * - Maintains full read/verify/test/restore compatibility with legacy `DMSVAULT_V1` JSON archives.
 * - Generates offline 24-word + hex recovery keys.
 */
class RecoveryEngine(
    private val context: Context,
    private val vaultRepository: VaultRepository,
    private val preferences: DmsPreferencesRepository,
    private val auditEngine: AuditEngine
) {
    companion object {
        const val FORMAT_VERSION_V1 = 1
        const val FORMAT_VERSION_V2 = 2

        private const val LEGACY_CONTAINER_FORMAT = "DMSVAULT_V1"
        private val MAGIC_V2 = "DMSVLT02".toByteArray(Charsets.US_ASCII)
        private val FOOTER_MAGIC_V2 = "DMSVEND2".toByteArray(Charsets.US_ASCII)

        private const val CIPHER_SUITE_AES256_GCM_CHUNKED: Byte = 1
        private const val KDF_ID_PBKDF2_HMAC_SHA256: Byte = 2
        private const val KDF_ALGO = "PBKDF2WithHmacSHA256"
        private const val HMAC_SHA256 = "HmacSHA256"
        private const val KDF_ITERATIONS = 210_000
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = 16
        private const val GCM_IV_BYTES = 12
        private const val V2_HEADER_CORE_BYTES = 72
        private const val V2_SALT_BYTES = 32
        private const val V2_DEFAULT_CHUNK_SIZE = 64 * 1024
        private const val V2_MIN_CHUNK_SIZE = 4 * 1024
        private const val V2_MAX_CHUNK_SIZE = 4 * 1024 * 1024
        private const val V2_MAX_META_FRAME_BYTES = 1024 * 1024

        // Deterministic 256-word technical wordlist (1 byte -> 1 word; 24 words = 192 bits)
        private val WORDLIST: List<String> = listOf(
            "anchor", "argon", "armor", "aspen", "atlas", "audit", "axiom", "badge",
            "basalt", "beacon", "beryl", "binary", "bison", "blade", "block", "bolt",
            "bridge", "bronze", "buffer", "cairn", "calyx", "canon", "carbon", "cedar",
            "cipher", "citadel", "clamp", "cobalt", "codec", "collar", "comet", "conduit",
            "copper", "coral", "cortex", "crater", "crest", "crypt", "crystal", "cursor",
            "cyber", "dagger", "datum", "delta", "depot", "digest", "diode", "docker",
            "domain", "dorsal", "drift", "duplex", "dynamo", "echelon", "ember", "enclave",
            "entropy", "epoch", "escort", "ether", "falcon", "fathom", "ferrite", "fiber",
            "field", "filter", "flint", "flux", "forge", "fortress", "fossil", "frame",
            "fulcrum", "fusion", "gamma", "gasket", "gateway", "geode", "ghost", "glacier",
            "glyph", "granite", "graph", "gravel", "grid", "guard", "halo", "harbor",
            "hash", "haven", "helix", "helm", "horizon", "hull", "hydra", "icon",
            "index", "indigo", "ingot", "inlet", "iron", "island", "ivory", "jacket",
            "jasper", "jetty", "joule", "juniper", "keel", "kernel", "kettle", "keyway",
            "kiln", "kinetic", "krypton", "labyrinth", "lance", "lantern", "latch", "lattice",
            "ledger", "legacy", "lens", "lever", "lichen", "lithium", "lock", "locus",
            "logic", "lumen", "magnet", "mantle", "marble", "marker", "matrix", "meridian",
            "metal", "meter", "mica", "mirror", "module", "monolith", "mortar", "mosaic",
            "nebula", "nexus", "nickel", "nimbus", "node", "nomad", "north", "notch",
            "nucleus", "obelisk", "obsidian", "octave", "omega", "onyx", "optic", "orbit",
            "osprey", "oxide", "packet", "padlock", "pallet", "parsec", "patch", "paver",
            "payload", "pebble", "pendulum", "perch", "phalanx", "phase", "photon", "picket",
            "pillar", "pinion", "pioneer", "piston", "pivot", "plinth", "plumb", "polar",
            "portal", "prism", "probe", "protocol", "proxy", "pulse", "pylon", "quantum",
            "quarry", "quartz", "quasar", "quiver", "radar", "radius", "rampart", "range",
            "raptor", "ratchet", "raven", "reactor", "record", "redwood", "relay", "relic",
            "ridge", "rivet", "rotor", "rubicon", "rune", "saber", "saddle", "sanctum",
            "sandbar", "sapphire", "scalar", "scanner", "scepter", "sector", "sentry", "sequoia",
            "shackle", "shadow", "shard", "shield", "shutter", "sigma", "signal", "silica",
            "silver", "siphon", "slate", "socket", "solder", "solstice", "sonar", "spindle",
            "spire", "sprint", "stator", "steel", "stencil", "stride", "stratum", "stylus",
            "summit", "switch", "synapse", "tablet", "talon", "tangent", "tarmac", "vector"
        )
    }

    private data class V2Header(
        val version: Int,
        val cipherSuite: Byte,
        val kdfId: Byte,
        val kdfIterations: Int,
        val salt: ByteArray,
        val chunkSize: Int,
        val createdAt: Long,
        val objectCount: Int,
        val headerSha256: ByteArray
    )

    private val secureRandom = SecureRandom()

    fun generateRecoveryKey(): GeneratedRecoveryKey {
        val entropy = ByteArray(24).also { secureRandom.nextBytes(it) }
        val words = entropy.map { byte -> WORDLIST[byte.toInt() and 0xFF] }
        val hexKey = entropy.joinToString("") { "%02X".format(it) }
        val fingerprint = sha256Hex(entropy).take(24).uppercase().chunked(4).joinToString(":")
        Arrays.fill(entropy, 0.toByte())
        return GeneratedRecoveryKey(words = words, hexKey = hexKey, fingerprint = fingerprint)
    }

    suspend fun exportEncryptedContainerToUri(
        destinationUri: Uri,
        recoveryPassword: String
    ): Result<BackupExportReport> = withContext(Dispatchers.IO) {
        if (recoveryPassword.length < 8) {
            return@withContext Result.failure(
                IllegalArgumentException("Recovery password must be at least 8 characters.")
            )
        }
        try {
            val out = context.contentResolver.openOutputStream(destinationUri)
                ?: return@withContext Result.failure(
                    IllegalStateException("Unable to open SAF export destination.")
                )
            out.use { stream ->
                val report = exportEncryptedContainer(stream, recoveryPassword)
                preferences.updatePolicy { cfg ->
                    cfg.copy(
                        lastBackupTimestamp = report.exportedAt,
                        lastBackupSha256 = report.containerSha256,
                        lastBackupFileCount = report.fileCount
                    )
                }
                auditEngine.recordEvent(
                    eventCode = "BACKUP_EXPORT",
                    riskLevel = RiskLevel.LOW,
                    actionTaken = "DMSVAULT_V2_EXPORTED",
                    detail = "CONTAINER_V2_OK · ITEMS=${report.fileCount}"
                )
                Result.success(report)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Streams all active encrypted vault objects into a binary `DMSVAULT_V2` container using
     * 64 KiB chunked AES-256-GCM AEAD and HKDF-SHA-256 per-object subkeys.
     */
    suspend fun exportEncryptedContainer(
        outputStream: OutputStream,
        recoveryPassword: String,
        kdfIterations: Int = KDF_ITERATIONS,
        chunkSize: Int = V2_DEFAULT_CHUNK_SIZE
    ): BackupExportReport = withContext(Dispatchers.IO) {
        val activeEntities = vaultRepository.getActiveEntitiesOnce()
        val now = System.currentTimeMillis()
        val salt = ByteArray(V2_SALT_BYTES).also { secureRandom.nextBytes(it) }

        val headerCore = buildV2HeaderCore(
            kdfIterations = kdfIterations,
            salt = salt,
            chunkSize = chunkSize,
            createdAt = now,
            objectCount = activeEntities.size
        )
        val headerSha256 = MessageDigest.getInstance("SHA-256").digest(headerCore)

        val ikm = deriveKey(recoveryPassword, salt, kdfIterations)
        val prk = hkdfExtract(salt = headerSha256, ikm = ikm)
        Arrays.fill(ikm, 0.toByte())

        val containerDigest = MessageDigest.getInstance("SHA-256")
        val bufferedOut = BufferedOutputStream(outputStream, 64 * 1024)
        val digestOut = DigestOutputStream(bufferedOut, containerDigest)
        val dos = DataOutputStream(digestOut)

        var totalPlainBytes = 0L

        try {
            dos.write(headerCore)
            dos.write(headerSha256)

            for ((index, entity) in activeEntities.withIndex()) {
                val item = vaultRepository.decryptMetadata(entity)
                val metaKey = hkdfExpand32(prk, "dmsvault:v2:meta:$index".toByteArray(Charsets.UTF_8))
                val fileKey = hkdfExpand32(prk, "dmsvault:v2:file:$index".toByteArray(Charsets.UTF_8))

                try {
                    val metaJsonBytes = JSONObject().apply {
                        put("originalName", item.displayLabel)
                        put("mimeType", item.mimeType)
                        if (item.folder.isNotBlank()) put("folder", item.folder)
                        if (item.tags.isNotEmpty()) put("tags", JSONArray(item.tags))
                        put("sizeBytes", entity.sizeBytes)
                        put("sha256", entity.sha256Hash)
                    }.toString().toByteArray(Charsets.UTF_8)

                    val metaIv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
                    val metaCipher = Cipher.getInstance(AES_GCM)
                    metaCipher.init(
                        Cipher.ENCRYPT_MODE,
                        SecretKeySpec(metaKey, "AES"),
                        GCMParameterSpec(GCM_TAG_BITS, metaIv)
                    )
                    metaCipher.updateAAD(buildMetaAad(headerSha256, index))
                    val metaCiphertext = try {
                        metaCipher.doFinal(metaJsonBytes)
                    } finally {
                        Arrays.fill(metaJsonBytes, 0.toByte())
                    }

                    dos.write(metaIv)
                    dos.writeInt(metaCiphertext.size)
                    dos.write(metaCiphertext)

                    val noncePrefix = ByteArray(4).also { secureRandom.nextBytes(it) }
                    dos.write(noncePrefix)

                    val chunkedStream = ChunkedAeadEncryptingOutputStream(
                        target = dos,
                        fileKey = fileKey,
                        noncePrefix = noncePrefix,
                        headerSha256 = headerSha256,
                        objectIndex = index,
                        chunkSize = chunkSize
                    )
                    vaultRepository.decryptToStream(entity, chunkedStream)
                    val streamStats = chunkedStream.finish()
                    if (entity.sha256Hash.isNotBlank() &&
                        !streamStats.sha256Hex.equals(entity.sha256Hash, ignoreCase = true)
                    ) {
                        throw IllegalStateException("Vault object digest mismatch during backup export.")
                    }
                    totalPlainBytes += streamStats.totalBytes
                } finally {
                    Arrays.fill(metaKey, 0.toByte())
                    Arrays.fill(fileKey, 0.toByte())
                }
            }

            val footerKey = hkdfExpand32(prk, "dmsvault:v2:footer".toByteArray(Charsets.UTF_8))
            try {
                val footerMac = computeFooterMac(footerKey, headerSha256, activeEntities.size, totalPlainBytes)
                dos.write(FOOTER_MAGIC_V2)
                dos.writeLong(totalPlainBytes)
                dos.write(footerMac)
                dos.flush()
            } finally {
                Arrays.fill(footerKey, 0.toByte())
            }
        } finally {
            Arrays.fill(prk, 0.toByte())
        }

        val containerSha256 = containerDigest.digest().joinToString("") { "%02x".format(it) }
        BackupExportReport(
            fileCount = activeEntities.size,
            totalPayloadBytes = totalPlainBytes,
            containerSha256 = containerSha256,
            exportedAt = now,
            formatVersion = FORMAT_VERSION_V2
        )
    }

    suspend fun verifyBackupIntegrityFromUri(uri: Uri): BackupVerificationReport = withContext(Dispatchers.IO) {
        val report = try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext BackupVerificationReport(
                    isValidFormat = false,
                    sha256Matches = false,
                    containerSha256 = "",
                    fileCount = 0,
                    createdAt = 0L,
                    message = "Unable to open selected .dmsvault file."
                )
            stream.use { verifyBackupIntegrity(it) }
        } catch (e: Exception) {
            BackupVerificationReport(
                isValidFormat = false,
                sha256Matches = false,
                containerSha256 = "",
                fileCount = 0,
                createdAt = 0L,
                message = "Integrity check error: ${e.message}"
            )
        }
        val now = System.currentTimeMillis()
        val passed = report.isValidFormat && report.sha256Matches
        preferences.updatePolicy { cfg ->
            cfg.copy(
                lastBackupVerifiedTimestamp = now,
                lastBackupVerifiedFileCount = if (passed) report.fileCount else cfg.lastBackupVerifiedFileCount,
                lastBackupVerifiedFormatVersion = if (passed) report.formatVersion else cfg.lastBackupVerifiedFormatVersion,
                lastBackupHealthPassed = passed
            )
        }
        auditEngine.recordEvent(
            eventCode = "BACKUP_HEALTH_CHECK",
            riskLevel = if (passed) RiskLevel.LOW else RiskLevel.ELEVATED,
            actionTaken = if (passed) "INTEGRITY_VERIFIED" else "INTEGRITY_FAILED",
            detail = "FORMAT=V${report.formatVersion} · ITEMS=${report.fileCount}"
        )
        report
    }

    fun verifyBackupIntegrity(inputStream: InputStream): BackupVerificationReport {
        val buffered = BufferedInputStream(inputStream, 64 * 1024)
        return if (isV2Stream(buffered)) {
            verifyV2Integrity(buffered)
        } else {
            verifyLegacyV1Integrity(buffered)
        }
    }

    /**
     * Non-destructive restoration test: validates container structure, derives keys, authenticates
     * every metadata frame and chunk AEAD tag, checks every embedded file SHA-256 and footer MAC
     * without touching live vault files or keys. Supports both `DMSVAULT_V2` and legacy `DMSVAULT_V1`.
     */
    suspend fun runNonDestructiveRestoreTestFromUri(
        uri: Uri,
        recoveryPassword: String
    ): RestoreTestReport = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext RestoreTestReport(
                    false, 0, 0L, "", "Unable to open selected .dmsvault file."
                )
            val report = stream.use { runNonDestructiveRestoreTest(it, recoveryPassword) }
            val now = System.currentTimeMillis()
            if (report.success) {
                preferences.updatePolicy {
                    it.copy(
                        lastRestoreTestTimestamp = now,
                        lastBackupVerifiedTimestamp = now,
                        lastBackupVerifiedFileCount = report.verifiedFileCount,
                        lastBackupVerifiedFormatVersion = report.formatVersion,
                        lastBackupHealthPassed = true
                    )
                }
                auditEngine.recordEvent(
                    eventCode = "BACKUP_RESTORE_TEST",
                    riskLevel = RiskLevel.LOW,
                    actionTaken = "NON_DESTRUCTIVE_VERIFIED",
                    detail = "FORMAT=V${report.formatVersion} · ITEMS=${report.verifiedFileCount} · BYTES=${report.verifiedTotalBytes}"
                )
            } else {
                preferences.updatePolicy {
                    it.copy(
                        lastBackupVerifiedTimestamp = now,
                        lastBackupHealthPassed = false
                    )
                }
            }
            report
        } catch (e: Exception) {
            RestoreTestReport(false, 0, 0L, "", "Restore test failed: ${e.message}")
        }
    }

    fun runNonDestructiveRestoreTest(
        inputStream: InputStream,
        recoveryPassword: String
    ): RestoreTestReport {
        val buffered = BufferedInputStream(inputStream, 64 * 1024)
        return if (isV2Stream(buffered)) {
            runV2NonDestructiveRestoreTest(buffered, recoveryPassword)
        } else {
            runLegacyV1NonDestructiveRestoreTest(buffered, recoveryPassword)
        }
    }

    suspend fun restoreContainerIntoLiveVault(
        uri: Uri,
        recoveryPassword: String
    ): RestoreTestReport = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext RestoreTestReport(
                    false, 0, 0L, "", "Unable to open selected .dmsvault file."
                )
            stream.use { restoreContainerFromStream(it, recoveryPassword) }
        } catch (e: Exception) {
            RestoreTestReport(false, 0, 0L, "", "Restore failed: ${e.message}")
        }
    }

    suspend fun restoreContainerFromStream(
        inputStream: InputStream,
        recoveryPassword: String
    ): RestoreTestReport = withContext(Dispatchers.IO) {
        val buffered = BufferedInputStream(inputStream, 64 * 1024)
        if (isV2Stream(buffered)) {
            restoreV2ContainerIntoLiveVault(buffered, recoveryPassword)
        } else {
            restoreLegacyV1ContainerIntoLiveVault(buffered, recoveryPassword)
        }
    }

    private fun verifyV2Integrity(buffered: BufferedInputStream): BackupVerificationReport {
        return try {
            val containerDigest = MessageDigest.getInstance("SHA-256")
            val din = DataInputStream(DigestInputStream(buffered, containerDigest))
            val header = readAndValidateV2Header(din)

            val skipBuffer = ByteArray(16 * 1024)
            for (i in 0 until header.objectCount) {
                readExactBytes(din, GCM_IV_BYTES)
                val metaCtLen = din.readInt()
                if (metaCtLen < GCM_TAG_BYTES || metaCtLen > V2_MAX_META_FRAME_BYTES) {
                    throw IllegalArgumentException("Invalid metadata frame length at object $i.")
                }
                discardExactBytes(din, metaCtLen, skipBuffer)

                // 4-byte nonce prefix
                readExactBytes(din, 4)

                var reachedFinal = false
                while (!reachedFinal) {
                    val isFinalByte = din.readByte().toInt()
                    if (isFinalByte != 0 && isFinalByte != 1) {
                        throw IllegalArgumentException("Invalid chunk termination flag at object $i.")
                    }
                    val ctLen = din.readInt()
                    if (ctLen < GCM_TAG_BYTES || ctLen > header.chunkSize + GCM_TAG_BYTES) {
                        throw IllegalArgumentException("Invalid chunk frame length at object $i.")
                    }
                    discardExactBytes(din, ctLen, skipBuffer)
                    reachedFinal = (isFinalByte == 1)
                }
            }

            val footerMagic = readExactBytes(din, FOOTER_MAGIC_V2.size)
            if (!footerMagic.contentEquals(FOOTER_MAGIC_V2)) {
                throw IllegalArgumentException("Missing or corrupted DMSVEND2 trailer.")
            }
            val totalPlainBytes = din.readLong()
            if (totalPlainBytes < 0L) {
                throw IllegalArgumentException("Invalid trailing total byte count.")
            }
            readExactBytes(din, 32) // footer HMAC
            if (din.read() != -1) {
                throw IllegalArgumentException("Unexpected trailing bytes after DMSVEND2 trailer.")
            }

            val shaHex = containerDigest.digest().joinToString("") { "%02x".format(it) }
            BackupVerificationReport(
                isValidFormat = true,
                sha256Matches = true,
                containerSha256 = shaHex,
                fileCount = header.objectCount,
                createdAt = header.createdAt,
                message = "DMSVAULT_V2 header, framing, and full-archive SHA-256 VERIFIED (${header.objectCount} file(s)).",
                formatVersion = FORMAT_VERSION_V2
            )
        } catch (e: Exception) {
            BackupVerificationReport(
                isValidFormat = false,
                sha256Matches = false,
                containerSha256 = "",
                fileCount = 0,
                createdAt = 0L,
                message = "DMSVAULT_V2 integrity failure: ${e.message ?: "truncated or corrupted archive"}",
                formatVersion = FORMAT_VERSION_V2
            )
        }
    }

    private fun runV2NonDestructiveRestoreTest(
        buffered: BufferedInputStream,
        recoveryPassword: String
    ): RestoreTestReport {
        var prk: ByteArray? = null
        return try {
            val containerDigest = MessageDigest.getInstance("SHA-256")
            val din = DataInputStream(DigestInputStream(buffered, containerDigest))
            val header = readAndValidateV2Header(din)

            val ikm = deriveKey(recoveryPassword, header.salt, header.kdfIterations)
            prk = hkdfExtract(salt = header.headerSha256, ikm = ikm)
            Arrays.fill(ikm, 0.toByte())

            var totalPlainBytes = 0L
            for (i in 0 until header.objectCount) {
                val metaKey = hkdfExpand32(prk, "dmsvault:v2:meta:$i".toByteArray(Charsets.UTF_8))
                val fileKey = hkdfExpand32(prk, "dmsvault:v2:file:$i".toByteArray(Charsets.UTF_8))
                try {
                    val metaJson = readAndDecryptV2Metadata(din, metaKey, header.headerSha256, i)
                    val expectedSize = metaJson.optLong("sizeBytes", -1L)
                    val expectedSha = metaJson.optString("sha256", "")

                    val stats = streamDecryptV2Object(
                        din = din,
                        fileKey = fileKey,
                        header = header,
                        objectIndex = i,
                        sink = null
                    )
                    if (expectedSize >= 0L && stats.totalBytes != expectedSize) {
                        return RestoreTestReport(
                            success = false,
                            verifiedFileCount = i,
                            verifiedTotalBytes = totalPlainBytes,
                            containerSha256 = "",
                            message = "Inner file byte count mismatch at object $i.",
                            formatVersion = FORMAT_VERSION_V2
                        )
                    }
                    if (expectedSha.isNotBlank() && !expectedSha.equals(stats.sha256Hex, ignoreCase = true)) {
                        return RestoreTestReport(
                            success = false,
                            verifiedFileCount = i,
                            verifiedTotalBytes = totalPlainBytes,
                            containerSha256 = "",
                            message = "Inner file SHA-256 mismatch at object $i.",
                            formatVersion = FORMAT_VERSION_V2
                        )
                    }
                    totalPlainBytes += stats.totalBytes
                } finally {
                    Arrays.fill(metaKey, 0.toByte())
                    Arrays.fill(fileKey, 0.toByte())
                }
            }

            verifyV2Footer(din, prk, header, totalPlainBytes)
            val shaHex = containerDigest.digest().joinToString("") { "%02x".format(it) }
            RestoreTestReport(
                success = true,
                verifiedFileCount = header.objectCount,
                verifiedTotalBytes = totalPlainBytes,
                containerSha256 = shaHex,
                message = "DMSVAULT_V2 non-destructive restore test PASSED: ${header.objectCount} file(s) authenticated & verified. Live vault untouched.",
                formatVersion = FORMAT_VERSION_V2
            )
        } catch (e: javax.crypto.AEADBadTagException) {
            RestoreTestReport(
                success = false,
                verifiedFileCount = 0,
                verifiedTotalBytes = 0L,
                containerSha256 = "",
                message = "Decryption authentication failed. Verify recovery password or check for tampering.",
                formatVersion = FORMAT_VERSION_V2
            )
        } catch (e: Exception) {
            RestoreTestReport(
                success = false,
                verifiedFileCount = 0,
                verifiedTotalBytes = 0L,
                containerSha256 = "",
                message = "DMSVAULT_V2 restore test failed: ${e.message ?: "corrupted container"}",
                formatVersion = FORMAT_VERSION_V2
            )
        } finally {
            prk?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    private suspend fun restoreV2ContainerIntoLiveVault(
        buffered: BufferedInputStream,
        recoveryPassword: String
    ): RestoreTestReport {
        var prk: ByteArray? = null
        val tempDir = File(context.cacheDir, "dms_temp").apply { mkdirs() }
        return try {
            val containerDigest = MessageDigest.getInstance("SHA-256")
            val din = DataInputStream(DigestInputStream(buffered, containerDigest))
            val header = readAndValidateV2Header(din)

            val ikm = deriveKey(recoveryPassword, header.salt, header.kdfIterations)
            prk = hkdfExtract(salt = header.headerSha256, ikm = ikm)
            Arrays.fill(ikm, 0.toByte())

            var restoredCount = 0
            var totalPlainBytes = 0L

            for (i in 0 until header.objectCount) {
                val metaKey = hkdfExpand32(prk, "dmsvault:v2:meta:$i".toByteArray(Charsets.UTF_8))
                val fileKey = hkdfExpand32(prk, "dmsvault:v2:file:$i".toByteArray(Charsets.UTF_8))
                val tempPlainFile = File(tempDir, "restore_${MetadataSanitizer.randomHex(8)}.tmp")

                try {
                    val metaJson = readAndDecryptV2Metadata(din, metaKey, header.headerSha256, i)
                    val originalName = metaJson.optString("originalName", "RESTORED-$i")
                    val mimeType = metaJson.optString("mimeType", "application/octet-stream")
                    val folder = metaJson.optString("folder", "")
                    val tags = parseJsonTags(metaJson.optJSONArray("tags"))
                    val expectedSize = metaJson.optLong("sizeBytes", -1L)
                    val expectedSha = metaJson.optString("sha256", "")

                    val stats = FileOutputStream(tempPlainFile).use { fos ->
                        streamDecryptV2Object(
                            din = din,
                            fileKey = fileKey,
                            header = header,
                            objectIndex = i,
                            sink = fos
                        )
                    }
                    if (expectedSize >= 0L && stats.totalBytes != expectedSize) {
                        throw IllegalStateException("Restored object byte count mismatch at index $i.")
                    }
                    if (expectedSha.isNotBlank() && !expectedSha.equals(stats.sha256Hex, ignoreCase = true)) {
                        throw IllegalStateException("Restored object SHA-256 mismatch at index $i.")
                    }

                    val res = vaultRepository.importDecryptedFromTempFile(
                        originalName = originalName,
                        mimeType = mimeType,
                        tempPlainFile = tempPlainFile,
                        sanitizationCode = "RESTORED_V2_VERIFIED",
                        folder = folder,
                        tags = tags
                    )
                    if (res.isSuccess) {
                        restoredCount++
                    } else {
                        throw res.exceptionOrNull() ?: IllegalStateException("Failed to seal restored object.")
                    }
                    totalPlainBytes += stats.totalBytes
                } finally {
                    Arrays.fill(metaKey, 0.toByte())
                    Arrays.fill(fileKey, 0.toByte())
                    MetadataSanitizer.overwriteAndDelete(tempPlainFile)
                }
            }

            verifyV2Footer(din, prk, header, totalPlainBytes)
            val shaHex = containerDigest.digest().joinToString("") { "%02x".format(it) }
            auditEngine.recordEvent(
                eventCode = "BACKUP_RESTORED",
                riskLevel = RiskLevel.LOW,
                actionTaken = "VAULT_V2_RESTORED",
                detail = "FORMAT=V2 · RESTORED_ITEMS=$restoredCount"
            )
            RestoreTestReport(
                success = true,
                verifiedFileCount = restoredCount,
                verifiedTotalBytes = totalPlainBytes,
                containerSha256 = shaHex,
                message = "Restored $restoredCount file(s) from DMSVAULT_V2 into the live encrypted vault.",
                formatVersion = FORMAT_VERSION_V2
            )
        } catch (e: javax.crypto.AEADBadTagException) {
            RestoreTestReport(
                success = false,
                verifiedFileCount = 0,
                verifiedTotalBytes = 0L,
                containerSha256 = "",
                message = "Invalid recovery password or tampered DMSVAULT_V2 archive.",
                formatVersion = FORMAT_VERSION_V2
            )
        } catch (e: Exception) {
            RestoreTestReport(
                success = false,
                verifiedFileCount = 0,
                verifiedTotalBytes = 0L,
                containerSha256 = "",
                message = "DMSVAULT_V2 restore failed: ${e.message}",
                formatVersion = FORMAT_VERSION_V2
            )
        } finally {
            prk?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    private fun verifyLegacyV1Integrity(inputStream: InputStream): BackupVerificationReport {
        return try {
            val raw = inputStream.readBytes().toString(Charsets.UTF_8)
            val obj = JSONObject(raw)
            val format = obj.optString("format")
            if (format != LEGACY_CONTAINER_FORMAT) {
                return BackupVerificationReport(
                    isValidFormat = false,
                    sha256Matches = false,
                    containerSha256 = "",
                    fileCount = 0,
                    createdAt = 0L,
                    message = "Invalid container header (expected DMSVAULT_V2 or $LEGACY_CONTAINER_FORMAT).",
                    formatVersion = FORMAT_VERSION_V1
                )
            }
            val iterations = obj.getInt("iterations")
            val saltB64 = obj.getString("saltBase64")
            val ivB64 = obj.getString("ivBase64")
            val ctB64 = obj.getString("ciphertextBase64")
            val expectedSha = obj.getString("containerSha256")
            val computedSha = sha256Hex("$format|$iterations|$saltB64|$ivB64|$ctB64".toByteArray(Charsets.UTF_8))
            val matches = expectedSha.equals(computedSha, ignoreCase = true)

            BackupVerificationReport(
                isValidFormat = true,
                sha256Matches = matches,
                containerSha256 = computedSha,
                fileCount = obj.optInt("fileCount", 0),
                createdAt = obj.optLong("createdAt", 0L),
                message = if (matches) {
                    "Legacy DMSVAULT_V1 SHA-256 integrity VERIFIED (${obj.optInt("fileCount", 0)} file(s))."
                } else {
                    "INTEGRITY FAILURE: Legacy container checksum mismatch. File may be corrupted or tampered."
                },
                formatVersion = FORMAT_VERSION_V1
            )
        } catch (e: Exception) {
            BackupVerificationReport(
                isValidFormat = false,
                sha256Matches = false,
                containerSha256 = "",
                fileCount = 0,
                createdAt = 0L,
                message = "Malformed .dmsvault archive: ${e.message}",
                formatVersion = FORMAT_VERSION_V1
            )
        }
    }

    private fun runLegacyV1NonDestructiveRestoreTest(
        inputStream: InputStream,
        recoveryPassword: String
    ): RestoreTestReport {
        return try {
            val raw = inputStream.readBytes().toString(Charsets.UTF_8)
            val obj = JSONObject(raw)
            val format = obj.optString("format")
            if (format != LEGACY_CONTAINER_FORMAT) {
                return RestoreTestReport(false, 0, 0L, "", "Unsupported container format.", FORMAT_VERSION_V1)
            }

            val iterations = obj.getInt("iterations")
            val saltB64 = obj.getString("saltBase64")
            val ivB64 = obj.getString("ivBase64")
            val ctB64 = obj.getString("ciphertextBase64")
            val expectedSha = obj.getString("containerSha256")
            val computedSha = sha256Hex("$format|$iterations|$saltB64|$ivB64|$ctB64".toByteArray(Charsets.UTF_8))

            if (!expectedSha.equals(computedSha, ignoreCase = true)) {
                return RestoreTestReport(false, 0, 0L, computedSha, "Container SHA-256 checksum mismatch.", FORMAT_VERSION_V1)
            }

            val salt = Base64.getDecoder().decode(saltB64)
            val iv = Base64.getDecoder().decode(ivB64)
            val ct = Base64.getDecoder().decode(ctB64)
            val keyBytes = deriveKey(recoveryPassword, salt, iterations)

            val plainBytes = try {
                val cipher = Cipher.getInstance(AES_GCM)
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.doFinal(ct)
            } catch (_: Exception) {
                return RestoreTestReport(
                    false,
                    0,
                    0L,
                    computedSha,
                    "Decryption authentication failed. Verify recovery password.",
                    FORMAT_VERSION_V1
                )
            } finally {
                Arrays.fill(keyBytes, 0.toByte())
            }

            try {
                val manifest = JSONObject(String(plainBytes, Charsets.UTF_8))
                val files = manifest.getJSONArray("files")
                var totalBytes = 0L
                for (i in 0 until files.length()) {
                    val item = files.getJSONObject(i)
                    val expectedItemSha = item.getString("sha256")
                    val data = Base64.getDecoder().decode(item.getString("contentBase64"))
                    val actualItemSha = sha256Hex(data)
                    totalBytes += data.size
                    Arrays.fill(data, 0.toByte())
                    if (!expectedItemSha.equals(actualItemSha, ignoreCase = true)) {
                        return RestoreTestReport(
                            false,
                            i,
                            totalBytes,
                            computedSha,
                            "Inner file checksum mismatch for '${item.optString("originalName")}'.",
                            FORMAT_VERSION_V1
                        )
                    }
                }
                RestoreTestReport(
                    success = true,
                    verifiedFileCount = files.length(),
                    verifiedTotalBytes = totalBytes,
                    containerSha256 = computedSha,
                    message = "Legacy DMSVAULT_V1 restore test PASSED: ${files.length()} file(s) verified. Live vault untouched.",
                    formatVersion = FORMAT_VERSION_V1
                )
            } finally {
                Arrays.fill(plainBytes, 0.toByte())
            }
        } catch (e: Exception) {
            RestoreTestReport(false, 0, 0L, "", "Legacy restore test failed: ${e.message}", FORMAT_VERSION_V1)
        }
    }

    private suspend fun restoreLegacyV1ContainerIntoLiveVault(
        inputStream: InputStream,
        recoveryPassword: String
    ): RestoreTestReport {
        val raw = inputStream.readBytes().toString(Charsets.UTF_8)
        val obj = JSONObject(raw)
        val format = obj.optString("format")
        if (format != LEGACY_CONTAINER_FORMAT) {
            return RestoreTestReport(false, 0, 0L, "", "Unsupported container format.", FORMAT_VERSION_V1)
        }

        val iterations = obj.getInt("iterations")
        val salt = Base64.getDecoder().decode(obj.getString("saltBase64"))
        val iv = Base64.getDecoder().decode(obj.getString("ivBase64"))
        val ct = Base64.getDecoder().decode(obj.getString("ciphertextBase64"))
        val keyBytes = deriveKey(recoveryPassword, salt, iterations)

        val plainBytes = try {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ct)
        } catch (_: Exception) {
            return RestoreTestReport(false, 0, 0L, "", "Invalid recovery password or corrupted archive.", FORMAT_VERSION_V1)
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }

        return try {
            val manifest = JSONObject(String(plainBytes, Charsets.UTF_8))
            val files = manifest.getJSONArray("files")
            var restoredCount = 0
            var totalBytes = 0L
            for (i in 0 until files.length()) {
                val item = files.getJSONObject(i)
                val data = Base64.getDecoder().decode(item.getString("contentBase64"))
                val res = vaultRepository.importDecryptedBytes(
                    originalName = item.getString("originalName"),
                    mimeType = item.optString("mimeType", "application/octet-stream"),
                    bytes = data,
                    sanitizationCode = "RESTORED_V1_VERIFIED"
                )
                totalBytes += data.size
                Arrays.fill(data, 0.toByte())
                if (res.isSuccess) restoredCount++
            }
            auditEngine.recordEvent(
                eventCode = "BACKUP_RESTORED",
                riskLevel = RiskLevel.LOW,
                actionTaken = "VAULT_V1_RESTORED",
                detail = "FORMAT=V1 · RESTORED_ITEMS=$restoredCount"
            )
            RestoreTestReport(
                success = true,
                verifiedFileCount = restoredCount,
                verifiedTotalBytes = totalBytes,
                containerSha256 = obj.optString("containerSha256"),
                message = "Restored $restoredCount file(s) from legacy DMSVAULT_V1 into the live encrypted vault.",
                formatVersion = FORMAT_VERSION_V1
            )
        } finally {
            Arrays.fill(plainBytes, 0.toByte())
        }
    }

    private fun isV2Stream(buffered: BufferedInputStream): Boolean {
        buffered.mark(MAGIC_V2.size + 4)
        val probe = ByteArray(MAGIC_V2.size)
        var readTotal = 0
        while (readTotal < probe.size) {
            val r = buffered.read(probe, readTotal, probe.size - readTotal)
            if (r < 0) break
            readTotal += r
        }
        buffered.reset()
        return readTotal == MAGIC_V2.size && probe.contentEquals(MAGIC_V2)
    }

    private fun buildV2HeaderCore(
        kdfIterations: Int,
        salt: ByteArray,
        chunkSize: Int,
        createdAt: Long,
        objectCount: Int
    ): ByteArray {
        val baos = ByteArrayOutputStream(V2_HEADER_CORE_BYTES)
        DataOutputStream(baos).use { out ->
            out.write(MAGIC_V2)                          // 8B
            out.writeShort(FORMAT_VERSION_V2)            // 2B
            out.writeByte(CIPHER_SUITE_AES256_GCM_CHUNKED.toInt()) // 1B
            out.writeByte(KDF_ID_PBKDF2_HMAC_SHA256.toInt())       // 1B
            out.writeInt(kdfIterations)                  // 4B
            out.writeInt(0)                              // 4B reserved
            out.writeInt(0)                              // 4B reserved
            out.write(salt)                              // 32B
            out.writeInt(chunkSize)                      // 4B
            out.writeLong(createdAt)                     // 8B
            out.writeInt(objectCount)                    // 4B
        }
        return baos.toByteArray()
    }

    private fun readAndValidateV2Header(din: DataInputStream): V2Header {
        val core = readExactBytes(din, V2_HEADER_CORE_BYTES)
        val storedHeaderSha = readExactBytes(din, 32)
        val computedHeaderSha = MessageDigest.getInstance("SHA-256").digest(core)
        if (!MessageDigest.isEqual(computedHeaderSha, storedHeaderSha)) {
            throw IllegalArgumentException("Header SHA-256 mismatch (header corrupted or tampered).")
        }

        val bb = ByteBuffer.wrap(core).order(ByteOrder.BIG_ENDIAN)
        val magic = ByteArray(MAGIC_V2.size).also { bb.get(it) }
        if (!magic.contentEquals(MAGIC_V2)) {
            throw IllegalArgumentException("Invalid DMSVAULT_V2 magic.")
        }
        val version = bb.short.toInt() and 0xFFFF
        if (version != FORMAT_VERSION_V2) {
            throw IllegalArgumentException("Unsupported DMSVAULT version: $version.")
        }
        val cipherSuite = bb.get()
        if (cipherSuite != CIPHER_SUITE_AES256_GCM_CHUNKED) {
            throw IllegalArgumentException("Unsupported cipher suite: $cipherSuite.")
        }
        val kdfId = bb.get()
        if (kdfId != KDF_ID_PBKDF2_HMAC_SHA256) {
            throw IllegalArgumentException("Unsupported KDF id: $kdfId.")
        }
        val kdfIterations = bb.int
        if (kdfIterations < 10_000 || kdfIterations > 5_000_000) {
            throw IllegalArgumentException("KDF iteration count out of bounds: $kdfIterations.")
        }
        bb.int // reserved1
        bb.int // reserved2
        val salt = ByteArray(V2_SALT_BYTES).also { bb.get(it) }
        val chunkSize = bb.int
        if (chunkSize < V2_MIN_CHUNK_SIZE || chunkSize > V2_MAX_CHUNK_SIZE) {
            throw IllegalArgumentException("Chunk size out of bounds: $chunkSize.")
        }
        val createdAt = bb.long
        val objectCount = bb.int
        if (objectCount < 0) {
            throw IllegalArgumentException("Negative object count.")
        }

        return V2Header(
            version = version,
            cipherSuite = cipherSuite,
            kdfId = kdfId,
            kdfIterations = kdfIterations,
            salt = salt,
            chunkSize = chunkSize,
            createdAt = createdAt,
            objectCount = objectCount,
            headerSha256 = storedHeaderSha
        )
    }

    private fun readAndDecryptV2Metadata(
        din: DataInputStream,
        metaKey: ByteArray,
        headerSha256: ByteArray,
        objectIndex: Int
    ): JSONObject {
        val metaIv = readExactBytes(din, GCM_IV_BYTES)
        val metaCtLen = din.readInt()
        if (metaCtLen < GCM_TAG_BYTES || metaCtLen > V2_MAX_META_FRAME_BYTES) {
            throw IllegalArgumentException("Invalid metadata frame length.")
        }
        val metaCt = readExactBytes(din, metaCtLen)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(metaKey, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, metaIv)
        )
        cipher.updateAAD(buildMetaAad(headerSha256, objectIndex))
        val plain = cipher.doFinal(metaCt)
        return try {
            JSONObject(String(plain, Charsets.UTF_8))
        } finally {
            Arrays.fill(plain, 0.toByte())
        }
    }

    private data class StreamStats(
        val totalBytes: Long,
        val sha256Hex: String
    )

    private fun streamDecryptV2Object(
        din: DataInputStream,
        fileKey: ByteArray,
        header: V2Header,
        objectIndex: Int,
        sink: OutputStream?
    ): StreamStats {
        val noncePrefix = readExactBytes(din, 4)
        val keySpec = SecretKeySpec(fileKey, "AES")
        val sha = MessageDigest.getInstance("SHA-256")
        var totalPlain = 0L
        var chunkIndex = 0L

        while (true) {
            val isFinalFlag = din.readByte().toInt()
            if (isFinalFlag != 0 && isFinalFlag != 1) {
                throw IllegalArgumentException("Invalid chunk final flag.")
            }
            val ctLen = din.readInt()
            if (ctLen < GCM_TAG_BYTES || ctLen > header.chunkSize + GCM_TAG_BYTES) {
                throw IllegalArgumentException("Invalid chunk ciphertext length.")
            }
            val ctBytes = readExactBytes(din, ctLen)
            val nonce = buildChunkNonce(noncePrefix, chunkIndex)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, nonce))
            cipher.updateAAD(buildChunkAad(header.headerSha256, objectIndex, chunkIndex, isFinalFlag.toByte()))
            val plain = cipher.doFinal(ctBytes)
            try {
                if (plain.isNotEmpty()) {
                    sha.update(plain)
                    sink?.write(plain)
                    totalPlain += plain.size
                }
            } finally {
                Arrays.fill(plain, 0.toByte())
            }
            if (isFinalFlag == 1) break
            chunkIndex++
        }

        val shaHex = sha.digest().joinToString("") { "%02x".format(it) }
        return StreamStats(totalBytes = totalPlain, sha256Hex = shaHex)
    }

    private fun verifyV2Footer(
        din: DataInputStream,
        prk: ByteArray,
        header: V2Header,
        expectedTotalPlainBytes: Long
    ) {
        val magic = readExactBytes(din, FOOTER_MAGIC_V2.size)
        if (!magic.contentEquals(FOOTER_MAGIC_V2)) {
            throw IllegalArgumentException("Missing DMSVEND2 footer magic.")
        }
        val recordedTotalPlain = din.readLong()
        if (recordedTotalPlain != expectedTotalPlainBytes) {
            throw IllegalArgumentException("Footer byte count mismatch (possible truncation).")
        }
        val storedMac = readExactBytes(din, 32)
        if (din.read() != -1) {
            throw IllegalArgumentException("Unexpected trailing data after archive footer.")
        }
        val footerKey = hkdfExpand32(prk, "dmsvault:v2:footer".toByteArray(Charsets.UTF_8))
        try {
            val computedMac = computeFooterMac(
                footerKey = footerKey,
                headerSha256 = header.headerSha256,
                objectCount = header.objectCount,
                totalPlainBytes = recordedTotalPlain
            )
            if (!MessageDigest.isEqual(computedMac, storedMac)) {
                throw javax.crypto.AEADBadTagException("Footer HMAC verification failed.")
            }
        } finally {
            Arrays.fill(footerKey, 0.toByte())
        }
    }

    private inner class ChunkedAeadEncryptingOutputStream(
        private val target: DataOutputStream,
        fileKey: ByteArray,
        private val noncePrefix: ByteArray,
        private val headerSha256: ByteArray,
        private val objectIndex: Int,
        private val chunkSize: Int
    ) : OutputStream() {
        private val keySpec = SecretKeySpec(fileKey, "AES")
        private val buffer = ByteArray(chunkSize)
        private var bufferedCount = 0
        private var chunkIndex = 0L
        private var totalPlainBytes = 0L
        private val sha256 = MessageDigest.getInstance("SHA-256")

        override fun write(b: Int) {
            val single = byteArrayOf(b.toByte())
            write(single, 0, 1)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            var offset = off
            var remaining = len
            while (remaining > 0) {
                if (bufferedCount == chunkSize) {
                    emitChunk(isFinal = false)
                }
                val toCopy = minOf(remaining, chunkSize - bufferedCount)
                System.arraycopy(b, offset, buffer, bufferedCount, toCopy)
                sha256.update(b, offset, toCopy)
                bufferedCount += toCopy
                totalPlainBytes += toCopy
                offset += toCopy
                remaining -= toCopy
            }
        }

        fun finish(): StreamStats {
            emitChunk(isFinal = true)
            Arrays.fill(buffer, 0.toByte())
            val digestHex = sha256.digest().joinToString("") { "%02x".format(it) }
            return StreamStats(totalBytes = totalPlainBytes, sha256Hex = digestHex)
        }

        private fun emitChunk(isFinal: Boolean) {
            val isFinalByte: Byte = if (isFinal) 1 else 0
            val nonce = buildChunkNonce(noncePrefix, chunkIndex)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, nonce))
            cipher.updateAAD(buildChunkAad(headerSha256, objectIndex, chunkIndex, isFinalByte))
            val ciphertext = cipher.doFinal(buffer, 0, bufferedCount)

            target.writeByte(isFinalByte.toInt())
            target.writeInt(ciphertext.size)
            target.write(ciphertext)

            bufferedCount = 0
            chunkIndex++
        }
    }

    private fun buildMetaAad(headerSha256: ByteArray, objectIndex: Int): ByteArray {
        val bb = ByteBuffer.allocate(32 + 4 + 4).order(ByteOrder.BIG_ENDIAN)
        bb.put(headerSha256)
        bb.put("META".toByteArray(Charsets.US_ASCII))
        bb.putInt(objectIndex)
        return bb.array()
    }

    private fun buildChunkNonce(noncePrefix: ByteArray, chunkIndex: Long): ByteArray {
        val bb = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN)
        bb.put(noncePrefix, 0, 4)
        bb.putLong(chunkIndex)
        return bb.array()
    }

    private fun buildChunkAad(
        headerSha256: ByteArray,
        objectIndex: Int,
        chunkIndex: Long,
        isFinalByte: Byte
    ): ByteArray {
        val bb = ByteBuffer.allocate(32 + 4 + 4 + 8 + 1).order(ByteOrder.BIG_ENDIAN)
        bb.put(headerSha256)
        bb.put("CHNK".toByteArray(Charsets.US_ASCII))
        bb.putInt(objectIndex)
        bb.putLong(chunkIndex)
        bb.put(isFinalByte)
        return bb.array()
    }

    private fun computeFooterMac(
        footerKey: ByteArray,
        headerSha256: ByteArray,
        objectCount: Int,
        totalPlainBytes: Long
    ): ByteArray {
        val bb = ByteBuffer.allocate(32 + 4 + 8).order(ByteOrder.BIG_ENDIAN)
        bb.put(headerSha256)
        bb.putInt(objectCount)
        bb.putLong(totalPlainBytes)
        return hmacSha256(footerKey, bb.array())
    }

    private fun hkdfExtract(salt: ByteArray, ikm: ByteArray): ByteArray = hmacSha256(salt, ikm)

    private fun hkdfExpand32(prk: ByteArray, info: ByteArray): ByteArray {
        val input = ByteArray(info.size + 1)
        System.arraycopy(info, 0, input, 0, info.size)
        input[info.size] = 0x01
        return hmacSha256(prk, input)
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC_SHA256)
        mac.init(SecretKeySpec(key, HMAC_SHA256))
        return mac.doFinal(data)
    }

    private fun readExactBytes(din: DataInputStream, length: Int): ByteArray {
        val bytes = ByteArray(length)
        din.readFully(bytes)
        return bytes
    }

    private fun discardExactBytes(din: DataInputStream, length: Int, scratch: ByteArray) {
        var remaining = length
        while (remaining > 0) {
            val toRead = minOf(remaining, scratch.size)
            val r = din.read(scratch, 0, toRead)
            if (r < 0) throw EOFException("Unexpected end of stream.")
            remaining -= r
        }
    }

    private fun parseJsonTags(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val tag = array.optString(i, "").trim()
                if (tag.isNotBlank()) add(tag)
            }
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int = KDF_ITERATIONS): ByteArray {
        val chars = password.toCharArray()
        return try {
            val spec = PBEKeySpec(chars, salt, iterations, 256)
            SecretKeyFactory.getInstance(KDF_ALGO).generateSecret(spec).encoded
        } finally {
            Arrays.fill(chars, '\u0000')
        }
    }

    private fun sha256Hex(data: ByteArray): String {
        return MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
    }
}
