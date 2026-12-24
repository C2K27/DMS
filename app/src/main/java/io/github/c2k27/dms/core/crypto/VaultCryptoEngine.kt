package io.github.c2k27.dms.core.crypto

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedFileResult(
    val wrappedKeyBase64: String,
    val keyIvBase64: String,
    val fileIvBase64: String,
    val sha256Hex: String,
    val sizeBytes: Long,
    val cryptoFormatVersion: Int = VaultCryptoEngine.FORMAT_V1_LEGACY
)

data class RewrappedKeyResult(
    val wrappedKeyBase64: String,
    val keyIvBase64: String,
    val nextCryptoFormatVersion: Int
)

data class EncryptedBlob(
    val ciphertextBase64: String,
    val ivBase64: String
)

data class PinCredential(
    val saltBase64: String,
    val hashBase64: String
)

/**
 * Encryption Engine (core.crypto):
 * - Per-file AES-256-GCM DEK wrapped by epoch-versioned AndroidKeyStore master key (KEK)
 * - Authenticated Associated Data (AAD) binding item IDs to DEK wrap, file body, and metadata (v2)
 * - Atomic Master KEK epoch rotation with immediate unwrap verification
 * - In-memory volatile session key cleared via zeroization on lock/invalidation
 * - Constant-time PBKDF2-HMAC-SHA256 PIN verification
 * - Local audit record encryption via dedicated audit key
 */
class VaultCryptoEngine(
    private val keyStoreManager: VaultKeyProvider
) {
    companion object {
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12
        private const val PIN_PBKDF2_ITERATIONS = 120_000
        private const val PIN_KEY_BITS = 256

        const val FORMAT_V1_LEGACY = 1
        const val FORMAT_V2_AAD = 2
        const val FORMAT_V3_ROTATED_V1_BODY = 3

        fun dekWrapAad(itemId: String): ByteArray =
            "dms:v2:dek-wrap:$itemId".toByteArray(Charsets.UTF_8)

        fun fileBodyAad(itemId: String): ByteArray =
            "dms:v2:file-body:$itemId".toByteArray(Charsets.UTF_8)

        fun metadataAad(itemId: String): ByteArray =
            "dms:v2:meta:$itemId".toByteArray(Charsets.UTF_8)
    }

    private val secureRandom = SecureRandom()

    @Volatile
    private var activeSessionKey: ByteArray? = null

    @Volatile
    private var activeSessionId: String? = null

    @Synchronized
    fun startAuthenticatedSession(): String {
        clearSessionKeys()
        val keyBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val idBytes = ByteArray(8).also { secureRandom.nextBytes(it) }
        activeSessionKey = keyBytes
        val sessionId = idBytes.joinToString("") { "%02x".format(it) }
        activeSessionId = sessionId
        return sessionId
    }

    @Synchronized
    fun isSessionActive(): Boolean = activeSessionKey != null && activeSessionId != null

    @Synchronized
    fun currentSessionId(): String? = activeSessionId

    @Synchronized
    fun clearSessionKeys() {
        activeSessionKey?.let { Arrays.fill(it, 0.toByte()) }
        activeSessionKey = null
        activeSessionId = null
    }

    fun getActiveMasterKeyEpoch(): Int = keyStoreManager.getActiveMasterKeyEpoch()

    fun setActiveMasterKeyEpoch(epoch: Int) {
        keyStoreManager.setActiveMasterKeyEpoch(epoch)
    }

    fun prepareMasterKeyForEpoch(epoch: Int): SecretKey =
        keyStoreManager.getOrCreateVaultMasterKeyForEpoch(epoch)

    fun destroyMasterKeyForEpoch(epoch: Int): Boolean =
        keyStoreManager.destroyVaultMasterKeyForEpoch(epoch)

    fun getKeyBackingType(): KeyBackingType = keyStoreManager.getKeyBackingType()

    fun hasMasterKey(): Boolean = keyStoreManager.hasVaultMasterKey()

    fun ensureMasterKey(): SecretKey = keyStoreManager.getOrCreateVaultMasterKey()

    fun ensureAuditKey(): SecretKey = keyStoreManager.getOrCreateAuditKey()

    fun destroyMasterKey(): Boolean {
        clearSessionKeys()
        return keyStoreManager.destroyVaultMasterKey()
    }

    fun destroyAuditKey(): Boolean = keyStoreManager.destroyAuditKey()

    /**
     * Encrypts [inputStream] into [destinationFile] using a fresh per-file AES-256-GCM key,
     * wraps the per-file key with the active AndroidKeyStore master key, binds item-ID AAD when
     * [itemId] is provided (v2), and zeroizes raw key bytes.
     */
    fun encryptFileToVault(
        inputStream: InputStream,
        destinationFile: File,
        itemId: String? = null
    ): EncryptedFileResult {
        val masterKey = keyStoreManager.getOrCreateVaultMasterKey()
        val fileKeyGen = KeyGenerator.getInstance("AES").apply { init(256, secureRandom) }
        val fileKey = fileKeyGen.generateKey()
        val rawFileKeyBytes = fileKey.encoded
        val formatVersion = if (!itemId.isNullOrBlank()) FORMAT_V2_AAD else FORMAT_V1_LEGACY

        try {
            val wrapCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            wrapCipher.init(Cipher.ENCRYPT_MODE, masterKey)
            if (formatVersion == FORMAT_V2_AAD) {
                wrapCipher.updateAAD(dekWrapAad(itemId!!))
            }
            val wrappedKeyBytes = wrapCipher.doFinal(rawFileKeyBytes)
            val keyIv = wrapCipher.iv

            val fileIv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
            val fileCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            fileCipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(rawFileKeyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, fileIv)
            )
            if (formatVersion == FORMAT_V2_AAD) {
                fileCipher.updateAAD(fileBodyAad(itemId!!))
            }

            val sha256 = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L

            destinationFile.parentFile?.mkdirs()
            FileOutputStream(destinationFile).use { fos ->
                CipherOutputStream(fos, fileCipher).use { cos ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = inputStream.read(buffer)
                        if (read <= 0) break
                        sha256.update(buffer, 0, read)
                        cos.write(buffer, 0, read)
                        totalBytes += read
                    }
                    cos.flush()
                }
            }

            val digestHex = sha256.digest().joinToString("") { "%02x".format(it) }
            return EncryptedFileResult(
                wrappedKeyBase64 = Base64.getEncoder().encodeToString(wrappedKeyBytes),
                keyIvBase64 = Base64.getEncoder().encodeToString(keyIv),
                fileIvBase64 = Base64.getEncoder().encodeToString(fileIv),
                sha256Hex = digestHex,
                sizeBytes = totalBytes,
                cryptoFormatVersion = formatVersion
            )
        } finally {
            Arrays.fill(rawFileKeyBytes, 0.toByte())
        }
    }

    /**
     * Unwraps the dedicated per-file AES key via AndroidKeyStore and decrypts [sourceFile] into [outputStream].
     * Enforces item-ID AAD on v2/v3 items so wrapped keys or file blobs cannot be swapped across records.
     */
    fun decryptVaultFile(
        sourceFile: File,
        wrappedKeyBase64: String,
        keyIvBase64: String,
        fileIvBase64: String,
        outputStream: OutputStream,
        itemId: String? = null,
        cryptoFormatVersion: Int = FORMAT_V1_LEGACY
    ) {
        val masterKey = keyStoreManager.getVaultMasterKeyOrNull()
            ?: throw IllegalStateException("Vault master key is destroyed or unavailable.")

        val wrappedKey = Base64.getDecoder().decode(wrappedKeyBase64)
        val keyIv = Base64.getDecoder().decode(keyIvBase64)
        val fileIv = Base64.getDecoder().decode(fileIvBase64)

        val unwrapCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        unwrapCipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, keyIv))
        if (cryptoFormatVersion >= FORMAT_V2_AAD) {
            val boundId = itemId?.takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Item ID required to authenticate v2 wrapped key.")
            unwrapCipher.updateAAD(dekWrapAad(boundId))
        }
        val rawFileKey = unwrapCipher.doFinal(wrappedKey)

        try {
            val fileCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            fileCipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(rawFileKey, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, fileIv)
            )
            if (cryptoFormatVersion == FORMAT_V2_AAD) {
                val boundId = itemId?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("Item ID required to authenticate v2 file body.")
                fileCipher.updateAAD(fileBodyAad(boundId))
            }

            FileInputStream(sourceFile).use { fis ->
                CipherInputStream(fis, fileCipher).use { cis ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = cis.read(buffer)
                        if (read <= 0) break
                        outputStream.write(buffer, 0, read)
                    }
                    outputStream.flush()
                }
            }
        } finally {
            Arrays.fill(rawFileKey, 0.toByte())
        }
    }

    fun encryptVaultMetadata(plaintext: String, itemId: String? = null): EncryptedBlob {
        val key = keyStoreManager.getOrCreateVaultMasterKey()
        return encryptMetadataWithKey(key, plaintext, itemId)
    }

    fun decryptVaultMetadata(
        ciphertextBase64: String,
        ivBase64: String,
        itemId: String? = null,
        cryptoFormatVersion: Int = FORMAT_V1_LEGACY
    ): String? {
        return try {
            val key = keyStoreManager.getVaultMasterKeyOrNull() ?: return null
            val useAad = cryptoFormatVersion >= FORMAT_V2_AAD && !itemId.isNullOrBlank()
            decryptMetadataWithKey(key, ciphertextBase64, ivBase64, if (useAad) itemId else null)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Re-wraps a single file's DEK from [oldEpoch] to [newEpoch] with v2 item-ID AAD binding
     * and immediately verifies the re-wrapped ciphertext can be unwrapped by [newEpoch].
     * Legacy v1 file bodies remain untouched on disk and transition to [FORMAT_V3_ROTATED_V1_BODY].
     */
    fun rewrapDekBetweenEpochs(
        wrappedKeyBase64: String,
        keyIvBase64: String,
        itemId: String,
        currentCryptoFormatVersion: Int,
        oldEpoch: Int,
        newEpoch: Int
    ): RewrappedKeyResult {
        val oldKey = keyStoreManager.getVaultMasterKeyForEpochOrNull(oldEpoch)
            ?: throw IllegalStateException("Source master key epoch v$oldEpoch is unavailable.")
        val newKey = keyStoreManager.getOrCreateVaultMasterKeyForEpoch(newEpoch)

        val wrappedKey = Base64.getDecoder().decode(wrappedKeyBase64)
        val keyIv = Base64.getDecoder().decode(keyIvBase64)

        val unwrapOld = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        unwrapOld.init(Cipher.DECRYPT_MODE, oldKey, GCMParameterSpec(GCM_TAG_BITS, keyIv))
        if (currentCryptoFormatVersion >= FORMAT_V2_AAD) {
            unwrapOld.updateAAD(dekWrapAad(itemId))
        }
        val rawDek = unwrapOld.doFinal(wrappedKey)
        var verifiedDek: ByteArray? = null

        try {
            val wrapNew = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            wrapNew.init(Cipher.ENCRYPT_MODE, newKey)
            wrapNew.updateAAD(dekWrapAad(itemId))
            val newWrappedBytes = wrapNew.doFinal(rawDek)
            val newKeyIv = wrapNew.iv

            val verifyCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            verifyCipher.init(Cipher.DECRYPT_MODE, newKey, GCMParameterSpec(GCM_TAG_BITS, newKeyIv))
            verifyCipher.updateAAD(dekWrapAad(itemId))
            verifiedDek = verifyCipher.doFinal(newWrappedBytes)

            if (!MessageDigest.isEqual(rawDek, verifiedDek)) {
                throw IllegalStateException("Master key rotation DEK verification mismatch.")
            }

            val nextVersion = if (currentCryptoFormatVersion == FORMAT_V1_LEGACY) {
                FORMAT_V3_ROTATED_V1_BODY
            } else {
                currentCryptoFormatVersion
            }

            return RewrappedKeyResult(
                wrappedKeyBase64 = Base64.getEncoder().encodeToString(newWrappedBytes),
                keyIvBase64 = Base64.getEncoder().encodeToString(newKeyIv),
                nextCryptoFormatVersion = nextVersion
            )
        } finally {
            Arrays.fill(rawDek, 0.toByte())
            verifiedDek?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    /**
     * Re-encrypts a vault item's metadata JSON from [oldEpoch] to [newEpoch] with v2 item-ID AAD
     * and immediately verifies round-trip decryption under [newEpoch].
     */
    fun reencryptMetadataBetweenEpochs(
        ciphertextBase64: String,
        ivBase64: String,
        itemId: String,
        currentCryptoFormatVersion: Int,
        oldEpoch: Int,
        newEpoch: Int
    ): EncryptedBlob {
        val oldKey = keyStoreManager.getVaultMasterKeyForEpochOrNull(oldEpoch)
            ?: throw IllegalStateException("Source master key epoch v$oldEpoch is unavailable.")
        val newKey = keyStoreManager.getOrCreateVaultMasterKeyForEpoch(newEpoch)

        val oldAadId = if (currentCryptoFormatVersion >= FORMAT_V2_AAD) itemId else null
        val plaintext = decryptMetadataWithKey(oldKey, ciphertextBase64, ivBase64, oldAadId)
        val newBlob = encryptMetadataWithKey(newKey, plaintext, itemId)
        val verified = decryptMetadataWithKey(newKey, newBlob.ciphertextBase64, newBlob.ivBase64, itemId)
        if (verified != plaintext) {
            throw IllegalStateException("Master key rotation metadata verification mismatch.")
        }
        return newBlob
    }

    private fun encryptMetadataWithKey(key: SecretKey, plaintext: String, itemId: String?): EncryptedBlob {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        if (!itemId.isNullOrBlank()) {
            cipher.updateAAD(metadataAad(itemId))
        }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedBlob(
            ciphertextBase64 = Base64.getEncoder().encodeToString(ciphertext),
            ivBase64 = Base64.getEncoder().encodeToString(cipher.iv)
        )
    }

    private fun decryptMetadataWithKey(
        key: SecretKey,
        ciphertextBase64: String,
        ivBase64: String,
        itemIdForAad: String?
    ): String {
        val ciphertext = Base64.getDecoder().decode(ciphertextBase64)
        val iv = Base64.getDecoder().decode(ivBase64)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (!itemIdForAad.isNullOrBlank()) {
            cipher.updateAAD(metadataAad(itemIdForAad))
        }
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    fun encryptAuditDetail(plaintext: String): EncryptedBlob {
        val key = keyStoreManager.getOrCreateAuditKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedBlob(
            ciphertextBase64 = Base64.getEncoder().encodeToString(ciphertext),
            ivBase64 = Base64.getEncoder().encodeToString(cipher.iv)
        )
    }

    fun decryptAuditDetail(ciphertextBase64: String, ivBase64: String): String {
        return try {
            val key = keyStoreManager.getOrCreateAuditKey()
            val ciphertext = Base64.getDecoder().decode(ciphertextBase64)
            val iv = Base64.getDecoder().decode(ivBase64)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            "[ENCRYPTED RECORD UNAVAILABLE]"
        }
    }

    fun hashPin(pin: String): PinCredential {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hash = derivePinHash(pin, salt)
        return PinCredential(
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            hashBase64 = Base64.getEncoder().encodeToString(hash)
        )
    }

    fun verifyPin(pin: String, saltBase64: String, expectedHashBase64: String): Boolean {
        return try {
            val salt = Base64.getDecoder().decode(saltBase64)
            val expected = Base64.getDecoder().decode(expectedHashBase64)
            val actual = derivePinHash(pin, salt)
            val matches = MessageDigest.isEqual(actual, expected)
            Arrays.fill(actual, 0.toByte())
            matches
        } catch (_: Exception) {
            false
        }
    }

    fun generateKeyFingerprint(): String {
        val randomSeed = ByteArray(32).also { secureRandom.nextBytes(it) }
        return keyStoreManager.computeFingerprintHex(randomSeed)
    }

    private fun derivePinHash(pin: String, salt: ByteArray): ByteArray {
        val chars = pin.toCharArray()
        return try {
            val spec = PBEKeySpec(chars, salt, PIN_PBKDF2_ITERATIONS, PIN_KEY_BITS)
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            Arrays.fill(chars, '\u0000')
        }
    }
}
