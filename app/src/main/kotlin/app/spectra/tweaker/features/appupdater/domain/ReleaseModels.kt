// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater.domain

import androidx.annotation.Keep

enum class ReleaseSource {
    GITHUB,
    GITLAB,
    CODEBERG
}

@Keep
data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val size: Long = 0L,
    val digest: String? = null
)

@Keep
data class UnifiedRelease(
    val source: ReleaseSource,
    val tagName: String,
    val name: String?,
    val body: String?,
    val htmlUrl: String,
    val publishedAt: String,
    val isPreRelease: Boolean,
    val assets: List<ReleaseAsset>
)

sealed class CheckUpdateResult {
    data class Success(val release: UnifiedRelease, val hasUpdate: Boolean) : CheckUpdateResult()
    data class RateLimited(val resetTimeSeconds: Long = 0L) : CheckUpdateResult()
    data class Offline(val message: String) : CheckUpdateResult()
    data class Error(val message: String) : CheckUpdateResult()
}
