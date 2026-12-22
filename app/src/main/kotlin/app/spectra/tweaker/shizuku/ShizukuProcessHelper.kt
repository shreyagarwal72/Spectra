// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.shizuku

import app.spectra.tweaker.adb.SpectraAdb
import rikka.shizuku.Shizuku
import java.lang.reflect.Method

object ShizukuProcessHelper {
    private var newProcessMethod: Method? = null

    init {
        try {
            newProcessMethod = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            newProcessMethod?.isAccessible = true
        } catch (_: Exception) {
        }
    }

    // Shizuku first; if it is not ready, fall back to Spectra's built-in ADB connection (null if neither).
    fun newProcess(cmd: Array<String>, env: Array<String>? = null, dir: String? = null): Process? {
        if (ShizukuManager.isShizukuReady()) {
            val viaShizuku = try {
                newProcessMethod?.invoke(null, cmd, env, dir) as? Process
            } catch (_: Exception) {
                null
            }
            if (viaShizuku != null) return viaShizuku
        }
        return SpectraAdb.newProcess(cmd, env, dir)
    }

    fun runCommand(command: String): Boolean {
        return runCommandWithOutput(command).first
    }

    fun runCommandDetailed(command: String): Triple<Int, String, String> {
        return try {
            val process = newProcess(arrayOf("sh", "-c", command))
                ?: return Triple(-1, "", "Shizuku process unavailable")
            // Drain stderr in parallel: a full stderr pipe would otherwise block the command forever.
            var err = ""
            val errReader = kotlin.concurrent.thread {
                err = runCatching { process.errorStream.bufferedReader().readText() }.getOrDefault("")
            }
            val out = process.inputStream.bufferedReader().readText()
            val code = process.waitFor()
            errReader.join()
            Triple(code, out.trim(), err.trim())
        } catch (e: Exception) {
            Triple(-1, "", e.message ?: "Command failed")
        }
    }

    fun runCommandWithOutput(command: String): Pair<Boolean, String> {
        val (code, out, err) = runCommandDetailed(command)
        val combined = out.ifBlank { err }
        return (code == 0) to combined
    }
}
