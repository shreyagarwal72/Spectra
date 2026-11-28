// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.shizuku

import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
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
        try {
            if (newProcessMethod != null) {
                (newProcessMethod?.invoke(null, cmd, env, dir) as? Process)?.let { return it }
            }
        } catch (_: Exception) {
        }
        return try {
            val binder = Shizuku.getBinder() ?: return null
            val service = IShizukuService.Stub.asInterface(binder) ?: return null
            val remote = service.newProcess(cmd, env, dir) ?: return null
            ShizukuRemoteProcess(remote)
        } catch (_: Exception) {
            null
        }
    }

    fun runCommand(command: String): Boolean {
        return runCommandWithOutput(command).first
    }

    fun runCommandWithOutput(command: String): Pair<Boolean, String> {
        return try {
            val process = newProcess(arrayOf("sh", "-c", command)) ?: return false to "Shizuku process unavailable"
            val out = process.inputStream.bufferedReader().readText()
            val err = process.errorStream.bufferedReader().readText()
            val code = process.waitFor()
            val combined = (out.ifBlank { err }).trim()
            (code == 0) to combined
        } catch (e: Exception) {
            false to (e.message ?: "Command failed")
        }
    }
}
