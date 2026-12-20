// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

/** Bounded undo/redo stack for the Flows block editor. */
class FlowUndoStack<T>(private val maxHistory: Int = 50) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    fun record(state: T) {
        undoStack.addLast(state)
        if (undoStack.size > maxHistory) undoStack.removeFirst()
        redoStack.clear()
    }

    fun canUndo(): Boolean = undoStack.size > 1
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo(): T? {
        if (!canUndo()) return null
        val current = undoStack.removeLast()
        redoStack.addLast(current)
        return undoStack.lastOrNull()
    }

    fun redo(): T? {
        if (!canRedo()) return null
        val next = redoStack.removeLast()
        undoStack.addLast(next)
        return next
    }
}

/** Search and reorder helpers for the Flows editor. */
object FlowOrganizer {
    fun search(rules: List<FlowRule>, query: String): List<FlowRule> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return rules
        return rules.filter { r ->
            r.name.lowercase().contains(q) ||
                r.trigger.label.lowercase().contains(q) ||
                r.triggerParam.lowercase().contains(q) ||
                r.steps.any { it.action.label.lowercase().contains(q) || it.param.lowercase().contains(q) }
        }
    }

    fun <T> move(list: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return list
        val copy = list.toMutableList()
        val item = copy.removeAt(fromIndex)
        copy.add(toIndex, item)
        return copy
    }
}

/** Validates JSON import/export and AI-drafted flows so nothing runs until approved. */
object FlowAiDraftValidator {
    fun exportJson(rules: List<FlowRule>): String = FlowCodec.encode(rules)

    /** Decodes imported or AI-drafted JSON and forces every flow to arrive disabled. */
    fun importDrafts(json: String): FlowDecodeResult {
        val decoded = FlowCodec.decodeResult(json)
        return decoded.copy(rules = FlowActionApproval.sanitizeForImport(decoded.rules))
    }
}
