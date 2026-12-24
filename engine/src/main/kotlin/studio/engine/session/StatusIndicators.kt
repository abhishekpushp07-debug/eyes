package studio.engine.session

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapNotNull
import studio.kernel.FlagExpr
import studio.script.model.StatusIndicator

/** Wait for the reveal boundary. A future choice must not leak through the status bar. */
internal fun Flow<SessionState>.indicator(definition: StatusIndicator): Flow<Boolean> =
    visibleWhen(definition.condition)

internal fun Flow<SessionState>.visibleWhen(condition: String): Flow<Boolean> {
    if (condition == "always") return flowOf(true)
    val rule = FlagExpr.parse(condition).getOrNull() ?: return flowOf(false)
    return mapNotNull { state ->
        val view = state.view
        if (view.revealed == view.raw.seq) rule.holds(view.raw.flags) else null
    }.distinctUntilChanged()
}
