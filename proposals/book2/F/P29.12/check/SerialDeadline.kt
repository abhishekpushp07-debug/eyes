package studio.engine.session

import studio.engine.director.DeadlineTimer
import studio.engine.query.replyLine
import studio.engine.vm.Input

/** Actor-side proposal. Keep the same mounted checks and selected-line lookup as playFrom. */
internal fun SessionActor.postTimed(
    expected: SessionState,
    owner: DeadlineTimer,
    run: Any,
    physical: Int,
    mounted: () -> Boolean,
    nowMs: () -> Long,
    complete: (Boolean, String?, Boolean) -> Unit,
): Boolean {
    val input = Input.Choose(expected.interaction?.index ?: return false, physical)
    val command = object : SessionCommand {
        override suspend fun invoke() {
            val before = world
            val now = nowMs()
            val accepted = output.current === expected && state.value === expected &&
                output.current.allows(expected, loop.state.value, input, files) &&
                owner.snapshot?.interaction == input.interaction && mounted() &&
                owner.choose(now, run, physical)
            val spoken = if (accepted) before.replyLine(episode, input.interaction, physical) else null
            complete(accepted, spoken, owner.snapshot == null)
        }

        override fun discard() = complete(false, null, false)
    }
    return mailbox.trySend(command).isSuccess
}
