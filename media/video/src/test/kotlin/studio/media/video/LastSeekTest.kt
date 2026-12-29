package studio.media.video

import studio.media.video.host.rules.LastSeek
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Frames and milliseconds of made-up drags.
internal class LastSeekTest {
    private var now = 0L
    private val sent = mutableListOf<Int>()
    private val seeks = LastSeek({ now }, sent::add)

    @Test
    fun oneIsOnItsWayAndOnlyTheNewestWaits() {
        seeks.to(5)
        seeks.to(6)
        seeks.to(7)
        assertEquals(listOf(5), sent)
        seeks.shown(5, running = false)
        assertEquals(listOf(5, 7), sent)
        seeks.shown(7, running = false)
        assertFalse(seeks.busy)
        assertEquals(listOf(5, 7), sent)
    }

    @Test
    fun everyDragEndsOnItsLastFrameHoweverSlowTheDecoder() {
        for (seed in 1L..500) {
            val dice = Random(seed)
            var due = Long.MAX_VALUE
            var picture = 0
            now = 0
            sent.clear()
            val drag =
                LastSeek({ now }) {
                    sent += it
                    due = now + 20 + dice.nextInt(200)
                }
            val moves = List(50) { dice.nextInt(300) }

            fun until(time: Long) {
                while (due <= time) {
                    now = due
                    due = Long.MAX_VALUE
                    picture = sent.last()
                    drag.shown(picture, running = false)
                }
                now = time
            }
            moves.forEach {
                until(now + 8)
                drag.to(it)
            }
            until(now + 1_000)
            assertEquals(moves.last(), picture, "seed $seed")
            assertTrue(sent.size <= 22 && !drag.busy, "seed $seed: ${sent.size}")
        }
    }

    @Test
    fun aFilmThatStandsIsPutRightOnceAndNeverInCircles() {
        seeks.stand(25)
        seeks.shown(25, running = false)
        assertTrue(sent.isEmpty())
        seeks.shown(26, running = false)
        assertEquals(listOf(25), sent)
        seeks.shown(24, running = false)
        assertEquals(listOf(25), sent)
    }

    @Test
    fun whileItRunsEveryPictureIsRight() {
        seeks.to(25)
        for (frame in 25..60) seeks.shown(frame, running = true)
        assertEquals(listOf(25), sent)
    }

    @Test
    fun anAnswerIsLateAfterTwoSeconds() {
        seeks.to(5)
        now += 2_000
        assertFalse(seeks.late)
        now += 1
        assertTrue(seeks.late)
        seeks.shown(5, running = false)
        assertFalse(seeks.late)
    }
}
