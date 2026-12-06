// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import javax.crypto.KeyGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiKeyVaultTest {
    private class MemStore : AiVaultStore {
        val map = mutableMapOf<String, String>()
        override fun get(name: String) = map[name]
        override fun put(name: String, value: String): Boolean { map[name] = value; return true }
        override fun remove(name: String): Boolean { map.remove(name); return true }
        override fun names() = map.keys.toSet()
    }

    private val aes = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun roundTrip() {
        val store = MemStore()
        val vault = AiKeyVault(store, AiVaultKeyProvider { aes })
        assertTrue(vault.save(AiProvider.GROQ, "  secret-123 ") is VaultResult.Ok)
        assertEquals("secret-123", (vault.load(AiProvider.GROQ) as VaultResult.Ok).value)
        assertFalse(store.map.values.any { it.contains("secret-123") })
        assertTrue(vault.has(AiProvider.GROQ))
        assertNull((vault.load(AiProvider.GEMINI) as VaultResult.Ok).value)
    }

    @Test fun failsClosedWhenKeystoreUnavailable() {
        val store = MemStore()
        val vault = AiKeyVault(store, AiVaultKeyProvider { error("no keystore") })
        assertTrue(vault.save(AiProvider.GEMINI, "k") is VaultResult.Failed)
        assertTrue(store.map.isEmpty())
    }

    @Test fun removeAndClear() {
        val vault = AiKeyVault(MemStore(), AiVaultKeyProvider { aes })
        vault.save(AiProvider.GEMINI, "a"); vault.save(AiProvider.GROQ, "b")
        vault.remove(AiProvider.GEMINI)
        assertFalse(vault.has(AiProvider.GEMINI))
        vault.clearAll()
        assertFalse(vault.has(AiProvider.GROQ))
    }
}
