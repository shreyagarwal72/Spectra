// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.walkietalkie

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** AES-256-GCM keyed from channel name + password. Packets from other channels simply fail to open. */
class WalkieCrypto(channel: String, password: String) {
    private val key = SecretKeySpec(
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(
            PBEKeySpec("$channel\u0000$password".toCharArray(), "spectra-walkie-v1".toByteArray(), 60_000, 256),
        ).encoded,
        "AES",
    )
    private val random = SecureRandom()

    fun seal(plain: ByteArray): ByteArray {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return iv + cipher.doFinal(plain)
    }

    fun open(data: ByteArray, length: Int): ByteArray? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data, 0, 12))
        cipher.doFinal(data, 12, length - 12)
    }.getOrNull()
}
