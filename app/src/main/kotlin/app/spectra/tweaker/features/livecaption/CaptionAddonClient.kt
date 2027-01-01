// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.livecaption

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.MessageDigest

sealed interface AddonStatus {
    data object NotInstalled : AddonStatus
    data object Untrusted : AddonStatus
    data class Outdated(val installedVersionCode: Long) : AddonStatus
    data class Ready(val versionCode: Long) : AddonStatus
}

/**
 * Signature-protected IPC client for the optional Spectra Captions add-on (`app.spectra.tweaker.captions`).
 */
object CaptionAddonClient {
    const val ADDON_PACKAGE = "app.spectra.tweaker.captions"
    const val PERMISSION_CAPTION_CONTROL = "app.spectra.tweaker.permission.CAPTION_CONTROL"
    const val ACTION_START = "app.spectra.tweaker.captions.ACTION_START"
    const val ACTION_STOP = "app.spectra.tweaker.captions.ACTION_STOP"
    const val ACTION_QUERY_STATE = "app.spectra.tweaker.captions.ACTION_QUERY_STATE"
    const val ACTION_STATE_CHANGED = "app.spectra.tweaker.captions.ACTION_STATE_CHANGED"
    const val EXTRA_RUNNING = "running"
    const val MIN_ADDON_VERSION_CODE = 100L
    // Standalone Spectra-Captions release signing certificate (SHA-256, lowercase hex).
    const val OFFICIAL_CAPTIONS_CERT_SHA256 =
        "3a7b50d66b68eff75d00b8aa2f12a05bfe1c798236d9347dc277fda8ecb24ab4"

    private val running = MutableStateFlow(false)
    val isRunning = running.asStateFlow()

    fun updateRunning(value: Boolean) {
        running.value = value
    }

    fun verifyAddon(context: Context): AddonStatus {
        val pm = context.packageManager
        val addonInfo = runCatching {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(ADDON_PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES)
        }.getOrNull() ?: return AddonStatus.NotInstalled

        val appInfo = runCatching {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        }.getOrNull() ?: return AddonStatus.Untrusted

        val actualDigests = certDigests(addonInfo)
        val trusted = signingCertsMatch(appInfo, addonInfo) ||
            OFFICIAL_CAPTIONS_CERT_SHA256 in actualDigests
        if (!trusted) {
            return AddonStatus.Untrusted
        }
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) addonInfo.longVersionCode else @Suppress("DEPRECATION") addonInfo.versionCode.toLong()
        return if (code < MIN_ADDON_VERSION_CODE) {
            AddonStatus.Outdated(code)
        } else {
            AddonStatus.Ready(code)
        }
    }

    fun signingCertsMatch(expected: PackageInfo, actual: PackageInfo): Boolean {
        val expectedDigests = certDigests(expected)
        val actualDigests = certDigests(actual)
        return expectedDigests.isNotEmpty() && expectedDigests == actualDigests
    }

    fun isTrustedStandaloneCert(info: PackageInfo): Boolean =
        OFFICIAL_CAPTIONS_CERT_SHA256 in certDigests(info)

    private fun certDigests(info: PackageInfo): Set<String> {
        val signers = info.signingInfo?.apkContentsSigners ?: return emptySet()
        val md = MessageDigest.getInstance("SHA-256")
        return signers.map { sig ->
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    fun queryState(context: Context) {
        if (verifyAddon(context) !is AddonStatus.Ready) {
            running.value = false
            return
        }
        val intent = Intent(ACTION_QUERY_STATE).apply {
            component = ComponentName(ADDON_PACKAGE, "$ADDON_PACKAGE.CaptionControlReceiver")
        }
        runCatching { context.sendBroadcast(intent, PERMISSION_CAPTION_CONTROL) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun toggle(context: Context) {
        if (verifyAddon(context) !is AddonStatus.Ready) return
        val starting = !running.value
        if (starting && ShizukuManager.isShizukuReady()) {
            scope.launch {
                runCatching {
                    ShizukuProcessHelper.runCommand("appops set $ADDON_PACKAGE PROJECT_MEDIA allow")
                }
            }
        }
        val action = if (starting) ACTION_START else ACTION_STOP
        val intent = Intent(action).apply {
            component = ComponentName(ADDON_PACKAGE, "$ADDON_PACKAGE.CaptionControlReceiver")
        }
        runCatching { context.sendBroadcast(intent, PERMISSION_CAPTION_CONTROL) }
    }

    fun openSetup(context: Context) {
        val intent = Intent().apply {
            component = ComponentName(ADDON_PACKAGE, "$ADDON_PACKAGE.MainActivity")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun uninstall(context: Context) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$ADDON_PACKAGE"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}

class CaptionStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == CaptionAddonClient.ACTION_STATE_CHANGED) {
            CaptionAddonClient.updateRunning(intent.getBooleanExtra(CaptionAddonClient.EXTRA_RUNNING, false))
        }
    }
}
