package dev.pixeldeck.client.data

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores persistent pairing credentials encrypted at rest via hardware-backed Android Keystore (AES-256-GCM),
 * and tracks the TOFU-pinned macOS server ECDSA fingerprint to prevent MITM session hijacking.
 */
class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("pixeldeck_auth_prefs", Context.MODE_PRIVATE)

    init {
        migrateLegacyPlaintextTokenIfNeeded()
    }

    var authToken: String?
        get() {
            val blob = prefs.getString(KEY_ENCRYPTED_TOKEN, null) ?: return null
            return decryptWithKeystore(blob)
        }
        set(value) {
            prefs.edit().apply {
                remove(KEY_LEGACY_TOKEN)
                if (value.isNullOrBlank()) {
                    remove(KEY_ENCRYPTED_TOKEN)
                } else {
                    val encrypted = encryptWithKeystore(value)
                    if (encrypted != null) {
                        putString(KEY_ENCRYPTED_TOKEN, encrypted)
                    }
                }
            }.apply()
        }

    var pinnedServerFingerprint: String?
        get() = prefs.getString(KEY_SERVER_FINGERPRINT, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_SERVER_FINGERPRINT)
                else putString(KEY_SERVER_FINGERPRINT, value)
            }.apply()
        }

    var lastHost: String?
        get() = prefs.getString(KEY_LAST_HOST, null)
        set(value) {
            prefs.edit().putString(KEY_LAST_HOST, value).apply()
        }

    var lastPort: Int
        get() = prefs.getInt(KEY_LAST_PORT, 8765)
        set(value) {
            prefs.edit().putInt(KEY_LAST_PORT, value).apply()
        }

    fun clearPairing() {
        prefs.edit()
            .remove(KEY_LEGACY_TOKEN)
            .remove(KEY_ENCRYPTED_TOKEN)
            .remove(KEY_SERVER_FINGERPRINT)
            .apply()
    }

    val deviceDisplayName: String
        get() {
            val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
            val model = Build.MODEL.orEmpty()
            return if (model.startsWith(manufacturer, ignoreCase = true)) {
                model
            } else {
                "$manufacturer $model".trim().ifEmpty { "Android Pixel" }
            }
        }

    private fun migrateLegacyPlaintextTokenIfNeeded() {
        val legacy = prefs.getString(KEY_LEGACY_TOKEN, null)
        if (!legacy.isNullOrBlank()) {
            authToken = legacy
            prefs.edit().remove(KEY_LEGACY_TOKEN).apply()
        }
    }

    private fun getOrCreateSecretKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return@runCatching existing.secretKey

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        keyGen.generateKey()
    }.getOrNull()

    private fun encryptWithKeystore(plaintext: String): String? = runCatching {
        val key = getOrCreateSecretKey() ?: return@runCatching null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.encodeToByteArray())
        val encoder = Base64.getEncoder()
        "${encoder.encodeToString(iv)}:${encoder.encodeToString(ciphertext)}"
    }.getOrNull()

    private fun decryptWithKeystore(encodedBlob: String): String? = runCatching {
        val parts = encodedBlob.split(":", limit = 2)
        if (parts.size != 2) return@runCatching null
        val decoder = Base64.getDecoder()
        val iv = decoder.decode(parts[0])
        val ciphertext = decoder.decode(parts[1])
        val key = getOrCreateSecretKey() ?: return@runCatching null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.doFinal(ciphertext).decodeToString()
    }.getOrNull()

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "pixeldeck_auth_master_key_v1"
        private const val KEY_LEGACY_TOKEN = "persistent_auth_token"
        private const val KEY_ENCRYPTED_TOKEN = "encrypted_auth_token_v2"
        private const val KEY_SERVER_FINGERPRINT = "pinned_server_ecdsa_fingerprint"
        private const val KEY_LAST_HOST = "last_mac_host"
        private const val KEY_LAST_PORT = "last_mac_port"
    }
}
