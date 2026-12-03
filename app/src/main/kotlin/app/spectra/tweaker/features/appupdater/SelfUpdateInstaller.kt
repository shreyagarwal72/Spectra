// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import java.io.File

/**
 * Installs a verified Spectra APK over the running app.
 *  1. Shizuku: `pm install` fed through stdin (the shell user can't read our private cache, so the bytes are streamed in).
 *  2. PackageInstaller session with USER_ACTION_NOT_REQUIRED: installs with no prompt on Android 12+ once Spectra is the
 *     installer of record; anything else falls back to Android's own confirmation, surfaced by [SelfUpdateInstallReceiver].
 */
object SelfUpdateInstaller {
    const val ACTION_RESULT = "app.spectra.tweaker.SELF_UPDATE_RESULT"

    fun hasSilentRoute(): Boolean = runCatching { ShizukuManager.isReady() }.getOrDefault(false)

    /** Returns null when the install was started successfully, otherwise a human readable error. */
    fun install(context: Context, file: File, info: UpdateInfo, interactive: Boolean): String? {
        if (hasSilentRoute()) {
            val err = installWithShizuku(file)
            if (err == null) return null
            // Fall through to the session installer when Shizuku refuses
        }
        return installWithSession(context.applicationContext, file)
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
            setAppPackageName(context.packageName)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            file.inputStream().use { input ->
                session.openWrite("spectra.apk", 0, file.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val intent = Intent(context, SelfUpdateInstallReceiver::class.java).setAction(ACTION_RESULT)
            val pi = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            session.commit(pi.intentSender)
        }
        null
    } catch (e: Exception) {
        e.message ?: "Could not start the installer"
    }
}

/** Receives the PackageInstaller result even when the app process was recreated. Declared in the manifest. */
class SelfUpdateInstallReceiver : BroadcastReceiver() {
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
                SelfUpdater.onInstallPendingUser()
                if (SelfUpdater.isForeground(context)) {
                    runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                } else {
                    SelfUpdateNotifications.confirmInstall(context, confirm)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // the app is replaced; SpectraApp announces the new version on next launch
            else -> {
                val text = friendly(status, message)
                SelfUpdater.onInstallFailed(text)
                if (!SelfUpdater.isForeground(context)) SelfUpdateNotifications.failed(context, text)
            }
        }
    }

    private fun friendly(status: Int, message: String): String = when (status) {
        PackageInstaller.STATUS_FAILURE_ABORTED -> "Installation was cancelled"
        PackageInstaller.STATUS_FAILURE_BLOCKED -> "Installation was blocked. Allow Spectra to install apps and try again."
        PackageInstaller.STATUS_FAILURE_CONFLICT -> "Conflicts with the installed version (signature mismatch?)"
        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "This build is not compatible with your device"
        PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough storage to install the update"
        else -> message.ifBlank { "Installation failed (code $status)" }
    }
}
