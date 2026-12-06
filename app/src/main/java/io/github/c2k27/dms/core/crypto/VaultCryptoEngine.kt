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
    val sizeBytes: Long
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
 * - Per-file AES-256-GCM DEK wrapped by AndroidKeyStore master key (KEK)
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

    fun getKeyBackingType(): KeyBackingType = keyStoreManager.getKeyBackingType()

    fun hasMasterKey(): Boolean = keyStoreManager.hasVaultMasterKey()

    fun ensureMasterKey(): SecretKey = keyStoreManager.getOrCreateVaultMasterKey()

    fun destroyMasterKey(): Boolean {
        clearSessionKeys()
        return keyStoreManager.destroyVaultMasterKey()
    }

    /**
     * Encrypts [inputStream] into [destinationFile] using a fresh per-file AES-256-GCM key,
     * wraps the per-file key with the AndroidKeyStore master key, and zeroizes raw key bytes.
     */
    fun encryptFileToVault(
        inputStream: InputStream,
        destinationFile: File
    ): EncryptedFileResult {
        val masterKey = keyStoreManager.getOrCreateVaultMasterKey()
        val fileKeyGen = KeyGenerator.getInstance("AES").apply { init(256, secureRandom) }
        val fileKey = fileKeyGen.generateKey()
        val rawFileKeyBytes = fileKey.encoded

        try {
            // Wrap per-file key with AndroidKeyStore master key
            val wrapCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            wrapCipher.init(Cipher.ENCRYPT_MODE, masterKey)
            val wrappedKeyBytes = wrapCipher.doFinal(rawFileKeyBytes)
            val keyIv = wrapCipher.iv

            // Encrypt file payload with per-file key
            val fileIv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
            val fileCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            fileCipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(rawFileKeyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, fileIv))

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
                sizeBytes = totalBytes
            )
        } finally {
            Arrays.fill(rawFileKeyBytes, 0.toByte())
        }
    }

    /**
     * Unwraps the dedicated per-file AES key via AndroidKeyStore and decrypts [sourceFile] into [outputStream].
     * Fails permanently if the master key was destroyed or wrapped key was erased.
     */
    fun decryptVaultFile(
        sourceFile: File,
        wrappedKeyBase64: String,
        keyIvBase64: String,
        fileIvBase64: String,
        outputStream: OutputStream
    ) {
        val masterKey = keyStoreManager.getVaultMasterKeyOrNull()
            ?: throw IllegalStateException("Vault master key is destroyed or unavailable.")

        val wrappedKey = Base64.getDecoder().decode(wrappedKeyBase64)
        val keyIv = Base64.getDecoder().decode(keyIvBase64)
        val fileIv = Base64.getDecoder().decode(fileIvBase64)

        val unwrapCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        unwrapCipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, keyIv))
        val rawFileKey = unwrapCipher.doFinal(wrappedKey)

        try {
            val fileCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            fileCipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(rawFileKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, fileIv))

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

    fun encryptVaultMetadata(plaintext: String): EncryptedBlob {
        val key = keyStoreManager.getOrCreateVaultMasterKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedBlob(
            ciphertextBase64 = Base64.getEncoder().encodeToString(ciphertext),
            ivBase64 = Base64.getEncoder().encodeToString(cipher.iv)
        )
    }

    fun decryptVaultMetadata(ciphertextBase64: String, ivBase64: String): String? {
        return try {
            val key = keyStoreManager.getVaultMasterKeyOrNull() ?: return null
            val ciphertext = Base64.getDecoder().decode(ciphertextBase64)
            val iv = Base64.getDecoder().decode(ivBase64)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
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
