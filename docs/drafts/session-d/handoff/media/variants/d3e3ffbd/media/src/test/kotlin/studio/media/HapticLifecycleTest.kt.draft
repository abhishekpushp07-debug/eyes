package studio.media

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import org.junit.Test
import studio.media.haptics.Capabilities
import studio.media.haptics.HapticGate
import studio.media.haptics.HapticLifecycle
import studio.media.haptics.HapticPlayer
import studio.media.haptics.HapticPriority
import studio.media.haptics.HapticRequest
import studio.media.haptics.Playback
import studio.media.haptics.Pulse

internal class HapticLifecycleTest : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this)
    private val events = mutableListOf<String>()
    private val player = HapticPlayer(Capabilities(true, true, emptySet()), ::play) { events.add("cancel") }

    private fun play(value: Playback) {
        check(value is Playback.Waveform)
        events.add("play")
    }

    private fun bind(released: () -> Unit = { events.add("release") }): HapticLifecycle {
        val play =
            HapticRequest { priority, parts, fallback, enabled, light ->
                val gate = HapticGate(interactive = true, systemEnabled = true, enabled, light)
                player.request(priority, parts, fallback, gate, START)
            }
        return HapticLifecycle(lifecycle, play, player::stop, released)
    }

    private fun HapticRequest.ring(enabled: Boolean = true): Boolean =
        request(HapticPriority.RING, emptyList(), listOf(Pulse(DURATION, AMPLITUDE)), enabled, light = false)

    @Test
    fun pauseCancelsOnceAndOldCallbacksStaySilentAcrossResume() {
        val owner = bind()
        lifecycle.currentState = Lifecycle.State.STARTED
        check(owner.active == null)
        lifecycle.currentState = Lifecycle.State.RESUMED
        val old = checkNotNull(owner.active)
        check(old.ring())
        lifecycle.currentState = Lifecycle.State.CREATED
        check(!old.ring() && owner.active == null)
        lifecycle.currentState = Lifecycle.State.RESUMED
        check(!old.ring())
        val current = checkNotNull(owner.active)
        check(current.ring())
        check(!current.ring(enabled = false))
        lifecycle.currentState = Lifecycle.State.DESTROYED
        check(!current.ring())
        check(events == listOf("play", "cancel", "play", "cancel", "release"))
    }

    @Test
    fun lateAttachmentAndReentrantTeardownCannotResurrectAnOldTitle() {
        lifecycle.currentState = Lifecycle.State.RESUMED
        var old: HapticRequest? = null
        val owner =
            bind {
                events.add("release")
                check(!checkNotNull(old).ring())
            }
        old = checkNotNull(owner.active)
        check(old.ring())
        owner.close()
        owner.close()
        lifecycle.currentState = Lifecycle.State.CREATED
        lifecycle.currentState = Lifecycle.State.RESUMED
        check(owner.active == null && !old.ring())
        check(events == listOf("play", "cancel", "release"))
    }

    @Test
    fun bindingAfterDestructionReleasesImmediately() {
        lifecycle.currentState = Lifecycle.State.CREATED
        lifecycle.currentState = Lifecycle.State.DESTROYED
        val owner = bind()
        check(owner.active == null)
        owner.close()
        check(events == listOf("release"))
    }

    private companion object {
        const val START = 0L
        const val DURATION = 80L
        const val AMPLITUDE = 200
    }
}
