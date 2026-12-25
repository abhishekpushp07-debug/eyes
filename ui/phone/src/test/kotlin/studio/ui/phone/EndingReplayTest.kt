package studio.ui.phone

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.PacingProfile
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.lock.EndingPresentation
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.lock.SleepWake
import studio.ui.phone.lock.sessionEnding
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.shell.PhoneSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EndingReplayTest {
    @Test
    fun savedContinuationCannotReturnFromAnIdenticalReplacementPlayback() {
        val script = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Sample")))
        NoticePlayback(script, ending = true).use { example ->
            example.session().use { time ->
                val actor = time.director
                val cues = mutableListOf<EndingStage>()
                val returns = mutableListOf<Long>()
                val display = presentation()
                val previous = finish(time)
                val phone = PhoneSession(actor)
                withShell({
                    sessionEnding(phone, display, cues::add, { returns.add(actor.state.value.playback) }) {}
                }) { view ->
                    val stale = view.continuation()
                    assertEquals(stages, cues)
                    // Complete the replay before giving Compose another frame.
                    actor.intent(Intent.StartEpisode(EPISODE))
                    val replacement = finish(time)
                    assertTrue(replacement.playback > previous.playback)
                    assertEquals(previous.director.ending, replacement.director.ending)
                    // The old button remains attached for this last frame.
                    assertTrue(stale())
                    assertTrue(returns.isEmpty())
                    view.settleShell()
                    assertTrue(LABEL !in view.shellText())
                    val current = view.continuation()
                    assertEquals(stages + stages, cues)
                    assertTrue(returns.isEmpty())
                    assertTrue(current())
                    assertEquals(listOf(replacement.playback), returns)
                    assertSame(replacement, actor.state.value)
                }
            }
        }
    }

    private fun finish(time: VirtualDirector<TitleSession, SessionState>): SessionState {
        // This short message uses the minimum typing time. FREE playback would pass the ending if drained.
        time.advance(firstNoticeMs)
        val actor = time.director
        val notice =
            actor.state.value.director.notices
                .single()
        actor.intent(Intent.Unlock(notice))
        time.advanceUntilIdle()
        return actor.state.value.also { assertEquals(SessionStatus.EPISODE_ENDED, it.status) }
    }

    private fun ComposeView.continuation(): () -> Boolean {
        settleShell(END_FRAMES)
        assertTrue(LABEL in shellText())
        return shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }.single()
    }

    private fun presentation(): EndingPresentation {
        val base = lockStyle(false)
        val notice = NoticeStyle<Unit>(base.card.palette, {}, { it.preview })
        val style = LockStyle(notice, base.heading, base.insertionMs, base.wallpaper)
        return EndingPresentation(style, "Phone", LABEL, SleepWake(false))
    }

    private companion object {
        const val EPISODE = 1
        val firstNoticeMs = PacingProfile().run { bubbleGapMs + minTypingMs }
        const val END_FRAMES = 320
        const val LABEL = "Continue"
        val stages = listOf(EndingStage.SLEEP, EndingStage.HELD)
    }
}
