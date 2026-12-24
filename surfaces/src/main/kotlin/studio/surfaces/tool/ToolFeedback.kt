package studio.surfaces.tool

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.director.DirectorMode
import studio.engine.query.ComparisonFeedback
import studio.engine.query.OptionView
import studio.engine.query.delayedOptions
import studio.engine.query.recordedToolMisses
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.ui.phone.shell.ToolChoices

/** The instrument and its question bar must consult the same counter for this playback. */
@Stable
public class ToolFeedback internal constructor(
    private val owner: TitleSession,
    private val search: ToolChoices,
) : ToolChoices {
    private val playback = owner.state.value.playback
    private val durations = mutableStateMapOf<Int, Long>()
    private val local = mutableStateMapOf<Int, Int>()
    private val rates = mutableMapOf<Int, Int>()
    internal val comparison: ComparisonFeedback = VisibleComparison(owner, local, ::rememberMiss)

    /** One playback only. Local misses never enter the story journal or include a search term. */
    public fun statistics(frame: SessionState): PersistentMap<Int, Int> {
        if (owner.state.value !== frame || frame.playback != playback) return persistentMapOf()
        val counts = frame.recordedToolMisses().builder()
        for ((index, count) in local) {
            val saved = counts[index] ?: ZERO
            counts[index] = saved + minOf(Int.MAX_VALUE - saved, count)
        }
        return counts.build()
    }

    /** Miss penalties for the writer. Free attempts never change the story or create a cost entry. */
    public fun costs(frame: SessionState): PersistentMap<Int, Long> {
        val result = persistentMapOf<Int, Long>().builder()
        for ((index, count) in statistics(frame)) {
            val rate = rates[index] ?: frame.toolMissCost(index)
            if (rate > ZERO) result[index] = rate.toLong() * count
        }
        return result.build()
    }

    private fun rememberMiss(
        frame: SessionState,
        index: Int,
        count: Int,
    ) {
        rates.getOrPut(index) { frame.toolMissCost(index) }
        local[index] = count
    }

    internal fun recordSearch(frame: SessionState): Int {
        val prompt = frame.interaction ?: return ZERO
        if (!active(frame) || prompt.tool != SEARCH) return ZERO
        val previous = local[prompt.index] ?: ZERO
        val count = if (previous == Int.MAX_VALUE) previous else previous.inc()
        rememberMiss(frame, prompt.index, count)
        return count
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
    private val misses: Map<Int, Int>,
    private val recordMiss: (SessionState, Int, Int) -> Unit,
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
        if (count > ZERO) recordMiss(frame, prompt.index, count)
        return count
    }

    override fun options(frame: SessionState): PersistentList<OptionView> {
        val prompt = frame.interaction ?: return persistentListOf()
        if (misses[prompt.index] == null && timed[prompt.index] == null &&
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
