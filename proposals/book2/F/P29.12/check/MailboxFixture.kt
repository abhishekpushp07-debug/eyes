package studio.engine.session

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import studio.apps.chat.composer.DirectorState
import studio.engine.query.ReplyWorld
import studio.engine.vm.Input

internal typealias SessionState = studio.apps.chat.composer.SessionState
internal typealias SessionStatus = studio.apps.chat.composer.SessionStatus
internal typealias DirectorMode = studio.apps.chat.composer.DirectorMode
internal const val INITIAL = 0

internal class Cue

internal class CueBus {
    val events = emptyFlow<Cue>()
    fun publish(cue: Cue, paused: Boolean): Unit = error("A reply cannot publish an extra cue")
}

/** Synthetic dependencies only. SessionPublication and sessionMailbox come from the technical tree. */
internal class SessionActor(expected: SessionState) {
    val output = SessionPublication(expected, persistent = true)
    val state = output.state
    lateinit var mailbox: Channel<SessionCommand>
    val loop = Loop(expected.director)
    val files = Unit
    val episode = Unit
    val world = ReplyWorld()
    val ordinary = mutableListOf<Input.Choose>()

    class Loop(screen: DirectorState) {
        val state = MutableStateFlow(screen)
    }

    fun playFrom(expected: SessionState, choice: Input.Choose, complete: (Boolean, String?) -> Unit) {
        check(expected === state.value)
        ordinary.add(choice)
        complete(true, "plain")
    }
}

internal fun SessionState.allows(
    expected: SessionState,
    screen: DirectorState,
    input: Input.Choose,
    files: Unit,
): Boolean = interaction != null && expected === this && director === screen &&
    screen.allowsControls(interaction.context) && interaction.index == input.interaction &&
    interaction.options.any { it.index == input.option && !it.tried }
