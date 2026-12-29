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
import studio.script.model.ir.Target
import studio.surfaces.tool.OfferedToolRows
import studio.surfaces.tool.ToolFeedback
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.shell.ToolChoices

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
    private val offered = OfferedToolRows()

    internal fun attachedTo(owner: TitleSession): Boolean = owner === session

    internal fun word(
        host: SurfaceHost<Target>,
        missed: (SessionState) -> Unit,
    ): SearchWord = SearchWord(session, host, missed)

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
        return offered.publish(frame, rows)
    }

    override fun confirm(
        frame: SessionState,
        option: OptionView,
        completed: (Boolean) -> Unit,
    ): Boolean {
        if (!active(frame) || !offered.includes(frame, option)) return false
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

    private companion object {
        const val NONE = 0
        const val START = 0L
    }
}
