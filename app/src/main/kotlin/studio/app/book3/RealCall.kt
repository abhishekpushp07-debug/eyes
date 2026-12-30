package studio.app.book3

import android.media.AudioManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.flow
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.ui.phone.call.LocalOnHold

private const val LOOK_MS = 1_000L

/**
 * Somebody really calls him. The story stands at once and on every page, and costs him nothing. It goes on when the other
 * call is over, when he comes back to the game, or when he touches it: then he has decided. The app may be ended meanwhile.
 */
@Composable
internal fun RealCall(
    owner: TitleSession,
    content: @Composable () -> Unit,
) {
    var held by rememberSaveable { mutableStateOf(false) }
    val back = {
        if (held) owner.intent(Intent.Return)
        held = false
    }
    val phone = LocalContext.current.getSystemService(AudioManager::class.java)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(owner, phone, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            back()
            // Whoever comes here in the middle of a call wants to play beside it.
            phone.calls().dropWhile { it }.collect { called ->
                if (called) owner.intent(Intent.Pause)
                if (called) held = true else back()
            }
        }
    }
    CompositionLocalProvider(LocalOnHold provides held) {
        val touched =
            Modifier.pointerInput(held) {
                if (!held) awaitCancellation()
                awaitPointerEventScope { awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial) }
                back()
            }
        Box(touched, propagateMinConstraints = true) { content() }
    }
}

/** Whether the phone rings or talks. Its sound says so to everybody, so nothing has to be allowed for it. */
private fun AudioManager.calls(): Flow<Boolean> {
    val modes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) told() else asked()
    return modes.distinctUntilChanged()
}

@RequiresApi(Build.VERSION_CODES.S)
private fun AudioManager.told(): Flow<Boolean> =
    callbackFlow {
        val listener = AudioManager.OnModeChangedListener { trySend(it != AudioManager.MODE_NORMAL) }
        send(mode != AudioManager.MODE_NORMAL)
        addOnModeChangedListener({ it.run() }, listener)
        awaitClose { removeOnModeChangedListener(listener) }
    }

/** An older phone tells nobody. */
private fun AudioManager.asked(): Flow<Boolean> =
    flow {
        while (true) {
            emit(mode != AudioManager.MODE_NORMAL)
            delay(LOOK_MS)
        }
    }
