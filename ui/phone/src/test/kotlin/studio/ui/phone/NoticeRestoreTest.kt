package studio.ui.phone

import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticePlayback.Companion.sms
import studio.ui.phone.notify.ArrivalCues
import studio.ui.phone.notify.CueKey
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Fixed timeline and sequence boundaries for the restore fixture.
internal class NoticeRestoreTest {
    private val external = SysEvent("app.notice", mapOf("app" to "Journal", "text" to "Desk"))
    private val reminder = SysEvent("reminder", mapOf("label" to "Break"))
    private val rows =
        listOf(
            Op.Enter(chat),
            Op.Sys(external, StoryInstant(START)),
            Op.Sys(
                reminder,
                StoryInstant(START + 1),
            ),
        )
    private val program = NoticeProgram(rows, follow = true)

    @Test
    fun dismissedAppStaysGoneAndEarlierReminderReturnsOnlyInTheShade() {
        OpeningSlot(program.title, program.episode).use { slot ->
            dismissFirstApp(slot)
            val time = slot.timer
            val next = slot.open()
            val restored = SessionNotices(next, program.title, time.clock, time.scope)
            time.advance(NOW)
            val frame = restored.state.value
            assertIs<NoticeTarget.Reminder>(
                frame.shade
                    .flatten()
                    .single()
                    .context,
            )
            assertNull(frame.center.banner)
            assertTrue(
                frame.center.queue.pending
                    .isEmpty(),
            )
            assertNull(ArrivalCues(program.title).visible(frame))

            next.intent(Intent.Route("title", null, frame.playback))
            next.intent(Intent.RestartEpisode)
            next.intent(Intent.Unlock())
            time.advance(NOW)
            assertEquals(0, next.state.value.restoredThrough)
            assertTrue(
                next.state.value.viewState.player.dismissedNotices
                    .isEmpty(),
            )
            val deadline = time.nowMs + TIMEOUT
            while (restored.state.value.center.banner == null && time.nowMs < deadline) time.advance(TICK)
            assertIs<NoticeTarget.External>(assertNotNull(restored.state.value.center.banner).context)
            slot.release(next)
        }
    }

    @Test
    fun dismissingAnUnaddressedBurstKeepsItsTargetedRowAfterRestore() {
        val list = "\"Desk: one\" \"Work: keep\" \"Desk: one\""
        val batch = SysEvent("banners", mapOf("list" to list))
        val story = NoticeProgram(listOf(Op.Enter(chat), Op.Sys(batch, StoryInstant(START))), follow = true)
        OpeningSlot(story.title, story.episode).use { slot ->
            val time = slot.timer
            val first = slot.open()
            val feed = SessionNotices(first, story.title, time.clock, time.scope)
            first.intent(Intent.Unlock())
            first.intent(Intent.Focus(chat))
            val deadline = time.nowMs + TIMEOUT
            while (feed.state.value.burst == null && time.nowMs < deadline) time.advance(TICK)
            val frame = feed.state.value
            val active = assertNotNull(frame.burst)
            assertEquals("Chats", active.lines.single().label)
            val target = NoticeTarget.DismissBurst(active.sequence)
            val passive = frame.shade.flatten().filter { it.context == target }
            assertEquals(2, passive.map { it.seq }.distinct().size)
            assertTrue(passive.all { it.sender == "Chats" })

            feed.tap(frame.playback, target) { error("Burst cannot navigate") }
            time.advance(NOW)
            assertNull(feed.state.value.burst)
            assertEquals(chat, first.state.value.director.focus)
            assertEquals(listOf(active.sequence), first.state.value.viewState.player.dismissedNotices)
            slot.flush(first)
            slot.release(first)

            val next = slot.open()
            val restored = SessionNotices(next, story.title, time.clock, time.scope)
            time.advance(NOW)
            val row =
                restored.state.value.shade
                    .flatten()
                    .single()
            assertEquals(NoticeTarget.Open(group), row.context)
            assertEquals("Work: keep", row.preview)
            assertNull(restored.state.value.burst)
            assertNull(restored.state.value.center.banner)
            slot.release(next)
        }
    }

    @Test
    fun nextDayRestoreShowsThreeEarlierRowsAndNoUnsentInputOrSound() {
        val story = recapStory()
        OpeningSlot(story.title, story.episode).use { slot ->
            val time = slot.timer
            val before = saveBeforeRecap(slot)
            time.setEpochMs(time.clock.epochMs() + SEVEN_HOURS)
            val next = slot.open()
            assertNotSame(before, next)
            val restored = SessionNotices(next, story.title, time.clock, time.scope)
            val cues = mutableListOf<CueKey>()
            time.observe(restored.cues(directed = false)) { cues.add(it) }
            time.observe(restored.cues(directed = true)) { cues.add(it) }
            time.advance(NOW)
            val frame = restored.state.value
            val recap = assertNotNull(frame.recap)
            assertEquals(listOf("Elsewhere", "Fourth", "Third", "Second"), recap.rows.map { it.row.preview })
            assertEquals(listOf(false, true, true, true), recap.rows.map { it.earlier })
            assertEquals("app/chat", next.state.value.viewState.route)
            assertEquals(chat.id, next.state.value.viewState.openThread)
            assertNull(frame.center.banner)
            assertTrue(cues.isEmpty())
            restored.leaveRecap(frame.playback)
            time.advance(NOW)
            val remounted = SessionNotices(next, story.title, time.clock, time.scope)
            time.advance(NOW)
            assertNull(remounted.state.value.recap)
            assertNull(remounted.state.value.center.banner)
            assertTrue(cues.isEmpty())
            assertEquals(chat.id, next.state.value.viewState.openThread)
            next.intent(Intent.Route("title", null, frame.playback))
            next.intent(Intent.RestartEpisode)
            time.advance(NOW)
            assertNull(next.state.value.restoredRecap)
            assertNull(remounted.state.value.recap)
            slot.release(next)
        }
    }

    /** A real call for a minute, while the page is open. Without the page nobody could leave it, and the story stood still. */
    @Test
    fun aMinuteAwayKeepsTheRestoredPageAndTheWayOutOfIt() {
        val story = recapStory()
        OpeningSlot(story.title, story.episode).use { slot ->
            val time = slot.timer
            saveBeforeRecap(slot)
            time.setEpochMs(time.clock.epochMs() + SEVEN_HOURS)
            val next = slot.open()
            val restored = SessionNotices(next, story.title, time.clock, time.scope)
            time.advance(NOW)
            val page = assertNotNull(restored.state.value.recap)
            next.intent(Intent.Pause)
            time.advance(MINUTE)
            next.intent(Intent.Resume)
            time.advance(NOW)
            assertEquals(page, restored.state.value.recap)
            restored.leaveRecap(next.state.value.playback)
            time.advance(NOW)
            assertNull(restored.state.value.recap)
            assertNull(next.state.value.restoredRecap)
            slot.release(next)
        }
    }

    @Test
    fun reopeningAfterExactlySixHoursDoesNotCoverTheRestoredRoute() {
        val story = recapStory()
        OpeningSlot(story.title, story.episode).use { slot ->
            val time = slot.timer
            saveBeforeRecap(slot)
            time.setEpochMs(time.clock.epochMs() + SIX_HOURS)
            val next = slot.open()
            val restored = SessionNotices(next, story.title, time.clock, time.scope)
            time.advance(NOW)
            assertNull(restored.state.value.recap)
            assertNull(restored.state.value.center.banner)
            assertEquals(chat.id, next.state.value.viewState.openThread)
            slot.release(next)
        }
    }

    @Test
    fun aFreeModeGapCannotRevealOrLoseItsBannerBehindTheRestoredRecap() {
        val story =
            NoticeProgram(
                listOf(
                    Op.Enter(chat),
                    Op.Say(sender, Body.Text("First"), StoryInstant(START)),
                    Op.Enter(group),
                    Op.Say(sender, Body.Text("Pending"), StoryInstant(START + GAP_MINUTES)),
                ),
                follow = false,
            )
        OpeningSlot(story.title, story.episode).use { slot ->
            saveMidGap(slot)
            val time = slot.timer
            time.setEpochMs(time.clock.epochMs() + SEVEN_HOURS)
            val next = slot.open()
            val restored = SessionNotices(next, story.title, time.clock, time.scope)
            next.intent(Intent.Resume)
            time.advance(TIMEOUT)
            val playback = next.state.value.playback
            assertNotNull(restored.state.value.recap)
            assertEquals(1, next.state.value.view.revealed)
            assertEquals(chat.id, next.state.value.viewState.openThread)
            assertNull(restored.state.value.center.banner)
            restored.leaveRecap(playback)
            val deadline = time.nowMs + TIMEOUT
            while (restored.state.value.center.banner == null && time.nowMs < deadline) time.advance(TICK)
            assertNull(restored.state.value.recap)
            val banner = assertNotNull(restored.state.value.center.banner)
            assertEquals(NoticeTarget.Open(group), banner.context)
            assertTrue(banner.preview.endsWith("Pending"))
            slot.release(next)
        }
    }

    private fun saveMidGap(slot: OpeningSlot) {
        val time = slot.timer
        time.setEpochMs(START_EPOCH)
        val first = slot.open()
        first.intent(Intent.Unlock())
        first.intent(Intent.Focus(chat))
        first.intent(Intent.Route("app/chat", chat.id, first.state.value.playback))
        val deadline = time.nowMs + TIMEOUT
        while (first.state.value.view.revealed == 0 && time.nowMs < deadline) time.advance(TICK)
        assertEquals(1, first.state.value.view.revealed)
        slot.flush(first)
        slot.release(first)
    }

    private fun recapStory(): NoticeProgram {
        val opening =
            listOf("First", "Second", "Third", "Fourth").mapIndexed { offset, words ->
                Op.Say(sender, Body.Text(words), StoryInstant(START + offset))
            }
        val next = listOf(Op.Enter(sms), Op.Say(sender, Body.Text("Elsewhere"), StoryInstant(START + opening.size)))
        val draft = listOf(Op.Enter(group), Op.Say(player, Body.Text("Unsent")))
        return NoticeProgram(listOf(Op.Enter(chat)) + opening + next + draft, follow = false)
    }

    private fun saveBeforeRecap(slot: OpeningSlot): TitleSession {
        val time = slot.timer
        time.setEpochMs(START_EPOCH)
        val first = slot.open()
        first.intent(Intent.Unlock())
        first.intent(Intent.Focus(chat))
        first.intent(Intent.Route("app/chat", chat.id, first.state.value.playback))
        time.advanceUntilIdle()
        assertTrue(
            first.state.value.director.notices
                .any { it.seq == null && it.context == group },
        )
        slot.flush(first)
        slot.release(first)
        return first
    }

    private fun dismissFirstApp(slot: OpeningSlot) {
        val time = slot.timer
        val first = slot.open()
        val feed = SessionNotices(first, program.title, time.clock, time.scope)
        first.intent(Intent.Unlock())
        time.advanceUntilIdle()
        val before = feed.state.value
        val app = before.shade.flatten().single { it.context is NoticeTarget.External }
        feed.tap(before.playback, app.context) { assertEquals(OpContext.InApp(AppId("journal")), it) }
        slot.flush(first)
        slot.release(first)
    }

    private companion object {
        const val START = 360L
        const val NOW = 0L
        const val MINUTE = 60_000L
        const val TIMEOUT = 10_000L
        const val TICK = 10L
        const val START_EPOCH = 1_000_000L
        const val SIX_HOURS = 21_600_000L
        const val SEVEN_HOURS = 25_200_000L
        const val GAP_MINUTES = 60L
    }
}
