package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.sessionAlerts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class BurstHandoffTest {
    private val list = "\"$TEXT\""

    @Test
    fun identicalBatchesRequireAFreshDismissalBeforeTheNextFrame() = checkHandoff(dismissEarlier = false)

    @Test
    fun dismissingAnEarlierShadeRowCannotRearmTheCurrentBatch() = checkHandoff(dismissEarlier = true)

    @Test
    fun holdingOneBatchCannotDismissItsIdenticalSuccessor() = checkPress(nextBatch = true)

    @Test
    fun holdingARowCannotDismissItAfterTheNextLineMovesItAway() = checkPress(nextBatch = false)

    private fun withBatches(
        batches: List<String>,
        check: (ComposeView, SessionNotices, VirtualDirector<TitleSession, SessionState>) -> Unit,
    ) {
        val ops = batches.map { Op.Sys(SysEvent("banners", mapOf("list" to it))) }
        val script = listOf(Op.Enter(chat)) + ops + Op.Enter(group) + Op.Say(sender, Body.Text("Later"))
        val program = NoticeProgram(script, follow = true)
        val card = NoticeStyle<NoticeTarget>(noticeStyle(false).palette, {}, { it.preview })
        program.session().use { time ->
            val session = time.director
            val notices = SessionNotices(session, program.title, time.clock, time.scope)
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            time.advance(program.title.manifest.pacing.bubbleGapMs)
            assertEquals(FIRST, assertNotNull(notices.state.value.burst).sequence)
            withShell({
                sessionAlerts(notices, card, BannerMotion(IMMEDIATE, true), "New") { error("Burst cannot navigate") }
            }) { view ->
                check(view, notices, time)
                assertEquals(chat, session.state.value.director.focus)
            }
        }
    }

    private fun checkHandoff(dismissEarlier: Boolean) =
        withBatches(listOf(list, list)) { view, notices, time ->
            val first = assertNotNull(notices.state.value.burst)
            val retained = view.dismissal()
            time.advance(BannerBurst(list).collapseAtMs)
            val second = assertNotNull(notices.state.value.burst)
            assertEquals(SECOND, second.sequence)
            assertEquals(first.lines, second.lines)
            assertFalse(retained())
            view.settleShell()
            assertFalse(retained())
            val fresh = view.dismissal()
            assertTrue(fresh())
            if (dismissEarlier) {
                notices.tap(notices.state.value.playback, NoticeTarget.DismissBurst(FIRST)) { error("No route") }
            }
            assertFalse(fresh())
            time.advance(NOW)
            assertNull(notices.state.value.burst)
            val dismissed = if (dismissEarlier) listOf(SECOND, FIRST) else listOf(SECOND)
            assertEquals(dismissed, time.director.state.value.viewState.player.dismissedNotices)
            checkShade(notices, dismissEarlier)
        }

    private fun checkPress(nextBatch: Boolean) {
        val batches = if (nextBatch) listOf(list, list) else listOf("$list, \"$NEXT\"")
        withBatches(batches) { view, notices, time ->
            val session = time.director
            val first = view.rows().single()
            assertEquals(TEXT, first.line())
            val point = first.boundsInRoot.center
            val down = SystemClock.uptimeMillis()

            assertTrue(view.sendPress(point, down, MotionEvent.ACTION_DOWN))
            time.advance(if (nextBatch) BannerBurst(list).collapseAtMs else NEXT_LINE_MS)
            view.settleShell()
            val sequence = if (nextBatch) SECOND else FIRST
            val active = notices.state.value
            assertEquals(sequence, assertNotNull(active.burst).sequence)
            val rows = view.rows()
            assertEquals(if (nextBatch) listOf(TEXT) else listOf(NEXT, TEXT), rows.map { it.line() })
            val under = rows.single { point in it.boundsInRoot }
            assertEquals(if (nextBatch) TEXT else NEXT, under.line())
            val dismissed = session.state.value.viewState.player.dismissedNotices
            assertTrue(dismissed.isEmpty())

            // A replaced batch detaches the old pointer target before UP.
            val handled = view.sendPress(point, down, MotionEvent.ACTION_UP)
            if (!nextBatch) assertTrue(handled)
            time.advance(NOW)
            assertEquals(dismissed, session.state.value.viewState.player.dismissedNotices)
            assertNotEquals(first.id, under.id)
            if (!nextBatch) assertEquals(first.id, rows.last().id)
            assertEquals(active.burst, notices.state.value.burst)
            assertEquals(active.shade, notices.state.value.shade)
            assertEquals(chat, session.state.value.director.focus)

            view.swipeNotice(point.x, point.y)
            view.settleShell()
            time.advance(NOW)
            assertEquals(listOf(sequence), session.state.value.viewState.player.dismissedNotices)
            assertNull(notices.state.value.burst)
            checkShade(notices, dismissed = !nextBatch)
        }
    }

    private fun ComposeView.sendPress(
        point: Offset,
        down: Long,
        action: Int,
    ): Boolean {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, point.x, point.y, NO_MODIFIERS)
        return try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
            settleShell()
        }
    }

    private fun checkShade(
        notices: SessionNotices,
        dismissed: Boolean,
    ) {
        val targets =
            notices.state.value.shade
                .flatten()
                .map { it.context }
                .filterIsInstance<NoticeTarget.DismissBurst>()
        val expected = if (dismissed) emptyList() else listOf(NoticeTarget.DismissBurst(FIRST))
        assertEquals(expected, targets)
    }

    private fun ComposeView.rows() = shellNodes().filter { SemanticsActions.OnClick in it.config }

    private fun SemanticsNode.line() = config[SemanticsProperties.Text].last().text

    private fun ComposeView.dismissal(): () -> Boolean {
        val row = rows().single()
        assertEquals(TEXT, row.line())
        return checkNotNull(row.config[SemanticsActions.OnClick].action)
    }

    private companion object {
        const val NO_MODIFIERS = 0
        const val TEXT = "Desk: Notice"
        const val NEXT = "Phone: Call"
        const val NEXT_LINE_MS = 350L
        const val NOW = 0L
        const val IMMEDIATE = 0
        const val FIRST = 1
        const val SECOND = 2
    }
}
