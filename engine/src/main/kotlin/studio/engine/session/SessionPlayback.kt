package studio.engine.session

import kotlinx.coroutines.channels.Channel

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
