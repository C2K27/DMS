package io.github.c2k27.dms.core.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory

enum class KeyBackingType(val label: String) {
    STRONGBOX("HARDWARE STRONGBOX"),
    TEE("TRUSTED EXECUTION ENV"),
    SOFTWARE("SOFTWARE KEYSTORE"),
    UNINITIALIZED("KEY DESTROYED / NONE")
}

interface VaultKeyProvider {
    fun getOrCreateVaultMasterKey(): SecretKey
    fun getVaultMasterKeyOrNull(): SecretKey?
    fun getOrCreateAuditKey(): SecretKey
    fun hasVaultMasterKey(): Boolean
    fun destroyVaultMasterKey(): Boolean
    fun getKeyBackingType(): KeyBackingType
    fun computeFingerprintHex(seed: ByteArray): String
}

class KeyStoreManager : VaultKeyProvider {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val VAULT_MASTER_KEY_ALIAS = "dms_vault_master_key_v1"
        const val AUDIT_LOG_KEY_ALIAS = "dms_audit_log_key_v1"
    }

    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply {
        load(null)
    }

    @Synchronized
    override fun getOrCreateVaultMasterKey(): SecretKey {
        return getKey(VAULT_MASTER_KEY_ALIAS) ?: generateAes256GcmKey(VAULT_MASTER_KEY_ALIAS)
    }

    @Synchronized
    override fun getVaultMasterKeyOrNull(): SecretKey? = getKey(VAULT_MASTER_KEY_ALIAS)

    @Synchronized
    override fun getOrCreateAuditKey(): SecretKey {
        return getKey(AUDIT_LOG_KEY_ALIAS) ?: generateAes256GcmKey(AUDIT_LOG_KEY_ALIAS)
    }

    @Synchronized
    override fun hasVaultMasterKey(): Boolean {
        return try {
            keyStore.containsAlias(VAULT_MASTER_KEY_ALIAS)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Cryptographic erasure primitive: destroys the AndroidKeyStore master key so all
     * wrapped per-file DEKs become permanently unrecoverable.
     */
    @Synchronized
    override fun destroyVaultMasterKey(): Boolean {
        return try {
            if (keyStore.containsAlias(VAULT_MASTER_KEY_ALIAS)) {
                keyStore.deleteEntry(VAULT_MASTER_KEY_ALIAS)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    override fun getKeyBackingType(): KeyBackingType {
        val key = getKey(VAULT_MASTER_KEY_ALIAS) ?: return KeyBackingType.UNINITIALIZED
        return try {
            val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
            val keyInfo = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (keyInfo.securityLevel) {
                    KeyProperties.SECURITY_LEVEL_STRONGBOX -> KeyBackingType.STRONGBOX
                    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> KeyBackingType.TEE
                    else -> KeyBackingType.SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                if (keyInfo.isInsideSecureHardware) KeyBackingType.TEE else KeyBackingType.SOFTWARE
            }
        } catch (_: Exception) {
            KeyBackingType.SOFTWARE
        }
    }

    override fun computeFingerprintHex(seed: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed)
        return digest.take(12).joinToString(":") { "%02X".format(it) }
    }

    private fun getKey(alias: String): SecretKey? {
        return try {
            if (keyStore.containsAlias(alias)) {
                keyStore.getKey(alias, null) as? SecretKey
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun generateAes256GcmKey(alias: String): SecretKey {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return buildAndGenerate(alias, strongBox = true)
            } catch (_: StrongBoxUnavailableException) {
                // Fall back to TEE / standard AndroidKeyStore hardware backing
            } catch (_: Exception) {
                // Some OEMs throw ProviderException when StrongBox is unavailable
            }
        }
        return buildAndGenerate(alias, strongBox = false)
    }

    private fun buildAndGenerate(alias: String, strongBox: Boolean): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }

        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }
}
