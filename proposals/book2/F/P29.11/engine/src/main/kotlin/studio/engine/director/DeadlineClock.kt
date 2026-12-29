package studio.engine.director

import studio.engine.vm.Input
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.StoryInstant

private fun RevealedWorld.atQuestion(interaction: InteractionId): Boolean =
    revealed == raw.seq && raw.status == Status.RUNNING && interaction >= 0 && raw.pending.interaction == interaction

// A previous timeout can advance the VM minute without adding a new timed item.
internal fun RevealedWorld.questionMinute(): StoryInstant? {
    val visible = storyClock ?: return null
    return maxOf(visible, raw.clock ?: visible)
}

/** Seed only a newly visible blocking question. Restore a saved wait without rebinding its budget. */
internal fun RevealedWorld.openDeadline(
    profile: DeadlineProfile,
    interaction: InteractionId,
    closesAt: StoryInstant?,
    allowance: Double = 1.0,
    seconds: Int? = null,
): DeadlineState? {
    if (!atQuestion(interaction) || (seconds == null && closesAt == null)) return null
    if (seconds != null && seconds <= 0) return null
    val now = questionMinute()
    if (closesAt != null) {
        if (now == null || closesAt < now) return null
        if (closesAt == now) return DeadlineState(interaction, 0, 0, closesAt)
    }
    return profile.bind(interaction, now, closesAt, allowance, seconds)
}

/** Prepare the immutable VM input world inside the store's compare-and-commit. Never choose a branch here. */
internal fun RevealedWorld.beforeDeadlineInput(wait: DeadlineState, at: StoryInstant?, input: Input): World? {
    if (!atQuestion(wait.interaction)) return null
    val close = wait.closesAt
    if (close != null) {
        val now = questionMinute() ?: return null
        if (close < now || (close == now && input !is Input.Timeout)) return null
    }
    return when (input) {
        is Input.Choose -> raw.takeIf {
            input.interaction == wait.interaction && wait.remainingMs > 0 && input.option >= 0 && at == null
        }
        is Input.Timeout -> when {
            input.interaction != wait.interaction || wait.remainingMs != 0L || at != close -> null
            at == null -> raw
            else -> raw.copy(clock = at)
        }
        else -> null
    }
}
