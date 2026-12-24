package studio.engine.session

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.vm.Input
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.EpisodePack

internal fun EpisodePack.openingState(
    world: World,
    gate: Gate?,
): SessionState = SessionState(RevealedWorld(world, world.seq, this), DirectorState(gate = gate), SessionStatus.BOOTING)

/** Publish the matching world, playback and read progress in the same state update. */
internal fun SessionState.next(
    screen: DirectorState,
    visible: World,
    episode: EpisodePack,
    restart: Boolean,
    accepted: Boolean,
): SessionState {
    val prefix =
        view.takeIf { it.raw === visible && it.revealed == screen.revealed }
            ?: RevealedWorld(visible, screen.revealed, episode)
    val current =
        when {
            visible.status == Status.FAULTED -> SessionStatus.FAULTED
            screen.mode == DirectorMode.ENDED -> SessionStatus.EPISODE_ENDED
            else -> SessionStatus.PLAYING
        }
    return SessionState(
        prefix,
        screen,
        current,
        if (restart) persistentMapOf() else readThrough,
        lastRejection.takeUnless { accepted || restart },
        if (restart) playback.inc() else playback,
    )
}

internal class ActiveEpisode(
    val scope: CoroutineScope,
    val loop: RevealLoop,
    val sends: Channel<Unit>,
) {
    fun close() {
        loop.close()
        scope.cancel()
        sends.cancel()
    }
}

internal fun DirectorState.accepts(
    input: Input,
    seq: Int,
): Boolean =
    !locked && gate == null && mode == DirectorMode.IDLE && revealed == seq && (input != Input.Send || ready != null)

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
