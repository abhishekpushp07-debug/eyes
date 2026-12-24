package studio.media.haptics

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

internal fun interface HapticRequest {
    fun request(
        priority: HapticPriority,
        parts: List<Primitive>,
        fallback: List<Pulse>,
        enabled: Boolean,
        light: Boolean,
    ): Boolean
}

/** Capture active on the main thread when scheduling each cue. A handle expires permanently on pause. */
internal class HapticLifecycle(
    private val lifecycle: Lifecycle,
    private val play: HapticRequest,
    private val stop: () -> Unit,
    private val release: () -> Unit,
) : LifecycleEventObserver,
    AutoCloseable {
    private var closed = false
    private var channel: Channel? = null
    val active: HapticRequest? get() = channel

    init {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED) {
            close()
        } else {
            lifecycle.addObserver(this)
        }
    }

    override fun onStateChanged(
        source: LifecycleOwner,
        event: Lifecycle.Event,
    ) {
        if (closed) return
        when (event) {
            Lifecycle.Event.ON_RESUME -> if (channel == null) channel = Channel(lifecycle, play)
            Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> pause()
            Lifecycle.Event.ON_DESTROY -> close()
            else -> Unit
        }
    }

    private fun pause() {
        val previous = channel ?: return
        channel = null
        previous.revoke()
        stop()
    }

    override fun close() {
        if (closed) return
        closed = true
        lifecycle.removeObserver(this)
        try {
            pause()
        } finally {
            release()
        }
    }

    /** A delayed callback must not retain its old owner or hardware adapter. */
    private class Channel(
        private var lifecycle: Lifecycle?,
        private var play: HapticRequest?,
    ) : HapticRequest {
        override fun request(
            priority: HapticPriority,
            parts: List<Primitive>,
            fallback: List<Pulse>,
            enabled: Boolean,
            light: Boolean,
        ): Boolean {
            if (lifecycle?.currentState != Lifecycle.State.RESUMED) return false
            return play?.request(priority, parts, fallback, enabled, light) == true
        }

        fun revoke() {
            lifecycle = null
            play = null
        }
    }
}
