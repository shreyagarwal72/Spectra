// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowEditorModelTest {
    @Test
    fun undoRedoAndReorderWork() {
        val stack = FlowUndoStack<List<String>>()
        stack.record(listOf("a"))
        stack.record(listOf("a", "b"))
        stack.record(listOf("a", "b", "c"))
        assertTrue(stack.canUndo())
        assertEquals(listOf("a", "b"), stack.undo())
        assertEquals(listOf("a", "b", "c"), stack.redo())
        assertFalse(stack.canRedo())
        assertEquals(listOf("b", "c", "a"), FlowOrganizer.move(listOf("a", "b", "c"), 0, 2))
    }

    @Test
    fun searchAndAiDraftImportDisableFlows() {
        val rules = listOf(
            FlowRule(id = "1", name = "Night Mode", trigger = FlowTrigger.SCREEN_OFF, steps = listOf(FlowStep(action = FlowAction.TORCH_OFF)), enabled = true),
            FlowRule(id = "2", name = "Work Wi-Fi", trigger = FlowTrigger.WIFI_CONNECTED, triggerParam = "Office", steps = listOf(FlowStep(action = FlowAction.SHOW_TOAST)), enabled = true),
        )
        assertEquals(listOf("2"), FlowOrganizer.search(rules, "office").map { it.id })
        val imported = FlowAiDraftValidator.importDrafts(FlowAiDraftValidator.exportJson(rules))
        assertEquals(2, imported.rules.size)
        assertTrue(imported.rules.all { !it.enabled })
    }
}
