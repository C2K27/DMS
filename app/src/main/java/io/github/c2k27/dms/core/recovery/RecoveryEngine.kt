package io.github.c2k27.dms.core.recovery

import android.content.Context
import android.net.Uri
import android.util.Base64
import io.github.c2k27.dms.core.audit.AuditEngine
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.core.storage.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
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
    val exportedAt: Long
)

data class BackupVerificationReport(
    val isValidFormat: Boolean,
    val sha256Matches: Boolean,
    val containerSha256: String,
    val fileCount: Int,
    val createdAt: Long,
    val message: String
)

data class RestoreTestReport(
    val success: Boolean,
    val verifiedFileCount: Int,
    val verifiedTotalBytes: Long,
    val containerSha256: String,
    val message: String
)

/**
 * Recovery Engine (core.recovery):
 * - Exports portable AES-256-GCM encrypted `.dmsvault` container files compatible with local
 *   storage and USB OTG external drives via Storage Access Framework.
 * - Generates 24-word + hex recovery keys.
 * - Verifies SHA-256 container integrity and runs non-destructive restoration tests without
 *   altering live vault data.
 */
class RecoveryEngine(
    private val context: Context,
    private val vaultRepository: VaultRepository,
    private val preferences: DmsPreferencesRepository,
    private val auditEngine: AuditEngine
) {
    companion object {
        private const val CONTAINER_FORMAT = "DMSVAULT_V1"
        private const val KDF_ALGO = "PBKDF2WithHmacSHA256"
        private const val KDF_ITERATIONS = 210_000
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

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
            return@withContext Result.failure(IllegalArgumentException("Recovery password must be at least 8 characters."))
        }
        try {
            val out = context.contentResolver.openOutputStream(destinationUri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open SAF export destination."))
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
                    actionTaken = "DMSVAULT_EXPORTED",
                    detail = "CONTAINER_EXPORT_OK · ITEMS=${report.fileCount}"
                )
                Result.success(report)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportEncryptedContainer(
        outputStream: OutputStream,
        recoveryPassword: String
    ): BackupExportReport = withContext(Dispatchers.IO) {
        val activeEntities = vaultRepository.getActiveEntitiesOnce()
        val filesArray = JSONArray()
        var totalBytes = 0L

        for (entity in activeEntities) {
            val item = vaultRepository.decryptMetadata(entity)
            val plainBytes = vaultRepository.decryptToBytes(entity)
            totalBytes += plainBytes.size
            val itemObj = JSONObject().apply {
                put("originalName", item.displayLabel)
                put("mimeType", item.mimeType)
                put("sizeBytes", plainBytes.size.toLong())
                put("sha256", sha256Hex(plainBytes))
                put("contentBase64", Base64.encodeToString(plainBytes, Base64.NO_WRAP))
            }
            Arrays.fill(plainBytes, 0.toByte())
            filesArray.put(itemObj)
        }

        val now = System.currentTimeMillis()
        val manifestJson = JSONObject().apply {
            put("version", 1)
            put("createdAt", now)
            put("fileCount", activeEntities.size)
            put("files", filesArray)
        }.toString().toByteArray(Charsets.UTF_8)

        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveKey(recoveryPassword, salt)

        val ciphertext = try {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(manifestJson)
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
            Arrays.fill(manifestJson, 0.toByte())
        }

        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        val containerSha256 = sha256Hex("$CONTAINER_FORMAT|$KDF_ITERATIONS|$saltB64|$ivB64|$ctB64".toByteArray(Charsets.UTF_8))

        val containerObj = JSONObject().apply {
            put("format", CONTAINER_FORMAT)
            put("kdf", KDF_ALGO)
            put("iterations", KDF_ITERATIONS)
            put("createdAt", now)
            put("fileCount", activeEntities.size)
            put("saltBase64", saltB64)
            put("ivBase64", ivB64)
            put("ciphertextBase64", ctB64)
            put("containerSha256", containerSha256)
        }

        outputStream.write(containerObj.toString(2).toByteArray(Charsets.UTF_8))
        outputStream.flush()

        BackupExportReport(
            fileCount = activeEntities.size,
            totalPayloadBytes = totalBytes,
            containerSha256 = containerSha256,
            exportedAt = now
        )
    }

    suspend fun verifyBackupIntegrityFromUri(uri: Uri): BackupVerificationReport = withContext(Dispatchers.IO) {
        try {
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
    }

    fun verifyBackupIntegrity(inputStream: InputStream): BackupVerificationReport {
        return try {
            val raw = inputStream.readBytes().toString(Charsets.UTF_8)
            val obj = JSONObject(raw)
            val format = obj.optString("format")
            if (format != CONTAINER_FORMAT) {
                return BackupVerificationReport(
                    isValidFormat = false,
                    sha256Matches = false,
                    containerSha256 = "",
                    fileCount = 0,
                    createdAt = 0L,
                    message = "Invalid container header (expected $CONTAINER_FORMAT)."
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
                    "SHA-256 container integrity VERIFIED (${obj.optInt("fileCount", 0)} file(s))."
                } else {
                    "INTEGRITY FAILURE: Container checksum mismatch — file may be corrupted or tampered."
                }
            )
        } catch (e: Exception) {
            BackupVerificationReport(
                isValidFormat = false,
                sha256Matches = false,
                containerSha256 = "",
                fileCount = 0,
                createdAt = 0L,
                message = "Malformed .dmsvault archive: ${e.message}"
            )
        }
    }

    /**
     * Non-destructive restoration test: verifies container SHA-256, derives AES-256 key,
     * validates AES-GCM authentication tag, and checks every embedded file checksum in memory
     * without touching live vault files or keys.
     */
    suspend fun runNonDestructiveRestoreTestFromUri(
        uri: Uri,
        recoveryPassword: String
    ): RestoreTestReport = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext RestoreTestReport(false, 0, 0L, "", "Unable to open selected .dmsvault file.")
            val report = stream.use { runNonDestructiveRestoreTest(it, recoveryPassword) }
            if (report.success) {
                preferences.updatePolicy { it.copy(lastRestoreTestTimestamp = System.currentTimeMillis()) }
                auditEngine.recordEvent(
                    eventCode = "BACKUP_RESTORE_TEST",
                    riskLevel = RiskLevel.LOW,
                    actionTaken = "NON_DESTRUCTIVE_VERIFIED",
                    detail = "Non-destructive restore test verified ${report.verifiedFileCount} file(s) (${report.verifiedTotalBytes} B)"
                )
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
        val raw = inputStream.readBytes().toString(Charsets.UTF_8)
        val obj = JSONObject(raw)
        val format = obj.optString("format")
        if (format != CONTAINER_FORMAT) {
            return RestoreTestReport(false, 0, 0L, "", "Unsupported container format.")
        }

        val iterations = obj.getInt("iterations")
        val saltB64 = obj.getString("saltBase64")
        val ivB64 = obj.getString("ivBase64")
        val ctB64 = obj.getString("ciphertextBase64")
        val expectedSha = obj.getString("containerSha256")
        val computedSha = sha256Hex("$format|$iterations|$saltB64|$ivB64|$ctB64".toByteArray(Charsets.UTF_8))

        if (!expectedSha.equals(computedSha, ignoreCase = true)) {
            return RestoreTestReport(false, 0, 0L, computedSha, "Container SHA-256 checksum mismatch.")
        }

        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val ct = Base64.decode(ctB64, Base64.NO_WRAP)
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
                "Decryption authentication failed. Verify recovery password."
            )
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }

        return try {
            val manifest = JSONObject(String(plainBytes, Charsets.UTF_8))
            val files = manifest.getJSONArray("files")
            var totalBytes = 0L
            for (i in 0 until files.length()) {
                val item = files.getJSONObject(i)
                val expectedItemSha = item.getString("sha256")
                val data = Base64.decode(item.getString("contentBase64"), Base64.NO_WRAP)
                val actualItemSha = sha256Hex(data)
                totalBytes += data.size
                Arrays.fill(data, 0.toByte())
                if (!expectedItemSha.equals(actualItemSha, ignoreCase = true)) {
                    return RestoreTestReport(
                        false,
                        i,
                        totalBytes,
                        computedSha,
                        "Inner file checksum mismatch for '${item.optString("originalName")}'."
                    )
                }
            }
            RestoreTestReport(
                success = true,
                verifiedFileCount = files.length(),
                verifiedTotalBytes = totalBytes,
                containerSha256 = computedSha,
                message = "Non-destructive restore test PASSED: ${files.length()} file(s) authenticated & verified. Live vault untouched."
            )
        } finally {
            Arrays.fill(plainBytes, 0.toByte())
        }
    }

    suspend fun restoreContainerIntoLiveVault(
        uri: Uri,
        recoveryPassword: String
    ): RestoreTestReport = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext RestoreTestReport(false, 0, 0L, "", "Unable to open selected .dmsvault file.")
            val raw = stream.use { it.readBytes().toString(Charsets.UTF_8) }
            val obj = JSONObject(raw)
            val format = obj.optString("format")
            if (format != CONTAINER_FORMAT) {
                return@withContext RestoreTestReport(false, 0, 0L, "", "Unsupported container format.")
            }

            val iterations = obj.getInt("iterations")
            val salt = Base64.decode(obj.getString("saltBase64"), Base64.NO_WRAP)
            val iv = Base64.decode(obj.getString("ivBase64"), Base64.NO_WRAP)
            val ct = Base64.decode(obj.getString("ciphertextBase64"), Base64.NO_WRAP)
            val keyBytes = deriveKey(recoveryPassword, salt, iterations)

            val plainBytes = try {
                val cipher = Cipher.getInstance(AES_GCM)
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.doFinal(ct)
            } catch (_: Exception) {
                return@withContext RestoreTestReport(false, 0, 0L, "", "Invalid recovery password or corrupted archive.")
            } finally {
                Arrays.fill(keyBytes, 0.toByte())
            }

            try {
                val manifest = JSONObject(String(plainBytes, Charsets.UTF_8))
                val files = manifest.getJSONArray("files")
                var restoredCount = 0
                var totalBytes = 0L
                for (i in 0 until files.length()) {
                    val item = files.getJSONObject(i)
                    val data = Base64.decode(item.getString("contentBase64"), Base64.NO_WRAP)
                    val res = vaultRepository.importDecryptedBytes(
                        originalName = item.getString("originalName"),
                        mimeType = item.optString("mimeType", "application/octet-stream"),
                        bytes = data
                    )
                    totalBytes += data.size
                    Arrays.fill(data, 0.toByte())
                    if (res.isSuccess) restoredCount++
                }
                auditEngine.recordEvent(
                    eventCode = "BACKUP_RESTORED",
                    riskLevel = RiskLevel.LOW,
                    actionTaken = "VAULT_RESTORED",
                    detail = "Restored $restoredCount file(s) into live encrypted vault from .dmsvault archive"
                )
                RestoreTestReport(
                    success = true,
                    verifiedFileCount = restoredCount,
                    verifiedTotalBytes = totalBytes,
                    containerSha256 = obj.optString("containerSha256"),
                    message = "Restored $restoredCount file(s) into the live encrypted vault."
                )
            } finally {
                Arrays.fill(plainBytes, 0.toByte())
            }
        } catch (e: Exception) {
            RestoreTestReport(false, 0, 0L, "", "Restore failed: ${e.message}")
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
