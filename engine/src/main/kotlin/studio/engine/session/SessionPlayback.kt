package studio.engine.session

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.engine.director.DirectorState
import studio.engine.phone.examination
import studio.engine.phone.looked
import studio.engine.phone.refuses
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
            refuses(input) || !output.current.allows(expected, screen, input, files, examination()) -> {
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

/**
 * What he has said goes to the story as it stands now, whatever was published since [asked]. In the middle of something
 * it waits until the story listens. Only the asking that he saw hears it: no other question, and no second try of it.
 */
internal fun SessionActor.tell(
    asked: SessionState,
    input: Input.Submit,
    heard: () -> Unit,
) {
    val gone = { now: SessionState -> !now.asksAs(asked, input.interaction) }
    val now = state.value
    if (gone(now)) return
    playFrom(now, input, { accepted, _ ->
        if (accepted) {
            heard()
        } else {
            active?.scope?.launch {
                state.first { gone(it) || (it.decisionContext != null && takes(it, input, heard)) }
            }
        }
    })
}

private suspend fun SessionActor.takes(
    now: SessionState,
    input: Input.Submit,
    heard: () -> Unit,
): Boolean {
    val reply = CompletableDeferred<Boolean>()
    playFrom(now, input, { accepted, _ ->
        if (accepted) heard()
        reply.complete(accepted)
    })
    return reply.await()
}

private fun SessionState.asksAs(
    asked: SessionState,
    index: Int,
): Boolean = playback == asked.playback && question(index) != null && tries(index) == asked.tries(index)

private fun SessionState.tries(index: Int): Pair<Set<Int>, Int> =
    view.raw.pending
        .attempt(index)
        .let { it.tried to it.misses }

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

internal suspend fun SessionActor.handle(intent: Intent) {
    if (refuses(intent)) return
    when (intent) {
        is Intent.Look -> update(looked(intent))
        is Intent.Play -> play(intent.input)
        is Intent.StartEpisode -> restart(intent.n)
        is Intent.Slot -> slot(intent)
        Intent.Close -> closeSession()
        else -> updateOrNavigate(intent)
    }
}

private suspend fun SessionActor.closeSession() {
    saveAndFlush()
    closing = true
}

private suspend fun SessionActor.updateOrNavigate(intent: Intent) {
    val next = output.current.viewAfter(intent, loop.state.value, title.manifest)
    if (next == null) handleDirectorOrRecovery(intent) else update(next)
}

internal fun SessionActor.update(view: ViewState) {
    if (view == output.current.viewState) return
    output.offer(output.current.copy(viewState = view, readThrough = view.readThrough))
    save()
}

private suspend fun SessionActor.play(input: Input) {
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

private suspend fun SessionActor.handleDirectorOrRecovery(intent: Intent) {
    if (intent == Intent.AcknowledgeNotice) return output.offer(output.current.copy(notice = null))
    if (intent is Intent.DismissRecap) {
        val frame = output.current
        if (frame.playback == intent.playback && (frame.restoredRecap != null || frame.director.recap != null)) {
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
