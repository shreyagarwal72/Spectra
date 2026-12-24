// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.taskmanager

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ActiveAppInfo(
    val packageName: String,
    val appName: String,
    val pid: Int,
    val uid: Int,
    val pssKb: Long,
    val rssKb: Long,
    val vmRssKb: Long,
    val memoryKb: Long,
    val processState: String,
    val hasForegroundService: Boolean,
    val cpuPercent: Float,
    val uptime: String,
    val versionName: String,
    val isSystem: Boolean,
)

data class BackgroundAppInfo(
    val packageName: String,
    val appName: String,
    val isSystem: Boolean,
    val services: List<BackgroundService>,
)

data class ActiveAppsSnapshot(
    val apps: List<ActiveAppInfo>,
    val shizukuReady: Boolean,
    val totalMb: Long,
    val availMb: Long,
    val usedMb: Long,
)

/**
 * Shared data layer for Spectra's Active Apps screen and Control Center's active apps pill/sheet.
 * Uses Shizuku (`dumpsys meminfo`, `dumpsys activity services`, `ps`, `/proc/<pid>/status`)
 * instead of `ActivityManager.runningAppProcesses`.
 */
object ActiveAppsHelper {
    private const val TAG = "ActiveAppsHelper"

    private val MEMINFO_LINE_REGEX = Regex("""^\s*([\d,]+)K:\s+([^\s(]+)\s+\(pid\s+(\d+)(?:\s*/\s*([^)]+))?\)""")
    private val SERVICE_RECORD_REGEX = Regex("""ServiceRecord\{[0-9a-fA-F]+\s+u\d+\s+([^/\s]+)/[^\s}]+\}""")
    private val PROCESS_RECORD_PID_REGEX = Regex("""ProcessRecord\{[0-9a-fA-F]+\s+(\d+):""")
    private val PS_LINE_REGEX = Regex("""^\s*(\d+)\s+([0-9.]+)\s+(\S+)\s+(.+)$""")
    private val VMRSS_LINE_REGEX = Regex("""^(\d+):VmRSS:\s*(\d+)\s*kB""", RegexOption.IGNORE_CASE)

    fun getRamInfo(context: Context): Triple<Long, Long, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val totalMb = info.totalMem / 1024L / 1024L
        val availMb = info.availMem / 1024L / 1024L
        return Triple(totalMb, availMb, (totalMb - availMb).coerceAtLeast(0L))
    }

    fun appInfoIntent(packageName: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    suspend fun forceStopApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        if (!ShellInputValidator.isValidPackageName(packageName)) return@withContext false
        if (!ShizukuManager.isReady()) return@withContext false
        if (!app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(packageName)) false
        else runCatching { ShizukuProcessHelper.runCommand("am force-stop ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(packageName)}") }.getOrDefault(false)
    }

    suspend fun getActiveApps(
        context: Context,
        includeSystem: Boolean = false,
    ): ActiveAppsSnapshot = withContext(Dispatchers.IO) {
        val (totalMb, availMb, usedMb) = runCatching { getRamInfo(context) }.getOrDefault(Triple(0L, 0L, 0L))
        if (!ShizukuManager.isReady()) {
            return@withContext ActiveAppsSnapshot(
                apps = emptyList(),
                shizukuReady = false,
                totalMb = totalMb,
                availMb = availMb,
                usedMb = usedMb,
            )
        }

        val apps = runCatching {
            queryActiveAppsViaShizuku(context, includeSystem = includeSystem, foregroundOnly = false)
        }.onFailure {
            SpectraLog.w(TAG, "getActiveApps failed", it)
        }.getOrDefault(emptyList())

        ActiveAppsSnapshot(
            apps = apps,
            shizukuReady = true,
            totalMb = totalMb,
            availMb = availMb,
            usedMb = usedMb,
        )
    }

    /** Apps with running services. Returns null if the list could not be read. */
    suspend fun getBackgroundApps(context: Context, includeSystem: Boolean): List<BackgroundAppInfo>? =
        withContext(Dispatchers.IO) {
            if (!ShizukuManager.isReady()) return@withContext null
            runCatching {
                val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("dumpsys activity services")
                if (!ok) return@runCatching null
                val pm = context.packageManager
                val installed = buildInstalledAppMap(pm)
                BackgroundServicesParser.parse(out).mapNotNull { (pkg, services) ->
                    if (pkg == context.packageName) return@mapNotNull null
                    val info = installed[pkg] ?: return@mapNotNull null
                    val system = isSystemApp(info)
                    if (!includeSystem && system) return@mapNotNull null
                    val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(pkg)
                    BackgroundAppInfo(pkg, label, system, services)
                }.sortedBy { it.appName.lowercase() }
            }.onFailure {
                SpectraLog.w(TAG, "getBackgroundApps failed", it)
            }.getOrNull()
        }

    /**
     * Returns apps currently running a foreground service (`isForeground=true` in `dumpsys activity services`).
     * Falls back to `ActivityManager.getRunningServices` when Shizuku is not ready.
     */
    suspend fun getForegroundServiceApps(context: Context): List<ActiveAppInfo> = withContext(Dispatchers.IO) {
        if (ShizukuManager.isReady()) {
            return@withContext runCatching {
                queryActiveAppsViaShizuku(context, includeSystem = true, foregroundOnly = true)
            }.onFailure {
                SpectraLog.w(TAG, "getForegroundServiceApps failed", it)
            }.getOrDefault(emptyList())
        }
        return@withContext runCatching {
            fallbackForegroundServices(context)
        }.getOrDefault(emptyList())
    }

    private fun queryActiveAppsViaShizuku(
        context: Context,
        includeSystem: Boolean,
        foregroundOnly: Boolean,
    ): List<ActiveAppInfo> {
        val pm = context.packageManager
        val installedMap = buildInstalledAppMap(pm)

        val fgResult = parseForegroundServicesViaShizuku()
        if (foregroundOnly && fgResult.packages.isEmpty()) return emptyList()

        val memInfo = parseMemInfoViaShizuku()
        val psMap = parsePsViaShizuku()

        // Collect all PIDs that still need VmRSS from /proc/<pid>/status
        val allPids = LinkedHashSet<Int>()
        memInfo.values.forEach { if (it.pid > 0) allPids.add(it.pid) }
        fgResult.pidByPackage.values.forEach { if (it > 0) allPids.add(it) }
        val vmRssMap = if (allPids.isNotEmpty()) readVmRssBatch(allPids.take(80)) else emptyMap()

        // Aggregate per package
        val byPkg = LinkedHashMap<String, MutableAppAgg>()

        for ((_, proc) in memInfo) {
            val pkg = proc.processName.substringBefore(':')
            val appInfo = installedMap[pkg] ?: continue
            if (pkg == context.packageName) continue
            val isSystem = isSystemApp(appInfo)
            if (!includeSystem && isSystem) continue
            val isFg = pkg in fgResult.packages
            if (foregroundOnly && !isFg) continue

            val ps = psMap[proc.pid]
            val vmRss = vmRssMap[proc.pid] ?: 0L
            val agg = byPkg.getOrPut(pkg) { MutableAppAgg(pkg, appInfo, isSystem) }
            agg.pssKb += proc.pssKb
            agg.rssKb += proc.rssKb
            agg.vmRssKb += vmRss
            if (agg.primaryPid <= 0 || proc.pssKb > agg.primaryPidMem) {
                agg.primaryPid = proc.pid
                agg.primaryPidMem = proc.pssKb
                if (ps != null) agg.uptime = ps.uptime
            }
            if (ps != null) agg.cpuPercent += ps.cpuPercent
            if (isFg) agg.hasForegroundService = true
            agg.state = pickHigherState(agg.state, normalizeState(proc.stateHint, isFg))
        }

        // Ensure foreground-service packages not listed in meminfo still appear
        for (pkg in fgResult.packages) {
            if (pkg in byPkg || pkg == context.packageName) continue
            val appInfo = installedMap[pkg] ?: continue
            val isSystem = isSystemApp(appInfo)
            if (!includeSystem && isSystem) continue
            val pid = fgResult.pidByPackage[pkg] ?: -1
            val ps = if (pid > 0) psMap[pid] else null
            val vmRss = if (pid > 0) (vmRssMap[pid] ?: 0L) else 0L
            val agg = MutableAppAgg(pkg, appInfo, isSystem).apply {
                primaryPid = pid
                vmRssKb = vmRss
                hasForegroundService = true
                state = "Foreground Service"
                if (ps != null) {
                    cpuPercent = ps.cpuPercent
                    uptime = ps.uptime
                }
            }
            byPkg[pkg] = agg
        }

        val out = byPkg.values.map { agg ->
            val label = runCatching { pm.getApplicationLabel(agg.appInfo).toString() }.getOrDefault(agg.pkg)
            val version = runCatching {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(agg.pkg, 0)?.versionName ?: ""
            }.getOrDefault("")
            val primaryMem = when {
                agg.pssKb > 0L -> agg.pssKb
                agg.rssKb > 0L -> agg.rssKb
                else -> agg.vmRssKb
            }
            ActiveAppInfo(
                packageName = agg.pkg,
                appName = label,
                pid = agg.primaryPid,
                uid = agg.appInfo.uid,
                pssKb = agg.pssKb,
                rssKb = agg.rssKb,
                vmRssKb = agg.vmRssKb,
                memoryKb = primaryMem,
                processState = agg.state.ifBlank { "Running" },
                hasForegroundService = agg.hasForegroundService,
                cpuPercent = agg.cpuPercent,
                uptime = agg.uptime,
                versionName = version,
                isSystem = agg.isSystem,
            )
        }

        return out.sortedByDescending { it.memoryKb }
    }

    private data class FgServicesResult(
        val packages: Set<String>,
        val pidByPackage: Map<String, Int>,
    )

    private fun parseForegroundServicesViaShizuku(): FgServicesResult {
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("dumpsys activity services")
        if (!ok || out.isBlank()) return FgServicesResult(emptySet(), emptyMap())
        val pkgs = LinkedHashSet<String>()
        val pids = HashMap<String, Int>()
        var currentPkg: String? = null
        var currentPid = -1
        for (line in out.lineSequence()) {
            val svcMatch = SERVICE_RECORD_REGEX.find(line)
            if (svcMatch != null) {
                currentPkg = svcMatch.groupValues[1]
                currentPid = -1
                continue
            }
            if (currentPkg != null) {
                if (line.contains("app=ProcessRecord{")) {
                    PROCESS_RECORD_PID_REGEX.find(line)?.let {
                        currentPid = it.groupValues[1].toIntOrNull() ?: -1
                    }
                }
                if (line.contains("isForeground=true")) {
                    pkgs.add(currentPkg)
                    if (currentPid > 0) pids[currentPkg] = currentPid
                }
                if (line.isBlank()) {
                    currentPkg = null
                    currentPid = -1
                }
            }
        }
        return FgServicesResult(pkgs, pids)
    }

    private data class MemProc(
        val pid: Int,
        val processName: String,
        var pssKb: Long = 0L,
        var rssKb: Long = 0L,
        var stateHint: String = "",
    )

    private fun parseMemInfoViaShizuku(): Map<Int, MemProc> {
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("dumpsys meminfo")
        if (!ok || out.isBlank()) return emptyMap()
        val map = LinkedHashMap<Int, MemProc>()
        var section = ""
        for (line in out.lineSequence()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("Total PSS by process:") -> { section = "pss"; continue }
                trimmed.startsWith("Total RSS by process:") -> { section = "rss"; continue }
                trimmed.startsWith("Total PSS by OOM adjustment:") -> { section = ""; continue }
                trimmed.startsWith("Total PSS by category:") -> { section = ""; continue }
                trimmed.isEmpty() && section.isNotEmpty() -> { section = ""; continue }
            }
            if (section.isEmpty()) continue
            val m = MEMINFO_LINE_REGEX.find(line) ?: continue
            val kb = m.groupValues[1].replace(",", "").toLongOrNull() ?: continue
            val name = m.groupValues[2]
            val pid = m.groupValues[3].toIntOrNull() ?: continue
            val hint = m.groupValues.getOrNull(4).orEmpty().trim()
            val entry = map.getOrPut(pid) { MemProc(pid = pid, processName = name) }
            if (section == "pss") entry.pssKb = kb else entry.rssKb = kb
            if (hint.isNotEmpty() && entry.stateHint.isEmpty()) entry.stateHint = hint
        }
        return map
    }

    private data class PsInfo(val cpuPercent: Float, val uptime: String)

    private fun parsePsViaShizuku(): Map<Int, PsInfo> {
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("ps -A -o PID=,PCPU=,ETIME=,ARGS=")
        if (!ok || out.isBlank()) return emptyMap()
        val map = HashMap<Int, PsInfo>()
        for (line in out.lineSequence()) {
            val m = PS_LINE_REGEX.find(line) ?: continue
            val pid = m.groupValues[1].toIntOrNull() ?: continue
            val cpu = m.groupValues[2].toFloatOrNull() ?: 0f
            val etime = m.groupValues[3]
            map[pid] = PsInfo(cpu, etime)
        }
        return map
    }

    private fun readVmRssBatch(pids: List<Int>): Map<Int, Long> {
        val cmd = "for p in ${pids.joinToString(" ")}; do r=\$(grep -m1 '^VmRSS:' /proc/\$p/status 2>/dev/null); [ -n \"\$r\" ] && echo \"\$p:\$r\"; done"
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput(cmd)
        if (!ok || out.isBlank()) return emptyMap()
        val map = HashMap<Int, Long>()
        for (line in out.lineSequence()) {
            val m = VMRSS_LINE_REGEX.find(line.trim()) ?: continue
            val pid = m.groupValues[1].toIntOrNull() ?: continue
            val kb = m.groupValues[2].toLongOrNull() ?: continue
            map[pid] = kb
        }
        return map
    }

    @Suppress("DEPRECATION")
    private fun fallbackForegroundServices(context: Context): List<ActiveAppInfo> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val pm = context.packageManager
        val services = runCatching { am.getRunningServices(100) }.getOrNull().orEmpty()
        val seen = LinkedHashSet<String>()
        val out = ArrayList<ActiveAppInfo>()
        for (s in services) {
            if (!s.foreground) continue
            val pkg = s.service?.packageName ?: continue
            if (!seen.add(pkg)) continue
            val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
            val memKb = runCatching {
                am.getProcessMemoryInfo(intArrayOf(s.pid)).firstOrNull()?.totalPss?.toLong() ?: 0L
            }.getOrDefault(0L)
            out.add(
                ActiveAppInfo(
                    packageName = pkg,
                    appName = label,
                    pid = s.pid,
                    uid = s.uid,
                    pssKb = memKb,
                    rssKb = 0L,
                    vmRssKb = 0L,
                    memoryKb = memKb,
                    processState = "Foreground Service",
                    hasForegroundService = true,
                    cpuPercent = 0f,
                    uptime = "",
                    versionName = "",
                    isSystem = isSystemApp(appInfo),
                )
            )
        }
        return out.sortedByDescending { it.memoryKb }
    }

    private fun buildInstalledAppMap(pm: PackageManager): Map<String, ApplicationInfo> {
        val list = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
        return list.associateBy { it.packageName }
    }

    private fun isSystemApp(info: ApplicationInfo): Boolean =
        (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
            (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

    private fun normalizeState(hint: String, isFgService: Boolean): String {
        if (isFgService) return "Foreground Service"
        val h = hint.lowercase()
        return when {
            h.contains("activities") || h.contains("top") -> "Foreground"
            h.contains("fg") -> "Foreground"
            h.contains("service") -> "Service"
            h.contains("perceptible") -> "Perceptible"
            h.contains("cached") -> "Cached"
            else -> "Background"
        }
    }

    private fun stateRank(state: String): Int = when (state) {
        "Foreground" -> 5
        "Foreground Service" -> 4
        "Perceptible" -> 3
        "Service" -> 2
        "Background" -> 1
        else -> 0
    }

    private fun pickHigherState(a: String, b: String): String =
        if (stateRank(a) >= stateRank(b)) a else b

    private class MutableAppAgg(
        val pkg: String,
        val appInfo: ApplicationInfo,
        val isSystem: Boolean,
    ) {
        var primaryPid: Int = -1
        var primaryPidMem: Long = -1L
        var pssKb: Long = 0L
        var rssKb: Long = 0L
        var vmRssKb: Long = 0L
        var cpuPercent: Float = 0f
        var uptime: String = ""
        var hasForegroundService: Boolean = false
        var state: String = ""
    }
}
