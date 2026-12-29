package studio.engine.session

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
internal class SessionActor(expected: SessionState, val mailbox: Channel<SessionCommand>) {
    var run = 1
    val saving: Writer? = Writer()
    var closing = false

    class Writer(var health: SaveHealth = SaveHealth.OK)

    /** Execute the pinned reader loop with a deterministic dispatcher and no IO worker. */
    fun withReader(test: () -> Unit) = runBlocking {
        val reader = launch(Dispatchers.Unconfined) { readCommands() }
        try {
            test()
        } finally {
            mailbox.close()
            reader.join()
            output.close()
        }
    }

    val output = SessionPublication(expected, persistent = true)
    val state = output.state
    val loop = Loop(expected.director)
    val files = Unit
    val episode = Unit
    val world = ReplyWorld()
    val ordinary = mutableListOf<Input.Choose>()

    class Loop(screen: DirectorState) {
        val state = MutableStateFlow(screen)
    }

    fun playFrom(expected: SessionState, choice: Input, complete: (Boolean, String?) -> Unit) {
        check(choice is Input.Choose)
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
): Boolean = matches(expected, screen) && screen.mode == DirectorMode.IDLE &&
    interaction?.offers(input, director.focus == interaction.context) == true
