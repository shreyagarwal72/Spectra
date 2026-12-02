// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheCleanerHelperTest {

    @Test
    fun parseDiskStats_readsPackageCacheSizes() {
        val dump = """
            Data-Free: 123 / 456 KB
            Package Names: ["com.a.app","com.b.app"]
            App Sizes: [100,200]
            Cache Sizes: [10,20]
            System Size: 5
        """.trimIndent()
        val map = CacheCleanerHelper.parseDiskStats(dump)
        assertEquals(10L, map["com.a.app"])
        assertEquals(20L, map["com.b.app"])
    }

    @Test
    fun parseDiskStats_missingSectionsGivesEmpty() {
        assertTrue(CacheCleanerHelper.parseDiskStats("nothing useful").isEmpty())
    }

    @Test
    fun customRules_ignoreInvalidRegex() {
        val rules = JunkRules.parseCustomRules("Download/.*\\.torrent\n([unclosed\n\n")
        assertEquals(1, rules.size)
    }
}
