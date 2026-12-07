// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.renderer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RendererHelperTest {

    @Test
    fun parse_recognisesVulkanAndOpenGlValues() {
        assertEquals(GpuRenderer.VULKAN, RendererHelper.parse("skiavk"))
        assertEquals(GpuRenderer.VULKAN, RendererHelper.parse("Vulkan"))
        assertEquals(GpuRenderer.OPENGL, RendererHelper.parse("opengl"))
        assertEquals(GpuRenderer.OPENGL, RendererHelper.parse("skiagl"))
    }

    @Test
    fun parse_unsetOrUnknownIsSystemDefault() {
        assertNull(RendererHelper.parse(""))
        assertNull(RendererHelper.parse("something-else"))
    }

    @Test
    fun fromId_roundTrips() {
        GpuRenderer.entries.forEach { assertEquals(it, GpuRenderer.fromId(it.id)) }
        assertNull(RendererHelper.parse("nope"))
        assertNull(GpuRenderer.fromId("nope"))
        assertNull(GpuRenderer.fromId(null))
        assertEquals("skiavk", GpuRenderer.VULKAN.propValue)
        assertEquals("skiagl", GpuRenderer.OPENGL.propValue)
    }
}
