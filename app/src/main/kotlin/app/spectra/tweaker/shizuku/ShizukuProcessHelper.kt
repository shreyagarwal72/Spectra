// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.shizuku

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

    fun newProcess(cmd: Array<String>, env: Array<String>? = null, dir: String? = null): Process? {
        return try {
            if (newProcessMethod != null) {
                newProcessMethod?.invoke(null, cmd, env, dir) as? Process
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun runCommand(command: String): Boolean {
        return runCommandWithOutput(command).first
    }

    fun runCommandDetailed(command: String): Triple<Int, String, String> {
        return try {
            val process = newProcess(arrayOf("sh", "-c", command))
                ?: return Triple(-1, "", "Shizuku process unavailable")
            val out = process.inputStream.bufferedReader().readText()
            val err = process.errorStream.bufferedReader().readText()
            val code = process.waitFor()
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
