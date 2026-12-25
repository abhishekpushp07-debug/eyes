package studio.surfaces.tool

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorMode
import studio.engine.query.ComparisonFeedback
import studio.engine.query.OptionView
import studio.engine.query.delayedOptions
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.surfaces.search.SearchFeedback
import studio.ui.phone.shell.ToolChoices

/** The instrument and its question bar must consult the same counter for this playback. */
@Stable
public class ToolFeedback internal constructor(
    private val owner: TitleSession,
    private val search: SearchFeedback,
) : ToolChoices {
    private val playback = owner.state.value.playback
    private val durations = mutableStateMapOf<Int, Long>()
    private val misses = MissPolicy(owner)
    internal val comparison: ComparisonFeedback = VisibleComparison(owner, misses)

    public fun statistics(frame: SessionState): PersistentMap<Int, Int> = misses.statistics(frame)

    public fun costs(frame: SessionState): PersistentMap<Int, Long> = misses.costs(frame)

    override fun missed(frame: SessionState) {
        val prompt = frame.interaction ?: return
        if (owner.state.value !== frame || frame.playback != playback || frame.decisionContext == null) return
        when (prompt.tool) {
            SEARCH -> search.record(frame)
            COMPARE -> comparison.record(frame)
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
        val duration = durations[prompt.index]
        val timed = duration?.let { frame.delayedOptions(it) } ?: persistentListOf()
        if (timed.isNotEmpty() || prompt.tool != COMPARE) return timed
        return comparison.options(frame)
    }

    override fun confirm(
        frame: SessionState,
        option: OptionView,
        completed: (Boolean) -> Unit,
    ): Boolean {
        val prompt = frame.interaction ?: return false
        if (!active(frame)) return false
        val elapsed = durations[prompt.index]
        if (elapsed != null && option in frame.delayedOptions(elapsed)) {
            if (option.tried) return false
            owner.playFrom(frame, Input.Choose(prompt.index, option.index)) { accepted, _ -> completed(accepted) }
            return true
        }
        return when (prompt.tool) {
            COMPARE -> {
                comparison.confirm(frame, option) { target ->
                    owner.playFrom(frame, Input.Submit(prompt.index, target)) { accepted, _ -> completed(accepted) }
                }
            }

            SEARCH -> {
                search.confirm(frame, option, completed)
            }

            else -> {
                false
            }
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

private const val ZERO = 0
private const val COMPARE = "compare"
private const val SEARCH = "search"
