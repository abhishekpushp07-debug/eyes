package studio.apps.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.chat.media.WaitingPhoto
import studio.apps.chat.media.WaitingPhoto.Bubble
import studio.apps.chat.media.WaitingPhoto.Effect
import studio.apps.chat.media.WaitingPhoto.Effect.*
import studio.apps.chat.media.WaitingPhoto.Input.*
import studio.apps.chat.media.WaitingPhoto.MediaOpen
import studio.apps.chat.media.WaitingPhoto.Preview.*

internal class WaitingPhotoTest {
    private val timing = MediaOpen(10_000, 30_000, 500)
    private val photo = WaitingPhoto(timing)
    private val none = emptyList<Effect>()

    @Test fun closedPreviewAndSingleNudgeLeaveTheQueueBlocked() {
        assertNull(photo.bubble(true, "size", "hint"))
        assertEquals(none, photo.handle(ARRIVE, 50))
        assertEquals(Bubble(GLASS, "size", "hint"), photo.bubble(true, "size", "hint"))
        assertEquals(Bubble(FLAT_TINT, "size", "hint"), photo.bubble(false, "size", "hint"))
        assertEquals(none, photo.handle(TICK, 10049))
        assertEquals(listOf(NUDGE), photo.handle(TICK, 10050))
        assertEquals(none, photo.handle(TICK, 30049))
        assertEquals(none, photo.handle(CLOSE, 30049))
    }

    @Test fun tapBeforeFallbackAndCloseReleaseOnce() {
        photo.handle(ARRIVE, 0)
        assertEquals(listOf(ACT_MEDIA_OPEN, SHOW_VIEWER), photo.handle(TAP, 29999))
        assertEquals(Bubble(OPEN), photo.bubble(true, "size", "hint"))
        assertEquals(none, photo.handle(TICK, 30000))
        assertEquals(none, photo.handle(CLOSE, 29999))
        assertEquals(listOf(CONTINUE), photo.handle(CLOSE, 30001))
        assertEquals(none, photo.handle(TICK, 31000))
    }

    @Test fun fallbackWinsBoundaryAndDelayedTickStillGetsFullViewingTime() {
        for (input in listOf(TAP, TICK)) {
            for (due in listOf(30000L, 36000L)) {
                val item = WaitingPhoto(timing)
                item.handle(ARRIVE, 0)
                assertEquals(listOf(TIMEOUT, SHOW_VIEWER), item.handle(input, due))
                assertEquals(none, item.handle(TICK, due + 499))
                assertEquals(listOf(CONTINUE), item.handle(TICK, due + 500))
                assertEquals(none, item.handle(CLOSE, due + 500))
            }
        }
    }

    @Test fun zeroDwellReleasesAfterViewerAndNeverAddsToAbsoluteClock() {
        val item = WaitingPhoto(MediaOpen(10000, 8000, 0))
        item.handle(ARRIVE, Long.MAX_VALUE - 8000)
        assertEquals(listOf(TIMEOUT, SHOW_VIEWER, CONTINUE), item.handle(TICK, Long.MAX_VALUE))
        assertEquals(none, item.handle(TAP, Long.MAX_VALUE))
    }

    @Test fun unboundArrivesOpenAndNeverSchedulesAnAction() {
        val item = WaitingPhoto(null)
        assertEquals(listOf(CONTINUE), item.handle(ARRIVE, 0))
        assertEquals(Bubble(OPEN), item.bubble(false, "size", "hint"))
        assertEquals(none, item.handle(ARRIVE, 1))
        assertEquals(none, item.handle(TICK, 90000))
    }

    @Test fun syntheticQueueProducesSameRevealsWithDistinctJournalEntries() {
        fun run(binding: MediaOpen?, tap: Boolean): Pair<List<String>, List<Effect>> {
            val item = WaitingPhoto(binding)
            val world = mutableListOf("picture")
            val journal = mutableListOf<Effect>()
            val inputs = listOf(ARRIVE to 0L, (if (tap) TAP else TICK) to 300L, TICK to 30000L, CLOSE to 30001L)
            for ((input, at) in inputs) {
                for (effect in item.handle(input, at)) when (effect) {
                    ACT_MEDIA_OPEN, TIMEOUT -> journal += effect
                    CONTINUE -> world.addAll(listOf("pin", "reply", "call"))
                    NUDGE, SHOW_VIEWER -> Unit
                }
            }
            return world to journal
        }
        val expected = listOf("picture", "pin", "reply", "call")
        assertEquals(expected to none, run(null, false))
        assertEquals(expected to listOf(ACT_MEDIA_OPEN), run(timing, true))
        assertEquals(expected to listOf(TIMEOUT), run(timing, false))
    }
}
