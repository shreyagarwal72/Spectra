// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.ActivityOptions
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Path
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.features.controlcenter.CcBrightness
import app.spectra.tweaker.features.controlcenter.CcDisplayBrightness
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.FlashlightUtil
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Tasker-grade non-root automation engine for Spectra Flows.
 *
 * Supports broadcast triggers, Wi-Fi network callbacks, foreground-app and notification events,
 * AND-gate conditions, multi-step sequential actions with delays, variable expansion (`%BATTERY`,
 * `%TIME`, `%APP`, `%WIFI_SSID`, `%HTTP_RESP`, etc.), Accessibility gestures, and Shizuku/ADB actions.
 */
class FlowEngine(private val context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val lastRun = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val runningFlows = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    @Volatile private var rules: List<FlowRule> = emptyList()
    private var receiver: BroadcastReceiver? = null
    private var registeredActions: Set<String> = emptySet()
    private var wifiCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var lastForegroundPkg: String = ""
    @Volatile private var lastNotifPkg: String = ""
    @Volatile private var lastNotifTitle: String = ""
    val globalVars = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Persistent run history. Null only if the app files directory is unavailable. */
    private val history: FlowRunHistory? = runCatching {
        FlowRunHistory(java.io.File(appContext.filesDir, "flows/run_history.jsonl"))
    }.getOrNull()

    init {
        // Seed the Logs tab with what survived the last process, once per process.
        if (!historyLoaded) {
            historyLoaded = true
            history?.let { h ->
                scope.launch(Dispatchers.IO) {
                    val saved = h.load(30).map { it.toLogEntry() }
                    if (saved.isNotEmpty()) {
                        _logs.update { current -> (current + saved).distinctBy { it.timestampMs to it.ruleName }.take(30) }
                    }
                }
            }
        }
    }

    private val recentRuns = java.util.concurrent.ConcurrentHashMap<String, ArrayDeque<Long>>()
    private val pausedUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val latched = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** True only when a level condition changes from false to true. */
    private fun crossed(id: String, holds: Boolean): Boolean =
        if (holds) latched.add(id) else { latched.remove(id); false }

    fun onAppClosed(pkg: String) {
        dispatchMatching(FlowTrigger.APP_CLOSED) { it.triggerParam.isBlank() || it.triggerParam.trim() == pkg }
    }

    fun onCustomIntent(action: String) {
        dispatchMatching(FlowTrigger.CUSTOM_INTENT) { it.triggerParam.isBlank() || it.triggerParam.trim() == action }
    }

    fun onQsTileClicked(labelOrId: String) {
        dispatchMatching(FlowTrigger.QS_TILE_CLICKED) {
            it.triggerParam.isBlank() || it.triggerParam.trim().equals(labelOrId, ignoreCase = true)
        }
    }

    fun onHotspotChanged(enabled: Boolean) {
        val trig = if (enabled) FlowTrigger.HOTSPOT_ENABLED else FlowTrigger.HOTSPOT_DISABLED
        dispatchMatching(trig) { true }
    }

    fun onVpnChanged(connected: Boolean) {
        val trig = if (connected) FlowTrigger.VPN_CONNECTED else FlowTrigger.VPN_DISCONNECTED
        dispatchMatching(trig) { true }
    }

    fun onSensorEvent(trigger: FlowTrigger) {
        dispatchMatching(trigger) { true }
    }

    fun onBatteryTemp(tempCelsius: Float) {
        globalVars["TEMP"] = tempCelsius.toInt().toString()
        dispatchMatching(FlowTrigger.BATTERY_TEMP_ABOVE) { rule ->
            val threshold = rule.triggerParam.trim().toFloatOrNull() ?: return@dispatchMatching false
            crossed(rule.id, tempCelsius >= threshold)
        }
    }

    fun dispatchNfcTag(uid: String, payload: String) {
        globalVars["NFC_UID"] = uid
        globalVars["NFC_PAYLOAD"] = payload
        dispatchMatching(FlowTrigger.NFC_TAG_SCANNED) { rule ->
            rule.triggerParam.isBlank() ||
                uid.equals(rule.triggerParam.trim(), ignoreCase = true) ||
                payload.contains(rule.triggerParam.trim(), ignoreCase = true)
        }
    }

    init {
        activeEngine = this
    }

    fun watchesApps(): Boolean =
        rules.any { it.trigger == FlowTrigger.APP_OPENED || it.trigger == FlowTrigger.APP_CLOSED }

    fun update(newRules: List<FlowRule>) {
        rules = newRules.filter { it.enabled }
        latched.retainAll(rules.map { it.id }.toSet())
        // Deliver a tag that was scanned while the engine was still starting.
        pendingNfc?.let { (uid, payload, at) ->
            pendingNfc = null
            if (System.currentTimeMillis() - at < 15_000L) dispatchNfcTag(uid, payload)
        }
        val needed = rules.mapNotNull { it.trigger.intentAction }.toSet()
        if (needed != registeredActions || (receiver == null && needed.isNotEmpty())) {
            unregisterReceiverOnly()
            if (needed.isNotEmpty()) {
                val r = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) = handleBroadcast(intent)
                }
                val filter = IntentFilter().apply { needed.forEach { addAction(it) } }
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        appContext.registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED)
                    } else {
                        @Suppress("UnspecifiedRegisterReceiverFlag")
                        appContext.registerReceiver(r, filter)
                    }
                    receiver = r
                    registeredActions = needed
                } catch (e: Exception) {
                    SpectraLog.w(TAG, "Could not register flow receiver", e)
                }
            }
        }

        val needsWifi = rules.any {
            it.trigger == FlowTrigger.WIFI_CONNECTED || it.trigger == FlowTrigger.WIFI_DISCONNECTED
        }
        if (needsWifi && wifiCallback == null) {
            registerWifiCallback()
        } else if (!needsWifi && wifiCallback != null) {
            unregisterWifiCallback()
        }
    }

    fun stop() {
        unregisterReceiverOnly()
        unregisterWifiCallback()
        rules = emptyList()
        if (activeEngine === this) activeEngine = null
        scope.cancel()
    }

    private fun unregisterReceiverOnly() {
        receiver?.let { try { appContext.unregisterReceiver(it) } catch (_: Exception) {} }
        receiver = null
        registeredActions = emptySet()
    }

    private fun registerWifiCallback() {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val ssid = currentWifiSsid()
                dispatchMatching(FlowTrigger.WIFI_CONNECTED) { rule ->
                    val filter = rule.triggerParam.trim()
                    filter.isEmpty() || ssid.equals(filter, ignoreCase = true)
                }
            }

            override fun onLost(network: Network) {
                dispatchMatching(FlowTrigger.WIFI_DISCONNECTED) { true }
            }
        }
        val req = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            cm.registerNetworkCallback(req, cb)
            wifiCallback = cb
        }
    }

    private fun unregisterWifiCallback() {
        val cb = wifiCallback ?: return
        wifiCallback = null
        runCatching {
            appContext.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb)
        }
    }

    private fun handleBroadcast(intent: Intent) {
        val action = intent.action ?: return
        val cal = Calendar.getInstance()
        val hhmm = String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) (level * 100 / scale) else -1
        val rawTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = if (rawTemp != Int.MIN_VALUE) rawTemp / 10f else Float.NaN
        if (!tempC.isNaN()) {
            globalVars["TEMP"] = tempC.toInt().toString()
            if (action == Intent.ACTION_BATTERY_CHANGED) onBatteryTemp(tempC)
        }
        if (action == Intent.ACTION_BATTERY_CHANGED) {
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
            globalVars["CHARGER_TYPE"] = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "WIRELESS"
                else -> "NONE"
            }
        }

        val matching = rules.filter { rule ->
            rule.trigger.intentAction == action && when (rule.trigger) {
                FlowTrigger.HEADSET_PLUGGED -> intent.getIntExtra("state", -1) == 1
                FlowTrigger.HEADSET_UNPLUGGED -> intent.getIntExtra("state", -1) == 0
                FlowTrigger.TIME_TICK -> rule.triggerParam.trim() == hhmm
                FlowTrigger.BATTERY_LEVEL_BELOW -> {
                    val t = rule.triggerParam.trim().toIntOrNull()
                    t != null && pct >= 0 && crossed(rule.id, pct < t)
                }
                FlowTrigger.BATTERY_LEVEL_ABOVE -> {
                    val t = rule.triggerParam.trim().toIntOrNull()
                    t != null && pct >= 0 && crossed(rule.id, pct > t)
                }
                else -> true
            }
        }
        triggerList(matching, action)
    }

    private fun dispatchMatching(trigger: FlowTrigger, predicate: (FlowRule) -> Boolean) {
        val matching = rules.filter { it.trigger == trigger && predicate(it) }
        triggerList(matching, trigger.label)
    }

    private fun triggerList(matching: List<FlowRule>, triggerLabel: String) {
        val now = System.currentTimeMillis()
        for (rule in matching) {
            val cooldownMs = maxOf(DEBOUNCE_MS, rule.cooldownSec * 1000L)
            val prev = lastRun[rule.id] ?: 0L
            if (now - prev < cooldownMs) continue
            if (!evaluateConditions(rule)) continue
            lastRun[rule.id] = now
            // Loop breaker: more than 10 automatic runs in a minute pauses the flow for 10 minutes.
            if (now < (pausedUntil[rule.id] ?: 0L)) continue
            val recent = recentRuns.getOrPut(rule.id) { ArrayDeque() }
            while (recent.isNotEmpty() && now - recent.first() > 60_000L) recent.removeFirst()
            recent.addLast(now)
            if (recent.size > 10) {
                pausedUntil[rule.id] = now + 10 * 60_000L
                recent.clear()
                notify(rule, "Paused for 10 minutes: it ran too often and may be looping")
                continue
            }
            scope.launch {
                runRuleInternal(rule, triggerLabel)
            }
        }
    }

    private fun runManual(rule: FlowRule) {
        scope.launch {
            runRuleInternal(rule, "Manual")
        }
    }

    private suspend fun runRuleInternal(rule: FlowRule, triggerLabel: String, depth: Int = 0) {
        if (depth > 5) {
            appendLog(
                FlowLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    ruleName = rule.name,
                    triggerLabel = triggerLabel,
                    ok = false,
                    detail = "Sub-flow recursion limit (5) reached",
                ),
            )
            return
        }
        if (!runningFlows.add(rule.id)) {
            appendLog(
                FlowLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    ruleName = rule.name,
                    triggerLabel = triggerLabel,
                    ok = true,
                    detail = "Skipped overlapping run",
                ),
            )
            return
        }
        val startedAt = System.currentTimeMillis()
        val vars = buildVars(triggerLabel)
        val persistedVars = persistableVariables(vars)
        val records = ArrayList<StepRecord>(rule.steps.size)
        var status = RunStatus.OK
        var stoppedByFlow = false
        var crash: String? = null
        try {
            for ((index, step) in rule.steps.withIndex()) {
                if (step.action == FlowAction.STOP_FLOW) {
                    stoppedByFlow = true
                    break
                }
                val stepStart = System.currentTimeMillis()
                val outcome = runOneStep(rule, step, vars, depth)
                records += StepRecord(
                    index = index,
                    stepId = step.id,
                    actionName = step.action.name,
                    label = step.action.label,
                    status = outcome.result.status,
                    reason = outcome.result.reason,
                    attempts = outcome.attempts,
                    durationMs = System.currentTimeMillis() - stepStart,
                )
                if (!outcome.result.isOk) {
                    if (status == RunStatus.OK) status = RunStatus.PARTIAL
                    if (step.onError == StepErrorMode.STOP) {
                        status = RunStatus.ABORTED
                        break
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            status = RunStatus.ABORTED
            crash = e.message ?: "Execution error"
            SpectraLog.w(TAG, "Flow '${rule.name}' failed", e)
        } finally {
            runningFlows.remove(rule.id)
        }
        val summary = crash ?: summarizeRun(rule.steps.size, records, status, stoppedByFlow)
        val record = FlowRunRecord(
            id = java.util.UUID.randomUUID().toString(),
            ruleId = rule.id,
            ruleName = rule.name,
            triggerLabel = triggerLabel,
            startedAtMs = startedAt,
            durationMs = System.currentTimeMillis() - startedAt,
            status = status,
            summary = summary,
            steps = records,
            variables = persistedVars,
        )
        appendLog(record.toLogEntry())
        history?.let { h -> scope.launch(Dispatchers.IO) { h.append(record) } }
    }

    /** Checks prerequisites, then runs one step under its error settings. Never throws except on cancellation. */
    private suspend fun runOneStep(
        rule: FlowRule,
        step: FlowStep,
        vars: MutableMap<String, String>,
        depth: Int,
    ): StepOutcome {
        prerequisiteFor(step.action)?.let { need ->
            val met = when (need) {
                StepPrerequisite.SHIZUKU -> ShizukuManager.isReady()
                StepPrerequisite.ACCESSIBILITY -> SpectraAccessibilityService.instance != null || ShizukuManager.isReady()
            }
            if (!met) return StepOutcome(StepResult.skipped(need.reason), attempts = 1)
        }
        return runStepWithPolicy(step.onError, step.retries) {
            try {
                // Expanded on every attempt, so a retry sees variables an earlier step changed.
                val expanded = if (step.action == FlowAction.SHELL) {
                    expandShellVariables(step.param.trim(), vars)
                } else {
                    expandFlowVariables(step.param.trim(), vars)
                }
                if (executeStep(rule, step.action, expanded, vars, depth)) {
                    StepResult.OK
                } else if (expanded.isBlank() && step.action.paramHint != null) {
                    StepResult.failed("Did not succeed. The step has no parameter (${step.action.paramHint})")
                } else {
                    StepResult.failed("The action did not succeed")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                SpectraLog.w(TAG, "Step '${step.action.label}' threw", e)
                StepResult.failed(e.message ?: e::class.java.simpleName)
            }
        }
    }

    private fun buildVars(triggerLabel: String): MutableMap<String, String> {
        val bm = appContext.getSystemService(BatteryManager::class.java)
        val battery = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
        val charging = bm?.isCharging == true
        val am = appContext.getSystemService(AudioManager::class.java)
        val ringer = when (am?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "silent"
            AudioManager.RINGER_MODE_VIBRATE -> "vibrate"
            else -> "sound"
        }
        val now = Date()
        val out = HashMap<String, String>(globalVars)
        out["BATTERY"] = battery.toString()
        out["CHARGING"] = charging.toString()
        out["TIME"] = SimpleDateFormat("HH:mm", Locale.US).format(now)
        out["DATE"] = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        out["APP"] = lastForegroundPkg
        out["WIFI_SSID"] = currentWifiSsid()
        out["RINGER"] = ringer
        out["TRIGGER"] = triggerLabel
        out["NOTIF_PKG"] = lastNotifPkg
        out["NOTIF_TITLE"] = lastNotifTitle
        out.putIfAbsent("HTTP_RESP", "")
        return out
    }

    private fun evaluateConditions(rule: FlowRule): Boolean {
        if (rule.conditions.isEmpty()) return true
        val bm = appContext.getSystemService(BatteryManager::class.java)
        val battery = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val charging = bm?.isCharging == true
        val pm = appContext.getSystemService(PowerManager::class.java)
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return rule.conditions.all { cond ->
            val p = cond.param.trim()
            when (cond.type) {
                FlowConditionType.BATTERY_BELOW -> p.toIntOrNull()?.let { battery in 0 until it } ?: false
                FlowConditionType.BATTERY_ABOVE -> p.toIntOrNull()?.let { battery >= it } ?: false
                FlowConditionType.IS_CHARGING -> charging
                FlowConditionType.NOT_CHARGING -> !charging
                FlowConditionType.TIME_BETWEEN -> isTimeInFlowWindow(nowMin, p)
                FlowConditionType.WIFI_IS_CONNECTED -> isWifiConnected()
                FlowConditionType.WIFI_SSID_EQUALS -> currentWifiSsid().equals(p, ignoreCase = true)
                FlowConditionType.SCREEN_IS_ON -> pm?.isInteractive == true
                FlowConditionType.HEADSET_IS_PLUGGED -> isHeadsetPlugged()
                FlowConditionType.DARK_MODE_IS_ON ->
                    (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                FlowConditionType.SHIZUKU_READY -> ShizukuManager.isReady()
                FlowConditionType.FOREGROUND_APP_IS -> lastForegroundPkg == p
                FlowConditionType.BLUETOOTH_IS_CONNECTED -> {
                    val bm = context.getSystemService(android.bluetooth.BluetoothManager::class.java)
                    runCatching { bm?.adapter?.isEnabled == true }.getOrDefault(false)
                }
                FlowConditionType.AIRPLANE_MODE_IS_ON -> {
                    runCatching {
                        android.provider.Settings.Global.getInt(context.contentResolver, android.provider.Settings.Global.AIRPLANE_MODE_ON, 0) != 0
                    }.getOrDefault(false)
                }
                FlowConditionType.BATTERY_SAVER_IS_ON -> {
                    val pm = context.getSystemService(android.os.PowerManager::class.java)
                    pm?.isPowerSaveMode == true
                }
                FlowConditionType.NFC_IS_ENABLED -> {
                    val na = android.nfc.NfcAdapter.getDefaultAdapter(context)
                    na?.isEnabled == true
                }
                FlowConditionType.DAY_OF_WEEK_IS -> {
                    val today = java.time.LocalDate.now().dayOfWeek.name.take(3)
                    p.split(',').any { it.trim().equals(today, ignoreCase = true) }
                }
                FlowConditionType.VAR_EQUALS -> {
                    val k = p.substringBefore('=').trim()
                    val v = p.substringAfter('=', "").trim()
                    globalVars[k] == v
                }
                FlowConditionType.VAR_CONTAINS -> {
                    val k = p.substringBefore('=').trim()
                    val v = p.substringAfter('=', "").trim()
                    globalVars[k]?.contains(v, ignoreCase = true) == true
                }
                FlowConditionType.APP_IS_FROZEN -> {
                    app.spectra.tweaker.features.freezer.FreezerManager.isFrozen(context, p.trim())
                }
                FlowConditionType.IN_GEOFENCE -> globalVars["GEOFENCE"].orEmpty().equals(p.trim(), ignoreCase = true)
                FlowConditionType.CHARGER_TYPE_IS -> globalVars["CHARGER_TYPE"].orEmpty().equals(p.trim(), ignoreCase = true)
                FlowConditionType.SCREEN_IS_LOCKED -> {
                    val km = context.getSystemService(android.app.KeyguardManager::class.java)
                    km?.isKeyguardLocked == true
                }
                FlowConditionType.MEDIA_IS_PLAYING -> {
                    val am = context.getSystemService(android.media.AudioManager::class.java)
                    am?.isMusicActive == true
                }
                FlowConditionType.APP_IS_RUNNING -> lastForegroundPkg == p.trim()
            }
        }
    }

    private suspend fun executeStep(
        rule: FlowRule,
        action: FlowAction,
        param: String,
        vars: MutableMap<String, String>,
        depth: Int = 0,
    ): Boolean {
        return when (action) {
            FlowAction.WIFI_ON -> runShell("svc wifi enable")
            FlowAction.FREEZE_APP -> {
                val state = app.spectra.tweaker.features.freezer.FreezerStore.load()
                app.spectra.tweaker.features.freezer.FreezerManager.freeze(
                    context, param.trim(), state.settings.mode, state.settings.forceStop,
                ).ok
            }
            FlowAction.UNFREEZE_APP -> app.spectra.tweaker.features.freezer.FreezerManager.unfreeze(context, param.trim()).ok
            FlowAction.FREEZE_GROUP -> {
                val state = app.spectra.tweaker.features.freezer.FreezerStore.load()
                val g = state.groups.firstOrNull { it.id == param.trim() || it.name.equals(param.trim(), ignoreCase = true) }
                if (g == null) false
                else app.spectra.tweaker.features.freezer.FreezerManager.freezeBatch(
                    context, g.packages, state.settings.mode, state.settings.forceStop,
                ).any { it.ok }
            }
            FlowAction.UNFREEZE_GROUP -> {
                val state = app.spectra.tweaker.features.freezer.FreezerStore.load()
                val g = state.groups.firstOrNull { it.id == param.trim() || it.name.equals(param.trim(), ignoreCase = true) }
                if (g == null) false
                else app.spectra.tweaker.features.freezer.FreezerManager.unfreezeBatch(context, g.packages).any { it.ok }
            }
            FlowAction.WIFI_OFF -> runShell("svc wifi disable")
            FlowAction.DATA_ON -> runShell("svc data enable")
            FlowAction.DATA_OFF -> runShell("svc data disable")
            FlowAction.BLUETOOTH_ON -> runShell("cmd bluetooth_manager enable") || runShell("svc bluetooth enable")
            FlowAction.BLUETOOTH_OFF -> runShell("cmd bluetooth_manager disable") || runShell("svc bluetooth disable")
            FlowAction.NFC_ON -> runShell("svc nfc enable")
            FlowAction.NFC_OFF -> runShell("svc nfc disable")
            FlowAction.AIRPLANE_ON -> runShell("cmd connectivity airplane-mode enable")
            FlowAction.AIRPLANE_OFF -> runShell("cmd connectivity airplane-mode disable")
            FlowAction.DARK_MODE_ON -> runShell("cmd uimode night yes")
            FlowAction.DARK_MODE_OFF -> runShell("cmd uimode night no")
            FlowAction.SAVER_ON -> runShell("cmd power set-mode 1")
            FlowAction.SAVER_OFF -> runShell("cmd power set-mode 0")
            FlowAction.ROTATE_ON -> putSystemInt(Settings.System.ACCELEROMETER_ROTATION, 1)
            FlowAction.ROTATE_OFF -> putSystemInt(Settings.System.ACCELEROMETER_ROTATION, 0)
            FlowAction.NIGHT_LIGHT_ON -> putSecureInt("night_display_activated", 1)
            FlowAction.NIGHT_LIGHT_OFF -> putSecureInt("night_display_activated", 0)
            FlowAction.EXTRA_DIM_ON -> putSecureInt("reduce_bright_colors_activated", 1)
            FlowAction.EXTRA_DIM_OFF -> putSecureInt("reduce_bright_colors_activated", 0)
            FlowAction.BRIGHTNESS_SET -> setBrightness(param.toFloatOrNull())
            FlowAction.AUTO_BRIGHTNESS_ON -> CcBrightness.setAuto(appContext, true)
            FlowAction.AUTO_BRIGHTNESS_OFF -> CcBrightness.setAuto(appContext, false)
            FlowAction.TORCH_ON -> setTorch(true)
            FlowAction.TORCH_OFF -> setTorch(false)
            FlowAction.RINGER_NORMAL -> setRinger(AudioManager.RINGER_MODE_NORMAL)
            FlowAction.RINGER_VIBRATE -> setRinger(AudioManager.RINGER_MODE_VIBRATE)
            FlowAction.RINGER_SILENT -> setRinger(AudioManager.RINGER_MODE_SILENT)
            FlowAction.DND_ON -> setDnd(NotificationManager.INTERRUPTION_FILTER_NONE)
            FlowAction.DND_OFF -> setDnd(NotificationManager.INTERRUPTION_FILTER_ALL)
            FlowAction.MEDIA_VOLUME -> setVolume(AudioManager.STREAM_MUSIC, param.toIntOrNull())
            FlowAction.RING_VOLUME -> setVolume(AudioManager.STREAM_RING, param.toIntOrNull())
            FlowAction.ALARM_VOLUME -> setVolume(AudioManager.STREAM_ALARM, param.toIntOrNull())
            FlowAction.MEDIA_PLAY_PAUSE -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            FlowAction.MEDIA_NEXT -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            FlowAction.MEDIA_PREV -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            FlowAction.GLOBAL_LOCK_SCREEN -> performGlobal(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            FlowAction.GLOBAL_HOME -> performGlobal(AccessibilityService.GLOBAL_ACTION_HOME)
            FlowAction.GLOBAL_BACK -> performGlobal(AccessibilityService.GLOBAL_ACTION_BACK)
            FlowAction.GLOBAL_RECENTS -> performGlobal(AccessibilityService.GLOBAL_ACTION_RECENTS)
            FlowAction.GLOBAL_SCREENSHOT -> performGlobal(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            FlowAction.OPEN_CONTROL_CENTER -> {
                val svc = SpectraAccessibilityService.instance ?: return false
                mainHandler.post { svc.openControlCenter() }
                true
            }
            FlowAction.OPEN_POWER_MENU -> {
                val svc = SpectraAccessibilityService.instance ?: return false
                mainHandler.post { svc.showPowerMenu("flow") }
                true
            }
            FlowAction.TAP_SCREEN -> dispatchTap(param)
            FlowAction.SWIPE_SCREEN -> dispatchSwipe(param)
            FlowAction.WAIT_SECONDS -> {
                val sec = param.toDoubleOrNull()?.coerceIn(0.05, 3600.0) ?: 1.0
                delay((sec * 1000.0).toLong())
                true
            }
            FlowAction.SET_CLIPBOARD -> {
                withContext(Dispatchers.Main) {
                    val cm = appContext.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText("Spectra Flow", param))
                }
                true
            }
            FlowAction.VIBRATE -> {
                val ms = (param.toLongOrNull() ?: 120L).coerceIn(10L, 5000L)
                val vib = appContext.getSystemService(Vibrator::class.java)
                vib?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                true
            }
            FlowAction.TOAST -> {
                if (param.isNotBlank()) {
                    mainHandler.post { Toast.makeText(appContext, param, Toast.LENGTH_SHORT).show() }
                }
                true
            }
            FlowAction.NOTIFY -> {
                notify(rule, param)
                true
            }
            FlowAction.LAUNCH_APP -> launchApp(param)
            FlowAction.LAUNCH_ACTIVITY -> launchActivity(param)
            FlowAction.OPEN_URL -> openUrl(param)
            FlowAction.HTTP_GET -> httpGet(param, vars)
            FlowAction.SHELL -> runShell(param)
            FlowAction.FORCE_STOP_APP -> {
                val pkg = param.trim()
                if (app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(pkg)) {
                    runShell("am force-stop ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(pkg)}")
                } else false
            }
            FlowAction.CLEAR_APP_CACHE -> {
                val pkg = param.trim()
                if (app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(pkg)) {
                    runShell("pm clear --cache-only ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(pkg)}")
                } else false
            }
            FlowAction.PUT_SETTING_GLOBAL -> {
                val k = param.substringBefore('=').trim()
                val v = param.substringAfter('=', "").trim()
                if (k.matches(Regex("^[a-zA-Z0-9_.-]+$"))) runShell("settings put global $k ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(v)}") else false
            }
            FlowAction.PUT_SETTING_SECURE -> {
                val k = param.substringBefore('=').trim()
                val v = param.substringAfter('=', "").trim()
                if (k.matches(Regex("^[a-zA-Z0-9_.-]+$"))) runShell("settings put secure $k ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(v)}") else false
            }
            FlowAction.PUT_SETTING_SYSTEM -> {
                val k = param.substringBefore('=').trim()
                val v = param.substringAfter('=', "").trim()
                if (k.matches(Regex("^[a-zA-Z0-9_.-]+$"))) runShell("settings put system $k ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(v)}") else false
            }
            FlowAction.INPUT_KEYEVENT -> {
                val code = param.trim().toIntOrNull()
                if (code != null) runShell("input keyevent $code") else false
            }
            FlowAction.INPUT_TAP -> {
                val parts = param.trim().split(Regex("\\s+"))
                val x = parts.getOrNull(0)?.toIntOrNull()
                val y = parts.getOrNull(1)?.toIntOrNull()
                if (x != null && y != null) runShell("input tap $x $y") else false
            }
            FlowAction.INPUT_TEXT -> {
                val txt = param.trim()
                if (txt.isNotBlank()) runShell("input text ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(txt)}") else false
            }
            FlowAction.TTS_SPEAK -> {
                runCatching {
                    var ttsRef: android.speech.tts.TextToSpeech? = null
                    ttsRef = android.speech.tts.TextToSpeech(context) { status ->
                        if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                            ttsRef?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {}
                                override fun onDone(utteranceId: String?) { ttsRef?.shutdown() }
                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) { ttsRef?.shutdown() }
                            })
                            ttsRef?.speak(param, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "spectra_flow_${System.currentTimeMillis()}")
                        } else {
                            ttsRef?.shutdown()
                        }
                    }
                    true
                }.getOrDefault(false)
            }
            FlowAction.SEND_INTENT -> {
                val action = param.substringBefore('|').trim()
                if (action.isBlank()) false else runCatching {
                    val intent = Intent(action)
                    param.substringAfter('|', "").split('&').forEach { kv ->
                        val k = kv.substringBefore('=').trim()
                        val v = kv.substringAfter('=', "").trim()
                        if (k.isNotBlank()) intent.putExtra(k, v)
                    }
                    context.sendBroadcast(intent)
                    true
                }.getOrDefault(false)
            }
            FlowAction.HTTP_POST -> {
                val urlStr = param.substringBefore('|').trim()
                val body = param.substringAfter('|', "{}")
                if (urlStr.isBlank()) false else withContext(Dispatchers.IO) {
                    runCatching {
                        val conn = (java.net.URL(urlStr).openConnection() as java.net.HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 8000
                            readTimeout = 8000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json")
                        }
                        conn.outputStream.use { it.write(body.toByteArray()) }
                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val resp = stream?.bufferedReader()?.use { it.readText().take(2048) }.orEmpty()
                        vars["HTTP_RESP"] = resp
                        globalVars["HTTP_RESP"] = resp
                        conn.disconnect()
                        code in 200..299
                    }.getOrDefault(false)
                }
            }
            FlowAction.SET_SCREEN_TIMEOUT -> {
                val sec = param.trim().toIntOrNull()
                if (sec != null && sec > 0) runShell("settings put system screen_off_timeout ${sec * 1000}") else false
            }
            FlowAction.SET_ANIMATION_SCALE -> {
                val scale = param.trim().toFloatOrNull()
                if (scale != null && scale in 0f..5f) {
                    runShell("settings put global window_animation_scale $scale") &&
                        runShell("settings put global transition_animation_scale $scale") &&
                        runShell("settings put global animator_duration_scale $scale")
                } else false
            }
            FlowAction.RUN_SUBFLOW -> {
                val target = rules.firstOrNull { it.id == param.trim() || it.name.equals(param.trim(), ignoreCase = true) }
                if (target != null && target.id != rule.id) {
                    runRuleInternal(target, "subflow", depth + 1)
                    true
                } else false
            }
            FlowAction.SET_GLOBAL_VAR -> {
                val k = param.substringBefore('=').trim()
                val v = param.substringAfter('=', "").trim()
                if (k.isNotBlank()) { globalVars[k] = v; vars[k] = v; true } else false
            }
            FlowAction.STOP_FLOW -> false
            FlowAction.TORCH_TOGGLE -> {
                val cm = context.getSystemService(android.hardware.camera2.CameraManager::class.java)
                val next = !(globalVars["TORCH_ON"] == "true")
                runCatching {
                    val id = cm?.cameraIdList?.firstOrNull() ?: return@runCatching false
                    cm.setTorchMode(id, next)
                    globalVars["TORCH_ON"] = next.toString()
                    true
                }.getOrDefault(false)
            }
            FlowAction.DND_TOGGLE -> {
                val nm = context.getSystemService(android.app.NotificationManager::class.java)
                if (nm == null || !nm.isNotificationPolicyAccessGranted) false
                else {
                    val next = if (nm.currentInterruptionFilter == android.app.NotificationManager.INTERRUPTION_FILTER_ALL) {
                        android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    } else android.app.NotificationManager.INTERRUPTION_FILTER_ALL
                    nm.setInterruptionFilter(next)
                    true
                }
            }
            FlowAction.WIFI_TOGGLE -> {
                val wm = context.getSystemService(android.net.wifi.WifiManager::class.java)
                runShell(if (wm?.isWifiEnabled == true) "svc wifi disable" else "svc wifi enable")
            }
            FlowAction.BLUETOOTH_TOGGLE -> {
                val bm = context.getSystemService(android.bluetooth.BluetoothManager::class.java)
                val enabled = bm?.adapter?.isEnabled == true
                runShell(if (enabled) "cmd bluetooth_manager disable" else "cmd bluetooth_manager enable")
            }
            FlowAction.HOTSPOT_TOGGLE -> {
                val next = !(globalVars["HOTSPOT_ON"] == "true")
                val ok = runShell(if (next) "cmd wifi start-softap" else "cmd wifi stop-softap")
                if (ok) globalVars["HOTSPOT_ON"] = next.toString()
                ok
            }
        }
    }

    private fun isWifiConnected(): Boolean {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    @Suppress("DEPRECATION")
    private fun currentWifiSsid(): String {
        val wm = appContext.getSystemService(WifiManager::class.java) ?: return ""
        val raw = runCatching { wm.connectionInfo?.ssid }.getOrNull().orEmpty()
        return raw.removePrefix("\"").removeSuffix("\"").let { if (it == "<unknown ssid>") "" else it }
    }

    private fun isHeadsetPlugged(): Boolean {
        val am = appContext.getSystemService(AudioManager::class.java) ?: return false
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == android.media.AudioDeviceInfo.TYPE_USB_HEADSET
        }
    }

    private fun putSystemInt(key: String, value: Int): Boolean {
        if (Settings.System.canWrite(appContext) &&
            runCatching { Settings.System.putInt(appContext.contentResolver, key, value) }.getOrDefault(false)
        ) {
            return true
        }
        return runShell("settings put system $key $value")
    }

    private fun putSecureInt(key: String, value: Int): Boolean {
        if (runCatching { Settings.Secure.putInt(appContext.contentResolver, key, value) }.getOrDefault(false)) {
            return true
        }
        return runShell("settings put secure $key $value")
    }

    private fun setBrightness(percent: Float?): Boolean {
        if (percent == null) return false
        val frac = (percent / 100f).coerceIn(0f, 1f)
        if (CcDisplayBrightness.isAvailable()) {
            CcDisplayBrightness.commit(CcBrightness.sliderToLinear(appContext, frac))
            return true
        }
        return CcBrightness.writeLive(appContext, frac) || CcBrightness.commitViaShell(appContext, frac)
    }

    private fun setTorch(on: Boolean): Boolean {
        val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = FlashlightUtil.getTorchCameraId(appContext) ?: return false
        return runCatching { cm.setTorchMode(id, on); true }.getOrDefault(false)
    }

    private fun setRinger(mode: Int): Boolean {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return runCatching { am.ringerMode = mode; true }.getOrDefault(false)
    }

    private fun setDnd(filter: Int): Boolean {
        val nm = appContext.getSystemService(NotificationManager::class.java) ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        nm.setInterruptionFilter(filter)
        return true
    }

    private fun setVolume(stream: Int, percent: Int?): Boolean {
        if (percent == null) return false
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(stream)
        am.setStreamVolume(stream, (max * percent.coerceIn(0, 100)) / 100, 0)
        return true
    }

    private fun sendMediaKey(keyCode: Int): Boolean {
        val am = appContext.getSystemService(AudioManager::class.java) ?: return false
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return true
    }

    private fun performGlobal(action: Int): Boolean =
        app.spectra.tweaker.features.privileged.PrivilegedActions.global(action)

    private fun dispatchTap(param: String): Boolean {
        val parts = param.split(',').mapNotNull { it.trim().toFloatOrNull() }
        if (parts.size < 2) return false
        if (app.spectra.tweaker.features.privileged.PrivilegedActions.tap(parts[0], parts[1])) return true
        val svc = SpectraAccessibilityService.instance ?: return false
        val path = Path().apply { moveTo(parts[0], parts[1]) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 40L))
            .build()
        return svc.dispatchGesture(gesture, null, null)
    }

    private fun dispatchSwipe(param: String): Boolean {
        val parts = param.split(',').mapNotNull { it.trim().toFloatOrNull() }
        if (parts.size < 4) return false
        val dur = parts.getOrNull(4)?.toLong()?.coerceIn(50L, 5000L) ?: 250L
        if (app.spectra.tweaker.features.privileged.PrivilegedActions.swipe(parts[0], parts[1], parts[2], parts[3], dur)) return true
        val svc = SpectraAccessibilityService.instance ?: return false
        val path = Path().apply {
            moveTo(parts[0], parts[1])
            lineTo(parts[2], parts[3])
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, dur))
            .build()
        return svc.dispatchGesture(gesture, null, null)
    }

    private fun startActivityBal(intent: Intent): Boolean {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opts = ActivityOptions.makeBasic().apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                    )
                }
            }
            appContext.startActivity(intent, opts.toBundle())
            true
        }.getOrDefault(false)
    }

    private fun launchApp(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        val intent = appContext.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return startActivityBal(intent)
    }

    private fun launchActivity(component: String): Boolean {
        val cn = ComponentName.unflattenFromString(component) ?: return false
        return startActivityBal(Intent().setComponent(cn))
    }

    private fun openUrl(url: String): Boolean {
        if (url.isBlank()) return false
        return startActivityBal(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private suspend fun httpGet(urlStr: String, vars: MutableMap<String, String>): Boolean =
        withContext(Dispatchers.IO) {
            if (urlStr.isBlank()) return@withContext false
            runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    requestMethod = "GET"
                }
                try {
                    val code = conn.responseCode
                    val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.use { it.readText() }?.take(1024).orEmpty()
                    vars["HTTP_RESP"] = body
                    code in 200..299
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(false)
        }

    private fun notify(rule: FlowRule, text: String) {
        val body = text.ifBlank { rule.name }
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val n = NotificationCompat.Builder(appContext, SpectraApp.CHANNEL_ALERTS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(rule.name)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()
        nm.notify(rule.id.hashCode(), n)
    }

    private fun runShell(command: String): Boolean {
        if (command.isBlank() || !ShizukuManager.isReady()) return false
        return ShizukuProcessHelper.runCommand(command)
    }

    companion object {
        private const val TAG = "FlowEngine"
        private const val DEBOUNCE_MS = 1_500L
        @Volatile private var historyLoaded = false

        @Volatile private var activeEngine: FlowEngine? = null
        @Volatile var pendingNfc: Triple<String, String, Long>? = null
        private val _logs = MutableStateFlow<List<FlowLogEntry>>(emptyList())
        val logs: StateFlow<List<FlowLogEntry>> = _logs.asStateFlow()

        private fun appendLog(entry: FlowLogEntry) {
            _logs.update { current -> (listOf(entry) + current).take(30) }
        }

        fun getInstance(): FlowEngine? = activeEngine

        fun onAppOpened(pkg: String) {
            val eng = activeEngine ?: return
            if (pkg == eng.lastForegroundPkg) return
            eng.lastForegroundPkg = pkg
            eng.dispatchMatching(FlowTrigger.APP_OPENED) { rule ->
                val f = rule.triggerParam.trim()
                f.isEmpty() || pkg.equals(f, ignoreCase = true)
            }
        }

        fun onAppClosed(pkg: String) {
            activeEngine?.onAppClosed(pkg)
        }

        fun onNotificationPosted(pkg: String, title: String) {
            val eng = activeEngine ?: return
            eng.lastNotifPkg = pkg
            eng.lastNotifTitle = title
            eng.dispatchMatching(FlowTrigger.NOTIFICATION_POSTED) { rule ->
                val f = rule.triggerParam.trim()
                f.isEmpty() || pkg.equals(f, ignoreCase = true) || title.contains(f, ignoreCase = true)
            }
        }

        fun runFlowNow(context: Context, rule: FlowRule) {
            val eng = activeEngine
            if (eng != null) {
                eng.runManual(rule)
            } else {
                FlowEngine(context.applicationContext).also { tmp ->
                    tmp.scope.launch {
                        tmp.runRuleInternal(rule, "Manual")
                    }
                }
            }
        }
    }
}
