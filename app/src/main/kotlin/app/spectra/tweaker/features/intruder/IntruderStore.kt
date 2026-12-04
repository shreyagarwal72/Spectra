// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.intruder

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.util.UUID

data class IntruderEvent(
    val id: String = UUID.randomUUID().toString(),
    val time: Long = System.currentTimeMillis(),
    val failed: Boolean = false,
    val photo: String? = null,
    val apps: List<String>? = null,
)

/** Settings and event log. Everything stays in app-private storage; nothing is uploaded or backed up. */
object IntruderStore {
    private const val MAX_EVENTS = 100
    private val gson = Gson()
    val events = MutableStateFlow<List<IntruderEvent>>(emptyList())

    private fun prefs(c: Context) = c.getSharedPreferences("intruder", Context.MODE_PRIVATE)
    fun enabled(c: Context) = prefs(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("enabled", v).apply()
    fun onUnlock(c: Context) = prefs(c).getBoolean("on_unlock", false)
    fun setOnUnlock(c: Context, v: Boolean) = prefs(c).edit().putBoolean("on_unlock", v).apply()

    private fun dir(c: Context) = File(c.filesDir, "intruder").apply { mkdirs() }
    private fun index(c: Context) = File(dir(c), "events.json")
    fun photoFile(c: Context, name: String) = File(dir(c), name)

    @Synchronized
    fun load(c: Context): List<IntruderEvent> {
        val list = runCatching {
            gson.fromJson<List<IntruderEvent>>(index(c).readText(), object : TypeToken<List<IntruderEvent>>() {}.type)
        }.getOrNull().orEmpty()
        events.value = list
        return list
    }

    @Synchronized
    private fun save(c: Context, list: List<IntruderEvent>) {
        val tmp = File(dir(c), "events.tmp")
        tmp.writeText(gson.toJson(list))
        tmp.renameTo(index(c))
        events.value = list
    }

    @Synchronized
    fun add(c: Context, event: IntruderEvent) {
        val all = listOf(event) + load(c)
        all.drop(MAX_EVENTS).forEach { e -> e.photo?.let { photoFile(c, it).delete() } }
        save(c, all.take(MAX_EVENTS))
    }

    @Synchronized
    fun setApps(c: Context, id: String, apps: List<String>) =
        save(c, load(c).map { if (it.id == id) it.copy(apps = apps) else it })

    @Synchronized
    fun clear(c: Context) {
        dir(c).listFiles()?.forEach { it.delete() }
        events.value = emptyList()
    }
}
