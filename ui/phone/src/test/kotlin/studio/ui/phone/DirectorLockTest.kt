package studio.ui.phone

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.EpisodeEnding
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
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
    fun aPublicNameOrAliasGetsItsOwnAvatarWithoutEatingAnUnrecognizedPrefix() {
        val photo = AssetId("profile")
        val person = Contact(sender, "Jo Carter", aliases = listOf("Jo"), avatar = photo)
        val cast = Cast(listOf(person), emptyList())
        val title = arrivalTitle.copy(cast = cast, assets = mapOf(photo.value to "digest"))

        fun arrival(text: String) =
            assertNotNull(
                DirectorState(ending = EpisodeEnding(text)).beginEnding(0L, SleepWake(false), "Phone", minute, title),
            ).state

        for (name in listOf("Jo Carter", "Jo")) {
            val ending = arrival("$name: Meet me at 10:30.")
            assertEquals(name, ending.finalLine.sender)
            assertEquals("Meet me at 10:30.", ending.finalLine.preview)
            assertEquals(person, ending.lock.contact)
            assertEquals(
                "digest",
                ending.lock
                    .photo
                    ?.ref
                    ?.hash,
            )
            assertEquals(minute, ending.lock.minute)
        }
        for (line in listOf("Unknown: Keep this", "A quiet morning")) {
            val ending = arrival(line)
            assertEquals("Phone", ending.finalLine.sender)
            assertEquals(line, ending.finalLine.preview)
            assertNull(ending.lock.contact)
            assertNull(ending.lock.photo)
        }
    }

    @Test
    fun aMaskedSenderKeepsTheWrittenLabelAndSilhouetteEvenWhenAnAssetExists() {
        val id = ContactId("hidden")
        val photo = AssetId("private")
        val safe = "•••• 001"
        val aliases = listOf("•••• 12345", "Guest", safe)
        val hidden = Contact(id, "+001234567", aliases, ContactKind.UNKNOWN_NUMBER, avatar = photo)
        val title = arrivalTitle.copy(cast = Cast(listOf(hidden)), assets = mapOf(photo.value to "digest"))
        for (name in aliases + hidden.name) {
            val state = DirectorState(ending = EpisodeEnding("$name: Last"))
            val ending = assertNotNull(state.beginEnding(0L, SleepWake(false), "Phone", minute, title)).state
            val label = if (name == safe) safe else "••••"
            assertEquals(label, ending.finalLine.sender)
            assertEquals("Last", ending.finalLine.preview)
            val silhouette = assertNotNull(ending.lock.contact)
            assertEquals(label, silhouette.name)
            assertEquals(ContactKind.UNKNOWN_NUMBER, silhouette.kind)
            assertNull(silhouette.avatar)
            assertNull(ending.lock.photo)
        }
    }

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
            assertNull(playback.state.opening(playback.view, playback.select(), minute.date, minute))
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
                val page = playback.state.recap?.takeIf { it.page }
                val recap = page?.let { seen.recap(it, playback.state, playback.source, minute) }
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
