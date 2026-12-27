package studio.ui.phone

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class BurstHandoffTest {
    private val list = "\"$TEXT\""

    private fun consecutiveBatches(): NoticeProgram {
        val batch = Op.Sys(SysEvent("banners", mapOf("list" to list)))
        val ops = listOf(Op.Enter(chat), batch, batch, Op.Enter(group), Op.Say(sender, Body.Text("Later")))
        return NoticeProgram(ops, follow = true)
    }

    @Test
    fun identicalBatchesRequireAFreshDismissalBeforeTheNextFrame() = checkHandoff(dismissEarlier = false)

    @Test
    fun dismissingAnEarlierShadeRowCannotRearmTheCurrentBatch() = checkHandoff(dismissEarlier = true)

    private fun checkHandoff(dismissEarlier: Boolean) {
        val program = consecutiveBatches()
        val card = NoticeStyle<NoticeTarget>(noticeStyle(false).palette, {}, { it.preview })
        program.session().use { time ->
            val session = time.director
            val notices = SessionNotices(session, program.title, time.clock, time.scope)
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            time.advance(program.title.manifest.pacing.bubbleGapMs)
            val first = assertNotNull(notices.state.value.burst)
            assertEquals(FIRST, first.sequence)
            withShell({
                sessionAlerts(notices, card, BannerMotion(IMMEDIATE, true), "New") { error("Burst cannot navigate") }
            }) { view ->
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
                assertEquals(dismissed, session.state.value.viewState.player.dismissedNotices)
                checkShade(notices, dismissEarlier)
                assertEquals(chat, session.state.value.director.focus)
            }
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

    private fun ComposeView.dismissal(): () -> Boolean {
        val row = shellNodes().single { SemanticsActions.OnClick in it.config }
        assertEquals(TEXT, row.config[SemanticsProperties.Text].last().text)
        return checkNotNull(row.config[SemanticsActions.OnClick].action)
    }

    private companion object {
        const val TEXT = "Desk: Notice"
        const val NOW = 0L
        const val IMMEDIATE = 0
        const val FIRST = 1
        const val SECOND = 2
    }
}
