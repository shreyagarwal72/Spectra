// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.lookback

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import java.io.File

data class ApkInfo(
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val installedVersionName: String?,
    val installedVersionCode: Long?,
    val fileSizeBytes: Long,
    val cachedPath: String,
)

object LookbackHelper {

    fun inspectPickedApk(context: Context, uri: Uri): Result<ApkInfo> = runCatching {
        val cacheDir = context.externalCacheDir ?: context.cacheDir
        val target = File(cacheDir, "lookback_install.apk")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Unable to open selected APK file")

        val pm = context.packageManager
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(target.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(target.absolutePath, 0)
        } ?: error("Invalid or corrupted APK archive")

        val pkgName = archiveInfo.packageName
        archiveInfo.applicationInfo?.apply {
            sourceDir = target.absolutePath
            publicSourceDir = target.absolutePath
        }
        val label = archiveInfo.applicationInfo?.loadLabel(pm)?.toString() ?: pkgName
        val newVersionCode = archiveInfo.longVersionCode
        val newVersionName = archiveInfo.versionName ?: "?"

        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkgName, 0)
            }
        }.getOrNull()

        ApkInfo(
            packageName = pkgName,
            appLabel = label,
            versionName = newVersionName,
            versionCode = newVersionCode,
            installedVersionName = installed?.versionName,
            installedVersionCode = installed?.longVersionCode,
            fileSizeBytes = target.length(),
            cachedPath = target.absolutePath,
        )
    }

    fun installDowngrade(apkInfo: ApkInfo): Pair<Boolean, String> {
        val file = File(apkInfo.cachedPath)
        return try {
            val escaped = apkInfo.cachedPath.replace("\"", "\\\"")
            val cmd = "cat \"$escaped\" | pm install -S ${apkInfo.fileSizeBytes} -r -d"
            val (code, out, err) = ShizukuProcessHelper.runCommandDetailed(cmd)
            val combined = listOf(out, err).filter { it.isNotBlank() }.joinToString("\n")
            val success = code == 0 && combined.contains("Success", ignoreCase = true)
            success to combined.ifBlank { if (success) "Success" else "Exit code $code" }
        } finally {
            runCatching { file.delete() }
        }
    }
}
