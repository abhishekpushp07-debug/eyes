package studio.ui.phone.shell

import kotlinx.collections.immutable.PersistentList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.OptionView
import studio.engine.session.SessionState

/** A tool may authorize additional labels after local misses, without revealing the hidden target. */
public interface ToolChoices {
    public fun missed(frame: SessionState): Unit = Unit

    public fun elapsed(
        frame: SessionState,
        elapsedMs: Long,
    ): Unit = Unit

    public fun options(frame: SessionState): PersistentList<OptionView>

    public fun confirm(
        frame: SessionState,
        option: OptionView,
        completed: (Boolean) -> Unit,
    ): Boolean
}

/** App changes may publish another frame while the same question stays on screen. */
internal suspend fun ToolChoices.observeDelays(states: StateFlow<SessionState>) {
    states.map { frame -> frame.optionTimer() }.distinctUntilChanged().collectLatest { timer ->
        if (timer != null) {
            delay(timer.durationMs)
            val frame = states.value
            if (frame.optionTimer() == timer) elapsed(frame, timer.durationMs)
        }
    }
}

private data class OptionTimer(
    val playback: Long,
    val index: Int,
    val durationMs: Long,
)

private fun SessionState.optionTimer(): OptionTimer? {
    val prompt = visibleTool() ?: return null
    val duration = toolOptionDelayMs ?: return null
    return OptionTimer(playback, prompt.index, duration)
}
