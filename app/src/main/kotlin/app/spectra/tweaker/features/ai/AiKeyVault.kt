// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Result of a vault operation. Failures carry a user-presentable reason, never key material. */
sealed interface VaultResult<out T> {
    data class Ok<T>(val value: T) : VaultResult<T>
    data class Failed(val reason: String) : VaultResult<Nothing>
}

/** Supplies the AES key. Production uses Android Keystore; tests use a software key. */
fun interface AiVaultKeyProvider {
    /** Return the AES-256 key, or throw if it is unavailable. There is no fallback key. */
    fun key(): SecretKey
}

/** Minimal blob store. Writes must report failure. */
interface AiVaultStore {
    fun get(name: String): String?
    fun put(name: String, value: String): Boolean
    fun remove(name: String): Boolean
    fun names(): Set<String>
}

class SharedPrefsVaultStore(context: Context) : AiVaultStore {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    override fun get(name: String): String? = prefs.getString(name, null)
    override fun put(name: String, value: String): Boolean = prefs.edit().putString(name, value).commit()
    override fun remove(name: String): Boolean = prefs.edit().remove(name).commit()
    override fun names(): Set<String> = prefs.all.keys.toSet()

    companion object {
        /** Must stay in sync with the exclude rules in backup_rules.xml and data_extraction_rules.xml. */
        const val FILE = "spectra_ai_vault"
    }
}

class AndroidKeystoreKeyProvider : AiVaultKeyProvider {
    override fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private companion object {
        const val ALIAS = "spectra_ai_vault_key"
    }
}

/**
 * Stores provider API keys encrypted with AES-256-GCM. Fails closed: if the key provider or the
 * cipher fails, nothing is stored and a [VaultResult.Failed] is returned. Keys are never logged.
 */
class AiKeyVault(
    private val store: AiVaultStore,
    private val keyProvider: AiVaultKeyProvider,
) {
    constructor(context: Context) : this(SharedPrefsVaultStore(context), AndroidKeystoreKeyProvider())

    fun save(provider: AiProvider, apiKey: String): VaultResult<Unit> {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return VaultResult.Failed("Key is empty.")
        val blob = try {
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, keyProvider.key())
            val iv = cipher.iv
            val enc = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
            Base64.getEncoder().encodeToString(iv + enc)
        } catch (e: Exception) {
            return VaultResult.Failed("Secure storage is unavailable on this device, so the key was not saved.")
        }
        return if (store.put(entry(provider), blob)) VaultResult.Ok(Unit)
        else VaultResult.Failed("Could not write the key to storage.")
    }

    /** Returns the key, null when none is saved, or Failed when decryption is impossible. */
    fun load(provider: AiProvider): VaultResult<String?> {
        val blob = store.get(entry(provider)) ?: return VaultResult.Ok(null)
        return try {
            val raw = Base64.getDecoder().decode(blob)
            if (raw.size <= IV_BYTES) return VaultResult.Failed("Saved key is corrupted. Remove it and add it again.")
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, keyProvider.key(), GCMParameterSpec(TAG_BITS, raw, 0, IV_BYTES))
            VaultResult.Ok(String(cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES), Charsets.UTF_8))
        } catch (e: Exception) {
            VaultResult.Failed("Saved key cannot be decrypted. Remove it and add it again.")
        }
    }

    fun has(provider: AiProvider): Boolean = store.get(entry(provider)) != null

    fun remove(provider: AiProvider): Boolean = store.remove(entry(provider))

    fun clearAll(): Boolean = store.names().all { store.remove(it) }

    private fun entry(provider: AiProvider) = "key_${provider.id}"

    private companion object {
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
