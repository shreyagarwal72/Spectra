// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.features.appupdater.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.coolappstore.spectra.features.appupdater.domain.TrackedRepo
import com.google.gson.Gson
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AppUpdatesStorage(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secretPrefs = context.getSharedPreferences(SECRET_PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        const val PREFS_NAME = "spectra_app_updater"
        const val SECRET_PREFS_NAME = "spectra_app_updater_secrets"
        const val KEY_TRACKED_REPOS = "tracked_repos"
        const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_GITHUB_TOKEN_ENC = "github_token_enc"
        private const val KEY_GITHUB_TOKEN_IV = "github_token_iv"
        private const val KEYSTORE_ALIAS = "spectra_github_token_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    init {
        migrateLegacyToken()
    }

    private fun migrateLegacyToken() {
        val legacy = prefs.getString(KEY_GITHUB_TOKEN, null)
        if (!legacy.isNullOrBlank()) {
            saveGitHubToken(legacy)
            prefs.edit().remove(KEY_GITHUB_TOKEN).apply()
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        kg.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return kg.generateKey()
    }

    fun getTrackedRepos(): List<TrackedRepo> {
        val json = prefs.getString(KEY_TRACKED_REPOS, null) ?: return emptyList()
        return try {
            gson.fromJson(json, Array<TrackedRepo>::class.java).toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTrackedRepos(repos: List<TrackedRepo>) {
        prefs.edit().putString(KEY_TRACKED_REPOS, gson.toJson(repos)).apply()
    }

    fun addOrUpdateTrackedRepo(repo: TrackedRepo) {
        val current = getTrackedRepos().toMutableList()
        val index = current.indexOfFirst { it.fullName == repo.fullName }
        if (index != -1) current[index] = repo else current.add(repo)
        saveTrackedRepos(current)
    }

    fun removeTrackedRepo(fullName: String) {
        val current = getTrackedRepos().toMutableList()
        current.removeAll { it.fullName == fullName }
        saveTrackedRepos(current)
    }

    fun getGitHubToken(): String? {
        val encB64 = secretPrefs.getString(KEY_GITHUB_TOKEN_ENC, null) ?: return null
        val ivB64 = secretPrefs.getString(KEY_GITHUB_TOKEN_IV, null) ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP))
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), spec)
            String(cipher.doFinal(Base64.decode(encB64, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun saveGitHubToken(token: String?) {
        prefs.edit().remove(KEY_GITHUB_TOKEN).apply()
        if (token.isNullOrBlank()) {
            secretPrefs.edit().remove(KEY_GITHUB_TOKEN_ENC).remove(KEY_GITHUB_TOKEN_IV).apply()
            return
        }
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
            secretPrefs.edit()
                .putString(KEY_GITHUB_TOKEN_ENC, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_GITHUB_TOKEN_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .apply()
        } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("AppUpdatesStorage", "Handled Exception", e) }
    }
}
