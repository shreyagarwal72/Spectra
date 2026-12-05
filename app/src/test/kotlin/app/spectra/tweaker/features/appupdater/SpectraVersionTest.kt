// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

import app.spectra.tweaker.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpectraVersionTest {

    // ── Beta detection ────────────────────────────────────────────────────

    @Test
    fun `two part versions from 2_0 are stable`() {
        listOf("2.0", "2.1", "3.0", "v2.1", "10.9").forEach { assertFalse(it, SpectraVersion.isBeta(it)) }
    }

    @Test
    fun `three part versions from 2_0 are beta`() {
        listOf("2.0.1", "2.0.8", "2.1.3", "v3.2.1").forEach { assertTrue(it, SpectraVersion.isBeta(it)) }
    }

    @Test
    fun `releases before 2_0 stay stable`() {
        listOf("1.14.1", "1.15.0", "1.0.7", "v1.9.1").forEach { assertFalse(it, SpectraVersion.isBeta(it)) }
    }

    @Test
    fun `github pre-release flag makes any version a beta`() {
        assertTrue(SpectraVersion.isBeta("2.1", githubPrerelease = true))
        assertTrue(SpectraVersion.isBeta("1.14.1", githubPrerelease = true))
        assertFalse(SpectraVersion.isBeta("2.1", githubPrerelease = false))
    }

    // ── versionCode formula ───────────────────────────────────────────────

    @Test
    fun `versionCode formula`() {
        assertEquals(200, SpectraVersion.expectedVersionCode("2.0"))
        assertEquals(201, SpectraVersion.expectedVersionCode("2.0.1"))
        assertEquals(208, SpectraVersion.expectedVersionCode("2.0.8"))
        assertEquals(210, SpectraVersion.expectedVersionCode("2.1"))
        assertEquals(213, SpectraVersion.expectedVersionCode("2.1.3"))
        assertEquals(300, SpectraVersion.expectedVersionCode("3.0"))
        assertEquals(1099, SpectraVersion.expectedVersionCode("10.9.9"))
    }

    @Test
    fun `versionCode formula rejects out of range or malformed names`() {
        assertNull(SpectraVersion.expectedVersionCode("2.10"))
        assertNull(SpectraVersion.expectedVersionCode("2.0.10"))
        assertNull(SpectraVersion.expectedVersionCode("2"))
        assertNull(SpectraVersion.expectedVersionCode("2.0.0.1"))
        assertNull(SpectraVersion.expectedVersionCode("2.1-beta"))
        assertNull(SpectraVersion.expectedVersionCode("abc"))
    }

    @Test
    fun `matchesFormula compares name and code`() {
        assertTrue(SpectraVersion.matchesFormula("2.1", 210))
        assertFalse(SpectraVersion.matchesFormula("2.1", 211))
        assertFalse(SpectraVersion.matchesFormula("2.0.8", 202))
    }

    @Test
    fun `app build uses the same code for versionName`() {
        assertTrue(
            "versionName ${BuildConfig.VERSION_NAME} must give versionCode ${SpectraVersion.expectedVersionCode(BuildConfig.VERSION_NAME)} but is ${BuildConfig.VERSION_CODE}",
            SpectraVersion.matchesFormula(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
        )
    }

    // ── Version comparison ────────────────────────────────────────────────

    @Test
    fun `beta sits between its stable and the next stable`() {
        assertTrue(SpectraVersion.compare("2.0.1", "2.0") > 0)
        assertTrue(SpectraVersion.compare("2.0.8", "2.0.7") > 0)
        assertTrue(SpectraVersion.compare("2.1", "2.0.8") > 0)
        assertTrue(SpectraVersion.compare("2.1.1", "2.1") > 0)
        assertTrue(SpectraVersion.compare("3.0", "2.9.9") > 0)
    }

    @Test
    fun `missing patch equals zero`() {
        assertEquals(0, SpectraVersion.compare("2.0", "2.0.0"))
        assertEquals(0, SpectraVersion.compare("v2.1", "2.1"))
    }

    @Test
    fun `numeric not lexical comparison and legacy versions`() {
        assertTrue(SpectraVersion.compare("1.10.0", "1.9.1") > 0)
        assertTrue(SpectraVersion.compare("2.0", "1.15.0") > 0)
        assertTrue(SpectraVersion.compare("1.14.1", "1.14.0") > 0)
    }

    @Test
    fun `old pre-release suffix still loses to the release`() {
        assertTrue(SpectraVersion.compare("1.0.0", "1.0.0-beta") > 0)
        assertTrue(SpectraVersion.compare("1.0.0-beta2", "1.0.0-beta1") > 0)
    }

    // ── Update selection ──────────────────────────────────────────────────

    private data class Rel(val tag: String, val pre: Boolean = false)

    private fun pick(releases: List<Rel>, joinedBeta: Boolean) =
        SpectraVersion.pickLatest(releases, joinedBeta, { it.tag.trimStart('v') }, { it.pre })?.tag

    private val published = listOf(
        // GitHub lists by date, which is not always version order
        Rel("v2.0.2"), Rel("v2.1"), Rel("v2.1.2"), Rel("v2.1.1"), Rel("v2.0"), Rel("v1.15.0"), Rel("v2.2", pre = true),
    )

    @Test
    fun `stable user never gets a beta`() {
        assertEquals("v2.1", pick(published, joinedBeta = false))
        assertEquals("v1.15.0", pick(listOf(Rel("v1.15.0"), Rel("v2.0.1")), joinedBeta = false))
        assertNull(pick(listOf(Rel("v2.0.1"), Rel("v2.0.2")), joinedBeta = false))
    }

    @Test
    fun `beta user gets the highest version, not the first item`() {
        assertEquals("v2.2", pick(published, joinedBeta = true))
        assertEquals("v2.1.2", pick(listOf(Rel("v2.1.1"), Rel("v2.1.2"), Rel("v2.1")), joinedBeta = true))
    }

    @Test
    fun `beta user moves to the next higher beta or to the stable build`() {
        val installed = "2.1.1"
        val nextBeta = pick(listOf(Rel("v2.1.2"), Rel("v2.1"), Rel("v2.1.1")), joinedBeta = true)!!
        assertTrue(SpectraVersion.compare(nextBeta.trimStart('v'), installed) > 0)
        assertEquals("v2.1.2", nextBeta)
        // once a newer stable exists, it wins over the older betas
        assertEquals("v2.2", pick(listOf(Rel("v2.1.2"), Rel("v2.2")), joinedBeta = true))
    }

    @Test
    fun `eligibility`() {
        assertTrue(SpectraVersion.isEligible("2.1", githubPrerelease = false, joinedBeta = false))
        assertFalse(SpectraVersion.isEligible("2.1.1", githubPrerelease = false, joinedBeta = false))
        assertFalse(SpectraVersion.isEligible("2.1", githubPrerelease = true, joinedBeta = false))
        assertTrue(SpectraVersion.isEligible("2.1.1", githubPrerelease = true, joinedBeta = true))
    }
}
