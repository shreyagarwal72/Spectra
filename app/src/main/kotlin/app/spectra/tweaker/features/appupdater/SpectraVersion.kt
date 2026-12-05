// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

/**
 * Spectra's version rules (see AGENTS.md). Pure Kotlin so it can be unit-tested without Android.
 *
 * - From 2.0 onward, `major.minor` (2.0, 2.1, 3.0) is a **stable** release and `major.minor.patch` (2.0.1, 2.0.8) is a **beta**.
 * - Releases before 2.0 (1.14.1, 1.15.0 ...) keep their old meaning and are always stable.
 * - versionCode = major * 100 + minor * 10 + patch, with minor and patch limited to 0-9.
 */
object SpectraVersion {
    /** First major version where three-part versions mean "beta". */
    const val BETA_FORMAT_FROM_MAJOR = 2

    data class Parsed(val major: Int, val minor: Int, val patch: Int, val parts: Int, val suffix: String)

    private fun clean(v: String) = v.trim().trimStart('v', 'V')

    /** Parses "2.1", "2.0.3", "v1.14.1" or "1.0.0-beta2". Returns null when the text has no numeric version. */
    fun parse(raw: String): Parsed? {
        val pieces = clean(raw).split("-", limit = 2)
        val nums = pieces[0].split(".")
        if (nums.isEmpty() || nums.size > 3) return null
        val ints = nums.map { it.takeIf { s -> s.isNotEmpty() && s.all(Char::isDigit) }?.toIntOrNull() ?: return null }
        return Parsed(ints[0], ints.getOrElse(1) { 0 }, ints.getOrElse(2) { 0 }, ints.size, pieces.getOrNull(1).orEmpty())
    }

    /** True when the version text itself follows the beta format (three parts, major 2 or higher). */
    fun isBetaFormat(version: String): Boolean {
        val p = parse(version) ?: return false
        return p.parts == 3 && p.major >= BETA_FORMAT_FROM_MAJOR
    }

    /** A release is a beta when GitHub marks it as a pre-release or its version follows the beta format. */
    fun isBeta(version: String, githubPrerelease: Boolean = false): Boolean =
        githubPrerelease || isBetaFormat(version)

    /** The versionCode a versionName must have, or null when the name is not valid for the formula. */
    fun expectedVersionCode(versionName: String): Int? {
        val p = parse(versionName) ?: return null
        if (p.parts !in 2..3 || p.suffix.isNotEmpty()) return null
        if (p.minor !in 0..9 || p.patch !in 0..9) return null
        return p.major * 100 + p.minor * 10 + p.patch
    }

    fun matchesFormula(versionName: String, versionCode: Int): Boolean =
        expectedVersionCode(versionName) == versionCode

    /** Semver-ish comparison: 1.10.0 > 1.9.1, 2.0 == 2.0.0, 2.0.8 < 2.1, and a release beats its own "-beta" suffix. */
    fun compare(a: String, b: String): Int {
        val pa = parse(a)
        val pb = parse(b)
        if (pa == null || pb == null) return clean(a).compareTo(clean(b))
        val byNumber = compareValuesBy(pa, pb, Parsed::major, Parsed::minor, Parsed::patch)
        if (byNumber != 0) return byNumber
        return when {
            pa.suffix.isEmpty() && pb.suffix.isNotEmpty() -> 1
            pa.suffix.isNotEmpty() && pb.suffix.isEmpty() -> -1
            else -> pa.suffix.compareTo(pb.suffix)
        }
    }

    /** Whether a release is allowed for this user: stable users never see betas, beta users see everything. */
    fun isEligible(version: String, githubPrerelease: Boolean, joinedBeta: Boolean): Boolean =
        joinedBeta || !isBeta(version, githubPrerelease)

    /**
     * Picks the highest eligible release (not the first in the list; GitHub orders by date, which can differ from version order).
     * A stable user gets the highest stable; a beta user gets the highest of betas and stables, so a beta user is moved to the next
     * higher beta, or to the stable build once it is newer.
     */
    fun <T> pickLatest(
        releases: List<T>,
        joinedBeta: Boolean,
        version: (T) -> String,
        prerelease: (T) -> Boolean,
    ): T? = releases
        .filter { isEligible(version(it), prerelease(it), joinedBeta) }
        .fold(null as T?) { best, r -> if (best == null || compare(version(r), version(best)) > 0) r else best }
}
