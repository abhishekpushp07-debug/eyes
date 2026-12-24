package studio.surfaces.search

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.query.OptionView
import studio.engine.query.confirmSearchOption
import studio.engine.query.searchOptions
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.surfaces.tool.ToolFeedback
import studio.ui.phone.shell.ToolChoices
import java.lang.ref.WeakReference

/** One playback, shared by the search modal and the phone's prompt. Hint visibility has its own timer. */
@Stable
public class SearchFeedback(
    private val session: TitleSession,
) : ToolChoices {
    public val choices: ToolFeedback = ToolFeedback(session, this)
    private val playback = session.state.value.playback
    private var prompt by mutableStateOf<Int?>(null)
    private var misses by mutableIntStateOf(NONE)
    private var elapsed by mutableLongStateOf(START)
    private var offered: Offered? = null

    internal fun attachedTo(owner: TitleSession): Boolean = owner === session

    internal fun missLine(): String? =
        session.state.value
            .takeIf(::active)
            ?.toolMissLine

    internal fun record(frame: SessionState) {
        if (!attach(frame)) return
        val count = choices.recordSearch(frame)
        if (count > NONE) misses = count
    }

    override fun elapsed(
        frame: SessionState,
        elapsedMs: Long,
    ) {
        if (elapsedMs < START || !attach(frame)) return
        elapsed = maxOf(elapsed, elapsedMs)
    }

    override fun options(frame: SessionState): PersistentList<OptionView> {
        if (!active(frame)) return persistentListOf()
        val rows = session.searchOptions(frame, count(frame), duration(frame))
        if (rows.isEmpty()) {
            offered = null
            return rows
        }
        val current = offered
        if (current != null && current.on(frame) && current.rows == rows) return current.rows
        offered = Offered(frame, rows)
        return rows
    }

    override fun confirm(
        frame: SessionState,
        option: OptionView,
        completed: (Boolean) -> Unit,
    ): Boolean {
        val visible = offered ?: return false
        if (!active(frame) || !visible.on(frame) || visible.rows.none { it === option }) return false
        return session.confirmSearchOption(frame, option, count(frame), duration(frame), completed)
    }

    private fun active(frame: SessionState): Boolean =
        session.state.value === frame && frame.playback == playback && frame.interaction?.tool == "search"

    private fun attach(frame: SessionState): Boolean {
        if (!active(frame)) return false
        val index = frame.interaction?.index ?: return false
        if (prompt != index) {
            prompt = index
            misses = NONE
            elapsed = START
        }
        return true
    }

    private fun count(frame: SessionState) = if (prompt == frame.interaction?.index) misses else NONE

    private fun duration(frame: SessionState) = if (prompt == frame.interaction?.index) elapsed else START

    /** A focus change can reuse a view. A new reveal may never inherit an old row, even with the same label. */
    private class Offered(
        frame: SessionState,
        val rows: PersistentList<OptionView>,
    ) {
        private val source = WeakReference(frame.view)

        fun on(frame: SessionState): Boolean = source.get() === frame.view
    }

    private companion object {
        const val NONE = 0
        const val START = 0L
    }
}
