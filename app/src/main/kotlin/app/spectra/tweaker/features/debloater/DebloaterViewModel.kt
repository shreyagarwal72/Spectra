// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.spectra.tweaker.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DebloaterUiState(
    val loading: Boolean = true,
    val items: List<PackageEntry> = emptyList(),
    val visible: List<PackageEntry> = emptyList(),
    val listCategories: List<String> = emptyList(),
    val filter: FilterState = FilterState(),
    val selected: Set<String> = emptySet(),
    val protectedSet: Set<String> = emptySet(),
    val ready: Boolean = false,
    val backend: String = "None",
    val uadCount: Int = 0,
    val uadSource: UadSource = UadSource.NONE,
    val uadFetchedAt: Long = 0,
    val uadError: String? = null,
    val history: List<BatchRecord> = emptyList(),
    val pending: PendingAction? = null,
    val progress: BatchProgress? = null,
    val summary: BatchSummary? = null,
    val importPreview: ImportPreview? = null,
) {
    val installedCount: Int get() = items.count { it.installed }
    val removedCount: Int get() = items.count { !it.installed }
    val disabledCount: Int get() = items.count { it.installed && it.disabled }
}

/**
 * State and actions of the Debloater screen. Survives rotation, and a running batch keeps going and
 * is recorded in the history even if the screen is left.
 */
class DebloaterViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context = app.applicationContext
    private val uadRepo = UadRepository(ctx.filesDir)
    private val history = BatchHistoryStore(
        file = File(ctx.filesDir, "debloat_history.json"),
        legacyUndoFile = File(ctx.filesDir, "debloat_undo.json"),
    )

    private val _state = MutableStateFlow(DebloaterUiState())
    val state: StateFlow<DebloaterUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** One-off messages for a toast. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var snapshot: UadSnapshot? = null
    private var tierAdjusted = false

    @Volatile
    private var cancelRequested = false
    private var batchJob: Job? = null

    init {
        viewModelScope.launch {
            ShizukuManager.readyFlow.collect { ready ->
                _state.update { it.copy(ready = ready, backend = ShizukuManager.backendName()) }
            }
        }
        refresh()
    }

    // ---- loading -----------------------------------------------------------------------------

    private class Loaded(val snap: UadSnapshot, val list: List<PackageEntry>, val protectedSet: Set<String>, val history: List<BatchRecord>)

    fun refresh(forceUad: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val loaded = withContext(Dispatchers.IO) {
                val snap = snapshot?.takeIf { !forceUad } ?: uadRepo.load(forceUad)
                Loaded(snap, PackageLoader.load(ctx, snap.entries), DebloaterHelper.protectedPackages(ctx), history.all())
            }
            snapshot = loaded.snap
            applyLoaded(loaded)
            if (forceUad) {
                emit(loaded.snap.error?.let { "Could not refresh the list: $it" } ?: "Debloat list is up to date")
            }
        }
    }

    private fun applyLoaded(l: Loaded) {
        _state.update { s ->
            var filter = s.filter
            // Without a UAD list every app is "Unlisted": don't open on an empty Recommended tab.
            if (l.snap.source == UadSource.NONE && !tierAdjusted && filter.tier == RemovalTier.RECOMMENDED) {
                filter = filter.copy(tier = null)
                tierAdjusted = true
            }
            val names = l.list.mapTo(HashSet()) { it.packageName }
            recompute(
                s.copy(
                    loading = false,
                    items = l.list,
                    protectedSet = l.protectedSet,
                    selected = s.selected.filterTo(HashSet()) { it in names },
                    uadCount = l.snap.entries.size,
                    uadSource = l.snap.source,
                    uadFetchedAt = l.snap.fetchedAt,
                    uadError = l.snap.error,
                    history = l.history,
                    filter = filter,
                ),
            )
        }
    }

    private fun recompute(s: DebloaterUiState): DebloaterUiState = s.copy(
        visible = DebloaterLogic.applyFilters(s.items, s.filter),
        listCategories = DebloaterLogic.listCategories(s.items),
    )

    // ---- filters and selection ---------------------------------------------------------------

    fun setQuery(q: String) = updateFilter { it.copy(query = q) }
    fun setTier(t: RemovalTier?) = updateFilter { it.copy(tier = t) }
    fun setStateFilter(f: StateFilter) = updateFilter { it.copy(state = f) }
    fun setListFilter(name: String?) = updateFilter { it.copy(listName = name) }

    private fun updateFilter(change: (FilterState) -> FilterState) =
        _state.update { recompute(it.copy(filter = change(it.filter))) }

    fun toggle(packageName: String) = _state.update {
        if (packageName in it.protectedSet) it
        else it.copy(selected = if (packageName in it.selected) it.selected - packageName else it.selected + packageName)
    }

    /** Selects everything in view except protected apps and the Unsafe tier; a second tap clears it. */
    fun selectAllVisible() = _state.update { s ->
        val selectable = s.visible
            .filter { it.packageName !in s.protectedSet && it.tier != RemovalTier.UNSAFE }
            .mapTo(HashSet()) { it.packageName }
        s.copy(selected = if (selectable.isNotEmpty() && s.selected.containsAll(selectable)) emptySet() else selectable)
    }

    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    // ---- actions -----------------------------------------------------------------------------

    /** Asks for confirmation (disable/uninstall) or runs straight away (enable/restore). */
    fun request(action: DebloatAction, packages: Collection<String> = state.value.selected) {
        val s = state.value
        if (!s.ready) return emit("Connect Shizuku or ADB first")
        if (s.progress != null) return
        val byPkg = s.items.associateBy { it.packageName }
        val eligible = packages.mapNotNull(byPkg::get).filter { it.isEligibleFor(action) }
        val skipped = if (action.isDestructive) eligible.count { it.packageName in s.protectedSet } else 0
        val todo = eligible.filterNot { action.isDestructive && it.packageName in s.protectedSet }
        if (todo.isEmpty()) {
            return emit(if (skipped > 0) "Protected apps can't be changed" else "Nothing to ${action.verb.lowercase()}")
        }
        val names = todo.map { it.packageName }
        if (!action.isDestructive) {
            runOps(names.map { BatchItem(it, action) }, action.past, resetToFactory = false)
            return
        }
        _state.update {
            it.copy(
                pending = PendingAction(
                    action = action,
                    packages = names,
                    riskyCount = todo.count { e -> e.tier.isRisky },
                    unsafeCount = todo.count { e -> e.tier == RemovalTier.UNSAFE },
                    skippedProtected = skipped,
                    canResetToFactory = action == DebloatAction.UNINSTALL && todo.any { e -> e.canResetToFactory },
                    dependencyWarnings = DebloaterLogic.dependencyWarnings(names, byPkg),
                ),
            )
        }
    }

    fun confirmPending(resetToFactory: Boolean) {
        val p = state.value.pending ?: return
        _state.update { it.copy(pending = null) }
        runOps(p.packages.map { BatchItem(it, p.action) }, p.action.past, resetToFactory)
    }

    fun dismissPending() = _state.update { it.copy(pending = null) }
    fun dismissSummary() = _state.update { it.copy(summary = null) }
    fun dismissImport() = _state.update { it.copy(importPreview = null) }
    fun cancelBatch() {
        cancelRequested = true
    }

    /** Reverses a recorded batch: re-enables, restores, or disables/removes again what an undo-able batch changed. */
    fun undo(recordId: Long) {
        val record = state.value.history.firstOrNull { it.id == recordId } ?: return
        if (!state.value.ready) return emit("Connect Shizuku or ADB first")
        if (state.value.progress != null) return
        runOps(
            ops = record.items.reversed().map { BatchItem(it.packageName, it.action.inverse) },
            titlePrefix = "Undid",
            resetToFactory = false,
            undoOf = record,
        )
    }

    // ---- backup ------------------------------------------------------------------------------

    fun exportJson(): String = DebloaterLogic.encodeBackup(state.value.items, System.currentTimeMillis())

    fun prepareImport(json: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val decoded = DebloaterLogic.decodeBackup(json)
            if (decoded == null || decoded.items.isEmpty()) {
                emit("That file isn't a Spectra backup or a Canta preset")
                return@launch
            }
            val s = state.value
            val preview = DebloaterLogic.planImport(decoded, s.items.associateBy { it.packageName }, s.protectedSet)
            _state.update { it.copy(importPreview = preview) }
        }
    }

    fun confirmImport() {
        val preview = state.value.importPreview ?: return
        _state.update { it.copy(importPreview = null) }
        if (!state.value.ready) return emit("Connect Shizuku or ADB first")
        if (preview.ops.isNotEmpty()) runOps(preview.ops, "Imported", resetToFactory = true)
    }

    // ---- batch runner ------------------------------------------------------------------------

    private fun runOps(ops: List<BatchItem>, titlePrefix: String, resetToFactory: Boolean, undoOf: BatchRecord? = null) {
        if (_state.value.progress != null) return
        val engine = PackageEngines.create(ctx) ?: return emit("Shizuku or ADB is not connected")
        cancelRequested = false
        val snapshotState = _state.value
        val protectedSet = snapshotState.protectedSet
        val labels = snapshotState.items.associate { it.packageName to it.label }

        batchJob = viewModelScope.launch {
            val results = ArrayList<OpResult>()
            val changed = ArrayList<BatchItem>()
            var stopped = false
            _state.update { it.copy(progress = BatchProgress(0, ops.size, ""), summary = null) }
            try {
                withContext(Dispatchers.IO) {
                    for ((i, op) in ops.withIndex()) {
                        if (cancelRequested || !isActive) {
                            stopped = true
                            break
                        }
                        _state.update { it.copy(progress = BatchProgress(i, ops.size, labels[op.packageName] ?: op.packageName)) }
                        val result = if (op.action.isDestructive && op.packageName in protectedSet) {
                            OpResult(op.packageName, false, "Protected: core system, launcher, keyboard, Shizuku or Spectra")
                        } else {
                            execute(engine, op, resetToFactory)
                        }
                        results += result
                        if (result.success) changed += op
                    }
                }
            } finally {
                withContext(NonCancellable) { finish(ops, titlePrefix, undoOf, results, changed, stopped || results.size < ops.size) }
            }
        }
    }

    private fun execute(engine: PackageEngine, op: BatchItem, resetToFactory: Boolean): OpResult = when (op.action) {
        DebloatAction.DISABLE -> engine.setEnabled(op.packageName, false)
        DebloatAction.ENABLE -> engine.setEnabled(op.packageName, true)
        DebloatAction.UNINSTALL -> engine.uninstall(op.packageName, resetToFactory)
        DebloatAction.RESTORE -> engine.reinstall(op.packageName)
    }

    private suspend fun finish(
        ops: List<BatchItem>,
        titlePrefix: String,
        undoOf: BatchRecord?,
        results: List<OpResult>,
        changed: List<BatchItem>,
        stopped: Boolean,
    ) {
        val now = System.currentTimeMillis()
        val title: String
        if (undoOf != null) {
            title = "Undid “${undoOf.title}”"
            history.remove(undoOf.id)
            val doneNames = changed.mapTo(HashSet()) { it.packageName }
            val notUndone = undoOf.items.filter { it.packageName !in doneNames }
            if (notUndone.isNotEmpty()) history.add(BatchRecord(now, now, "${undoOf.title} (partly undone)", notUndone))
        } else {
            title = "$titlePrefix ${changed.size} ${if (changed.size == 1) "app" else "apps"}"
            if (changed.isNotEmpty()) history.add(BatchRecord(now, now, title, changed))
        }
        val reloaded = withContext(Dispatchers.IO) {
            PackageLoader.load(ctx, snapshot?.entries.orEmpty()) to history.all()
        }
        _state.update { s ->
            recompute(
                s.copy(
                    items = reloaded.first,
                    history = reloaded.second,
                    selected = emptySet(),
                    progress = null,
                    summary = BatchSummary(
                        title = title,
                        total = ops.size,
                        succeeded = changed.size,
                        failed = results.filterNot { it.success },
                        stopped = stopped,
                    ),
                ),
            )
        }
    }

    private fun emit(message: String) {
        _messages.tryEmit(message)
    }
}
