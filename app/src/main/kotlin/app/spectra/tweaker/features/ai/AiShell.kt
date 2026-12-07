// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

data class ShellResult(
    val code: Int,
    val out: String,
    val err: String,
    val timedOut: Boolean = false,
    val unavailable: Boolean = false,
)

/** Raw stdout of a command that prints binary data (screencap). [truncated] is true when the cap was hit. */
class BinaryResult(
    val code: Int,
    val bytes: ByteArray,
    val err: String,
    val timedOut: Boolean = false,
    val unavailable: Boolean = false,
    val truncated: Boolean = false,
)

/**
 * Runs one shell command through Shizuku (ADB fallback) with a hard timeout.
 * The process is destroyed on timeout and on cancellation. Output is capped per stream.
 */
object AiShell {
    const val TIMEOUT_MS = 15_000L
    private const val MAX_CAPTURE = 64 * 1024

    suspend fun run(command: String, timeoutMs: Long = TIMEOUT_MS): ShellResult = withContext(Dispatchers.IO) {
        if (!ShizukuManager.isReady()) {
            return@withContext ShellResult(-1, "", "No Shizuku or ADB connection.", unavailable = true)
        }
        val started: Process? = try {
            ShizukuProcessHelper.newProcess(arrayOf("sh", "-c", command))
        } catch (e: Exception) {
            null
        }
        val p = started
            ?: return@withContext ShellResult(-1, "", "Could not start a shell process.", unavailable = true)
        var timedOut = false
        coroutineScope {
            val watchdog = launch {
                delay(timeoutMs)
                timedOut = true
                p.destroy()
            }
            try {
                val o = async { readCapped(p.inputStream) }
                val e = async { readCapped(p.errorStream) }
                val code = runInterruptible { p.waitFor() }
                val out = o.await()
                val err = e.await()
                ShellResult(code, out.trim(), err.trim(), timedOut)
            } finally {
                watchdog.cancel()
                p.destroy()
            }
        }
    }

    /** Like [run] but keeps stdout as bytes (up to [maxBytes]). Same timeout and cancellation behaviour. */
    suspend fun runBinary(command: String, timeoutMs: Long = 12_000L, maxBytes: Int = 12 * 1024 * 1024): BinaryResult = withContext(Dispatchers.IO) {
        if (!ShizukuManager.isReady()) {
            return@withContext BinaryResult(-1, ByteArray(0), "No Shizuku or ADB connection.", unavailable = true)
        }
        val started: Process? = try {
            ShizukuProcessHelper.newProcess(arrayOf("sh", "-c", command))
        } catch (e: Exception) {
            null
        }
        val p = started
            ?: return@withContext BinaryResult(-1, ByteArray(0), "Could not start a shell process.", unavailable = true)
        var timedOut = false
        coroutineScope {
            val watchdog = launch {
                delay(timeoutMs)
                timedOut = true
                p.destroy()
            }
            try {
                val o = async { readBytesCapped(p.inputStream, maxBytes) }
                val e = async { readCapped(p.errorStream) }
                val code = runInterruptible { p.waitFor() }
                val (bytes, truncated) = o.await()
                BinaryResult(code, bytes, e.await().trim(), timedOut, truncated = truncated)
            } finally {
                watchdog.cancel()
                p.destroy()
            }
        }
    }

    private fun readBytesCapped(stream: InputStream, max: Int): Pair<ByteArray, Boolean> {
        val buf = ByteArray(16 * 1024)
        val sink = ByteArrayOutputStream()
        var truncated = false
        try {
            stream.use { s ->
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    val room = max - sink.size()
                    if (room <= 0) { truncated = true; continue }
                    sink.write(buf, 0, minOf(n, room))
                    if (n > room) truncated = true
                }
            }
        } catch (_: Exception) {
            // Stream closed by destroy(); keep what was read.
        }
        return sink.toByteArray() to truncated
    }

    private fun readCapped(stream: InputStream): String {
        val buf = ByteArray(4096)
        val sink = ByteArrayOutputStream()
        try {
            stream.use { s ->
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    val room = MAX_CAPTURE - sink.size()
                    if (room > 0) sink.write(buf, 0, minOf(n, room))
                }
            }
        } catch (_: Exception) {
            // Stream closed by destroy(); keep what was read.
        }
        return sink.toString("UTF-8")
    }
}
