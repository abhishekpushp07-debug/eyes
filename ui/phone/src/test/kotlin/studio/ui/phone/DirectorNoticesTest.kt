package studio.ui.phone

import studio.engine.director.DirectorMode
import studio.engine.phone.on
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.DirectorNotices
import studio.ui.phone.notify.Leading
import studio.ui.phone.notify.NoticeFrame
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.follow
import studio.ui.phone.shell.shadeGroups
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Virtual time, sequence and count assertions are explicit boundary values.
@Suppress("MagicNumber")
internal class DirectorNoticesTest {
    private val photo =
        Op.Say(
            sender,
            Body.Media("photo", caption = "Hidden", transcript = "Unseen"),
            StoryInstant(360L),
        )
    private val same = Op.Say(sender, Body.Text("Hi\nthere"), StoryInstant(361L))
    private val start = NotificationCenter<NoticeTarget>()

    @Test
    fun theColdLockUsesTheDirectorsPreviewBeforeAnyItemIsVisible() {
        val queued = photo.copy(at = StoryInstant(361L))
        val ops = listOf(Op.Enter(chat), queued, Op.Enter(group), same.copy(at = StoryInstant(362L)))
        val program = NoticeProgram(ops, follow = true, opening = StoryInstant(360L))
        program.session().use { time ->
            val owner = time.director
            val notices = SessionNotices(owner, program.title, time.clock, time.scope)
            time.advance(program.title.manifest.pacing.bubbleGapMs)
            val arrival = assertNotNull(notices.state.value.opening)
            assertFalse(arrival.nudged)
            time.advanceUntilIdle()
            val frame = notices.state.value
            val before = owner.state.value
            assertEquals(DirectorMode.WAITING_FOCUS, before.director.mode)
            assertTrue(before.view.items(chat).isEmpty())
            assertNull(before.storyClock)
            assertEquals(queued.at, before.view.nextTimed)
            val target = openingTarget(frame)
            var taps = 0
            notices.tap(frame.playback, target) {
                assertEquals(chat, it)
                taps++
            }
            time.advanceUntilIdle()
            assertEquals(1, taps)
            val after = owner.state.value.director
            assertEquals(chat, after.focus)
            assertEquals(1, after.revealed)
            val next = notices.state.value
            val waiting = next.shade.single().single()
            assertEquals("Jo: Hi there", waiting.preview)
            assertEquals(1, next.center.badges.apps[app])
            owner.intent(Intent.Read(chat.id, 1, frame.playback))
            time.advanceUntilIdle()
            val read = notices.state.value.center
            assertEquals(0, read.badges.apps[app])
        }
    }

    private fun openingTarget(frame: NoticeFrame): NoticeTarget {
        val opening = assertNotNull(frame.opening)
        assertEquals("06:00", opening.screen.clock)
        assertTrue(opening.nudged)
        val badges = frame.center.badges
        assertTrue(badges.threads.isEmpty())
        assertNull(frame.center.banner)
        val notice = opening.rows.single().newest
        assertEquals("Image", notice.preview)
        assertEquals(NoticeTarget.Open(chat), notice.context)
        return assertNotNull(opening.tap(notice.seq).routeAndFocus)
    }

    @Test
    fun equalLinesHaveDistinctAddressesAndReplayDoesNotRestartBannerTimers() {
        val ops = listOf(Op.Enter(chat), same, same, Op.Enter(group), same)
        NoticePlayback(ops).use { playback ->
            val selection = playback.select()
            val rows = selection.notices
            assertEquals(3, rows.map { it.seq }.distinct().size)
            val center = start.advance(selection, 0L)
            val shade = shadeGroups(rows, selection.focus, { it.seq }, { it.context })
            assertEquals(shade.map { it.size }, center.lockStack.map { it.count })
            assertEquals(rows.first(), center.banner)
            assertEquals(center, center.advance(selection, 1_199L))
            assertEquals(rows[1], center.advance(selection, 1_200L).banner)
            playback.director.focus(chat)
            playback.advance()
            val pruned = center.advance(playback.select(), 1_300L)
            assertEquals(rows.last(), pruned.banner)
            assertEquals(1, pruned.lockStack.size)
            assertEquals(3, pruned.badges.apps[app])
            assertNull(pruned.advance(playback.select(), 5_300L).banner)
        }
    }

    @Test
    fun aBatchRetainsItsPartKeysWhenAnotherChatIsCleared() {
        val list = "Jo: one · Work: two · Jo: three"
        val batch = Op.Sys(SysEvent("banners", mapOf("list" to list)), StoryInstant(360L))
        NoticePlayback(listOf(Op.Enter(chat), batch), follow = true).use { playback ->
            val initial = playback.select()
            assertEquals(
                3,
                initial.notices
                    .map { it.seq }
                    .distinct()
                    .size,
            )
            assertEquals(listOf(2, 1), start.advance(initial, 0L).lockStack.map { it.count })
            playback.director.focus(chat)
            playback.advance()
            assertEquals(initial.notices[1], playback.select().notices.single())
            assertEquals(0, playback.select().badges.apps[app])
        }
    }

    @Test
    fun remindersDismissWithoutOpeningTheThreadOrDroppingThePill() {
        val reminder = Op.Sys(SysEvent("reminder", mapOf("label" to "Break")), StoryInstant(1_260L))
        NoticePlayback(listOf(Op.Enter(chat), reminder), follow = true).use { playback ->
            val selection = playback.select()
            val alert = assertNotNull(start.advance(selection, 0L).banner)
            assertEquals("“Break”", alert.sender)
            assertEquals("21:00", alert.preview)
            assertEquals(0, selection.badges.apps[app])
            val dismissed = mutableSetOf<Long>()
            alert.context.tap({ error("Unexpected route") }, { dismissed.add(it) })
            assertEquals(setOf(1L), dismissed)
            assertTrue(playback.select(dismissed = dismissed).notices.isEmpty())
            assertTrue(playback.view.items(chat).single() is Item.Pill)
            assertNull(playback.state.focus)
        }
    }

    @Test
    fun publicCallRowsUseTheEventTimeCountAndDuration() {
        val calls =
            listOf(
                SysEvent("call.missed", mapOf("n" to "3")),
                SysEvent("call.dialing"),
                SysEvent("call.ended", mapOf("dur" to "1 min 7 sec")),
            )
        val items = calls.mapIndexed { index, event -> Op.Sys(event, StoryInstant(360L + index)) }
        NoticePlayback(listOf(Op.Enter(chat)) + items).use { playback ->
            val rows = playback.select().notices
            assertEquals(calls.map { it.kind }, rows.map { it.glyph })
            assertEquals(
                listOf("3 missed voice calls · 06:00", "Calling… · 06:01", "1:07 · 06:02"),
                rows.map { it.preview },
            )
        }
    }

    /** The line of the script says who rang. When the call can be seen, he still has the name that this phone has saved. */
    @Test
    fun aCallThatIsRevealedKeepsTheNameOfThisPhone() {
        val missed = Op.Sys(SysEvent("call.missed", mapOf("who" to "Jo Carter")), StoryInstant(360L))
        val ops = listOf(Op.Enter(chat), missed)
        val phone = Device(PhoneId("red"), NoticePlayback.player, names = mapOf(sender to "Uncle"))
        val table = PhonesTable.TABLE.run { mapOf(name to encode(PhonesTable(listOf(phone)))) }
        val notices = DirectorNotices(NoticeProgram(ops, follow = false).title.copy(tables = table).on(phone.id))
        NoticePlayback(ops).use { playback ->
            val row = notices.select(playback.state, notices.prefix(playback.view)).notices.single()
            assertEquals("Uncle" to "Missed voice call · 06:00", row.sender to row.preview)
        }
    }

    @Test
    fun externalNoticesLeadToTheirAppWithoutBlockingTheNextMessage() {
        val fields = mapOf("app" to "Journal", "text" to "From desk “New”")
        val external = Op.Sys(SysEvent("app.notice", fields), StoryInstant(360L))
        NoticePlayback(listOf(Op.Enter(chat), external, same), follow = true).use { playback ->
            val selected = playback.select()
            val first = selected.notices.first()
            assertEquals("Journal", first.sender)
            assertEquals("From desk\n“New”", first.preview)
            assertEquals(1, playback.state.revealed)
            assertEquals(DirectorMode.WAITING_FOCUS, playback.state.mode)
            val dismissed = mutableSetOf<Long>()
            val opened = mutableListOf<OpContext>()
            first.context.tap(opened::add, { dismissed.add(it) })
            assertEquals<List<OpContext>>(listOf(OpContext.InApp(AppId("journal"))), opened)
            val remaining = playback.select(dismissed = dismissed)
            assertEquals(NoticeTarget.Open(chat), remaining.notices.single().context)
            assertEquals("Hi there", remaining.notices.single().preview)
            assertTrue(
                remaining.badges.threads.values
                    .all { it == 0 },
            )
        }
    }

    @Test
    fun oneNudgeSurvivesUntilFocusAndNeverRepeats() {
        NoticePlayback(listOf(Op.Enter(chat), photo), follow = true).use { playback ->
            val waiting = playback.select()
            val shown = start.advance(waiting, 0L)
            val hidden = shown.advance(waiting, 4_000L)
            val covered = Leading<NoticeTarget>().follow(playback.state, waiting, shown.banner, false)
            assertFalse(covered.homeDot || covered.pulse)
            val first = covered.follow(playback.state, waiting, hidden.banner, false)
            assertTrue(first.homeDot && first.pulse)
            assertFalse(first.follow(playback.state, waiting, null, false).pulse)
            playback.director.focus(chat)
            playback.advance()
            assertFalse(first.follow(playback.state, playback.select(), null, false).homeDot)
        }
    }

    @Test
    fun aChoiceKeepsThePendingMessageAndUsesItsOnlyTapTarget() {
        NoticePlayback(listOf(Op.Enter(chat), same, Op.Ask(0))).use { playback ->
            assertEquals(DirectorMode.WAITING_FOCUS, playback.state.mode)
            assertEquals(2, playback.state.notices.size)
            val waiting = playback.select()
            val cue = waiting.notices.single()
            assertEquals("Hi there", cue.preview)
            val leading = Leading<NoticeTarget>()
            assertNull(leading.follow(playback.state, waiting, cue, false).pill)
            assertEquals(cue, leading.follow(playback.state, waiting, null, false).pill)
            assertEquals(
                1,
                start
                    .advance(waiting, 0L)
                    .lockStack
                    .single()
                    .count,
            )
            cue.context.tap(playback.director::focus) { error("A choice opens its thread") }
            playback.advance()
            assertEquals(chat, playback.state.focus)
            assertTrue(playback.select().notices.isEmpty())
            assertEquals(1, playback.view.items(chat).size)
        }
    }

    @Test
    fun composerAttentionCanRouteWithoutDisclosingAReplyOrRaisingUnreadCounts() {
        val outgoing = Op.Say(NoticePlayback.player, Body.Text("Not sent"), StoryInstant(362L))
        NoticePlayback(listOf(Op.Enter(chat), outgoing), follow = true).use { playback ->
            val waiting = playback.select()
            val cue = waiting.notices.single()
            assertEquals("", cue.preview)
            assertTrue(waiting.badges.threads.isEmpty())
            assertEquals(0, playback.state.revealed)
            cue.context.tap(playback.director::focus) { error("No reminder") }
            playback.advance()
            assertEquals(chat, playback.state.focus)
            assertTrue(playback.select().notices.isEmpty())
            assertTrue(playback.view.items(chat).isEmpty())
            assertNotNull(playback.state.ready)
        }
    }
}
