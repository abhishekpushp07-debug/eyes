package studio.ui.phone

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.query.selectors
import studio.engine.query.unreadCount
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticePlayback.Companion.sms
import studio.ui.phone.notify.BannerWindow
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Exact virtual-time boundaries and ids are independent test inputs.
@Suppress("MagicNumber")
internal class SessionNoticesTest {
    private val ops =
        listOf(
            Op.Enter(chat),
            Op.Say(sender, Body.Text("First"), StoryInstant(360L)),
            Op.Enter(group),
            Op.Say(sender, Body.Text("Second"), StoryInstant(361L)),
        )
    private val fixture = NoticeProgram(ops, follow = true, opening = StoryInstant(360L))
    private val gap = with(fixture.title.manifest.pacing) { bubbleGapMs + minTypingMs }

    private fun session(program: NoticeProgram = fixture) =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, program.title, program.episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    @Test
    fun theGapPrecedesTheFirstLockRowAndAReadMarkUpdatesBothTheBadgeAndList() =
        session().use { time ->
            val session = time.director
            val notices = SessionNotices(session, fixture.title, time.clock, time.scope)
            val unread = mutableListOf<List<Pair<ThreadId, Int>>>()
            time.observe(session.selectors.threadRows) { rows -> unread.add(rows.map { it.id to it.unread }) }
            time.advance(gap - 1L)
            assertTrue(
                notices.state.value.center.lockStack
                    .isEmpty(),
            )
            time.advance(1L)
            val frame = notices.state.value
            assertEquals("06:00", assertNotNull(frame.opening).screen.clock)
            val first =
                frame.center.lockStack
                    .single()
                    .newest
            assertNull(frame.center.banner)
            notices.tap(frame.playback, first.context) { assertEquals(chat, it) }
            time.advanceUntilIdle()
            val next = notices.state.value
            assertNull(next.opening)
            assertNull(next.center.banner)
            assertTrue(next.leading.homeDot)
            // The center counts revealed items. The list and launcher also count the waiting group notice.
            val threads = listOf(group.id, chat.id)
            assertEquals(1, next.center.badges.apps[app])
            assertEquals(listOf(group.id to 1, chat.id to 1), unread.last())
            assertEquals(2, threads.sumOf { session.state.value.unreadCount(it) })
            session.intent(Intent.View(chat.id, 1, frame.playback))
            time.advanceUntilIdle()
            assertEquals(0, notices.state.value.center.badges.apps[app])
            assertEquals(listOf(group.id to 1, chat.id to 0), unread.last())
            assertEquals(1, threads.sumOf { session.state.value.unreadCount(it) })
        }

    /** The story does not wait there. A press on its card on the lock leads past the lock all the same. */
    @Test
    fun theCardOfAnAppFromOutsideLeadsPastTheLock() {
        val ticket = SysEvent("app.notice", mapOf("app" to "Journal", "text" to "Your ticket"))
        val (before, after) = ops.take(2) to ops.drop(2)
        val rows = before + Op.Sys(ticket, StoryInstant(361L)) + Op.Lock("Pause", false) + after
        val program = NoticeProgram(rows, follow = true, opening = StoryInstant(360L))
        session(program).use { time ->
            val session = time.director
            val notices = SessionNotices(session, program.title, time.clock, time.scope)
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            time.advanceUntilIdle()
            assertTrue(session.state.value.director.locked)
            val frame = notices.state.value
            val card = frame.shade.flatten().single { it.context is NoticeTarget.External }
            val opened = mutableListOf<OpContext>()
            notices.tap(frame.playback, card.context, opened::add)
            time.advanceUntilIdle()
            assertEquals<List<OpContext>>(listOf(OpContext.InApp(AppId("journal"))), opened)
            assertFalse(session.state.value.director.locked)
        }
    }

    @Test
    fun dismissalSurvivesAWindowRefreshBeforeProjection() =
        session().use { time ->
            val notices = SessionNotices(time.director, fixture.title, time.clock, time.scope)
            time.advance(gap)
            notices.tap(notices.state.value.playback, NoticeTarget.Open(chat)) {}
            val limit = time.nowMs + 10_000L
            while (notices.state.value.center.banner == null && time.nowMs < limit) time.advance(10L)
            val before = notices.state.value
            val banner = assertNotNull(before.center.banner)

            notices.window(before.playback, BannerWindow(foreground = false), scrollingHistory = false)
            assertFalse(notices.acceptsBanner(before.playback, banner.seq, allowExit = true))
            notices.window(before.playback, BannerWindow(), scrollingHistory = false)
            assertTrue(notices.acceptsBanner(before.playback, banner.seq, allowExit = false))
            notices.dismissBanner(before.playback, banner.seq)
            assertFalse(notices.acceptsBanner(before.playback, banner.seq, allowExit = true))
            notices.window(before.playback, BannerWindow(), scrollingHistory = true)
            time.advance(0L)

            val after = notices.state.value
            assertNull(after.center.banner)
            assertEquals(before.shade, after.shade)
            assertEquals(before.center.badges, after.center.badges)
            assertEquals(banner, after.leading.pill)
            assertEquals(chat, time.director.state.value.director.focus)
        }

    @Test
    fun timedOutReminderAllowsOpeningButNotAnotherSwipe() = checkReminderExit(background = false)

    @Test
    fun returningFromBackgroundDoesNotReviveTheReminderBanner() = checkReminderExit(background = true)

    private fun checkReminderExit(background: Boolean) {
        val alarm = Op.Sys(SysEvent("reminder", mapOf("label" to "Break")), StoryInstant(1260L))
        val program = NoticeProgram(ops.take(2) + alarm, follow = true)
        session(program).use { time ->
            val notices = SessionNotices(time.director, program.title, time.clock, time.scope)
            time.advanceUntilIdle()
            notices.tap(notices.state.value.playback, NoticeTarget.Open(chat)) {}
            val limit = time.nowMs + 10_000L
            while (notices.state.value.center.banner == null && time.nowMs < limit) time.advance(10L)
            val before = notices.state.value
            val banner = assertNotNull(before.center.banner)
            assertTrue(banner.context is NoticeTarget.Reminder)
            assertTrue(notices.acceptsBanner(before.playback, banner.seq, allowExit = false))

            if (background) {
                notices.window(before.playback, BannerWindow(foreground = false), scrollingHistory = false)
                time.advance(0L)
                assertNull(notices.state.value.center.banner)
                notices.window(before.playback, BannerWindow(), scrollingHistory = false)
                time.advance(0L)
            } else {
                time.advance(assertNotNull(before.center.queue.deadlineMs()) - time.nowMs)
            }

            val after = notices.state.value
            assertNull(after.center.banner)
            assertNull(after.leading.pill)
            assertEquals(banner, after.shade.single().single())
            assertFalse(notices.acceptsBanner(before.playback, banner.seq, allowExit = false))
            assertEquals(!background, notices.acceptsBanner(before.playback, banner.seq, allowExit = true))
        }
    }

    @Test
    fun restartingAtTheSamePrefixInvalidatesOldRowsAndResetsTheOpeningDeadline() =
        session().use { time ->
            val session = time.director
            val notices = SessionNotices(session, fixture.title, time.clock, time.scope)
            time.advance(gap)
            val old = notices.state.value
            val target =
                old.center.lockStack
                    .single()
                    .newest.context
            session.intent(Intent.StartEpisode(fixture.episode.header.episode))
            time.advance(0L)
            assertTrue(notices.state.value.playback > old.playback)
            assertTrue(
                notices.state.value.shade
                    .isEmpty(),
            )
            time.advance(gap)
            val fresh = notices.state.value
            assertEquals(
                target,
                fresh.center.lockStack
                    .single()
                    .newest.context,
            )
            notices.tap(old.playback, target) { error("Obsolete route") }
            assertTrue(session.state.value.director.locked)
            notices.tap(fresh.playback, target) { assertEquals(chat, it) }
            time.advanceUntilIdle()
            assertFalse(session.state.value.director.locked)
        }

    @Test
    fun resumeUsesTheSameSessionHistoryWithoutOpeningTheOutstandingThread() =
        session(NoticeProgram(ops + ops, follow = true)).use { time ->
            val session = time.director
            val notices = SessionNotices(session, fixture.title, time.clock, time.scope)
            time.advance(gap)
            val first = notices.state.value
            notices.tap(first.playback, NoticeTarget.Open(chat)) { assertEquals(chat, it) }
            time.advanceUntilIdle()
            for (focus in listOf(group, chat)) {
                session.intent(Intent.Focus(focus))
                time.advanceUntilIdle()
            }
            val prior = session.state.value
            session.intent(Intent.Pause)
            time.advance(0L)
            time.advance(7 * 3_600_000L)
            session.intent(Intent.Resume)
            time.advanceUntilIdle()
            val recap = assertNotNull(notices.state.value.recap)
            assertEquals(listOf(false, true, true, true), recap.rows.map { it.earlier })
            assertEquals(
                NoticeTarget.Open(group),
                recap.rows
                    .first()
                    .row.context,
            )
            assertEquals(prior.director.focus, session.state.value.director.focus)
            assertEquals(prior.view.revealed, session.state.value.view.revealed)
            notices.leaveRecap(first.playback)
            time.advance(0L)
            assertNull(notices.state.value.recap)
            assertEquals(chat, session.state.value.director.focus)
        }

    /** The clocks of the engine stand behind the page, so it has to come where the story tells no time as well. */
    @Test
    fun aStoryWithoutAClockHasThePageToo() {
        val timeless = NoticeProgram(ops.map { if (it is Op.Say) it.copy(at = null) else it }, follow = true)
        session(timeless).use { time ->
            val session = time.director
            val notices = SessionNotices(session, timeless.title, time.clock, time.scope)
            session.intent(Intent.Unlock())
            time.advanceUntilIdle()
            assertNull(session.state.value.storyClock)
            session.intent(Intent.Pause)
            time.advance(7 * 3_600_000L)
            session.intent(Intent.Resume)
            time.advanceUntilIdle()
            assertNull(assertNotNull(notices.state.value.recap).minute)
            notices.leaveRecap(notices.state.value.playback)
            time.advance(0L)
            assertNull(notices.state.value.recap)
            assertNull(session.state.value.director.recap)
        }
    }

    @Test
    fun sixRequestsGroupByContextAndClearingTheNewestPreservesOtherGroups() {
        val deliveries = listOf(chat, group, chat, sms, group, chat)
        val script =
            deliveries.flatMapIndexed { index, context ->
                listOf(Op.Enter(context), Op.Say(sender, Body.Text("Line $index"), StoryInstant(360L + index)))
            }
        val free = NoticeProgram(script, follow = false)
        session(free).use { time ->
            val session = time.director
            val notices = SessionNotices(session, free.title, time.clock, time.scope)
            time.advanceUntilIdle()
            val stack = notices.state.value.center.lockStack
            assertEquals(listOf(3, 2, 1), stack.map { it.count })
            assertEquals(listOf(chat, group, sms).map { NoticeTarget.Open(it) }, stack.map { it.newest.context })
            assertEquals(
                6,
                notices.state.value.center.badges.apps.values
                    .sum(),
            )
            val first = notices.state.value
            notices.tap(first.playback, stack.first().newest.context) { assertEquals(chat, it) }
            time.advanceUntilIdle()
            val current = notices.state.value
            assertEquals(stack.drop(1), current.center.lockStack)
            assertEquals(listOf(2, 1), current.shade.map { it.size })
            assertNull(current.center.banner)
            assertEquals(
                6,
                current.center.badges.apps.values
                    .sum(),
            )
        }
    }
}
