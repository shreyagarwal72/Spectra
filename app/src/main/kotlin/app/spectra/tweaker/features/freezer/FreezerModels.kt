// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.freezer

import com.google.gson.Gson
import com.google.gson.JsonParser

data class FrozenEntry(val pkg: String, val mode: FreezeMode, val timestamp: Long)

data class FreezerGroup(
    val id: String,
    val name: String,
    val color: Int = 0,
    val icon: String = "snowflake",
    val packages: List<String> = emptyList(),
)

data class FreezerSettings(
    val mode: FreezeMode = FreezeMode.DISABLE,
    val forceStop: Boolean = true,
    val autoFreeze: Boolean = false,
    val autoFreezeDelayMin: Int = 5,
    val skipActive: Boolean = true,
    val showSystemApps: Boolean = false,
    val confirmBatch: Boolean = true,
    val autoFreezePackages: List<String> = emptyList(),
    val defaultGroupId: String = "",
)

data class FreezerState(
    val frozen: List<FrozenEntry> = emptyList(),
    val groups: List<FreezerGroup> = emptyList(),
    val settings: FreezerSettings = FreezerSettings(),
)

/** JSON codec; tolerant of missing/unknown fields so older exports keep loading. */
object FreezerCodec {
    val AUTO_DELAYS = listOf(1, 5, 15, 30, 60)
    private val gson = Gson()

    fun encode(state: FreezerState): String = gson.toJson(state)

    fun decode(raw: String): FreezerState {
        if (raw.isBlank()) return FreezerState()
        return runCatching {
            val o = JsonParser.parseString(raw).asJsonObject
            val frozen = o.getAsJsonArray("frozen")?.mapNotNull { e ->
                val f = e.asJsonObject
                val pkg = f.get("pkg")?.asString ?: return@mapNotNull null
                val mode = f.get("mode")?.asString?.let { m -> FreezeMode.values().firstOrNull { it.name == m } }
                    ?: FreezeMode.DISABLE
                FrozenEntry(pkg, mode, f.get("timestamp")?.asLong ?: 0L)
            }.orEmpty()
            val groups = o.getAsJsonArray("groups")?.mapNotNull { e ->
                val g = e.asJsonObject
                val id = g.get("id")?.asString ?: return@mapNotNull null
                FreezerGroup(
                    id = id,
                    name = g.get("name")?.asString ?: id,
                    color = g.get("color")?.asInt ?: 0,
                    icon = g.get("icon")?.asString ?: "snowflake",
                    packages = g.getAsJsonArray("packages")?.map { it.asString }.orEmpty(),
                )
            }.orEmpty()
            val d = FreezerSettings()
            val s = o.getAsJsonObject("settings")
            val settings = if (s == null) d else FreezerSettings(
                mode = s.get("mode")?.asString?.let { m -> FreezeMode.values().firstOrNull { it.name == m } } ?: d.mode,
                forceStop = s.get("forceStop")?.asBoolean ?: d.forceStop,
                autoFreeze = s.get("autoFreeze")?.asBoolean ?: d.autoFreeze,
                autoFreezeDelayMin = (s.get("autoFreezeDelayMin")?.asInt ?: d.autoFreezeDelayMin)
                    .takeIf { it in AUTO_DELAYS } ?: d.autoFreezeDelayMin,
                skipActive = s.get("skipActive")?.asBoolean ?: d.skipActive,
                showSystemApps = s.get("showSystemApps")?.asBoolean ?: d.showSystemApps,
                confirmBatch = s.get("confirmBatch")?.asBoolean ?: d.confirmBatch,
                autoFreezePackages = s.getAsJsonArray("autoFreezePackages")?.map { it.asString }.orEmpty(),
                defaultGroupId = s.get("defaultGroupId")?.asString ?: d.defaultGroupId,
            )
            FreezerState(frozen, groups, settings)
        }.getOrDefault(FreezerState())
    }
}
