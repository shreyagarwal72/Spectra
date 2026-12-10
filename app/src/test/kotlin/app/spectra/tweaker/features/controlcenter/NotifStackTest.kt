package app.spectra.tweaker.features.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Test

class NotifStackTest {

    @Test
    fun `notifCornerRadii returns Pixel connected stack radii`() {
        assertEquals(28f to 28f, notifCornerRadii(0, 1))
        assertEquals(28f to 6f, notifCornerRadii(0, 3))
        assertEquals(6f to 6f, notifCornerRadii(1, 3))
        assertEquals(6f to 28f, notifCornerRadii(2, 3))
    }

    @Test
    fun `groupNotifsByKey preserves first-seen order and groups matching packages`() {
        val input = listOf("a:1", "b:1", "a:2", "c:1", "b:2")
        val grouped = groupNotifsByKey(input) { it.substringBefore(":") }
        assertEquals(listOf(listOf("a:1", "a:2"), listOf("b:1", "b:2"), listOf("c:1")), grouped)
    }
}
