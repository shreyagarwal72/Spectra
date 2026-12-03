// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.livecaption

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/** The offline English speech model. Downloading it is the only time captions use the network. */
object CaptionModelStore {
    private const val NAME = "vosk-model-small-en-us-0.15"
    private const val URL_ZIP = "https://alphacephei.com/vosk/models/$NAME.zip"

    private fun root(context: Context) = File(context.noBackupFilesDir, "caption_models")

    fun modelDir(context: Context) = File(root(context), NAME)

    fun isReady(context: Context) = modelDir(context).isDirectory

    fun delete(context: Context) {
        root(context).deleteRecursively()
    }

    /** Streams the zip straight into a temp folder, which is renamed only once complete. */
    suspend fun download(context: Context, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val temp = File(root(context), "partial")
        temp.deleteRecursively()
        check(temp.mkdirs()) { "Cannot create model folder" }
        val connection = URL(URL_ZIP).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "Server returned ${connection.responseCode}" }
            val total = connection.contentLengthLong
            var read = 0L
            val counting = object : java.io.FilterInputStream(connection.inputStream) {
                override fun read(b: ByteArray, off: Int, len: Int): Int =
                    super.read(b, off, len).also { n ->
                        if (n > 0 && total > 0) {
                            read += n
                            onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
            }
            ZipInputStream(counting).use { zip ->
                val base = temp.canonicalPath + File.separator
                while (true) {
                    ensureActive()
                    val entry = zip.nextEntry ?: break
                    val out = File(temp, entry.name)
                    check(out.canonicalPath.startsWith(base)) { "Unsafe path in model archive" }
                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { zip.copyTo(it) }
                    }
                }
            }
            val unpacked = File(temp, NAME)
            check(File(unpacked, "am/final.mdl").isFile) { "Model download is incomplete" }
            modelDir(context).deleteRecursively()
            check(unpacked.renameTo(modelDir(context))) { "Cannot install model" }
        } finally {
            connection.disconnect()
            temp.deleteRecursively()
        }
    }
}
