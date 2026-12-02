// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.privatedns

import android.content.Context
import app.spectra.tweaker.data.AppPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * User-editable provider list. A blank stored value means "never edited", which falls back to the
 * built-in defaults; an explicit empty list is respected.
 */
object PrivateDnsPresetStore {
    private fun parse(json: String): List<DnsProviderPreset> {
        if (json.isBlank()) return PrivateDnsHelper.presets
        return runCatching {
            val type = object : TypeToken<List<DnsProviderPreset>>() {}.type
            Gson().fromJson<List<DnsProviderPreset>>(json, type) ?: PrivateDnsHelper.presets
        }.getOrDefault(PrivateDnsHelper.presets)
    }

    fun flow(): Flow<List<DnsProviderPreset>> =
        AppPreferences.get(AppPreferences.PRIVATE_DNS_PRESETS_JSON, "").map(::parse)

    suspend fun load(): List<DnsProviderPreset> = flow().first()

    suspend fun save(presets: List<DnsProviderPreset>) {
        AppPreferences.set(AppPreferences.PRIVATE_DNS_PRESETS_JSON, Gson().toJson(presets))
    }

    suspend fun add(name: String, hostname: String) {
        val current = load()
        save(
            current + DnsProviderPreset(
                id = "custom_${System.currentTimeMillis()}",
                name = name.trim(),
                hostname = hostname.trim(),
                description = "Custom provider",
            ),
        )
    }

    suspend fun remove(id: String) = save(load().filterNot { it.id == id })

    suspend fun reset() = AppPreferences.set(AppPreferences.PRIVATE_DNS_PRESETS_JSON, "")

    fun nameFor(presets: List<DnsProviderPreset>, hostname: String): String? =
        presets.firstOrNull { it.hostname.equals(hostname, ignoreCase = true) }?.name
}

/**
 * The one place that decides what a tap on the tile / widget does, so both always agree.
 *
 *  Toggle mode: Automatic -> Custom hostname -> Automatic   (or ... -> Off -> Automatic)
 *  Cycle mode:  Automatic -> preset 1 -> preset 2 -> ... -> Automatic (or Off)
 */
object PrivateDnsSwitcher {
    suspend fun advance(context: Context): Boolean {
        val state = PrivateDnsHelper.readState(context)
        val cycle = AppPreferences.get(AppPreferences.PRIVATE_DNS_CYCLE_MODE, false).first()
        val includeOff = AppPreferences.get(AppPreferences.PRIVATE_DNS_TOGGLE_OFF, false).first()
        val presets = PrivateDnsPresetStore.load()
        val fallbackEnd = if (includeOff) PrivateDnsMode.OFF else PrivateDnsMode.AUTOMATIC

        suspend fun host(hostname: String): Boolean {
            val ok = PrivateDnsHelper.applyHostname(context, hostname)
            if (ok) AppPreferences.set(AppPreferences.PRIVATE_DNS_HOSTNAME, hostname.trim())
            return ok
        }

        if (cycle && presets.isNotEmpty()) {
            if (state.mode != PrivateDnsMode.HOSTNAME) return host(presets.first().hostname)
            val i = presets.indexOfFirst { it.hostname.equals(state.hostname, ignoreCase = true) }
            return if (i == -1 || i == presets.lastIndex) {
                PrivateDnsHelper.applyMode(context, fallbackEnd)
            } else {
                host(presets[i + 1].hostname)
            }
        }

        val saved = AppPreferences.get(AppPreferences.PRIVATE_DNS_HOSTNAME, "").first()
        val target = saved.ifBlank { presets.firstOrNull()?.hostname ?: "dns.adguard-dns.com" }
        return when (state.mode) {
            PrivateDnsMode.HOSTNAME -> PrivateDnsHelper.applyMode(context, fallbackEnd)
            PrivateDnsMode.OFF -> PrivateDnsHelper.applyMode(context, PrivateDnsMode.AUTOMATIC)
            PrivateDnsMode.AUTOMATIC -> host(state.hostname.ifBlank { target })
        }
    }
}
