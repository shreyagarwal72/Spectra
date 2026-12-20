// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DebloaterLogicTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun entry(
        pkg: String,
        label: String = pkg,
        tier: RemovalTier = RemovalTier.RECOMMENDED,
        installed: Boolean = true,
        disabled: Boolean = false,
        list: String = "Oem",
        neededBy: List<String> = emptyList(),
    ) = PackageEntry(pkg, label, tier = tier, installed = installed, disabled = disabled, listCategory = list, neededBy = neededBy)

    // ---- tiers and actions -------------------------------------------------------------------

    @Test
    fun tierParsingIsCaseInsensitiveAndFallsBackToUnlisted() {
        assertEquals(RemovalTier.EXPERT, RemovalTier.parse("expert"))
        assertEquals(RemovalTier.UNSAFE, RemovalTier.parse(" Unsafe "))
        assertEquals(RemovalTier.UNLISTED, RemovalTier.parse("???"))
        assertEquals(RemovalTier.UNLISTED, RemovalTier.parse(null))
        assertTrue(RemovalTier.EXPERT.isRisky && RemovalTier.UNSAFE.isRisky)
        assertFalse(RemovalTier.ADVANCED.isRisky)
    }

    @Test
    fun inverseActionsRoundTrip() {
        DebloatAction.entries.forEach { assertEquals(it, it.inverse.inverse) }
        assertEquals(DebloatAction.RESTORE, DebloatAction.UNINSTALL.inverse)
        assertEquals(DebloatAction.ENABLE, DebloatAction.DISABLE.inverse)
        assertTrue(DebloatAction.UNINSTALL.isDestructive && DebloatAction.DISABLE.isDestructive)
        assertFalse(DebloatAction.RESTORE.isDestructive || DebloatAction.ENABLE.isDestructive)
    }

    @Test
    fun eligibilityFollowsPackageState() {
        val on = entry("a.b")
        val off = entry("a.c", disabled = true)
        val gone = entry("a.d", installed = false)
        assertTrue(on.isEligibleFor(DebloatAction.DISABLE) && on.isEligibleFor(DebloatAction.UNINSTALL))
        assertFalse(on.isEligibleFor(DebloatAction.ENABLE) || on.isEligibleFor(DebloatAction.RESTORE))
        assertTrue(off.isEligibleFor(DebloatAction.ENABLE) && !off.isEligibleFor(DebloatAction.DISABLE))
        assertTrue(gone.isEligibleFor(DebloatAction.RESTORE))
        assertFalse(gone.isEligibleFor(DebloatAction.UNINSTALL) || gone.isEligibleFor(DebloatAction.DISABLE))
    }

    // ---- filtering and sorting ---------------------------------------------------------------

    private val sample = listOf(
        entry("com.a.one", "Alpha", RemovalTier.RECOMMENDED),
        entry("com.a.two", "Beta", RemovalTier.ADVANCED, disabled = true, list = "Google"),
        entry("com.a.three", "Gamma", RemovalTier.RECOMMENDED, installed = false, list = "Google"),
        entry("com.b.four", "Delta", RemovalTier.UNLISTED),
    )

    @Test
    fun filtersByTierStateListAndQuery() {
        fun names(f: FilterState) = DebloaterLogic.applyFilters(sample, f).map { it.packageName }
        assertEquals(4, names(FilterState(tier = null)).size)
        assertEquals(listOf("com.a.one", "com.a.three"), names(FilterState(tier = RemovalTier.RECOMMENDED)))
        assertEquals(listOf("com.a.two"), names(FilterState(tier = null, state = StateFilter.DISABLED)))
        assertEquals(listOf("com.a.three"), names(FilterState(tier = null, state = StateFilter.REMOVED)))
        assertEquals(listOf("com.a.one", "com.b.four"), names(FilterState(tier = null, state = StateFilter.ENABLED)))
        assertEquals(listOf("com.a.two", "com.a.three"), names(FilterState(tier = null, listName = "google")))
        assertEquals(listOf("com.b.four"), names(FilterState(tier = null, query = " delta ")))
        assertEquals(listOf("com.b.four"), names(FilterState(tier = null, query = "COM.B")))
    }

    @Test
    fun sortsInstalledFirstThenTierThenName() {
        val sorted = DebloaterLogic.sortEntries(sample.reversed()).map { it.packageName }
        assertEquals(listOf("com.a.one", "com.a.two", "com.b.four", "com.a.three"), sorted)
    }

    @Test
    fun listCategoriesAreUniqueAndSorted() {
        assertEquals(listOf("Google", "Oem"), DebloaterLogic.listCategories(sample))
    }

    // ---- dependencies ------------------------------------------------------------------------

    @Test
    fun warnsOnlyAboutActiveDependentsOutsideTheBatch() {
        val items = listOf(
            entry("lib.core", neededBy = listOf("app.active", "app.off", "app.gone", "app.inbatch", "not.on.device")),
            entry("app.active"),
            entry("app.off", disabled = true),
            entry("app.gone", installed = false),
            entry("app.inbatch"),
        ).associateBy { it.packageName }
        val w = DebloaterLogic.dependencyWarnings(listOf("lib.core", "app.inbatch"), items)
        assertEquals(1, w.size)
        assertEquals("lib.core", w.single().packageName)
        assertEquals(listOf("app.active"), w.single().neededBy)
        assertTrue(DebloaterLogic.dependencyWarnings(listOf("app.active"), items).isEmpty())
    }

    // ---- UAD parsing -------------------------------------------------------------------------

    @Test
    fun parsesUadListAndDropsInvalidOrBrokenEntries() {
        val json = """
            {
              "com.good.app": {"list":"Oem","description":"Bloat. https://x.org/a","dependencies":["a.b"],"neededBy":null,"labels":["x"],"removal":"Recommended"},
              "bad; rm -rf /": {"list":"Oem","removal":"Recommended"},
              "noobject": "text",
              "single": {"removal":"Expert"},
              "com.sparse.app": {}
            }
        """.trimIndent()
        val map = DebloaterLogic.parseUadJson(json)
        assertEquals(setOf("com.good.app", "com.sparse.app"), map.keys)
        val good = map.getValue("com.good.app")
        assertEquals("Oem", good.list)
        assertEquals(listOf("a.b"), good.dependencies)
        assertTrue(good.neededBy.isEmpty())
        assertEquals("", map.getValue("com.sparse.app").removal)
        assertTrue(DebloaterLogic.parseUadJson("not json").isEmpty())
        assertTrue(DebloaterLogic.parseUadJson("[1,2]").isEmpty())
    }

    @Test
    fun descriptionLinksAreExtracted() {
        val e = PackageEntry("a.b", "A", description = "See https://x.org/a and (https://y.org/b) again https://x.org/a")
        assertEquals(listOf("https://x.org/a", "https://y.org/b"), e.links)
    }

    // ---- backups -----------------------------------------------------------------------------

    @Test
    fun backupRoundTripKeepsDisabledAndRemoved() {
        val json = DebloaterLogic.encodeBackup(sample, now = 5L)
        val decoded = DebloaterLogic.decodeBackup(json)!!
        assertEquals("Spectra backup", decoded.format)
        assertEquals(
            listOf(BackupItem("com.a.two", BackupState.DISABLED), BackupItem("com.a.three", BackupState.UNINSTALLED)),
            decoded.items,
        )
    }

    @Test
    fun readsOlderSpectraArrayAndCantaPresets() {
        val legacy = DebloaterLogic.decodeBackup("""[{"package":"a.b","state":"uninstalled"},{"package":"c.d"}]""")!!
        assertEquals(listOf(BackupItem("a.b", BackupState.UNINSTALLED), BackupItem("c.d", BackupState.DISABLED)), legacy.items)

        val canta = DebloaterLogic.decodeBackup("""{"name":"x","apps":["a.b","c.d"]}""")!!
        assertEquals("Canta preset", canta.format)
        assertTrue(canta.items.all { it.state == BackupState.UNINSTALLED })

        val cantaOld = DebloaterLogic.decodeBackup("""{"apps":[{"packageName":"a.b"}]}""")!!
        assertEquals(listOf(BackupItem("a.b", BackupState.UNINSTALLED)), cantaOld.items)
    }

    @Test
    fun importedFilesAreTreatedAsUntrusted() {
        val d = DebloaterLogic.decodeBackup("""{"apps":["ok.pkg","evil;reboot","$(id)","a b.c","x"]}""")!!
        assertEquals(listOf("ok.pkg"), d.items.map { it.packageName })
        assertNull(DebloaterLogic.decodeBackup("garbage"))
        assertNull(DebloaterLogic.decodeBackup("""{"other":1}"""))
    }

    @Test
    fun importPlanCountsWhatItSkips() {
        val device = listOf(
            entry("a.one"),
            entry("a.two", disabled = true),
            entry("a.gone", installed = false),
            entry("a.core"),
            entry("a.keep"),
        ).associateBy { it.packageName }
        val decoded = DebloaterLogic.DecodedBackup(
            listOf(
                BackupItem("a.one", BackupState.UNINSTALLED),
                BackupItem("a.keep", BackupState.DISABLED),
                BackupItem("a.two", BackupState.DISABLED),
                BackupItem("a.gone", BackupState.UNINSTALLED),
                BackupItem("a.core", BackupState.UNINSTALLED),
                BackupItem("not.here", BackupState.DISABLED),
            ),
            "Spectra backup",
        )
        val p = DebloaterLogic.planImport(decoded, device, protectedSet = setOf("a.core"))
        assertEquals(listOf(BatchItem("a.one", DebloatAction.UNINSTALL), BatchItem("a.keep", DebloatAction.DISABLE)), p.ops)
        assertEquals(2, p.alreadyDone)
        assertEquals(1, p.notOnDevice)
        assertEquals(1, p.skippedProtected)
    }

    // ---- history -----------------------------------------------------------------------------

    private fun record(id: Long, vararg pkgs: String) =
        BatchRecord(id, id, "Batch $id", pkgs.map { BatchItem(it, DebloatAction.DISABLE) })

    @Test
    fun historyKeepsNewestFirstAndCapsLength() {
        val store = BatchHistoryStore(File(tmp.root, "h.json"), max = 3)
        (1L..5L).forEach { store.add(record(it, "a.p$it")) }
        assertEquals(listOf(5L, 4L, 3L), store.all().map { it.id })
        store.remove(4L)
        assertEquals(listOf(5L, 3L), store.all().map { it.id })
        assertEquals(listOf(BatchItem("a.p5", DebloatAction.DISABLE)), store.all().first().items)
    }

    @Test
    fun historySurvivesCorruptFile() {
        val f = File(tmp.root, "h.json").apply { writeText("{{{") }
        val store = BatchHistoryStore(f)
        assertTrue(store.all().isEmpty())
        store.add(record(1, "a.b"))
        assertEquals(1, store.all().size)
    }

    @Test
    fun migratesTheOldSingleBatchUndoFile() {
        val legacy = File(tmp.root, "debloat_undo.json").apply {
            writeText("""[{"package":"a.b","action":"UNINSTALL"},{"package":"c.d","action":"DISABLE"},{"package":"bad name","action":"DISABLE"}]""")
        }
        val store = BatchHistoryStore(File(tmp.root, "h.json"), legacy)
        val all = store.all()
        assertEquals(1, all.size)
        assertEquals(listOf(BatchItem("a.b", DebloatAction.UNINSTALL), BatchItem("c.d", DebloatAction.DISABLE)), all.single().items)
        assertFalse(legacy.exists())
        assertEquals(1, store.all().size)
    }

    // ---- UAD repository ----------------------------------------------------------------------

    private fun uadJson(n: Int = 60): String =
        (1..n).joinToString(",", "{", "}") { """"com.vendor.app$it":{"list":"Oem","removal":"Recommended","description":"d$it"}""" }

    private class Fetcher(private val replies: List<UadFetch>) {
        val calls = mutableListOf<Pair<String, String?>>()
        fun fetch(url: String, etag: String?): UadFetch {
            calls += url to etag
            return replies[minOf(calls.size - 1, replies.lastIndex)]
        }
    }

    private fun repo(fetcher: Fetcher, clock: () -> Long = { 1_000L }, ttl: Long = 10_000L) =
        UadRepository(tmp.root, now = clock, ttlMs = ttl, fetch = fetcher::fetch)

    @Test
    fun downloadsAndCachesTheListThenServesItWithoutNetwork() {
        val f = Fetcher(listOf(UadFetch.Body(uadJson(), "etag-1")))
        val first = repo(f).load()
        assertEquals(UadSource.NETWORK, first.source)
        assertEquals(60, first.entries.size)
        assertNull(first.error)

        val second = repo(f, clock = { 2_000L }).load()
        assertEquals(UadSource.CACHE, second.source)
        assertEquals(60, second.entries.size)
        assertEquals(1, f.calls.size)
    }

    @Test
    fun staleCacheIsRevalidatedWithItsEtag() {
        val f = Fetcher(listOf(UadFetch.Body(uadJson(), "etag-1"), UadFetch.NotModified))
        repo(f).load()
        val again = repo(f, clock = { 50_000L }).load()
        assertEquals("etag-1", f.calls.last().second)
        assertEquals(UadSource.NETWORK, again.source)
        assertEquals(60, again.entries.size)
        assertNull(again.error)
        // The check restarted the freshness window.
        repo(f, clock = { 55_000L }).load()
        assertEquals(2, f.calls.size)
    }

    @Test
    fun failedRefreshKeepsTheCachedListAndReportsWhy() {
        val ok = Fetcher(listOf(UadFetch.Body(uadJson(), null)))
        repo(ok).load()
        val down = Fetcher(listOf(UadFetch.Failure("offline")))
        val snap = repo(down, clock = { 99_000L }).load()
        assertEquals(UadSource.CACHE, snap.source)
        assertEquals(60, snap.entries.size)
        assertEquals("offline", snap.error)
        assertEquals(2, down.calls.size) // primary and mirror
    }

    @Test
    fun invalidDownloadNeverReplacesAGoodCache() {
        repo(Fetcher(listOf(UadFetch.Body(uadJson(), null)))).load()
        val bad = Fetcher(listOf(UadFetch.Body("{}", "e")))
        val snap = repo(bad, clock = { 99_000L }).load(forceRefresh = true)
        assertEquals(UadSource.CACHE, snap.source)
        assertEquals(60, snap.entries.size)
        assertNotNull(snap.error)
        assertEquals(60, repo(Fetcher(listOf(UadFetch.Failure("x"))), clock = { 1_500L }).load().entries.size)
    }

    @Test
    fun noCacheAndNoNetworkReportsNoList() {
        val snap = repo(Fetcher(listOf(UadFetch.Failure("boom")))).load()
        assertEquals(UadSource.NONE, snap.source)
        assertTrue(snap.entries.isEmpty())
        assertEquals("boom", snap.error)
    }

    @Test
    fun fallsBackToTheMirrorWhenThePrimaryFails() {
        val f = Fetcher(listOf(UadFetch.Failure("primary down"), UadFetch.Body(uadJson(), "mirror-etag")))
        val snap = repo(f).load()
        assertEquals(UadSource.NETWORK, snap.source)
        assertEquals(UadRepository.URLS[1], f.calls[1].first)
        assertNull(f.calls[1].second)
    }
}
