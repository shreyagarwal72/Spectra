// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

import java.io.File
import java.net.HttpURLConnection
import java.net.URL

sealed interface UadFetch {
    data object NotModified : UadFetch
    data class Body(val text: String, val etag: String?) : UadFetch
    data class Failure(val message: String) : UadFetch
}

/**
 * The UAD list with an on-disk cache. A usable cached list is never replaced by a failed or invalid
 * download, an unchanged list costs a single conditional request (ETag), and the caller is told when
 * the list could not be refreshed instead of silently seeing an empty one.
 *
 * Blocking: call from a background dispatcher.
 */
class UadRepository(
    private val dir: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val ttlMs: Long = TTL_MS,
    private val fetch: (url: String, etag: String?) -> UadFetch = ::httpFetch,
) {
    private val cacheFile get() = File(dir, CACHE_FILE)
    private val metaFile get() = File(dir, META_FILE)

    fun load(forceRefresh: Boolean = false): UadSnapshot {
        val cached = readCache()
        val meta = readMeta()
        val fetchedAt = meta.first ?: cacheFile.takeIf { it.exists() }?.lastModified() ?: 0L
        val fresh = cached != null && now() - fetchedAt < ttlMs
        if (cached != null && fresh && !forceRefresh) return UadSnapshot(cached, UadSource.CACHE, fetchedAt)

        var lastError: String? = null
        for ((index, url) in URLS.withIndex()) {
            // The ETag only belongs to the primary URL.
            val etag = if (index == 0 && cached != null) meta.second else null
            when (val r = fetch(url, etag)) {
                is UadFetch.NotModified ->
                    if (cached != null) {
                        val t = now()
                        writeMeta(t, meta.second)
                        return UadSnapshot(cached, UadSource.NETWORK, t)
                    }
                is UadFetch.Body -> {
                    val parsed = DebloaterLogic.parseUadJson(r.text)
                    if (parsed.size < MIN_ENTRIES) {
                        lastError = "Downloaded list was empty or invalid"
                    } else {
                        runCatching { writeCache(r.text) }
                        val t = now()
                        writeMeta(t, if (index == 0) r.etag else null)
                        return UadSnapshot(parsed, UadSource.NETWORK, t)
                    }
                }
                is UadFetch.Failure -> lastError = r.message
            }
        }
        return if (cached != null) {
            UadSnapshot(cached, UadSource.CACHE, fetchedAt, error = lastError ?: "Could not check for list updates")
        } else {
            UadSnapshot(emptyMap(), UadSource.NONE, 0L, error = lastError ?: "No debloat list available")
        }
    }

    private fun readCache(): Map<String, UadEntry>? {
        val f = cacheFile
        if (!f.exists() || f.length() < 100) return null
        return runCatching { DebloaterLogic.parseUadJson(f.readText()) }.getOrNull()?.takeIf { it.size >= MIN_ENTRIES }
    }

    private fun readMeta(): Pair<Long?, String?> = runCatching {
        val lines = metaFile.readLines()
        lines.getOrNull(0)?.toLongOrNull() to lines.getOrNull(1)?.takeIf { it.isNotBlank() }
    }.getOrDefault(null to null)

    private fun writeMeta(time: Long, etag: String?) {
        runCatching { metaFile.writeText("$time\n${etag.orEmpty()}\n") }
    }

    private fun writeCache(text: String) {
        val tmp = File(dir, "$CACHE_FILE.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(cacheFile)) {
            cacheFile.writeText(text)
            tmp.delete()
        }
    }

    companion object {
        const val CACHE_FILE = "uad_lists.json"
        const val META_FILE = "uad_lists.meta"
        const val TTL_MS = 24L * 60 * 60 * 1000
        const val MIN_ENTRIES = 50

        val URLS = listOf(
            "https://raw.githubusercontent.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/main/resources/assets/uad_lists.json",
            "https://cdn.jsdelivr.net/gh/Universal-Debloater-Alliance/universal-android-debloater-next-generation@main/resources/assets/uad_lists.json",
        )

        fun httpFetch(url: String, etag: String?): UadFetch = try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 25_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Spectra-Debloater")
                if (etag != null) setRequestProperty("If-None-Match", etag)
            }
            try {
                when (val code = conn.responseCode) {
                    HttpURLConnection.HTTP_NOT_MODIFIED -> UadFetch.NotModified
                    HttpURLConnection.HTTP_OK ->
                        UadFetch.Body(conn.inputStream.bufferedReader().use { it.readText() }, conn.getHeaderField("ETag"))
                    else -> UadFetch.Failure("List server answered HTTP $code")
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            UadFetch.Failure(e.message ?: "Network error")
        }
    }
}
