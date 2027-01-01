// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.livecaption

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import app.spectra.tweaker.BuildConfig
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AddonReleaseAsset(
    val name: String,
    val url: String,
    val sizeBytes: Long,
    val tagName: String,
)

sealed interface AddonInstallState {
    data object Idle : AddonInstallState
    data class Downloading(val progress: Float) : AddonInstallState
    data object Installing : AddonInstallState
    data object Installed : AddonInstallState
    data class Failed(val message: String) : AddonInstallState
}

/**
 * Downloads, verifies (package name, signing certificate, version), and installs the
 * Spectra Captions add-on APK for the device's ABI from GitHub Releases over HTTPS.
 */
object CaptionAddonInstaller {
    const val ACTION_INSTALL_RESULT = "app.spectra.tweaker.CAPTION_ADDON_INSTALL_RESULT"
    private const val RELEASES_BASE = "https://api.github.com/repos/shreyagarwal72/Spectra-Captions/releases"

    private val state = MutableStateFlow<AddonInstallState>(AddonInstallState.Idle)
    val installState = state.asStateFlow()

    fun resetState() {
        state.value = AddonInstallState.Idle
    }

    internal fun onInstallPendingUser() {
        state.value = AddonInstallState.Installing
    }

    internal fun onInstallSuccess() {
        state.value = AddonInstallState.Installed
    }

    internal fun onInstallFailed(message: String) {
        state.value = AddonInstallState.Failed(message)
    }

    fun preferredAbi(): String {
        val abis = Build.SUPPORTED_ABIS
        return when {
            abis.any { it == "arm64-v8a" } -> "arm64-v8a"
            abis.any { it == "armeabi-v7a" } -> "armeabi-v7a"
            else -> "arm64-v8a"
        }
    }

    suspend fun fetchAddonAsset(): Result<AddonReleaseAsset> = withContext(Dispatchers.IO) {
        runCatching {
            val release = fetchJson("$RELEASES_BASE/latest")
                ?: error("Could not reach Spectra-Captions GitHub Releases")
            val tagName = release.optString("tag_name", "latest")
            val abi = preferredAbi()
            val assets = release.optJSONArray("assets") ?: error("No assets in release $tagName")
            val list = (0 until assets.length()).map { assets.getJSONObject(it) }
            val match = list.firstOrNull {
                val n = it.optString("name")
                n.contains("Captions", ignoreCase = true) && n.contains(abi) && n.endsWith(".apk", true)
            } ?: error("No $abi Captions add-on APK found in $tagName")
            val url = match.optString("browser_download_url")
            check(url.startsWith("https://")) { "Insecure download URL" }
            AddonReleaseAsset(
                name = match.optString("name"),
                url = url,
                sizeBytes = match.optLong("size", 0L),
                tagName = tagName,
            )
        }
    }

    private fun fetchJson(url: String): JSONObject? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            JSONObject(conn.inputStream.bufferedReader().readText())
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    suspend fun downloadVerifyAndInstall(context: Context, asset: AddonReleaseAsset) {
        val appCtx = context.applicationContext
        state.value = AddonInstallState.Downloading(0f)
        val file = try {
            downloadApk(appCtx, asset) { p -> state.value = AddonInstallState.Downloading(p) }
        } catch (e: Exception) {
            state.value = AddonInstallState.Failed(e.message ?: "Download failed")
            return
        }

        val verifyErr = verifyDownloadedApk(appCtx, file)
        if (verifyErr != null) {
            file.delete()
            state.value = AddonInstallState.Failed(verifyErr)
            return
        }

        state.value = AddonInstallState.Installing
        if (runCatching { ShizukuManager.isReady() }.getOrDefault(false)) {
            val shizukuErr = withContext(Dispatchers.IO) { installWithShizuku(file) }
            if (shizukuErr == null) {
                state.value = AddonInstallState.Installed
                return
            }
        }
        val sessionErr = installWithSession(appCtx, file)
        if (sessionErr != null) {
            state.value = AddonInstallState.Failed(sessionErr)
        }
    }

    private suspend fun downloadApk(context: Context, asset: AddonReleaseAsset, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "caption_addon").apply { mkdirs() }
            val out = File(dir, asset.name)
            val conn = (URL(asset.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
            }
            try {
                check(conn.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${conn.responseCode}" }
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: asset.sizeBytes
                var read = 0L
                conn.inputStream.use { input ->
                    out.outputStream().use { fos ->
                        val buf = ByteArray(8192)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            fos.write(buf, 0, n)
                            read += n
                            if (total > 0) onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                out
            } finally {
                conn.disconnect()
            }
        }

    private fun verifyDownloadedApk(context: Context, file: File): String? {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val archiveInfo = pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            ?: return "Invalid APK package"
        if (archiveInfo.packageName != CaptionAddonClient.ADDON_PACKAGE) {
            return "Unexpected package: ${archiveInfo.packageName}"
        }
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) archiveInfo.longVersionCode else @Suppress("DEPRECATION") archiveInfo.versionCode.toLong()
        if (code < CaptionAddonClient.MIN_ADDON_VERSION_CODE) {
            return "Add-on APK version ($code) is outdated"
        }
        @Suppress("DEPRECATION")
        val appInfo = runCatching { pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES) }.getOrNull()
            ?: return "Cannot verify main app signature"
        val trusted = CaptionAddonClient.signingCertsMatch(appInfo, archiveInfo) ||
            CaptionAddonClient.isTrustedStandaloneCert(archiveInfo)
        if (!trusted) {
            return "Add-on signing certificate does not match Spectra or official Spectra Captions"
        }
        return null
    }

    private fun installWithShizuku(file: File): String? = try {
        val proc = ShizukuProcessHelper.newProcess(arrayOf("sh", "-c", "pm install -r -S ${file.length()}"))
            ?: return "Shizuku process unavailable"
        file.inputStream().use { input -> proc.outputStream.use { out -> input.copyTo(out) } }
        val out = proc.inputStream.bufferedReader().readText()
        val err = proc.errorStream.bufferedReader().readText()
        val code = proc.waitFor()
        if (code == 0 || out.contains("Success", ignoreCase = true)) null else err.ifBlank { out }.ifBlank { "pm install failed ($code)" }
    } catch (e: Exception) {
        e.message ?: "Shizuku install failed"
    }

    private fun installWithSession(context: Context, file: File): String? = try {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(CaptionAddonClient.ADDON_PACKAGE)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            file.inputStream().use { input ->
                session.openWrite("caption_addon.apk", 0, file.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val intent = Intent(context, CaptionAddonInstallReceiver::class.java).setAction(ACTION_INSTALL_RESULT)
            val pi = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            session.commit(pi.intentSender)
        }
        null
    } catch (e: Exception) {
        e.message ?: "Could not start installer"
    }
}

class CaptionAddonInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                } ?: return
                CaptionAddonInstaller.onInstallPendingUser()
                runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> CaptionAddonInstaller.onInstallSuccess()
            PackageInstaller.STATUS_FAILURE_ABORTED -> CaptionAddonInstaller.onInstallFailed("Installation cancelled")
            else -> CaptionAddonInstaller.onInstallFailed(message.ifBlank { "Installation failed ($status)" })
        }
    }
}
