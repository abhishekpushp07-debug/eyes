package studio.surfaces.search

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

/** One playback, shared by the search modal and the phone's prompt. Hint visibility has its own timer. */
@Stable
public class SearchFeedback(
    private val session: TitleSession,
) : ToolChoices {
    public val choices: ToolFeedback = ToolFeedback(session, this)
    private val playback = session.state.value.playback
    private var prompt by mutableStateOf<Int?>(null)
    private var misses by mutableIntStateOf(NONE)

    internal fun attachedTo(owner: TitleSession): Boolean = owner === session

    internal fun missLine(): String? =
        session.state.value
            .takeIf(::active)
            ?.toolMissLine

    internal fun record(frame: SessionState) {
        if (session.state.value !== frame || frame.playback != playback) return
        val open = frame.interaction ?: return
        if (open.tool != "search") return
        if (prompt != open.index) misses = NONE
        prompt = open.index
        if (misses < Int.MAX_VALUE) misses++
    }

    override fun options(frame: SessionState): PersistentList<OptionView> {
        if (!active(frame)) return persistentListOf()
        return session.searchOptions(frame, misses)
    }

    override fun confirm(
        frame: SessionState,
        option: OptionView,
        completed: (Boolean) -> Unit,
    ): Boolean = active(frame) && session.confirmSearchOption(frame, option, misses, completed)

    private fun active(frame: SessionState): Boolean =
        frame.playback == playback && prompt != null && prompt == frame.interaction?.index

    private companion object {
        const val NONE = 0
    }
}
