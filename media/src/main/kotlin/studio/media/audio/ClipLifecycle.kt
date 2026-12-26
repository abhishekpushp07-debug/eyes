package studio.media.audio

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.util.UnstableApi
import studio.media.image.PackKey

/** Bind to the graph owner's lifecycle. Stopping pauses without automatically restarting on resume. */
internal class ClipLifecycle(
    private val lifecycle: Lifecycle,
    private val player: ClipPlayer,
    private val allowed: (PackKey) -> Boolean = { true },
) : AudioSlot by player,
    LifecycleEventObserver,
    AutoCloseable {
    init {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED) {
            player.close()
        } else {
            lifecycle.addObserver(this)
        }
    }

    fun volume(gain: Float) = player.volume(gain)

    override fun play(clip: PackKey) = play(clip, state.value.speed)

    fun play(
        clip: PackKey,
        speed: ClipSpeed,
    ) {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && allowed(clip)) player.play(clip, speed)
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

    companion object {
        /** Keep one application-scoped transport per active owner and allocate it only on first play. */
        @UnstableApi
        fun create(
            context: Context,
            lifecycle: Lifecycle,
            assets: ClipAssets,
            ownFocus: Boolean = true,
        ): ClipLifecycle {
            val app = context.applicationContext
            val player = ClipPlayer { ExoClipTransport(app, assets, ownFocus) }
            return ClipLifecycle(lifecycle, player, assets::contains)
        }
    }
}
