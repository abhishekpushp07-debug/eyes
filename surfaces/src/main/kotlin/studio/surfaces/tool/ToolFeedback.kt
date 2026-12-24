package studio.surfaces.tool

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorMode
import studio.engine.query.ComparisonFeedback
import studio.engine.query.OptionView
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
    internal val comparison: ComparisonFeedback = VisibleComparison(owner)

    override fun options(frame: SessionState): PersistentList<OptionView> {
        if (!active(frame)) return persistentListOf()
        return when (frame.interaction?.tool) {
            COMPARE -> comparison.options(frame)
            SEARCH -> search.options(frame)
            else -> persistentListOf()
        }
    }

    override fun confirm(
        frame: SessionState,
        option: OptionView,
        completed: (Boolean) -> Unit,
    ): Boolean {
        val prompt = frame.interaction ?: return false
        if (!active(frame)) return false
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
) : ComparisonFeedback {
    private val engine = ComparisonFeedback(owner)
    private val misses = mutableStateMapOf<Int, Int>()

    override fun record(frame: SessionState): Int {
        val prompt = frame.interaction ?: return ZERO
        val count = engine.record(frame)
        if (count > ZERO) misses[prompt.index] = count
        return count
    }

    override fun options(frame: SessionState): PersistentList<OptionView> {
        val prompt = frame.interaction ?: return persistentListOf()
        if (misses[prompt.index] == null && prompt.options.isEmpty()) return persistentListOf()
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
