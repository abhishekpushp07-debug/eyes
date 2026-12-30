package studio.engine.session

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import studio.kernel.FlagExpr
import studio.script.model.StatusIndicator

private const val ALWAYS = "always"

/** Wait for the reveal boundary. A future choice must not leak through the status bar. */
internal fun Flow<SessionState>.indicator(definition: StatusIndicator): Flow<Boolean> =
    visibleWhen { definition.condition }

/** Every phone declares its own, so [condition] may be another after a change of phone. Without one nothing is shown. */
internal fun Flow<SessionState>.visibleWhen(condition: (SessionState) -> String?): Flow<Boolean> =
    flow {
        var rule = VisibleRule(null)
        collect { state ->
            val written = condition(state)
            if (written != rule.written) rule = VisibleRule(written)
            rule.holds(state)?.let { emit(it) }
        }
    }.distinctUntilChanged()

private class VisibleRule(
    val written: String?,
) {
    private val flags = written?.let { FlagExpr.parse(it).getOrNull() }

    /** Null while the engine is ahead of what the player has seen. */
    fun holds(state: SessionState): Boolean? =
        when {
            written == ALWAYS -> true
            flags == null -> false
            state.view.revealed != state.view.raw.seq -> null
            else -> flags.holds(state.view.raw.flags)
        }
}
