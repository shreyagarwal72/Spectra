// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.adb

import io.github.muntashirakon.adb.AdbStream
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Builds the `exec:` service script for a command.
 *
 * Layout of what adbd sends back (adbd's raw exec service has no exit status and no stderr):
 *
 *     __SPX_PID_<pid>__  <stdout, streamed live>  __SPX_EXIT_<code>__  <stderr>
 *
 * stderr goes to a temp file while the command runs and is appended after the exit marker, so stdout
 * can stream immediately while stderr and the exit code still arrive separately.
 */
internal object AdbScript {
    const val PID_PREFIX = "__SPX_PID_"
    const val EXIT_PREFIX = "__SPX_EXIT_"
    const val TAIL = "__"

    fun quote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    fun build(cmd: Array<String>, env: Array<String>?, dir: String?): String {
        val run = StringBuilder()
        if (dir != null) run.append("cd ").append(quote(dir)).append(" && ")
        if (!env.isNullOrEmpty()) {
            run.append("env ")
            env.forEach { run.append(quote(it)).append(' ') }
        }
        cmd.forEachIndexed { i, arg ->
            if (i > 0) run.append(' ')
            run.append(quote(arg))
        }
        return "printf '${PID_PREFIX}%d${TAIL}' \"\$\$\"; " +
            "E=/data/local/tmp/.spx_\$\$; : >\"\$E\" 2>/dev/null || E=/dev/null; " +
            "( $run ) 2>\"\$E\"; C=\$?; " +
            "printf '${EXIT_PREFIX}%d${TAIL}' \"\$C\"; " +
            "cat \"\$E\" 2>/dev/null; [ \"\$E\" = /dev/null ] || rm -f \"\$E\""
    }
}

/**
 * Incremental parser for the layout described on [AdbScript]. Feed it raw chunks; it releases stdout as soon
 * as it can prove the bytes are not the start of the exit marker, and reports pid / exit code / stderr at the end.
 */
internal class AdbOutputSplitter(private val onStdout: (ByteArray) -> Unit) {
    private val exitBytes = AdbScript.EXIT_PREFIX.toByteArray(Charsets.ISO_8859_1)
    private val pidBytes = AdbScript.PID_PREFIX.toByteArray(Charsets.ISO_8859_1)

    private var pending = ByteArray(0)
    private var headDone = false
    private var markerSeen = false

    /** Pid of the remote shell, once its announcement has been read; 0 until then. */
    @Volatile var pid = 0
        private set

    var exitCode = -1
        private set
    var stderr = ByteArray(0)
        private set

    fun feed(chunk: ByteArray) {
        if (chunk.isEmpty()) return
        pending += chunk
        if (!headDone && !consumeHead()) return
        if (markerSeen) return
        val idx = indexOf(pending, exitBytes)
        if (idx >= 0) {
            if (idx > 0) onStdout(pending.copyOfRange(0, idx))
            pending = pending.copyOfRange(idx, pending.size)
            markerSeen = true
        } else {
            val keep = (exitBytes.size - 1).coerceAtMost(pending.size)
            val release = pending.size - keep
            if (release > 0) {
                onStdout(pending.copyOfRange(0, release))
                pending = pending.copyOfRange(release, pending.size)
            }
        }
    }

    /** Call once at end of stream. */
    fun finish() {
        if (!headDone) {
            // Stream ended before the head was settled: whatever is pending is plain output.
            headDone = true
        }
        if (!markerSeen) {
            if (pending.isNotEmpty()) onStdout(pending)
            pending = ByteArray(0)
            return // exit code stays -1: the command never reported
        }
        val numStart = exitBytes.size
        var i = numStart
        while (i < pending.size && (pending[i] == '-'.code.toByte() || pending[i] in '0'.code.toByte()..'9'.code.toByte())) i++
        val tail = AdbScript.TAIL.toByteArray(Charsets.ISO_8859_1)
        val ok = i < pending.size && startsWith(pending, tail, i)
        exitCode = if (ok) String(pending, numStart, i - numStart, Charsets.ISO_8859_1).toIntOrNull() ?: -1 else -1
        stderr = if (ok) pending.copyOfRange(i + tail.size, pending.size) else ByteArray(0)
        pending = ByteArray(0)
    }

    /** Returns true once the head is settled and normal scanning may continue. */
    private fun consumeHead(): Boolean {
        val n = minOf(pending.size, pidBytes.size)
        for (k in 0 until n) if (pending[k] != pidBytes[k]) { headDone = true; return true }
        if (pending.size < pidBytes.size) return false // could still become the pid prefix
        var i = pidBytes.size
        while (i < pending.size && pending[i] in '0'.code.toByte()..'9'.code.toByte()) i++
        val tail = AdbScript.TAIL.toByteArray(Charsets.ISO_8859_1)
        if (i + tail.size > pending.size) return false
        if (!startsWith(pending, tail, i)) { headDone = true; return true }
        pid = String(pending, pidBytes.size, i - pidBytes.size, Charsets.ISO_8859_1).toIntOrNull() ?: 0
        pending = pending.copyOfRange(i + tail.size, pending.size)
        headDone = true
        return true
    }

    private fun startsWith(a: ByteArray, p: ByteArray, at: Int): Boolean {
        if (at + p.size > a.size) return false
        for (k in p.indices) if (a[at + k] != p[k]) return false
        return true
    }

    private fun indexOf(a: ByteArray, p: ByteArray): Int {
        var i = 0
        while (i + p.size <= a.size) {
            if (startsWith(a, p, i)) return i
            i++
        }
        return -1
    }
}

/** Blocking byte queue exposed as an InputStream, so stdout can be read while the command still runs. */
private class StreamingInput : InputStream() {
    private val queue = LinkedBlockingQueue<ByteArray>()
    private var current: ByteArray? = null
    private var pos = 0
    private var eof = false

    fun push(bytes: ByteArray) {
        if (bytes.isNotEmpty()) queue.put(bytes)
    }

    fun end() = queue.put(END)

    private fun fill(): Boolean {
        while (true) {
            val c = current
            if (c != null && pos < c.size) return true
            if (eof) return false
            val next = queue.take()
            if (next === END) { eof = true; return false }
            current = next
            pos = 0
        }
    }

    override fun read(): Int {
        if (!fill()) return -1
        return current!![pos++].toInt() and 0xff
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (!fill()) return -1
        val c = current!!
        val n = minOf(len, c.size - pos)
        System.arraycopy(c, pos, b, off, n)
        pos += n
        return n
    }

    override fun available(): Int = current?.let { it.size - pos } ?: 0

    private companion object {
        val END = ByteArray(0)
    }
}

/**
 * A java.lang.Process backed by an ADB `exec:` stream. stdout streams live; stderr and the real exit code
 * arrive when the command ends (see [AdbScript]). [destroy] also asks the device to stop the remote command.
 */
internal class AdbProcess(
    private val stream: AdbStream,
    private val killRemote: (Int) -> Unit,
    private val onFinished: () -> Unit,
) : Process() {

    private val done = CountDownLatch(1)
    private val stdout = StreamingInput()
    private val splitter = AdbOutputSplitter { stdout.push(it) }
    @Volatile private var code = -1
    @Volatile private var errBytes = ByteArray(0)

    init {
        thread(name = "spectra-adb-pump", isDaemon = true) {
            try {
                stream.openInputStream().use { input ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        splitter.feed(buf.copyOf(n))
                    }
                }
            } catch (_: Throwable) {
            }
            splitter.finish()
            code = splitter.exitCode
            errBytes = splitter.stderr
            runCatching { stream.close() }
            done.countDown()
            stdout.end()
            onFinished()
        }
    }

    override fun getOutputStream(): OutputStream = stream.openOutputStream()

    override fun getInputStream(): InputStream = stdout

    override fun getErrorStream(): InputStream = object : InputStream() {
        private val data by lazy {
            done.await()
            ByteArrayInputStream(errBytes)
        }

        override fun read(): Int = data.read()
        override fun read(b: ByteArray, off: Int, len: Int): Int = data.read(b, off, len)
        override fun available(): Int = if (done.count == 0L) data.available() else 0
    }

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
        val remote = splitter.pid
        if (done.count != 0L && remote > 0) runCatching { killRemote(remote) }
        runCatching { stream.close() }
    }
}
