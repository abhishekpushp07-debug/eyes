package studio.ui.phone

import androidx.compose.runtime.SideEffect
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import studio.ui.phone.shell.Yes
import studio.ui.phone.shell.rememberYes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What becomes of his yes between his finger and the story. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OpenQuestionTest {
    private val heard = mutableListOf<SessionState>()

    /** The story runs on its own thread. Something new came while he pressed, and his yes goes to the story as it stands then. */
    @Test
    fun aYesThatIsOvertakenGoesToTheNextMoment() =
        asked { run, yes ->
            yes { now ->
                heard += now
                if (heard.size == ONCE) {
                    run.director.intent(Intent.SetPace(Pace.INSTANT))
                    run.advanceUntilIdle()
                }
                run.director.state.value === now
            }
            run.advanceUntilIdle()
            assertEquals(run.director.state.value, heard.last())
            assertEquals(ONCE + ONCE, heard.size, "Once too early, and once again")
        }

    /** He has begun the evening anew. The same question comes again, and it waits for an answer of its own. */
    @Test
    fun aYesFromBeforeTheNewStartAnswersNothing() =
        asked { run, yes ->
            val owner = run.director
            val before = owner.state.value.playback
            owner.intent(Intent.Pause)
            run.advanceUntilIdle()
            yes { heard.add(it) }
            owner.intent(Intent.Route("title", null, before))
            owner.intent(Intent.RestartEpisode)
            owner.intent(Intent.Unlock())
            run.advanceUntilIdle()
            assertNotEquals(before, owner.state.value.playback)
            assertTrue(owner.state.value.stillAsks(FIRST))
            assertNotNull(owner.state.value.decisionContext, "The story listens again")
            assertEquals(emptyList(), heard)
        }

    private fun asked(play: (VirtualDirector<TitleSession, SessionState>, Yes) -> Unit) =
        NoticeProgram(listOf(Op.Enter(OpContext.InScene), Op.Ask(FIRST)), follow = false).session().use { run ->
            run.advance(NOW)
            run.director.intent(Intent.Unlock())
            run.advanceUntilIdle()
            var yes: Yes? = null
            withShell({
                val way = run.director.rememberYes(run.director.state.value.playback, FIRST)
                SideEffect { yes = way }
            }) { play(run, assertNotNull(yes)) }
        }

    private companion object {
        const val NOW = 0L
        const val FIRST = 0
        const val ONCE = 1
    }
}
