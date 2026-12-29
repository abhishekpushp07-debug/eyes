package studio.engine.session

import kotlinx.coroutines.CoroutineScope
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.engine.query.hasPinRoom
import studio.engine.vm.Input
import studio.engine.vm.NO_CLOCK
import studio.engine.vm.runsOut

/** The director says when. Only here its word becomes an input, and only for the question that is still open. */
internal fun SessionActor.expire(
    owner: CoroutineScope,
    interaction: Int,
) {
    mailbox.trySend {
        if (owner !== active?.scope || world.pending.interaction != interaction) return@trySend
        val before = world
        if (output.current.status == SessionStatus.PLAYING) apply(Input.Timeout(interaction))
        // Broken content or a fault on the screen: a burnt question may not lock the player in.
        if (world === before) loop.forgetClock()
    }
}

/** Why the story cannot take this input. */
internal fun SessionActor.refusal(input: Input): String? =
    when {
        input is Input.SavePin && !output.current.hasPinRoom() -> "Player pin limit reached"
        tooLate(input) -> "Time has run out"
        input is Input.Timeout && !episode.runsOut(input.interaction) -> NO_CLOCK
        else -> null
    }

/** An expiry wins an exact tie. Hints, pins and bookmarks answer nothing and are never too late. */
private fun SessionActor.tooLate(input: Input): Boolean {
    val interaction =
        when (input) {
            is Input.Choose -> input.interaction
            is Input.Present -> input.interaction
            is Input.Submit -> input.interaction
            is Input.Act -> world.pending.interaction
            else -> null
        }
    return interaction != null && loop.timedOut(interaction)
}

internal fun SessionActor.letPass(
    expected: SessionState,
    completed: (Boolean) -> Unit,
) {
    val question = expected.director.deadline ?: return completed(false)
    playFrom(expected, Input.Timeout(question.interaction), { accepted, _ -> completed(accepted) })
}

/** Where a clock runs, only the clock may end a question. */
internal val DirectorState.letsPass: Boolean get() = timePolicy == TimePolicy.Untimed
