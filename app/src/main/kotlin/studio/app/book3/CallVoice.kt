package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.session.CallState
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.media.audio.TitleSound

private const val TRIES = 5
private const val AGAIN_MS = 200L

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

/** When the phone comes back, its sound wakes a moment after it. With the sound off there is nothing to hold. */
private suspend fun TitleSound.call() {
    var held: AutoCloseable? = null
    try {
        repeat(TRIES) {
            held = held ?: lease({}, {}, call = true)
            if (held == null) delay(AGAIN_MS)
        }
        awaitCancellation()
    } finally {
        held?.close()
    }
}
