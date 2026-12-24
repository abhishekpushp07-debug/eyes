package studio.engine.session

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.vm.Input
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.EpisodePack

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

internal fun RevealLoop.navigate(intent: Intent) {
    when (intent) {
        is Intent.Focus -> focus(intent.ctx)
        is Intent.Unlock -> unlock(intent.notice)
        is Intent.SetPace -> setPace(intent.pace)
        Intent.Hurry -> hurry()
        Intent.Resume -> resume()
        Intent.Pause -> pause()
        Intent.ClearGate -> clearGate()
        else -> error("Expected a playback command")
    }
}
