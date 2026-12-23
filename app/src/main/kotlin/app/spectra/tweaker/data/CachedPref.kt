// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.Preferences
import java.util.concurrent.ConcurrentHashMap

private val lastValues = ConcurrentHashMap<String, Any>()

/**
 * [AppPreferences.get] as state that starts from the last value seen in this process. A page you come
 * back to then has its real layout on the first frame, not the defaults while DataStore reloads.
 */
@Composable
@Suppress("UNCHECKED_CAST", "ProduceStateDoesNotAssignValue")
fun <T : Any> rememberCachedPref(key: Preferences.Key<T>, default: T): State<T> {
    val flow = remember(key) { AppPreferences.get(key, default) }
    return produceState((lastValues[key.name] as T?) ?: default, flow) {
        flow.collect {
            lastValues[key.name] = it
            value = it
        }
    }
}
