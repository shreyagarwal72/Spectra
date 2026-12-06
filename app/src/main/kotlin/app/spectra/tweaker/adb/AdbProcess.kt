// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.adb

import io.github.muntashirakon.adb.AdbStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Builds the `exec:` service script for a command, ending with a marker that carries the exit code. */
internal object AdbScript {
    private const val MARK = "__SPX_EXIT_"
    private val markerRegex = Regex("__SPX_EXIT_(-?\\d+)__$")

    fun quote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    fun build(cmd: Array<String>, env: Array<String>?, dir: String?): String {
        val sb = StringBuilder()
        if (dir != null) sb.append("cd ").append(quote(dir)).append(" && ")
        if (!env.isNullOrEmpty()) {
            sb.append("env ")
            env.forEach { sb.append(quote(it)).append(' ') }
        }
        cmd.forEachIndexed { i, arg ->
            if (i > 0) sb.append(' ')
            sb.append(quote(arg))
        }
        sb.append(" 2>&1; printf '").append(MARK).append("%d__' \"\$?\"")
        return sb.toString()
    }

    /** Splits raw output into (body, exitCode); exit code is -1 when the marker never arrived. */
    fun split(raw: ByteArray): Pair<ByteArray, Int> {
        val tailStart = (raw.size - 40).coerceAtLeast(0)
        val tail = String(raw, tailStart, raw.size - tailStart, Charsets.ISO_8859_1)
        val m = markerRegex.find(tail) ?: return raw to -1
        val body = raw.copyOf(raw.size - m.value.length)
        return body to (m.groupValues[1].toIntOrNull() ?: -1)
    }
}

/**
 * A java.lang.Process backed by an ADB `exec:` stream. adbd's raw exec service is binary-safe and has no
 * exit status, so the command is followed by an exit-code marker that is stripped from the output.
 * Output is buffered until the command ends; stderr is merged into stdout (the error stream is empty).
 */
internal class AdbProcess(
    private val stream: AdbStream,
    private val onFinished: () -> Unit,
) : Process() {

    private val done = CountDownLatch(1)
    @Volatile private var body = ByteArray(0)
    @Volatile private var code = -1

    private val stdout = object : InputStream() {
        private val data by lazy {
            done.await()
            ByteArrayInputStream(body)
        }

        override fun read(): Int = data.read()
        override fun read(b: ByteArray, off: Int, len: Int): Int = data.read(b, off, len)
        override fun available(): Int = if (done.count == 0L) data.available() else 0
    }

    init {
        thread(name = "spectra-adb-pump", isDaemon = true) {
            val buffer = ByteArrayOutputStream()
            try {
                stream.openInputStream().use { it.copyTo(buffer) }
            } catch (_: Throwable) {
            }
            val (out, exit) = AdbScript.split(buffer.toByteArray())
            body = out
            code = exit
            runCatching { stream.close() }
            done.countDown()
            onFinished()
        }
    }

    override fun getOutputStream(): OutputStream = stream.openOutputStream()

    override fun getInputStream(): InputStream = stdout

    override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))

    override fun waitFor(): Int {
        done.await()
        return code
    }

    override fun waitFor(timeout: Long, unit: TimeUnit): Boolean = done.await(timeout, unit)

    override fun exitValue(): Int {
        if (done.count != 0L) throw IllegalThreadStateException("ADB command still running")
        return code
    }

    override fun destroy() {
        runCatching { stream.close() }
    }
}
