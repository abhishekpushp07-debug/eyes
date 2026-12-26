package studio.media

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.media.audio.ClipLifecycle
import studio.media.audio.ClipPhase
import studio.media.audio.ClipPlayer
import studio.media.audio.ClipSpeed
import studio.media.audio.ClipTransport
import studio.media.audio.PackAudio
import studio.media.image.PackKey
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class ClipLifecycleTest : LifecycleOwner {
    override val lifecycle = LifecycleRegistry(this)
    private var opens = NONE
    private var releases = NONE
    private val key = checkNotNull(PackKey.parse("pack://mini/tone"))
    private val player =
        ClipPlayer {
            opens++
            Transport()
        }

    @Test
    fun stopPausesWithoutAutoResumeAndDestroyReleasesExactlyOnce() {
        val binding = ClipLifecycle(lifecycle, player)
        lifecycle.currentState = Lifecycle.State.STARTED
        assertEquals(NONE, opens)
        player.play(key)
        assertEquals(ClipPhase.PLAYING, player.state.value.phase)
        lifecycle.currentState = Lifecycle.State.CREATED
        assertEquals(ClipPhase.PAUSED, player.state.value.phase)
        lifecycle.currentState = Lifecycle.State.STARTED
        assertEquals(ClipPhase.PAUSED, player.state.value.phase)
        lifecycle.currentState = Lifecycle.State.DESTROYED
        binding.close()
        player.play(key)
        assertEquals(ONE, releases)
        assertEquals(ONE, opens)
        assertEquals(NONE, lifecycle.observerCount)
        assertEquals(ClipPhase.IDLE, player.state.value.phase)
    }

    @Test
    fun theBoundSlotIgnoresReplacedTitlesAndLateTapsAfterBackgrounding() {
        ClipLifecycle(lifecycle, player) { it == key }.use { slot ->
            lifecycle.currentState = Lifecycle.State.CREATED
            slot.play(key)
            lifecycle.currentState = Lifecycle.State.STARTED
            slot.play(checkNotNull(PackKey.parse("pack://another/tone")))
            assertEquals(NONE, opens)
            slot.play(key)
            assertEquals(ONE, opens)
            assertEquals(ClipPhase.PLAYING, slot.state.value.phase)
            lifecycle.currentState = Lifecycle.State.CREATED
            slot.play(key)
            assertEquals(ClipPhase.PAUSED, slot.state.value.phase)
            lifecycle.currentState = Lifecycle.State.DESTROYED
            assertEquals(ClipPhase.IDLE, slot.state.value.phase)
        }
        assertEquals(ONE, releases)
        assertEquals(NONE, lifecycle.observerCount)
    }

    @Test
    fun togglingAnotherRowPublishesItsOwnRateFromTheFirstLoadingFrame() {
        val next = AssetId("next")
        val hash = ContentHash("a".repeat(HASH_DIGITS))
        val clips = mapOf(key.asset to hash, next to hash)
        val audio =
            PackAudio(RuntimeEnvironment.getApplication(), lifecycle, key.title, clips) { _, _, _ ->
                error("The loading observer pauses before opening any bytes")
            }
        lifecycle.currentState = Lifecycle.State.STARTED
        audio.use {
            val seen = mutableListOf<Pair<AssetId, Float>>()
            runBlocking {
                val observer =
                    launch(Dispatchers.Unconfined) {
                        audio.playback.collect { frame ->
                            if (frame.phase == ClipPhase.LOADING) {
                                seen += checkNotNull(frame.clip) to frame.rate
                                audio.pause()
                            }
                        }
                    }
                for (rate in listOf(ClipSpeed.NORMAL.rate, ClipSpeed.QUICK.rate)) {
                    audio.toggle(key.asset, ClipSpeed.DOUBLE.rate)
                    audio.toggle(next, Float.NaN)
                    audio.toggle(next, rate)
                }
                observer.cancel()
            }
            val fast = key.asset to ClipSpeed.DOUBLE.rate
            assertEquals(listOf(fast, next to ClipSpeed.NORMAL.rate, fast, next to ClipSpeed.QUICK.rate), seen)
        }
    }

    @Test
    fun anAlreadyDestroyedGraphCannotConstructAPlayer() {
        lifecycle.currentState = Lifecycle.State.CREATED
        lifecycle.currentState = Lifecycle.State.DESTROYED
        ClipLifecycle(lifecycle, player).use { player.play(key) }
        assertEquals(NONE, opens)
        assertEquals(NONE, releases)
    }

    private inner class Transport : ClipTransport {
        override val positionMs = START
        override val durationMs: Long? = null

        override fun load(
            clip: PackKey,
            onPhase: (ClipPhase) -> Unit,
        ) = onPhase(ClipPhase.PLAYING)

        override fun pause() = Unit

        override fun resume() = error("unsolicited resume")

        override fun speed(value: ClipSpeed) = Unit

        override fun seek(positionMs: Long) = error("unsolicited seek")

        override fun stop() = error("unsolicited stop")

        override fun close() {
            releases++
        }
    }

    private companion object {
        const val HASH_DIGITS = 64
        const val NONE = 0
        const val ONE = 1
        const val START = 0L
    }
}
