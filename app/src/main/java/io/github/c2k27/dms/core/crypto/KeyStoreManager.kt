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
    fun getActiveMasterKeyEpoch(): Int
    fun setActiveMasterKeyEpoch(epoch: Int)
    fun getOrCreateVaultMasterKey(): SecretKey
    fun getVaultMasterKeyOrNull(): SecretKey?
    fun getOrCreateVaultMasterKeyForEpoch(epoch: Int): SecretKey
    fun getVaultMasterKeyForEpochOrNull(epoch: Int): SecretKey?
    fun destroyVaultMasterKeyForEpoch(epoch: Int): Boolean
    fun getOrCreateAuditKey(): SecretKey
    fun destroyAuditKey(): Boolean
    fun hasVaultMasterKey(): Boolean
    fun destroyVaultMasterKey(): Boolean
    fun getKeyBackingType(): KeyBackingType
    fun computeFingerprintHex(seed: ByteArray): String
}

class KeyStoreManager : VaultKeyProvider {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val VAULT_MASTER_KEY_PREFIX = "dms_vault_master_key_v"
        const val VAULT_MASTER_KEY_ALIAS = "${VAULT_MASTER_KEY_PREFIX}1"
        const val AUDIT_LOG_KEY_ALIAS = "dms_audit_log_key_v1"

        fun aliasForEpoch(epoch: Int): String = "$VAULT_MASTER_KEY_PREFIX${epoch.coerceAtLeast(1)}"
    }

    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply {
        load(null)
    }

    @Volatile
    private var activeMasterKeyEpoch: Int = 1

    @Synchronized
    override fun getActiveMasterKeyEpoch(): Int = activeMasterKeyEpoch

    @Synchronized
    override fun setActiveMasterKeyEpoch(epoch: Int) {
        activeMasterKeyEpoch = epoch.coerceAtLeast(1)
    }

    @Synchronized
    override fun getOrCreateVaultMasterKey(): SecretKey {
        return getOrCreateVaultMasterKeyForEpoch(activeMasterKeyEpoch)
    }

    @Synchronized
    override fun getVaultMasterKeyOrNull(): SecretKey? {
        return getVaultMasterKeyForEpochOrNull(activeMasterKeyEpoch)
    }

    @Synchronized
    override fun getOrCreateVaultMasterKeyForEpoch(epoch: Int): SecretKey {
        val alias = aliasForEpoch(epoch)
        return getKey(alias) ?: generateAes256GcmKey(alias)
    }

    @Synchronized
    override fun getVaultMasterKeyForEpochOrNull(epoch: Int): SecretKey? {
        return getKey(aliasForEpoch(epoch))
    }

    @Synchronized
    override fun destroyVaultMasterKeyForEpoch(epoch: Int): Boolean {
        val alias = aliasForEpoch(epoch)
        return try {
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    override fun getOrCreateAuditKey(): SecretKey {
        return getKey(AUDIT_LOG_KEY_ALIAS) ?: generateAes256GcmKey(AUDIT_LOG_KEY_ALIAS)
    }

    @Synchronized
    override fun destroyAuditKey(): Boolean {
        return try {
            if (keyStore.containsAlias(AUDIT_LOG_KEY_ALIAS)) {
                keyStore.deleteEntry(AUDIT_LOG_KEY_ALIAS)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    override fun hasVaultMasterKey(): Boolean {
        val alias = aliasForEpoch(activeMasterKeyEpoch)
        return try {
            keyStore.containsAlias(alias)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Cryptographic erasure primitive: destroys the active AndroidKeyStore master key and
     * sweeps any residual epoch-versioned master keys so all wrapped per-file DEKs become
     * permanently unrecoverable.
     */
    @Synchronized
    override fun destroyVaultMasterKey(): Boolean {
        return try {
            val aliasesToDelete = mutableListOf<String>()
            val enumeration = keyStore.aliases()
            while (enumeration.hasMoreElements()) {
                val alias = enumeration.nextElement()
                if (alias.startsWith(VAULT_MASTER_KEY_PREFIX)) {
                    aliasesToDelete.add(alias)
                }
            }
            val activeAlias = aliasForEpoch(activeMasterKeyEpoch)
            if (!aliasesToDelete.contains(activeAlias) && keyStore.containsAlias(activeAlias)) {
                aliasesToDelete.add(activeAlias)
            }
            aliasesToDelete.forEach { alias ->
                if (keyStore.containsAlias(alias)) {
                    keyStore.deleteEntry(alias)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    override fun getKeyBackingType(): KeyBackingType {
        val key = getKey(aliasForEpoch(activeMasterKeyEpoch)) ?: return KeyBackingType.UNINITIALIZED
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
