// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteFeaturesCodecTest {

    @Test
    fun decode_ignoresBlanksAndDuplicatesPreservingOrder() {
        assertEquals(emptyList<String>(), FavoriteFeaturesCodec.decode("  "))
        assertEquals(
            listOf("haptics", "os_blur", "fake_shutdown"),
            FavoriteFeaturesCodec.decode("haptics||os_blur|haptics|fake_shutdown|"),
        )
    }

    @Test
    fun toggle_addsAndRemovesCleanly() {
        val added = FavoriteFeaturesCodec.toggle(listOf("haptics"), "os_blur")
        assertEquals(listOf("haptics", "os_blur"), added)

        val removed = FavoriteFeaturesCodec.toggle(added, "haptics")
        assertEquals(listOf("os_blur"), removed)
    }

    @Test
    fun move_reordersWithinBounds() {
        val start = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), FavoriteFeaturesCodec.move(start, "a", +1))
        assertEquals(listOf("a", "b", "c"), FavoriteFeaturesCodec.move(start, "a", -1))
        assertEquals(listOf("a", "c", "b"), FavoriteFeaturesCodec.move(start, "c", -1))
    }
}
