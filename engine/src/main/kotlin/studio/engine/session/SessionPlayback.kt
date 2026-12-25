package studio.engine.session

import kotlinx.coroutines.channels.Channel
import studio.engine.director.DirectorState
import studio.engine.query.replyLine
import studio.engine.vm.Input

/** A cancelled actor must reject queued controls without running VM work during shutdown. */
internal fun interface SessionCommand {
    suspend operator fun invoke()

    fun discard() = Unit
}

internal fun sessionMailbox(): Channel<SessionCommand> =
    Channel(Channel.UNLIMITED, onUndeliveredElement = SessionCommand::discard)

internal fun Channel<SessionCommand>.queueControl(
    completed: (Boolean, String?) -> Unit,
    action: suspend () -> Unit,
) {
    val control =
        object : SessionCommand {
            override suspend fun invoke() = action()

            override fun discard() = completed(false, null)
        }
    // trySend leaves a failed submission with its caller. A queued one belongs to the channel.
    if (trySend(control).isFailure) control.discard()
}

/**
 * Submit a mounted control against its original publication. Undelivered taps are rejected,
 * even during shutdown. Only a committed reply can carry words. A first tap can just finish typing.
 */
internal fun SessionActor.playFrom(
    expected: SessionState,
    input: Input,
    completed: (Boolean, String?) -> Unit,
    beforeReveal: (suspend () -> Unit)? = null,
) {
    mailbox.queueControl(completed) {
        val screen = loop.state.value
        when {
            !output.current.allows(expected, screen, input, files) -> {
                completed(false, null)
            }

            input == Input.Send -> {
                completed(tapMounted(expected.director), null)
            }

            else -> {
                val before = world
                val outcome = if (input is Input.Choose || input is Input.Submit) expected.decisionContext else null
                apply(input, outcome, beforeReveal)
                val accepted = before !== world
                val line =
                    if (accepted && input is Input.Choose) {
                        before.replyLine(episode, input.interaction, input.option)
                    } else {
                        null
                    }
                completed(accepted, line)
            }
        }
    }
}

private suspend fun SessionActor.tapMounted(expected: DirectorState): Boolean {
    if (!loop.tapMounted(expected)) return false
    loop.sync()
    if (expected.ready != null) return commitSend()
    publish(accepted = true)
    return true
}

/** A tap and a timer can race. Only the director can authorize a send, once per ready line. */
internal suspend fun SessionActor.commitSend(): Boolean {
    if (!checkNotNull(active).sends.tryReceive().isSuccess) return false
    if (output.current.status == SessionStatus.FAULTED) {
        loop.restoreSend(world)
        return false
    }
    apply(Input.Send)
    return true
}

internal suspend fun SessionActor.play(input: Input) {
    if (output.current.status == SessionStatus.FAULTED) return
    val screen = loop.state.value
    if (input == Input.Send && screen.canTapSend(world.seq)) {
        loop.tapSend()
        loop.sync()
        if (!commitSend()) publish(accepted = true)
    } else if (screen.accepts(input, world)) {
        apply(input)
    } else if (input != Input.Send || !commitSend()) {
        output.reject("Wait for the current reveal")
    }
}

internal suspend fun SessionActor.handleDirectorOrRecovery(intent: Intent) {
    if (intent == Intent.AcknowledgeNotice) return output.offer(output.current.copy(notice = null))
    if (intent is Intent.DismissRecap) {
        val frame = output.current
        if (frame.playback == intent.playback && frame.restoredRecap != null) {
            output.offer(frame.copy(restoredRecap = null))
            loop.dismissRecap()
            loop.sync()
            publish()
        }
        return
    }
    if (intent == Intent.RetryStep) return output.retryStep()
    loop.navigate(intent)
    loop.sync()
    publish()
    if (intent == Intent.Pause) saving?.flush()
}
