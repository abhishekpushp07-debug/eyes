package studio.ui.phone.lock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.words.P72Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback
import studio.ui.phone.NoticeProgram
import studio.ui.phone.OpeningSlot
import studio.ui.phone.lockStyle
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.settleShell
import studio.ui.phone.shellNodes
import studio.ui.phone.shellText
import studio.ui.phone.withShell
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A run that is really left alone for two days. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RoadTest {
    private val room = NoticePlayback.chat
    private val first = Op.Say(NoticePlayback.sender, Body.Text(ASKED), StoryInstant(NOW))
    private val program = NoticeProgram(listOf(Op.Enter(room), first), follow = true)

    @Test
    fun hisOwnRoadLiesThereAndHeGoesOnWhereHeWas() =
        program.session().use { time ->
            val session = time.director
            val notices = SessionNotices(session, program.title, time.clock, time.scope)
            time.advanceUntilIdle()
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .last(),
                ),
            )
            time.advanceUntilIdle()
            session.intent(Intent.Pause)
            time.advance(NOTHING)
            val left = session.state.value.director.revealed
            time.advance(TWO_DAYS)
            session.intent(Intent.Resume)
            time.advanceUntilIdle()
            val road = session.road(program.title, null)
            withShell({ notices.Lock(road) }) { view ->
                time.advanceUntilIdle()
                view.settleShell()
                val line = view.shellNodes().single { node -> node.texts().any { it == LINE } }
                assertTrue(line.config[SemanticsActions.OnClick].action?.invoke() == true)
                view.settleShell()
                assertTrue(ASKED in view.shellText(), "${view.shellText()}")
                view.swipeUp(Offset(view.width / HALF, view.height / HALF))
                time.advanceUntilIdle()
                view.settleShell()
                assertTrue(view.shellText().isEmpty())
            }
            assertNull(notices.state.value.recap)
            assertEquals(left, session.state.value.director.revealed)
            assertEquals(room, session.state.value.director.focus)
        }

    /** The usual return: the app was gone long before he came back. */
    @Test
    fun whoseAppWasClosedMeanwhileFindsHisRoadToo() =
        OpeningSlot(program.title, program.episode).use { slot ->
            val time = slot.timer
            val left = slot.open()
            left.intent(Intent.Unlock())
            left.intent(Intent.Focus(room))
            time.advanceUntilIdle()
            slot.flush(left)
            slot.release(left)
            time.setEpochMs(time.clock.epochMs() + TWO_DAYS)
            val back = slot.open()
            val notices = SessionNotices(back, program.title, time.clock, time.scope)
            time.advanceUntilIdle()
            val road = back.road(program.title, null)
            withShell({ notices.Lock(road) }) { view ->
                time.advanceUntilIdle()
                view.settleShell()
                assertTrue(LINE in view.shellText(), "${view.shellText()}")
            }
            slot.release(back)
        }

    private fun SemanticsNode.texts() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    @Composable
    private fun SessionNotices.Lock(road: Road) {
        val frame = state.collectAsState().value
        val style =
            remember {
                val sample = lockStyle(true)
                val card = NoticeStyle<NoticeTarget>(sample.card.palette, {}, { it.preview })
                LockStyle(card, sample.heading, sample.insertionMs, sample.wallpaper)
            }
        CompositionLocalProvider(LocalStudioLexicon provides lexicon, LocalRoad provides road) {
            StudioTheme(reduceMotion = true) {
                frame.recap?.let { recapSurface(it, style, "") { leaveRecap(frame.playback) } }
            }
        }
    }

    private companion object {
        val lexicon = Words.of("en")
        val LINE = lexicon.text(P72Words.PREVIOUSLY)
        const val ASKED = "Who is there?"
        const val NOW = 9_000L
        const val NOTHING = 0L
        const val TWO_DAYS = 172_800_000L
        const val HALF = 2f
    }
}
