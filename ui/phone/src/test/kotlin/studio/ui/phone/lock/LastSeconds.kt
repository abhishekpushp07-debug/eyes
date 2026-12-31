package studio.ui.phone.lock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.PacingProfile
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback
import studio.ui.phone.glass.Glass
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.lockStyle
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.settleShell
import studio.ui.phone.shell.PhoneSession
import studio.ui.phone.withShell
import kotlin.test.assertTrue

private const val NOW = 0L
private const val TICK = 10L
private const val PATIENCE = 10_000L
private const val SETTLED = 10

/** Two messages and the lock. [begun] is called while the second is still to come, and [rests] while the app sleeps then, [check] when it stands there and he may read it. */
internal fun lastSeconds(
    page: @Composable (TitleSession) -> Unit,
    begun: (ComposeView) -> Unit = {},
    rests: ((ComposeView) -> Unit)? = null,
    check: (ComposeView, VirtualDirector<TitleSession, SessionState>) -> Unit,
) {
    val said = listOf("Before", "Last").map { Op.Say(NoticePlayback.sender, Body.Text(it)) }
    NoticePlayback(listOf(Op.Enter(NoticePlayback.chat)) + said, ending = true).use { fixture ->
        fixture.session().use { time ->
            val session = time.director
            time.advance(PacingProfile().run { bubbleGapMs + minTypingMs })
            val sample = lockStyle(false)
            val card = NoticeStyle<Unit>(sample.card.palette, {}, { it.preview })
            val style = LockStyle(card, sample.heading, sample.insertionMs, sample.wallpaper)
            val ending = EndingPresentation(style, "Phone", "Continue", SleepWake(true))
            val glass = Glass(session)
            withShell({
                CompositionLocalProvider(LocalGlass provides glass) {
                    sessionEnding(PhoneSession(session), ending, {}, {}) { page(session) }
                }
            }) { view ->
                session.intent(
                    Intent.Unlock(
                        session.state.value.director.notices
                            .single(),
                    ),
                )
                time.advance(NOW)
                view.settleShell()
                begun(view)
                view.settleShell()
                if (rests != null) time.rest(view, rests)
                val limit = time.nowMs + PATIENCE
                while (!session.state.value.view.ended && time.nowMs < limit) time.advance(TICK)
                assertTrue(session.state.value.let { it.view.ended && it.director.ending == null })
                view.settleShell(SETTLED)
                check(view, time)
            }
        }
    }
}

private fun VirtualDirector<TitleSession, SessionState>.rest(
    view: ComposeView,
    rests: (ComposeView) -> Unit,
) {
    for (intent in listOf(Intent.Pause, Intent.Resume)) {
        director.intent(intent)
        advance(NOW)
        view.settleShell()
        if (intent == Intent.Pause) rests(view)
    }
}
