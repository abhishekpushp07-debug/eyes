package studio.ui.phone

import studio.engine.director.Cue
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.notify.AppNotice
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.ArrivalCues
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BurstFrame
import studio.ui.phone.notify.CueKey
import studio.ui.phone.notify.DirectedNotices
import studio.ui.phone.notify.DirectedOverride
import studio.ui.phone.notify.NoticeFrame
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.Situation
import studio.ui.phone.shell.ShellCueOverrides
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// All sequence keys and times below identify independent test occurrences.
@Suppress("MagicNumber")
internal class ArrivalCuesTest {
    private val delivery = ArrivalCues(NoticeProgram(emptyList(), true).title)
    private val row = Arrival<NoticeTarget>(6L, NoticeTarget.Open(group), "Room", "Hi")
    private val rows = listOf(NoticeGroup(row, 1))
    private val frame =
        NoticeFrame(1L, NotificationCenter(lockStack = rows), lock = LockScreen(StoryInstant(60L), rows))

    @Test
    fun badgeAndLifecycleRefreshDoNotRepeatAnArrival() {
        val key = CueKey(NoticeKind.GROUP, Situation.LOCKED)
        assertEquals(key, delivery.visible(frame))
        assertNull(delivery.visible(frame.copy()))
        assertNull(delivery.visible(NoticeFrame(1L, NotificationCenter(banner = row))))
        val missed = row.copy(seq = 7L, glyph = "call.missed")
        val banner = NoticeFrame(1L, NotificationCenter(banner = missed))
        assertEquals(CueKey(NoticeKind.MISSED_CALL, Situation.ELSEWHERE), delivery.visible(banner))
        assertEquals(key, delivery.visible(frame.copy(playback = 2L)))
    }

    @Test
    fun theStackTicksOnlyOnNewRows() {
        val lines = BannerBurst(listOf("first", "second", "third"))
        for (time in listOf(0L, 350L, 700L)) {
            val active = NoticeFrame(1L, burst = BurstFrame(4, lines.visible(time)))
            assertEquals(CueKey(NoticeKind.BURST, Situation.ELSEWHERE), delivery.visible(active))
            assertNull(delivery.visible(active))
        }
    }

    @Test
    fun directedPlaybackAddsOnlyNewExternalRowsAndBannerTicks() {
        val external = NoticeTarget.External(7L, AppNotice(AppId("journal"), "Journal", "Note"))
        val fresh = row.copy(seq = 7L shl Int.SIZE_BITS, context = external)
        val ordinary = fresh.copy(context = NoticeTarget.Open(OpContext.InApp(NoticePlayback.app)))
        val live = NoticeFrame(1L, NotificationCenter(banner = fresh))
        assertNull(delivery.visible(live.copy(center = NotificationCenter(banner = ordinary)), 6))
        assertNull(delivery.visible(live, 7))
        assertEquals(CueKey(NoticeKind.APP, Situation.ELSEWHERE), delivery.visible(live, 6))
        assertNull(delivery.visible(live.copy(), 6))
        val lines = BannerBurst(listOf("first", "second"))
        for (time in listOf(0L, 350L)) {
            val tick = NoticeFrame(1L, burst = BurstFrame(8, lines.visible(time)))
            assertNull(delivery.visible(tick, 8))
            assertEquals(CueKey(NoticeKind.BURST, Situation.ELSEWHERE), delivery.visible(tick, 6))
            assertNull(delivery.visible(tick, 6))
        }
    }

    @Test
    fun directedChangesRetainUnspecifiedChannelsAndExplicitSilence() {
        val ops = listOf(Op.Enter(chat), Op.Say(NoticePlayback.sender, Body.Text("Hello"), StoryInstant(360L)))
        val sounds = mutableMapOf("notice.direct.locked" to "", "notice.group.locked" to Sounds.reminder)
        val touches = mapOf("notice.group.locked" to "pair", "notice.reminder.locked" to "knock")
        val changes = DirectedNotices(NoticeProgram(ops, true).title, ShellCueOverrides(sounds, touches))
        sounds.clear()
        NoticePlayback(ops, follow = true).use { playback ->
            playback.session().use { time ->
                time.advance(1L)
                val state = time.director.state.value
                assertEquals(DirectedOverride("", null), changes.resolve(Cue("message.elsewhere", chat), state))
                val pair = DirectedOverride(Sounds.reminder, "pair")
                assertEquals(pair, changes.resolve(Cue("message.elsewhere", group), state))
                assertEquals(DirectedOverride(null, "knock"), changes.resolve(Cue("reminder", chat), state))
                assertNull(changes.resolve(Cue("message.sent", chat), state))
                assertNull(changes.resolve(Cue("member.removed", group), state))
            }
        }
    }

    @Test
    fun projectedExternalRemainsAudibleBehindDirectedLockRow() {
        val order = 7L shl Int.SIZE_BITS
        val external = NoticeTarget.External(7L, AppNotice(AppId("journal"), "Journal", "Note"))
        val fresh = Arrival<NoticeTarget>(order, external, "App", "Notice")
        val ordinary = fresh.copy(seq = 8L shl Int.SIZE_BITS, context = NoticeTarget.Open(group))
        val pending = listOf(NoticeGroup(ordinary, 1), NoticeGroup(fresh, 1))
        val locked =
            NoticeFrame(1L, NotificationCenter(lockStack = pending), lock = LockScreen(StoryInstant(60L), pending))
        val title = NoticeProgram(emptyList(), true).title
        val directed = ArrivalCues(title)
        assertEquals(CueKey(NoticeKind.GROUP, Situation.LOCKED), ArrivalCues(title).visible(locked))
        assertEquals(CueKey(NoticeKind.APP, Situation.LOCKED), directed.visible(locked, projectedAfter = 6))
        assertNull(ArrivalCues(title).visible(locked.copy(restoredThrough = 7), projectedAfter = 6))
        assertNull(directed.visible(locked.copy(), projectedAfter = 6))
        assertNull(ArrivalCues(title).visible(locked, projectedAfter = 7))
    }
}
