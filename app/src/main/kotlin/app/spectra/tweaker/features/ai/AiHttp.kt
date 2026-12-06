// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Minimal HTTPS JSON client. Keys travel only in [headers]. https only, no redirects.
 * Cancelling the calling coroutine disconnects the socket.
 */
object AiHttp {
    const val CONNECT_MS = 15_000
    const val READ_MS = 60_000
    private const val MAX_CHARS = 4_000_000

    suspend fun postJson(url: String, headers: Map<String, String>, body: String, secrets: List<String> = emptyList()): String =
        request("POST", url, headers, body, secrets)

    suspend fun getJson(url: String, headers: Map<String, String>, secrets: List<String> = emptyList()): String =
        request("GET", url, headers, null, secrets)

    private suspend fun request(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
        secrets: List<String>,
    ): String = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) throw AiException(AiErrorKind.BAD_ENDPOINT, "Only https:// endpoints are supported.")
        val conn = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw AiException(AiErrorKind.BAD_ENDPOINT, "The endpoint address is not valid.")
        }
        val reg = coroutineContext[Job]?.invokeOnCompletion { cause -> if (cause != null) conn.disconnect() }
        try {
            conn.requestMethod = method
            conn.connectTimeout = CONNECT_MS
            conn.readTimeout = READ_MS
            conn.instanceFollowRedirects = false
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText().take(MAX_CHARS) }.orEmpty()
            if (code !in 200..299) throw AiErrors.fromHttp(code, AiErrors.scrub(text, secrets))
            text
        } catch (e: AiException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isActive) throw CancellationException("Request cancelled")
            throw AiErrors.fromThrowable(e)
        } finally {
            reg?.dispose()
            conn.disconnect()
        }
    }
}
