// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.mixedaudio

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.shizuku.ShellInputValidator

enum class AudioFocusMode(val opValue: String, val label: String) {
    ALLOWED("allow", "Allow"),
    IGNORED("ignore", "Ignore"),
    DENIED("deny", "Deny"),
}

data class MixedAudioAppState(
    val packageName: String,
    val appName: String,
    val isMuted: Boolean,
    val focusMode: AudioFocusMode,
)

object MixedAudioHelper {

    fun loadAppStates(context: Context): List<MixedAudioAppState> {
        val pm = context.packageManager
        val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
        val labels = installed.associate { it.packageName to it.loadLabel(pm).toString() }

        val mutedSet = queryOp("PLAY_AUDIO", "deny")
        val focusIgnored = queryOp("TAKE_AUDIO_FOCUS", "ignore")
        val focusDenied = queryOp("TAKE_AUDIO_FOCUS", "deny")

        val allPkgs = (installed.filter {
            (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 ||
                it.packageName in mutedSet ||
                it.packageName in focusIgnored ||
                it.packageName in focusDenied
        }.map { it.packageName } + mutedSet + focusIgnored + focusDenied).distinct()

        return allPkgs.filter { it.isNotBlank() }.map { pkg ->
            val focus = when {
                pkg in focusIgnored -> AudioFocusMode.IGNORED
                pkg in focusDenied -> AudioFocusMode.DENIED
                else -> AudioFocusMode.ALLOWED
            }
            MixedAudioAppState(
                packageName = pkg,
                appName = labels[pkg] ?: pkg,
                isMuted = pkg in mutedSet,
                focusMode = focus,
            )
        }.sortedWith(
            compareByDescending<MixedAudioAppState> { it.isMuted || it.focusMode != AudioFocusMode.ALLOWED }
                .thenBy { it.appName.lowercase() }
        )
    }

    private fun queryOp(op: String, mode: String): Set<String> {
        val (_, out, _) = ShizukuProcessHelper.runCommandDetailed("appops query-op $op $mode")
        return out.lines().map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }

    fun setMuted(packageName: String, mute: Boolean): Boolean {
        val mode = if (mute) "deny" else "allow"
        if (!app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(packageName)) return false
        return ShizukuProcessHelper.runCommand("appops set ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(packageName)} PLAY_AUDIO ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(mode)}")
    }

    fun setFocusMode(packageName: String, mode: AudioFocusMode): Boolean {
        if (!app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(packageName)) return false
        return ShizukuProcessHelper.runCommand("appops set ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(packageName)} TAKE_AUDIO_FOCUS ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(mode.opValue)}")
    }

    fun restoreAll(states: List<MixedAudioAppState>) {
        states.forEach { state ->
            if (state.isMuted) setMuted(state.packageName, false)
            if (state.focusMode != AudioFocusMode.ALLOWED) {
                setFocusMode(state.packageName, AudioFocusMode.ALLOWED)
            }
        }
    }
}
