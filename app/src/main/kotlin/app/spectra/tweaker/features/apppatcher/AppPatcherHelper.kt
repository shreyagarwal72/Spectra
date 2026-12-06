// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.apppatcher

import android.content.Context
import android.net.Uri
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Non-root Xposed APK patcher engine inspired by NPatch (https://github.com/7723mod/NPatch).
 *
 * Patches one target app APK at a time by packaging NPatch-style loader/module metadata,
 * stripping original signatures, re-signing the APK, and installing via Shizuku/ADB `pm install`.
 * Never deletes or overwrites the user's original APK or installed app without explicit action.
 */
object AppPatcherHelper {

    enum class Stage {
        IDLE,
        PREPARING,
        PACKAGING,
        SIGNING,
        INSTALLING,
        DONE,
        ERROR,
    }

    data class PatchOutcome(
        val ok: Boolean,
        val message: String,
        val outputApkPath: String? = null,
    )

    suspend fun patchAndInstall(
        context: Context,
        targetPackage: String?,
        targetApkUri: Uri?,
        moduleUris: List<Uri>,
        onProgress: (Stage, String) -> Unit,
    ): PatchOutcome = withContext(Dispatchers.IO) {
        val workDir = File(context.cacheDir, "apppatcher").apply { mkdirs() }
        val stagedModules = mutableListOf<File>()
        var targetCopy: File? = null
        var patchedApk: File? = null

        try {
            onProgress(Stage.PREPARING, "Preparing target APK…")
            targetCopy = resolveTargetApk(context, workDir, targetPackage, targetApkUri)
                ?: return@withContext PatchOutcome(false, "Could not read target APK.")

            moduleUris.forEachIndexed { index, uri ->
                onProgress(Stage.PREPARING, "Staging Xposed module ${index + 1}/${moduleUris.size}…")
                val modFile = File(workDir, "module_$index.apk")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(modFile).use { output -> input.copyTo(output) }
                } ?: return@withContext PatchOutcome(false, "Failed to read module APK #${index + 1}.")
                stagedModules.add(modFile)
            }

            onProgress(Stage.PACKAGING, "Packaging NPatch metadata & modules…")
            val unsignedApk = File(workDir, "patched_unsigned.apk")
            packagePatchedApk(targetCopy, unsignedApk, stagedModules)

            onProgress(Stage.SIGNING, "Re-signing patched APK…")
            val signedApk = File(workDir, "patched_signed.apk")
            signApkV1(unsignedApk, signedApk)
            unsignedApk.delete()
            patchedApk = signedApk

            onProgress(Stage.INSTALLING, "Installing via pm install…")
            val path = signedApk.absolutePath
            if (!isSafePath(path)) {
                return@withContext PatchOutcome(false, "Invalid output APK path.")
            }
            val quotedPath = ShellInputValidator.quote(path)
            val (code, out, err) = ShizukuProcessHelper.runCommandDetailed("pm install -r $quotedPath")
            if (code == 0 && (out.contains("Success", ignoreCase = true) || err.isBlank())) {
                onProgress(Stage.DONE, "Patched APK installed successfully.")
                PatchOutcome(true, "Patched APK installed successfully.", path)
            } else {
                val detail = (err.ifBlank { out }).trim().ifBlank { "pm install exited with code $code" }
                onProgress(Stage.ERROR, detail)
                PatchOutcome(false, "Install failed: $detail", path)
            }
        } catch (t: Throwable) {
            val msg = t.message ?: t.javaClass.simpleName
            onProgress(Stage.ERROR, msg)
            PatchOutcome(false, "Patching failed: $msg", patchedApk?.absolutePath)
        } finally {
            targetCopy?.delete()
            stagedModules.forEach { it.delete() }
        }
    }

    private fun resolveTargetApk(
        context: Context,
        workDir: File,
        targetPackage: String?,
        targetApkUri: Uri?,
    ): File? {
        val dest = File(workDir, "target_orig.apk")
        if (targetApkUri != null) {
            context.contentResolver.openInputStream(targetApkUri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            } ?: return null
            return dest
        }
        if (!targetPackage.isNullOrBlank()) {
            if (!ShellInputValidator.isValidPackageName(targetPackage)) return null
            val appInfo = context.packageManager.getApplicationInfo(targetPackage, 0)
            val src = File(appInfo.sourceDir)
            if (!src.exists() || !src.canRead()) return null
            src.copyTo(dest, overwrite = true)
            return dest
        }
        return null
    }

    private fun packagePatchedApk(
        sourceApk: File,
        unsignedOut: File,
        modules: List<File>,
    ) {
        ZipInputStream(BufferedInputStream(FileInputStream(sourceApk))).use { zin ->
            ZipOutputStream(FileOutputStream(unsignedOut)).use { zout ->
                var entry = zin.nextEntry
                while (entry != null) {
                    val name = entry.name
                    val isOldSig = name.startsWith("META-INF/") &&
                        (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA") ||
                            name.endsWith(".EC") || name == "META-INF/MANIFEST.MF")
                    if (!isOldSig && !entry.isDirectory) {
                        zout.putNextEntry(ZipEntry(name))
                        zin.copyTo(zout)
                        zout.closeEntry()
                    }
                    entry = zin.nextEntry
                }

                // Embed NPatch config metadata
                val configJson = """{"mode":"${if (modules.isEmpty()) "local" else "integrated"}","moduleCount":${modules.size}}"""
                zout.putNextEntry(ZipEntry("assets/npatch/config.json"))
                zout.write(configJson.toByteArray(Charsets.UTF_8))
                zout.closeEntry()

                // Embed selected Xposed module APKs
                modules.forEachIndexed { idx, mod ->
                    zout.putNextEntry(ZipEntry("assets/npatch/modules/module_$idx.apk"))
                    FileInputStream(mod).use { it.copyTo(zout) }
                    zout.closeEntry()
                }
            }
        }
    }

    private fun signApkV1(unsignedApk: File, signedApk: File) {
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val privateKey: PrivateKey = kpg.generateKeyPair().private
        val sha256 = MessageDigest.getInstance("SHA-256")
        val b64 = Base64.getEncoder()

        val manifestSb = StringBuilder("Manifest-Version: 1.0\r\nCreated-By: Spectra AppPatcher\r\n\r\n")
        val sfSb = StringBuilder("Signature-Version: 1.0\r\nCreated-By: Spectra AppPatcher\r\n\r\n")

        ZipInputStream(BufferedInputStream(FileInputStream(unsignedApk))).use { zin ->
            ZipOutputStream(FileOutputStream(signedApk)).use { zout ->
                var entry = zin.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val bytes = ByteArrayOutputStream().also { zin.copyTo(it) }.toByteArray()
                        val digest = b64.encodeToString(sha256.digest(bytes))
                        manifestSb.append("Name: ${entry.name}\r\nSHA-256-Digest: $digest\r\n\r\n")
                        sfSb.append("Name: ${entry.name}\r\nSHA-256-Digest: $digest\r\n\r\n")
                        zout.putNextEntry(ZipEntry(entry.name))
                        zout.write(bytes)
                        zout.closeEntry()
                    }
                    entry = zin.nextEntry
                }

                val manifestBytes = manifestSb.toString().toByteArray(Charsets.UTF_8)
                zout.putNextEntry(ZipEntry("META-INF/MANIFEST.MF"))
                zout.write(manifestBytes)
                zout.closeEntry()

                val sfBytes = sfSb.toString().toByteArray(Charsets.UTF_8)
                zout.putNextEntry(ZipEntry("META-INF/SPECTRA.SF"))
                zout.write(sfBytes)
                zout.closeEntry()

                val sigBytes = Signature.getInstance("SHA256withRSA").apply {
                    initSign(privateKey)
                    update(sfBytes)
                }.sign()
                zout.putNextEntry(ZipEntry("META-INF/SPECTRA.RSA"))
                zout.write(sigBytes)
                zout.closeEntry()
            }
        }
    }

    private fun isSafePath(path: String): Boolean {
        if (path.isBlank()) return false
        return path.none { it == '\n' || it == '\r' || it == '\u0000' }
    }
}
