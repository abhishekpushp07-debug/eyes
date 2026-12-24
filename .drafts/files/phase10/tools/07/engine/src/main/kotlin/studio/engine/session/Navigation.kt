package studio.engine.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import studio.engine.director.Cue
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.vm.Input

internal class ActiveEpisode(
    val scope: CoroutineScope,
    val loop: RevealLoop,
    val sends: Channel<Unit>,
) {
    fun observe(post: (Cue?) -> Unit) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { loop.state.collect { post(null) } }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { loop.cues.collect { post(it) } }
    }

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
