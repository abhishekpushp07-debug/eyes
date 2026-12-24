package studio.ui.phone.shell

import kotlinx.collections.immutable.PersistentList
import studio.engine.query.OptionView
import studio.engine.session.SessionState

/** A tool may authorize additional labels after local misses, without revealing the hidden target. */
public interface ToolChoices {
    public fun elapsed(frame: SessionState, elapsedMs: Long) = Unit

    public fun options(frame: SessionState): PersistentList<OptionView>

    public fun confirm(
        frame: SessionState,
        option: OptionView,
        completed: (Boolean) -> Unit,
    ): Boolean
}
