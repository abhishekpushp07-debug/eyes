package studio.surfaces.tool

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorMode
import studio.engine.query.ComparisonFeedback
import studio.engine.query.OptionView
import studio.engine.query.confirmLocalToolOption
import studio.engine.query.localToolOptions
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.surfaces.search.SearchFeedback
import studio.ui.phone.shell.ToolChoices
import java.lang.ref.WeakReference

/** The instrument and its question bar must consult the same counter for this playback. */
@Stable
public class ToolFeedback internal constructor(
    private val owner: TitleSession,
    private val search: SearchFeedback,
) : ToolChoices {
    private val playback = owner.state.value.playback
    private val durations = mutableStateMapOf<Int, Long>()
    private val misses = MissPolicy(owner)
    private val offered = OfferedToolRows()
    internal val comparison: ComparisonFeedback = VisibleComparison(owner, misses)

    public fun statistics(frame: SessionState): PersistentMap<Int, Int> = misses.statistics(frame)

    public fun costs(frame: SessionState): PersistentMap<Int, Long> = misses.costs(frame)

    override fun missed(frame: SessionState) {
        val prompt = frame.interaction ?: return
        if (owner.state.value !== frame || frame.playback != playback || frame.decisionContext == null) return
        when (prompt.tool) {
            SEARCH -> search.record(frame)

            COMPARE -> comparison.record(frame)

            UNLOCK -> Unit

            // A wrong try is written down in the save, and counted there.
            else -> misses.next(frame, prompt.index)
        }
    }

    internal fun recordSearch(frame: SessionState): Int {
        val prompt = frame.interaction ?: return ZERO
        if (!active(frame) || prompt.tool != SEARCH) return ZERO
        return misses.next(frame, prompt.index)
    }

    override fun elapsed(
        frame: SessionState,
        elapsedMs: Long,
    ) {
        val prompt = frame.interaction ?: return
        val wait = frame.toolOptionDelayMs ?: return
        if (!active(frame) || !showOptions(true, ZERO, elapsedMs, ToolFallback.AfterDelay(wait))) return
        when (prompt.tool) {
            SEARCH -> search.elapsed(frame, elapsedMs)
            COMPARE -> comparison.elapsed(frame, elapsedMs)
        }
        durations[prompt.index] = wait
    }

    override fun options(frame: SessionState): PersistentList<OptionView> {
        if (!active(frame)) return persistentListOf()
        val prompt = frame.interaction ?: return persistentListOf()
        if (prompt.tool == SEARCH) return search.options(frame)
        val count = misses.statistics(frame)[prompt.index] ?: ZERO
        val rows = owner.localToolOptions(frame, count, durations[prompt.index] ?: START)
        val displayed = if (rows.isEmpty() && prompt.tool == COMPARE) comparison.options(frame) else rows
        return offered.publish(frame, displayed)
    }

    override fun confirm(
        frame: SessionState,
        option: OptionView,
        completed: (Boolean) -> Unit,
    ): Boolean {
        val prompt = frame.interaction ?: return false
        if (!active(frame)) return false
        if (prompt.tool == SEARCH) return search.confirm(frame, option, completed)
        if (!offered.includes(frame, option)) return false
        val count = misses.statistics(frame)[prompt.index] ?: ZERO
        val elapsed = durations[prompt.index] ?: START
        if (owner.confirmLocalToolOption(frame, option, count, elapsed, completed)) return true
        if (prompt.tool != COMPARE) return false
        return comparison.confirm(frame, option) { target ->
            owner.playFrom(frame, Input.Submit(prompt.index, target)) { accepted, _ -> completed(accepted) }
        }
    }

    private fun active(frame: SessionState): Boolean {
        val screen = frame.director
        return owner.state.value === frame && frame.playback == playback &&
            frame.status == SessionStatus.PLAYING && !screen.locked &&
            screen.mode == DirectorMode.IDLE && screen.gate == null
    }
}

/** Only the engine can resolve the limit, visible labels, tried options and the original hotspot. */
private class VisibleComparison(
    owner: TitleSession,
    private val misses: MissPolicy,
) : ComparisonFeedback {
    private val engine = ComparisonFeedback(owner)

    private val timed = mutableStateMapOf<Int, Long>()

    override fun elapsed(
        frame: SessionState,
        elapsedMs: Long,
    ) {
        val index = frame.interaction?.index ?: return
        engine.elapsed(frame, elapsedMs)
        timed[index] = elapsedMs
    }

    override fun record(frame: SessionState): Int {
        val prompt = frame.interaction ?: return ZERO
        val count = engine.record(frame)
        if (count > ZERO) misses.record(frame, prompt.index, count)
        return count
    }

    override fun options(frame: SessionState): PersistentList<OptionView> {
        val prompt = frame.interaction ?: return persistentListOf()
        if (!misses.hasMiss(prompt.index) && timed[prompt.index] == null &&
            prompt.options.isEmpty()
        ) {
            return persistentListOf()
        }
        return engine.options(frame)
    }

    override fun confirm(
        frame: SessionState,
        option: OptionView,
        submit: (Target) -> Unit,
    ): Boolean = engine.confirm(frame, option, submit)
}

/** A focus change may reuse its display. A new reveal cannot inherit even an identically labelled row. */
internal class OfferedToolRows {
    private class Offer(
        frame: SessionState,
        val rows: PersistentList<OptionView>,
    ) {
        private val source = WeakReference(frame.view)
        private val playback = frame.playback
        private val prompt = frame.interaction?.index

        fun on(frame: SessionState): Boolean =
            frame.playback == playback && frame.interaction?.index == prompt && source.get() === frame.view
    }

    private var current: Offer? = null

    fun publish(
        frame: SessionState,
        rows: PersistentList<OptionView>,
    ): PersistentList<OptionView> {
        val previous = current
        if (previous != null && previous.on(frame) && previous.rows == rows) return previous.rows
        current = if (rows.isEmpty()) null else Offer(frame, rows)
        return rows
    }

    fun includes(
        frame: SessionState,
        option: OptionView,
    ): Boolean {
        val visible = current ?: return false
        return visible.on(frame) && visible.rows.any { it === option }
    }
}

private const val ZERO = 0
private const val START = 0L
private const val COMPARE = "compare"
private const val SEARCH = "search"
private const val UNLOCK = "unlock"
