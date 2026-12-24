package studio.ui.phone

import studio.engine.director.DirectorMode
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.SeenNotices
import studio.ui.phone.lock.SleepWake
import studio.ui.phone.lock.advance
import studio.ui.phone.lock.beginEnding
import studio.ui.phone.lock.midLock
import studio.ui.phone.lock.opening
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Exact virtual timestamps establish the hold and recap boundaries.
@Suppress("MagicNumber")
internal class DirectorLockTest {
    private val minute = StoryInstant(360L)
    private val line = Op.Say(sender, Body.Text("Earlier"), minute)

    @Test
    fun onlyTheDirectorEndingStartsSleepAndReleasesContinueAfterTheVisibleHold() {
        NoticePlayback(listOf(Op.Enter(chat), line), ending = true).use { playback ->
            val timeline = playback.time.timeline()
            val onset = timeline.first { it.state.ending != null }
            val sleep = SleepWake(false)
            assertTrue(
                timeline.takeWhile { it !== onset }.all { it.state.beginEnding(it.atMs, sleep, "Phone") == null },
            )
            val start = assertNotNull(onset.state.beginEnding(onset.atMs, sleep, "Phone"))
            assertTrue(start.playSleep)
            assertEquals(EndingStage.SLEEP, start.state.stage)
            assertEquals(DirectorMode.ENDED, playback.state.mode)
            assertTrue(playback.select().notices.isEmpty())
            assertNull(playback.state.opening(playback.view, playback.select()))
            val black = start.state.advance(onset.atMs + sleep.sleepMs).state
            assertEquals(EndingStage.BLACK, black.stage)
            val wake = black.advance(black.enteredMs + 1_000L).state
            val arrival = wake.advance(wake.enteredMs + sleep.arrivalMs)
            assertTrue(arrival.playArrival)
            val held = arrival.state
            assertEquals("End", held.row?.preview)
            assertFalse(held.continueTap().completeAndReturnToTitle)
            val ready = held.enteredMs + 2_500L
            assertEquals(held, held.advance(onset.state, ready).state)
            assertEquals(held, held.advance(playback.state, ready - 1L).state)
            val done = held.advance(playback.state, ready).state.continueTap()
            assertTrue(done.completeAndReturnToTitle)
            assertFalse(done.state.continueTap().completeAndReturnToTitle)
        }
    }

    @Test
    fun aLongPauseRestoresTheOutstandingAndThreeEarlierNoticesWithoutMovingFocus() {
        val script = listOf(Op.Enter(chat), line, line, line, Op.Enter(group), line)
        NoticePlayback(script).use { playback ->
            val seen = SeenNotices().showed(playback.select().notices.take(3))
            playback.director.focus(chat)
            playback.advance()
            val waiting = playback.select().notices.single()
            val hour = 3_600_000L
            for (away in listOf(hour, 7 * hour)) {
                playback.director.pause()
                playback.time.advance(away)
                playback.director.resume()
                playback.advance()
                val recap = seen.recap(playback.state, playback.source, away, minute)
                if (away == hour) {
                    assertNull(recap)
                } else {
                    val rows = assertNotNull(recap).rows
                    assertEquals(waiting, rows.first().row)
                    assertEquals(listOf(false, true, true, true), rows.map { it.earlier })
                    assertEquals(4, rows.distinctBy { it.row.seq }.size)
                }
                assertEquals(chat, playback.state.focus)
                assertEquals(4, playback.state.revealed)
            }
        }
    }

    @Test
    fun aMidEpisodeLockKeepsThePauseLineAndBlocksLaterMessagesUntilUnlock() {
        for (first in listOf(line, line.copy(at = null))) {
            val ops = listOf(Op.Enter(chat), first, Op.Lock("Pause", false), Op.Enter(group), line)
            NoticePlayback(ops).use { playback ->
                val notices = playback.select()
                val center = NotificationCenter<NoticeTarget>().advance(notices, 0L)
                val lock = assertNotNull(playback.state.midLock(playback.view, center))
                assertEquals(first.at, lock.minute)
                assertEquals("Pause", lock.lockText)
                assertEquals(1, lock.rows.size)
                assertTrue(playback.view.items(group).isEmpty())
                assertNull(playback.state.beginEnding(0L, SleepWake(false), "Phone"))
                playback.director.unlock()
                playback.advance()
                assertNull(playback.state.midLock(playback.view, center))
                assertEquals(1, playback.view.items(group).size)
            }
        }
    }
}
