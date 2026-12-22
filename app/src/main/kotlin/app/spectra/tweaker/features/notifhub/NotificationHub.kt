// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.notifhub

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class NotifRuleAction(val label: String, val snoozeMinutes: Int = 0) {
    DISMISS("Dismiss"),
    SNOOZE_15("Snooze 15 min", 15),
    SNOOZE_60("Snooze 1 hour", 60),
    SNOOZE_240("Snooze 4 hours", 240);

    companion object { fun fromName(n: String?) = entries.firstOrNull { it.name == n } }
}

/** A rule matches when every non-blank field matches. At least one field must be set. */
data class NotifRule(
    val id: String = UUID.randomUUID().toString(),
    val packageName: String = "",
    val keyword: String = "",
    val action: NotifRuleAction = NotifRuleAction.DISMISS,
    val enabled: Boolean = true,
)

data class NotifRecord(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val time: Long,
    val handled: String? = null,
)

/**
 * Notification Hub: keeps a searchable local history and applies dismiss/snooze rules.
 * It rides on the app's existing NotificationListenerService (AutoFreezeService), which forwards
 * every posted notification to [onPosted]. Nothing leaves the device.
 */
object NotificationHub {
    private const val TAG = "NotificationHub"
    private const val MAX_HISTORY = 200
    private const val KEEP_MS = 7 * 24 * 60 * 60 * 1000L
    private const val RELEASE_WINDOW_MS = 10 * 60_000L
    @Volatile private var excluded: Set<String> = emptySet()
    private val SENSITIVE = Regex("(?i)\\b(otp|code|passcode|password|pin|verification|cvv)\\b")
    private val DIGITS = Regex("\\b\\d{3,8}\\b|\\b\\d{3}[- ]\\d{3}\\b")

    /** Hides one-time codes before anything is stored. */
    fun redact(title: String, text: String): Pair<String, String> =
        if (!SENSITIVE.containsMatchIn("$title $text")) title to text
        else DIGITS.replace(title, "••••") to DIGITS.replace(text, "••••")

    fun parseExcluded(raw: String): Set<String> = raw.split(',').filter { it.isNotBlank() }.toSet()
    private const val FILE_NAME = "notif_hub_history.json"

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val lock = Any()
    private val historyLock = Any()
    private var started = false
    @Volatile private var prefsLoaded = false
    private var persistJob: Job? = null
    private lateinit var appContext: Context

    @Volatile private var enabled = false
    @Volatile private var logEnabled = true
    @Volatile private var rules: List<NotifRule> = emptyList()

    private val _history = MutableStateFlow<List<NotifRecord>>(emptyList())
    val history: StateFlow<List<NotifRecord>> = _history

    fun ensureStarted(context: Context) {
        synchronized(lock) {
            if (started) return
            started = true
            appContext = context.applicationContext
        }
        scope.launch {
            val loaded = readHistory()
            val cleaned = loaded.filter { System.currentTimeMillis() - it.time < KEEP_MS }.map {
                val (t, x) = redact(it.title, it.text)
                it.copy(title = t, text = x)
            }
            synchronized(historyLock) {
                if (_history.value.isEmpty()) _history.value = cleaned
                if (cleaned != loaded) schedulePersist()
            }
        }
        scope.launch {
            AppPreferences.get(AppPreferences.NOTIF_HUB_ENABLED, false).collect {
                enabled = it
                prefsLoaded = true
            }
        }
        scope.launch { AppPreferences.get(AppPreferences.NOTIF_HUB_EXCLUDED, "").collect { excluded = parseExcluded(it) } }
        scope.launch { AppPreferences.get(AppPreferences.NOTIF_HUB_LOG_ENABLED, true).collect { logEnabled = it } }
        scope.launch {
            AppPreferences.get(AppPreferences.NOTIF_HUB_RULES_JSON, "").collect { rules = decodeRules(it) }
        }
    }

    fun onPosted(service: NotificationListenerService, sbn: StatusBarNotification) {
        ensureStarted(service.applicationContext)
        if (!prefsLoaded) {
            // Cold start: wait briefly for DataStore's initial emission before deciding whether to drop.
            scope.launch {
                val isEnabled = AppPreferences.get(AppPreferences.NOTIF_HUB_ENABLED, false).first()
                enabled = isEnabled
                prefsLoaded = true
                if (isEnabled) handlePosted(service, sbn)
            }
            return
        }
        if (!enabled) return
        handlePosted(service, sbn)
    }

    private fun handlePosted(service: NotificationListenerService, sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        // Skip our own notifications, ongoing/foreground-service ones and group summaries.
        if (sbn.packageName == service.packageName) return
        if (n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_GROUP_SUMMARY) != 0) return

        val title = n.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = n.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val haystack = "$title $text"

        val rule = rules.firstOrNull { r ->
            r.enabled &&
                (r.packageName.isNotBlank() || r.keyword.isNotBlank()) &&
                (r.packageName.isBlank() || r.packageName == sbn.packageName) &&
                (r.keyword.isBlank() || haystack.contains(r.keyword, ignoreCase = true))
        }

        var handled: String? = null
        if (rule != null) {
            try {
                if (rule.action == NotifRuleAction.DISMISS) {
                    service.cancelNotification(sbn.key)
                    handled = rule.action.label
                } else {
                    // Snooze once: when it comes back, let it through instead of snoozing forever.
                    val prefs = service.getSharedPreferences("notif_hub_snoozed", android.content.Context.MODE_PRIVATE)
                    val now = System.currentTimeMillis()
                    val until = prefs.getLong(sbn.key, 0L)
                    if (until > 0L && now >= until - 5_000L && now <= until + RELEASE_WINDOW_MS) {
                        prefs.edit().remove(sbn.key).apply()
                    } else {
                        val duration = rule.action.snoozeMinutes * 60_000L
                        prefs.edit().putLong(sbn.key, now + duration).apply()
                        service.snoozeNotification(sbn.key, duration)
                        handled = rule.action.label
                    }
                }
            } catch (e: Exception) {
                SpectraLog.w(TAG, "Could not apply rule to ${sbn.packageName}", e)
            }
        }

        if (logEnabled && sbn.packageName !in excluded) {
            val (safeTitle, safeText) = redact(title, text)
            val rec = NotifRecord(sbn.key, sbn.packageName, safeTitle, safeText, sbn.postTime, handled)
            synchronized(historyLock) {
                _history.value = (listOf(rec) + _history.value).filter { rec.time - it.time < KEEP_MS }.take(MAX_HISTORY)
            }
            schedulePersist()
        }
    }

    fun clearHistory() {
        synchronized(historyLock) {
            _history.value = emptyList()
        }
        schedulePersist()
    }

    // ---- persistence -------------------------------------------------------------------------

    private fun schedulePersist() {
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(2_000)
            try {
                val arr = JSONArray()
                _history.value.forEach {
                    arr.put(
                        JSONObject().put("k", it.key).put("p", it.packageName).put("t", it.title)
                            .put("x", it.text).put("w", it.time).put("h", it.handled ?: JSONObject.NULL)
                    )
                }
                File(appContext.filesDir, FILE_NAME).writeText(arr.toString())
            } catch (e: Exception) {
                SpectraLog.w(TAG, "Could not save history", e)
            }
        }
    }

    private fun readHistory(): List<NotifRecord> = try {
        val f = File(appContext.filesDir, FILE_NAME)
        if (!f.exists()) emptyList() else {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                NotifRecord(
                    key = o.optString("k"), packageName = o.optString("p"),
                    title = o.optString("t"), text = o.optString("x"), time = o.optLong("w"),
                    handled = if (o.isNull("h")) null else o.optString("h"),
                )
            }
        }
    } catch (_: Exception) { emptyList() }

    fun exportText(records: List<NotifRecord>): String = records.joinToString("\n\n") {
        "${java.util.Date(it.time)} | ${it.packageName}\n${it.title}\n${it.text}"
    }

    fun encodeRules(list: List<NotifRule>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("pkg", it.packageName).put("kw", it.keyword)
                    .put("act", it.action.name).put("on", it.enabled)
            )
        }
        return arr.toString()
    }

    fun decodeRules(json: String?): List<NotifRule> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                NotifRule(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    packageName = o.optString("pkg"), keyword = o.optString("kw"),
                    action = NotifRuleAction.fromName(o.optString("act")) ?: NotifRuleAction.DISMISS,
                    enabled = o.optBoolean("on", true),
                )
            }
        } catch (_: Exception) { emptyList() }
    }
}
