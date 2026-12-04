// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

import app.spectra.tweaker.BuildConfig
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** One published release, as shown in the "What's new" list. */
data class ReleaseNote(
    val tag: String,
    val version: String,
    val title: String,
    val body: String,
    val date: String,
    val isPre: Boolean,
)

/** The newest release plus everything the user would catch up on by installing it. */
data class UpdateInfo(
    val version: String,
    val tag: String,
    val title: String,
    val apkUrl: String,
    val apkSize: Long,
    val sha256: String?,
    val htmlUrl: String,
    val date: String,
    val isPre: Boolean,
    val installed: String,
    val hasUpdate: Boolean,
    /** Releases newer than the installed one (newest first); when up to date, just the installed release. */
    val notes: List<ReleaseNote>,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val info: UpdateInfo) : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val downloaded: Long, val total: Long, val bytesPerSec: Long) : UpdateState
    data class Installing(val info: UpdateInfo, val message: String) : UpdateState
    /** "Install unknown apps" is not granted for Spectra yet. */
    data class NeedsPermission(val info: UpdateInfo) : UpdateState
    data class Failed(val message: String, val info: UpdateInfo?) : UpdateState
}

/**
 * Spectra's built-in updater: reads GitHub releases, downloads the APK (resumable), verifies it and installs it over the running app.
 * State lives here, not in a ViewModel, so a download keeps going while the screen is closed and the background worker shares it.
 */
object SelfUpdater {
    const val REPO = "shreyagarwal72/Spectra"
    private const val USER_AGENT = "Spectra-Updater"
    private const val PREFS = "spectra_updater"
    private const val KEY_LAST_NOTIFIED = "last_notified_version"
    private const val KEY_LAST_VERSION_CODE = "last_version_code"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var job: Job? = null

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    // ── Public API used by the screen ─────────────────────────────────────────

    fun check(context: Context, includePre: Boolean) {
        if (busy()) return
        val app = context.applicationContext
        job = scope.launch {
            _state.value = UpdateState.Checking
            when (val r = fetch(app, includePre)) {
                is Fetch.Ok -> _state.value = if (r.info.hasUpdate) UpdateState.Available(r.info) else UpdateState.UpToDate(r.info)
                is Fetch.Fail -> _state.value = UpdateState.Failed(r.message, null)
            }
        }
    }

    /** Download (if needed), verify and install. [interactive] is true when the user tapped the button. */
    fun update(context: Context, info: UpdateInfo, interactive: Boolean) {
        if (!BuildConfig.ALLOW_SELF_UPDATE) {
            _state.value = UpdateState.Failed("In-app updates are disabled in this build (${BuildConfig.DISTRIBUTION_CHANNEL})", info)
            return
        }
        if (busy()) return
        val app = context.applicationContext
        job = scope.launch { runUpdate(app, info, interactive) }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.update { s ->
            val info = (s as? UpdateState.Downloading)?.info ?: (s as? UpdateState.Installing)?.info
            if (info != null) UpdateState.Available(info) else s
        }
    }

    fun dismissError() {
        _state.update { s -> if (s is UpdateState.Failed) UpdateState.Idle else s }
    }

    private fun busy(): Boolean {
        val s = _state.value
        return s is UpdateState.Checking || s is UpdateState.Downloading || s is UpdateState.Installing
    }

    // ── Used by the background worker ─────────────────────────────────────────

    sealed interface Fetch {
        data class Ok(val info: UpdateInfo) : Fetch
        data class Fail(val message: String) : Fetch
    }

    suspend fun fetch(context: Context, includePre: Boolean): Fetch = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/repos/$REPO/releases?per_page=100"
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = conn.responseCode
            if (code == 403 || code == 429) return@withContext Fetch.Fail("GitHub rate limit reached. Try again in a while.")
            if (code !in 200..299) return@withContext Fetch.Fail("GitHub returned HTTP $code")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(text)
            val releases = (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { !it.optBoolean("draft", false) && (includePre || !isBetaRelease(it)) }
            if (releases.isEmpty()) return@withContext Fetch.Fail("No releases published yet")

            val installed = installedVersionName(context)
            val latest = releases.maxWithOrNull { a, b ->
                compareVersions(a.optString("tag_name"), b.optString("tag_name"))
            } ?: return@withContext Fetch.Fail("No releases published yet")
            val apk = latest.optJSONArray("assets")?.let { assets ->
                (0 until assets.length()).map { assets.getJSONObject(it) }
                    .firstOrNull {
                        val name = it.optString("name")
                        name.endsWith(".apk", true) && !name.contains("Captions", ignoreCase = true)
                    }
            } ?: return@withContext Fetch.Fail("The latest release has no APK attached")

            val tag = latest.optString("tag_name")
            val version = tag.trimStart('v', 'V')
            val hasUpdate = compareVersions(version, installed) > 0

            val notes = releases
                .filter { compareVersions(it.optString("tag_name").trimStart('v', 'V'), installed) > 0 }
                .take(8)
                .ifEmpty {
                    releases.filter { compareVersions(it.optString("tag_name").trimStart('v', 'V'), installed) == 0 }.take(1)
                        .ifEmpty { listOf(latest) }
                }
                .map { toNote(it) }

            val digest = apk.optString("digest", "").removePrefix("sha256:").trim().ifBlank { null }
            Fetch.Ok(
                UpdateInfo(
                    version = version,
                    tag = tag,
                    title = toNote(latest).title,
                    apkUrl = apk.optString("browser_download_url"),
                    apkSize = apk.optLong("size", 0L),
                    sha256 = digest,
                    htmlUrl = latest.optString("html_url"),
                    date = latest.optString("published_at").take(10),
                    isPre = isBetaRelease(latest),
                    installed = installed,
                    hasUpdate = hasUpdate,
                    notes = notes,
                )
            )
        } catch (_: UnknownHostException) {
            Fetch.Fail("No internet connection")
        } catch (_: SocketTimeoutException) {
            Fetch.Fail("Connection timed out")
        } catch (e: Exception) {
            Fetch.Fail(e.message ?: "Could not check for updates")
        }
    }

    sealed interface Outcome {
        data object Started : Outcome
        data class NeedsPermission(val info: UpdateInfo) : Outcome
        data class Failed(val message: String) : Outcome
    }

    /** Download + verify + hand over to the installer. Safe to call from the worker (suspends until the install is committed). */
    suspend fun runUpdate(context: Context, info: UpdateInfo, interactive: Boolean): Outcome {
        if (!BuildConfig.ALLOW_SELF_UPDATE) {
            return Outcome.Failed("In-app updates are disabled in this build (${BuildConfig.DISTRIBUTION_CHANNEL})")
        }
        if (!mutex.tryLock()) return Outcome.Failed("Another update is already running")
        try {
            val file = download(context, info) ?: return Outcome.Failed(failureMessage())
            _state.value = UpdateState.Installing(info, "Verifying…")
            val problem = verify(context, file, info)
            if (problem != null) {
                runCatching { file.delete() }
                _state.value = UpdateState.Failed(problem, info)
                return Outcome.Failed(problem)
            }
            val silentRoute = SelfUpdateInstaller.hasSilentRoute()
            if (!silentRoute && !context.packageManager.canRequestPackageInstalls()) {
                _state.value = UpdateState.NeedsPermission(info)
                return Outcome.NeedsPermission(info)
            }
            _state.value = UpdateState.Installing(info, if (silentRoute) "Installing with Shizuku…" else "Installing…")
            val err = SelfUpdateInstaller.install(context, file, info, interactive)
            return if (err == null) {
                Outcome.Started
            } else {
                _state.value = UpdateState.Failed(err, info)
                Outcome.Failed(err)
            }
        } finally {
            mutex.unlock()
        }
    }

    private fun failureMessage(): String = (_state.value as? UpdateState.Failed)?.message ?: "Download failed"

    // Called by the install receiver (any process state)
    fun onInstallFailed(message: String) {
        val info = (_state.value as? UpdateState.Installing)?.info
        _state.value = UpdateState.Failed(message, info)
    }

    fun onInstallPendingUser() {
        // The system confirmation is on screen; keep showing "Installing…" under it
    }

    // ── Download ──────────────────────────────────────────────────────────────

    private fun updatesDir(context: Context): File = File(context.cacheDir, "updates").apply { mkdirs() }

    private suspend fun download(context: Context, info: UpdateInfo): File? = withContext(Dispatchers.IO) {
        val dir = updatesDir(context)
        // Old versions are never needed again
        dir.listFiles()?.filter { !it.name.startsWith("Spectra-${info.version}.") }?.forEach { runCatching { it.delete() } }
        val done = File(dir, "Spectra-${info.version}.apk")
        val part = File(dir, "Spectra-${info.version}.apk.part")

        if (done.exists() && done.length() > 0 && (info.apkSize <= 0 || done.length() == info.apkSize)) return@withContext done

        val need = if (info.apkSize > 0) info.apkSize * 2 else 300L * 1024 * 1024
        val free = runCatching { StatFs(Environment.getDataDirectory().path).availableBytes }.getOrDefault(Long.MAX_VALUE)
        if (free < need) {
            _state.value = UpdateState.Failed("Not enough free storage for the update", info)
            return@withContext null
        }

        try {
            val resumeFrom = if (part.exists()) part.length() else 0L
            val conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                if (resumeFrom > 0) setRequestProperty("Range", "bytes=$resumeFrom-")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                _state.value = UpdateState.Failed("Download failed (HTTP $code)", info)
                return@withContext null
            }
            val resumed = code == 206 && resumeFrom > 0
            if (!resumed) part.delete()
            val already = if (resumed) resumeFrom else 0L
            val total = (conn.contentLengthLong.takeIf { it > 0 }?.plus(already)) ?: info.apkSize

            var downloaded = already
            var windowStart = System.currentTimeMillis()
            var windowBytes = 0L
            var speed = 0L
            _state.value = UpdateState.Downloading(info, downloaded, total, 0L)

            conn.inputStream.use { input ->
                java.io.FileOutputStream(part, resumed).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (coroutineContext.isActive) {
                        val n = input.read(buf)
                        if (n == -1) break
                        out.write(buf, 0, n)
                        downloaded += n
                        windowBytes += n
                        val now = System.currentTimeMillis()
                        if (now - windowStart >= 500) {
                            speed = windowBytes * 1000 / (now - windowStart)
                            windowStart = now
                            windowBytes = 0
                            _state.value = UpdateState.Downloading(info, downloaded, total, speed)
                        }
                    }
                    out.fd.sync()
                }
            }
            if (!coroutineContext.isActive) return@withContext null
            if (total > 0 && part.length() != total) {
                _state.value = UpdateState.Failed("Download was interrupted. Tap retry to continue.", info)
                return@withContext null
            }
            if (!part.renameTo(done)) {
                _state.value = UpdateState.Failed("Could not save the downloaded file", info)
                return@withContext null
            }
            done
        } catch (e: UnknownHostException) {
            _state.value = UpdateState.Failed("No internet connection. Tap retry to continue.", info); null
        } catch (e: SocketTimeoutException) {
            _state.value = UpdateState.Failed("Connection timed out. Tap retry to continue.", info); null
        } catch (e: IOException) {
            _state.value = UpdateState.Failed(e.message ?: "Download failed", info); null
        }
    }

    // ── Verification ──────────────────────────────────────────────────────────

    /** Returns a human readable problem, or null when the APK is safe to install over this app. */
    private fun verify(context: Context, file: File, info: UpdateInfo): String? {
        if (!info.sha256.isNullOrBlank() && !sha256(file).equals(info.sha256, ignoreCase = true)) {
            return "The download is corrupt (checksum mismatch)"
        }
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return "The downloaded file is not a valid APK"
        if (archive.packageName != context.packageName) return "The downloaded APK is for a different app"
        val installed = pm.getPackageInfo(context.packageName, 0)
        val newCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else @Suppress("DEPRECATION") archive.versionCode.toLong()
        val curCode = if (Build.VERSION.SDK_INT >= 28) installed.longVersionCode else @Suppress("DEPRECATION") installed.versionCode.toLong()
        if (newCode <= curCode) return "This build is not newer than the installed one"
        return null
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { i ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = i.read(buf)
                if (n == -1) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    fun installedVersionName(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "0.0.0"

    fun isForeground(context: Context): Boolean {
        val am = context.getSystemService(ActivityManager::class.java) ?: return false
        val mine = am.runningAppProcesses?.firstOrNull { it.pid == android.os.Process.myPid() } ?: return false
        return mine.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    /** True if [version] is a 3-part beta (X.Y.Z with major >= 2) or has a pre-release suffix. */
    fun isBetaVersion(version: String): Boolean {
        val clean = version.trim().trimStart('v', 'V')
        if (clean.contains("-")) return true
        val parts = clean.split(".").mapNotNull { it.toIntOrNull() }
        return parts.size == 3 && parts[0] >= 2
    }

    private fun isBetaRelease(release: JSONObject): Boolean =
        release.optBoolean("prerelease", false) || isBetaVersion(release.optString("tag_name"))

    /** Semver-ish comparison: 1.10.0 > 1.9.1, and a release beats its own pre-release (1.0.0 > 1.0.0-beta). */
    fun compareVersions(a: String, b: String): Int {
        fun clean(v: String) = v.trim().trimStart('v', 'V')
        val pa = clean(a).split("-", limit = 2)
        val pb = clean(b).split("-", limit = 2)
        val na = pa[0].split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val nb = pb[0].split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(na.size, nb.size)) {
            val x = na.getOrElse(i) { 0 }
            val y = nb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        val preA = pa.getOrNull(1).orEmpty()
        val preB = pb.getOrNull(1).orEmpty()
        return when {
            preA.isEmpty() && preB.isNotEmpty() -> 1
            preA.isNotEmpty() && preB.isEmpty() -> -1
            else -> preA.compareTo(preB)
        }
    }

    /** "Spectra v1.9.0 (159) - Fake Call Redesign Update" → "Fake Call Redesign Update". */
    private fun toNote(r: JSONObject): ReleaseNote {
        val tag = r.optString("tag_name")
        val name = r.optString("name")
        val body = r.optString("body").replace("\r\n", "\n")
        val title = name.substringAfter(" - ", "").ifBlank {
            body.lineSequence().firstOrNull { it.trimStart().startsWith("#") && " - " in it }
                ?.substringAfter(" - ")?.trim().orEmpty()
        }
        return ReleaseNote(
            tag = tag,
            version = tag.trimStart('v', 'V'),
            title = title,
            body = body,
            date = r.optString("published_at").take(10),
            isPre = isBetaRelease(r),
        )
    }

    // ── Notification bookkeeping (so a version is announced once) ─────────────

    fun shouldNotify(context: Context, version: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_NOTIFIED, null) != version

    fun markNotified(context: Context, version: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LAST_NOTIFIED, version).apply()
    }

    /** True once right after the app was replaced by a newer build. */
    fun consumeJustUpdated(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prev = sp.getLong(KEY_LAST_VERSION_CODE, 0L)
        val cur = runCatching {
            val p = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong()
        }.getOrDefault(0L)
        sp.edit().putLong(KEY_LAST_VERSION_CODE, cur).apply()
        return prev in 1 until cur
    }
}
