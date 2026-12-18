// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater.domain

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipFile

enum class InstallMode {
    SYSTEM_DIALOG,
    SHIZUKU_SILENT,
    PACKAGE_INSTALLER_UNATTENDED
}

sealed class InstallResult {
    object Success : InstallResult()
    data class PendingUserConfirmation(val intent: Intent?) : InstallResult()
    data class Failed(val reason: String) : InstallResult()
}

object ApkInstallerHelper {

    /**
     * Installs single APK or bundle (APKS, APKM, XAPK, ZIP) using chosen mode.
     */
    suspend fun install(
        context: Context,
        file: File,
        mode: InstallMode = InstallMode.PACKAGE_INSTALLER_UNATTENDED,
        onStatus: (String) -> Unit = {}
    ): InstallResult = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() == 0L) {
            return@withContext InstallResult.Failed("File not found or empty")
        }

        // Shizuku silent install
        if (mode == InstallMode.SHIZUKU_SILENT && ShizukuManager.isReady()) {
            onStatus("Installing via Shizuku...")
            val (code, out, err) = ShizukuProcessHelper.runCommandDetailed("pm install -r -d ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(file.absolutePath)}")
            return@withContext if (code == 0 || out.contains("Success", ignoreCase = true)) {
                runCatching { file.delete() }
                InstallResult.Success
            } else {
                InstallResult.Failed(err.ifBlank { out })
            }
        }

        // Check if bundle or standalone APK
        val isBundle = file.name.endsWith(".xapk", true) ||
                file.name.endsWith(".apks", true) ||
                file.name.endsWith(".apkm", true) ||
                file.name.endsWith(".zip", true)

        if (isBundle) {
            return@withContext installApkBundle(context, file, onStatus)
        }

        // Standard PackageInstaller session with USER_ACTION_NOT_REQUIRED on API 31+
        installViaPackageInstaller(context, listOf(file), onStatus)
    }

    private suspend fun installApkBundle(
        context: Context,
        bundleFile: File,
        onStatus: (String) -> Unit
    ): InstallResult = withContext(Dispatchers.IO) {
        onStatus("Extracting compatible APK slices...")
        val tempDir = File(context.cacheDir, "bundle_extract_${System.currentTimeMillis()}").apply { mkdirs() }
        val extractedApks = mutableListOf<File>()

        try {
            val zip = ZipFile(bundleFile)
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.name.endsWith(".apk", ignoreCase = true)) {
                    // Extract entry
                    val outFile = File(tempDir, File(entry.name).name)
                    zip.getInputStream(entry).use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    extractedApks.add(outFile)
                }
            }
            zip.close()

            if (extractedApks.isEmpty()) {
                return@withContext InstallResult.Failed("No APK files found inside bundle")
            }

            installViaPackageInstaller(context, extractedApks, onStatus)
        } finally {
            runCatching { tempDir.deleteRecursively() }
            runCatching { bundleFile.delete() }
        }
    }

    private fun installViaPackageInstaller(
        context: Context,
        apks: List<File>,
        onStatus: (String) -> Unit
    ): InstallResult {
        onStatus("Committing installation session...")
        val appContext = context.applicationContext
        val installer = appContext.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }

        val sessionId = installer.createSession(params)
        var userActionIntent: Intent? = null
        var installFailure: String? = null

        installer.openSession(sessionId).use { session ->
            for ((idx, apk) in apks.withIndex()) {
                val name = "split_${idx}_${apk.name}"
                session.openWrite(name, 0, apk.length()).use { out ->
                    FileInputStream(apk).use { input -> input.copyTo(out) }
                    session.fsync(out)
                }
            }

            val action = "${appContext.packageName}.INSTALL_UPDATE_COMMIT_$sessionId"
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                    if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                        userActionIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(Intent.EXTRA_INTENT)
                        }
                        userActionIntent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { appContext.startActivity(it) }
                    } else if (status != PackageInstaller.STATUS_SUCCESS) {
                        installFailure = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Install code $status"
                    }
                    if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
                        runCatching { appContext.unregisterReceiver(this) }
                    }
                }
            }

            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(action),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            val pi = PendingIntent.getBroadcast(
                appContext,
                sessionId,
                Intent(action).setPackage(appContext.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            session.commit(pi.intentSender)
        }

        // Clean up downloaded base APKs on success
        apks.forEach { runCatching { it.delete() } }

        return when {
            userActionIntent != null -> InstallResult.PendingUserConfirmation(userActionIntent)
            installFailure != null -> InstallResult.Failed(installFailure)
            else -> InstallResult.Success
        }
    }
}
