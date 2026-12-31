package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.session.CallState
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.media.audio.TitleSound
import studio.media.bench.audible
import studio.media.bench.heardAgain

/**
 * From the first ring to the end a call has the one voice of the phone: a note that speaks stops, and none begins. Also
 * when the call is small, because the phone is still at it.
 */
@Composable
internal fun CallVoice(
    owner: TitleSession,
    sound: TitleSound,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(owner, sound, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            owner.state
                .map { it.call.holdsTheLine }
                .distinctUntilChanged()
                .collectLatest { if (it) sound.call() }
        }
    }
}

private val CallState.holdsTheLine: Boolean
    get() = this != CallState.Idle && this !is CallState.Ended

/**
 * Another app, the background, a pulled plug or the switch in the settings takes the voice away. She is still on the line, so
 * the call has it again as soon as the phone may be heard. With the sound off there is nothing to hold.
 */
private suspend fun TitleSound.call() {
    val lost = MutableStateFlow(false)
    var held: AutoCloseable? = null
    val take = {
        held = if (audible) lease({ lost.value = true }, {}, call = true) else null
        lost.value = held == null
    }
    try {
        take()
        heardAgain(lost, take)
    } finally {
        held?.close()
    }
}
