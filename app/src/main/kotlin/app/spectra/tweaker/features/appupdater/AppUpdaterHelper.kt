// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

import android.content.Context
import app.spectra.tweaker.features.appupdater.domain.CheckUpdateResult
import app.spectra.tweaker.features.appupdater.domain.ReleaseAsset
import app.spectra.tweaker.features.appupdater.domain.ReleaseSource
import app.spectra.tweaker.features.appupdater.domain.UnifiedRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateResult(
    val packageName: String,
    val appName: String,
    val installedVersion: String,
    val latestVersion: String,
    val downloadUrl: String,
    val hasUpdate: Boolean,
    val releaseBody: String? = null,
    val sha256Digest: String? = null
)

class AppUpdaterHelper {
    companion object {
        const val SELF_REPO = "shreyagarwal72/Spectra"
        private const val USER_AGENT = "Spectra-App/1.0"
        private const val CONNECT_TIMEOUT = 15_000
        private const val READ_TIMEOUT = 20_000

        /**
         * Robust semver comparison supporting pre-release tags (e.g., 1.0.1 > 1.0.0, 1.0.0 > 1.0.0-beta)
         * Returns: > 0 if v1 > v2, < 0 if v1 < v2, 0 if equal
         */
        fun compareVersions(v1: String, v2: String): Int {
            fun clean(v: String) = v.trim().trimStart('v', 'V')
            val s1 = clean(v1)
            val s2 = clean(v2)

            val p1 = s1.split("-", limit = 2)
            val p2 = s2.split("-", limit = 2)

            val nums1 = p1[0].split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
            val nums2 = p2[0].split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }

            val maxLen = maxOf(nums1.size, nums2.size)
            for (i in 0 until maxLen) {
                val n1 = nums1.getOrElse(i) { 0 }
                val n2 = nums2.getOrElse(i) { 0 }
                if (n1 != n2) return n1.compareTo(n2)
            }

            // Both base versions match: check pre-release suffix
            // A version with no suffix is GREATER than a version with a pre-release suffix (e.g. 1.0.0 > 1.0.0-rc1)
            val hasPre1 = p1.size > 1 && p1[1].isNotBlank()
            val hasPre2 = p2.size > 1 && p2[1].isNotBlank()
            if (!hasPre1 && hasPre2) return 1
            if (hasPre1 && !hasPre2) return -1
            if (hasPre1 && hasPre2) return p1[1].compareTo(p2[1])

            return 0
        }

        fun isNewerVersion(latest: String, installed: String): Boolean =
            compareVersions(latest, installed) > 0

        /**
         * Verifies SHA-256 checksum of an APK file against an expected hex string.
         */
        fun verifySha256(file: File, expectedHex: String): Boolean {
            val cleanExpected = expectedHex.trim().removePrefix("sha256:").lowercase()
            if (cleanExpected.isBlank()) return false
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { fis ->
                val buf = ByteArray(8192)
                var r: Int
                while (fis.read(buf).also { r = it } != -1) {
                    digest.update(buf, 0, r)
                }
            }
            val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
            return actualHex.equals(cleanExpected, ignoreCase = true)
        }

        /**
         * Fetch release from GitHub API with rate limit, offline, and timeout handling.
         */
        suspend fun fetchGitHubRelease(
            owner: String,
            repo: String,
            token: String? = null,
            stableOnly: Boolean = false
        ): CheckUpdateResult = withContext(Dispatchers.IO) {
            val urlStr = if (stableOnly) {
                "https://api.github.com/repos/$owner/$repo/releases/latest"
            } else {
                "https://api.github.com/repos/$owner/$repo/releases?per_page=5"
            }
            try {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT
                    readTimeout = READ_TIMEOUT
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/vnd.github.v3+json")
                    if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
                }

                val code = conn.responseCode
                if (code == 403 || code == 429) {
                    val reset = conn.getHeaderField("X-RateLimit-Reset")?.toLongOrNull() ?: 0L
                    return@withContext CheckUpdateResult.RateLimited(reset)
                }
                if (code !in 200..299) {
                    return@withContext CheckUpdateResult.Error("HTTP $code from GitHub")
                }

                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val releaseObj = if (text.trim().startsWith("[")) {
                    val arr = JSONArray(text)
                    if (arr.length() == 0) return@withContext CheckUpdateResult.Error("No releases found")
                    // If stable only, filter first non-prerelease
                    if (stableOnly) {
                        var found: JSONObject? = null
                        for (i in 0 until arr.length()) {
                            val r = arr.getJSONObject(i)
                            if (!r.optBoolean("prerelease", false)) { found = r; break }
                        }
                        found ?: arr.getJSONObject(0)
                    } else {
                        arr.getJSONObject(0)
                    }
                } else {
                    JSONObject(text)
                }

                val assetsArr = releaseObj.optJSONArray("assets") ?: JSONArray()
                val assets = mutableListOf<ReleaseAsset>()
                for (i in 0 until assetsArr.length()) {
                    val a = assetsArr.getJSONObject(i)
                    assets.add(
                        ReleaseAsset(
                            name = a.optString("name"),
                            downloadUrl = a.optString("browser_download_url"),
                            size = a.optLong("size", 0L),
                            digest = a.optString("digest", null)
                        )
                    )
                }

                val unified = UnifiedRelease(
                    source = ReleaseSource.GITHUB,
                    tagName = releaseObj.optString("tag_name"),
                    name = releaseObj.optString("name"),
                    body = releaseObj.optString("body"),
                    htmlUrl = releaseObj.optString("html_url"),
                    publishedAt = releaseObj.optString("published_at"),
                    isPreRelease = releaseObj.optBoolean("prerelease", false),
                    assets = assets
                )
                CheckUpdateResult.Success(unified, hasUpdate = true)
            } catch (e: java.net.UnknownHostException) {
                CheckUpdateResult.Offline("No internet connection")
            } catch (e: java.net.SocketTimeoutException) {
                CheckUpdateResult.Offline("Connection timed out")
            } catch (e: Exception) {
                CheckUpdateResult.Error(e.message ?: "Unknown error")
            }
        }

        /**
         * Fetch release from Codeberg (Gitea API v1)
         */
        suspend fun fetchCodebergRelease(owner: String, repo: String): CheckUpdateResult = withContext(Dispatchers.IO) {
            try {
                val url = "https://codeberg.org/api/v1/repos/$owner/$repo/releases?limit=1"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT
                    readTimeout = READ_TIMEOUT
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/json")
                }
                if (conn.responseCode !in 200..299) return@withContext CheckUpdateResult.Error("HTTP ${conn.responseCode} from Codeberg")
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(text)
                if (arr.length() == 0) return@withContext CheckUpdateResult.Error("No releases on Codeberg")
                val r = arr.getJSONObject(0)

                val assetsArr = r.optJSONArray("assets") ?: JSONArray()
                val assets = mutableListOf<ReleaseAsset>()
                for (i in 0 until assetsArr.length()) {
                    val a = assetsArr.getJSONObject(i)
                    assets.add(ReleaseAsset(a.optString("name"), a.optString("browser_download_url"), a.optLong("size")))
                }

                val unified = UnifiedRelease(
                    source = ReleaseSource.CODEBERG,
                    tagName = r.optString("tag_name"),
                    name = r.optString("name"),
                    body = r.optString("body"),
                    htmlUrl = r.optString("html_url"),
                    publishedAt = r.optString("published_at"),
                    isPreRelease = r.optBoolean("prerelease", false),
                    assets = assets
                )
                CheckUpdateResult.Success(unified, hasUpdate = true)
            } catch (e: Exception) {
                CheckUpdateResult.Error(e.message ?: "Codeberg check failed")
            }
        }

        /**
         * Fetch release from GitLab (API v4)
         */
        suspend fun fetchGitLabRelease(projectId: String): CheckUpdateResult = withContext(Dispatchers.IO) {
            try {
                val url = "https://gitlab.com/api/v4/projects/$projectId/releases?per_page=1"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT
                    readTimeout = READ_TIMEOUT
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/json")
                }
                if (conn.responseCode !in 200..299) return@withContext CheckUpdateResult.Error("HTTP ${conn.responseCode} from GitLab")
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(text)
                if (arr.length() == 0) return@withContext CheckUpdateResult.Error("No releases on GitLab")
                val r = arr.getJSONObject(0)

                val unified = UnifiedRelease(
                    source = ReleaseSource.GITLAB,
                    tagName = r.optString("tag_name"),
                    name = r.optString("name"),
                    body = r.optString("description"),
                    htmlUrl = "https://gitlab.com",
                    publishedAt = r.optString("released_at"),
                    isPreRelease = false,
                    assets = emptyList()
                )
                CheckUpdateResult.Success(unified, hasUpdate = true)
            } catch (e: Exception) {
                CheckUpdateResult.Error(e.message ?: "GitLab check failed")
            }
        }

        /**
         * Self-updater check for Spectra app
         */
        suspend fun checkSelfUpdate(context: Context, stableOnly: Boolean = false): UpdateResult? = withContext(Dispatchers.IO) {
            val parts = SELF_REPO.split("/")
            val result = fetchGitHubRelease(parts[0], parts[1], stableOnly = stableOnly)
            if (result !is CheckUpdateResult.Success) return@withContext null

            val release = result.release
            val latestTag = release.tagName.trimStart('v', 'V')
            val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk") }
            val downloadUrl = apkAsset?.downloadUrl ?: release.htmlUrl

            val pm = context.packageManager
            val installed = try {
                pm.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
            } catch (_: Exception) { "1.0.0" }

            val hasUpdate = isNewerVersion(latestTag, installed)
            UpdateResult(
                packageName = context.packageName,
                appName = "Spectra",
                installedVersion = installed,
                latestVersion = latestTag,
                downloadUrl = downloadUrl,
                hasUpdate = hasUpdate,
                releaseBody = release.body,
                sha256Digest = apkAsset?.digest
            )
        }
    }
}
