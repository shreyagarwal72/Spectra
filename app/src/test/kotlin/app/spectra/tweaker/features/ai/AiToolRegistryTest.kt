// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AiToolRegistryTest {
    private val everything = AiCapabilities(fullShell = true, shareScreen = true, vision = true)
    private fun names(caps: AiCapabilities) = AiTools.specs(caps).map { it.name }.toSet()
    private fun tier(name: String) = AiTools.specs(everything).first { it.name == name }.tier

    @Test fun namesAreUniqueAndProviderSafe() {
        val all = AiTools.specs(everything).map { it.name }
        assertEquals(all.size, all.toSet().size)
        all.forEach { assertTrue(it, Regex("^[a-z][a-z0-9_]{0,63}$").matches(it)) }
    }

    @Test fun everySchemaIsAnObjectSchema() {
        AiTools.specs(everything).forEach { s ->
            val o = JsonParser.parseString(s.paramsSchema).asJsonObject
            assertEquals(s.name, "object", o.get("type").asString)
            assertTrue(s.name, s.description.isNotBlank())
        }
    }

    @Test fun tiersMatchTheSafetyModel() {
        listOf("device_info", "list_apps", "dumpsys", "screen_dump", "notifications").forEach { assertEquals(it, AiTier.T0_READ, tier(it)) }
        listOf("write_setting", "freeze_app", "force_stop", "input", "screenshot").forEach { assertEquals(it, AiTier.T1_REVERSIBLE, tier(it)) }
        listOf("run_shell", "uninstall_for_user", "clear_app_data", "reboot", "delete_path", "install_apk", "set_private_dns").forEach {
            assertEquals(it, AiTier.T2_DESTRUCTIVE, tier(it))
            assertTrue(it, AiRisk.needsConfirm(tier(it), sessionActive = true))
        }
        AiTools.specs(everything).filter { it.tier == AiTier.T1_REVERSIBLE }.forEach {
            assertTrue(it.name, AiRisk.needsConfirm(it.tier, sessionActive = false))
            assertFalse(it.name, AiRisk.needsConfirm(it.tier, sessionActive = true))
        }
    }

    @Test fun gatedToolsAreHiddenByDefault() {
        val n = names(AiCapabilities())
        listOf("run_shell", "screen_dump", "input", "screenshot").forEach { assertFalse(it, it in n) }
        assertTrue("device_info" in n)
        assertNull(AiTools.visibleSpec("run_shell", AiCapabilities()))
        assertTrue("run_shell" in names(AiCapabilities(fullShell = true)))
        assertFalse("screenshot" in names(AiCapabilities(shareScreen = true)))
        assertTrue("screenshot" in names(AiCapabilities(shareScreen = true, vision = true)))
    }

    @Test fun undoTargetsAreNeverOffered() {
        val n = names(everything)
        listOf("restore_setting", "revoke_permission", "reinstall_for_user", "restore_private_dns").forEach { assertFalse(it, it in n) }
    }

    @Test fun argumentParsing() {
        assertEquals(0, AiTools.parseArgs("").size())
        assertEquals(1, AiTools.parseArgs("""{"a":1}""").size())
        listOf("[]", "\"x\"", "{bad", "null").forEach {
            try { AiTools.parseArgs(it); fail("expected AiToolException for $it") } catch (_: AiToolException) { }
        }
    }
}
