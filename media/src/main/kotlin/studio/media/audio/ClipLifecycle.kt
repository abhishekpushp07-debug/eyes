package studio.media.audio

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

/** Bind to the graph owner's lifecycle. Stopping pauses without automatically restarting on resume. */
internal class ClipLifecycle(
    private val lifecycle: Lifecycle,
    private val player: ClipPlayer,
) : LifecycleEventObserver,
    AutoCloseable {
    init {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED) {
            player.close()
        } else {
            lifecycle.addObserver(this)
        }
    }

    override fun onStateChanged(
        source: LifecycleOwner,
        event: Lifecycle.Event,
    ) {
        if (event == Lifecycle.Event.ON_STOP) player.onBackground()
        if (event == Lifecycle.Event.ON_DESTROY) close()
    }

    override fun close() {
        lifecycle.removeObserver(this)
        player.close()
    }
}
