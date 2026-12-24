package studio.apps.chat

import studio.apps.chat.media.LoopBudget
import studio.apps.chat.media.LoopClip
import studio.apps.chat.media.LoopCoordinator
import studio.apps.chat.media.LoopMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// API levels, visibility and byte counts are explicit playback boundary cases.
@Suppress("MagicNumber")
class LoopClipTest {
    private val clip = LoopClip(2_000_000L, 6000L, 100L)
    private val modes = mutableMapOf<Long, LoopMode>()
    private var allocated = 0L
    private val budget =
        object : LoopBudget {
            override fun reserve(bytes: Long): Boolean {
                if (bytes > 100L) return false
                assertEquals(0L, allocated)
                allocated += bytes
                return true
            }

            override fun release(bytes: Long) {
                allocated -= bytes
            }
        }

    private fun coordinator(api: Int) =
        LoopCoordinator(api, budget) { id, mode ->
            modes[id] = mode
            assertTrue(modes.values.count { it == LoopMode.PLAYING } <= 1)
        }

    @Test
    fun staticOnApi27ReducedMotionOrInsufficientMemory() {
        coordinator(27).visible(1L, clip, 1f)
        assertEquals(LoopMode.FIRST_FRAME, modes[1L])
        val modern = coordinator(28)
        modern.reduceMotion = true
        modern.visible(1L, clip, 1f)
        assertEquals(LoopMode.FIRST_FRAME, modes[1L])
        modern.reduceMotion = false
        assertEquals(LoopMode.PLAYING, modes[1L])
        modern.visible(1L, clip.copy(decodedBytes = 101L), 1f)
        assertEquals(LoopMode.FIRST_FRAME, modes[1L])
        assertEquals(0L, allocated)
    }

    @Test
    fun moreVisibleWinsAndOffscreenStops() {
        val owner = coordinator(30)
        owner.visible(1L, clip, 0.5f)
        assertEquals(LoopMode.PLAYING, modes[1L])
        owner.visible(2L, clip, 0.7f)
        assertEquals(LoopMode.PAUSED, modes[1L])
        assertEquals(LoopMode.PLAYING, modes[2L])
        owner.visible(2L, clip, 0.49f)
        assertEquals(LoopMode.PLAYING, modes[1L])
        owner.visible(1L, clip, 0f)
        assertEquals(LoopMode.PAUSED, modes[1L])
        assertEquals(0L, allocated)
        owner.visible(2L, clip, 1f)
        owner.remove(2L)
        assertEquals(0L, allocated)
    }

    @Test
    fun oversizedOrOverlongClipsNeverStart() {
        val owner = coordinator(30)
        owner.visible(1L, clip.copy(durationMs = 6001L), 1f)
        owner.visible(2L, clip.copy(encodedBytes = 2_000_001L), 1f)
        assertEquals(LoopMode.UNAVAILABLE, modes[1L])
        assertEquals(LoopMode.UNAVAILABLE, modes[2L])
    }
}
