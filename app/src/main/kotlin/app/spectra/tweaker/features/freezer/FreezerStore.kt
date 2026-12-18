// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.freezer

import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Persists frozen set, groups and settings as one JSON blob in DataStore. */
object FreezerStore {
    private val mutex = Mutex()

    val state: Flow<FreezerState> =
        AppPreferences.get(AppPreferences.FREEZER_STATE_JSON, "").map { FreezerCodec.decode(it) }

    suspend fun load(): FreezerState = state.first()

    suspend fun update(transform: (FreezerState) -> FreezerState) = mutex.withLock {
        val next = transform(load())
        AppPreferences.set(AppPreferences.FREEZER_STATE_JSON, FreezerCodec.encode(next))
    }

    suspend fun record(pkg: String, mode: FreezeMode) = update { s ->
        s.copy(frozen = s.frozen.filterNot { it.pkg == pkg } + FrozenEntry(pkg, mode, System.currentTimeMillis()))
    }

    suspend fun forget(pkg: String) = update { s -> s.copy(frozen = s.frozen.filterNot { it.pkg == pkg }) }

    /** Drops stored entries the system no longer reports as frozen (reboot/other tool drift). */
    suspend fun reconcile(systemFrozen: Set<String>) = update { s ->
        s.copy(frozen = s.frozen.filter { it.pkg in systemFrozen })
    }

    suspend fun exportJson(): String = FreezerCodec.encode(load())

    suspend fun importJson(raw: String) {
        val imported = FreezerCodec.decode(raw)
        update { imported }
    }
}
