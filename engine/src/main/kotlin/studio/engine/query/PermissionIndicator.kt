package studio.engine.query

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapNotNull
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.world.AttemptState
import studio.script.model.StatusIndicator
import studio.script.model.ir.Presentation

/** A permission granted by a dialog applies to its episode and is restored with that episode's decisions. */
internal fun StateFlow<SessionState>.permissionIndicator(choice: StatusIndicator.DialogChoice): Flow<Boolean> {
    val pack = value.view.pack ?: return flowOf(false)
    if (pack.header.season != choice.season || pack.header.episode != choice.episode) return flowOf(false)
    val dialog =
        pack.interactions.withIndex().singleOrNull {
            it.value.present == Presentation.DIALOG && it.value.prompt == choice.prompt
        } ?: return flowOf(false)
    val option =
        dialog.value.options
            .withIndex()
            .singleOrNull { it.value.label == choice.option } ?: return flowOf(false)
    return mapNotNull { frame ->
        val view = frame.view
        if (view.pack !== pack) return@mapNotNull false
        if (view.revealed != view.raw.seq) return@mapNotNull null
        view.resolvedDialogOption(dialog.index) == option.index
    }.distinctUntilChanged()
}

private fun RevealedWorld.resolvedDialogOption(index: Int): Int? {
    val result = raw.result
    if (result == null) {
        val attempt = raw.pending.attempt(index)
        return attempt.settled.takeIf { attempt.state == AttemptState.RESOLVED }
    }
    return result.attempts.singleOrNull { it.index == index && it.state == AttemptState.RESOLVED }?.settled
}
