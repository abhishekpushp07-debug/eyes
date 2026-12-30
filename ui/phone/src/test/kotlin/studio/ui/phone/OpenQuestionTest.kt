package studio.ui.phone

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.acceptsAppAnswer
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.phone.shell.rememberAsked
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What a page hears of the open question. It draws a frame that the story may have left behind already (decision 168). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // One question, counted from nought.
internal class OpenQuestionTest {
    private val wrong = Target.App(AppId("chat"))

    @Test
    fun aQuestionThatTakesLessAfterAWrongAnswerSaysSoAtOnce() {
        val story = NoticeProgram(listOf(Op.Enter(OpContext.InScene), Op.Ask(0)), follow = false)
        val options =
            listOf(
                OptionDef("Wrong", result = ChoiceResult.WRONG, targets = listOf(wrong)),
                OptionDef("Right", targets = listOf(Target.Text("brass"))),
            )
        val ask = InteractionDef(Presentation.TOOL, "search", Resolution.RETRY, "Which?", null, options)
        story.session(EpisodePack(story.episode.header, story.episode.ops, listOf(ask))).use { time ->
            val session = time.director
            session.intent(Intent.Unlock())
            time.advanceUntilIdle()
            var frame by mutableStateOf(session.state.value)
            var takesApps: Boolean? = null
            withShell({
                takesApps = session.rememberAsked(frame) { now -> true.takeIf { acceptsAppAnswer(now) } }
            }) { view ->
                assertEquals(true, takesApps)
                session.intent(Intent.Play(Input.Submit(0, wrong)))
                time.advanceUntilIdle()
                val less = session.state.value
                assertNotNull(less.decisionContext, "the question is still open")
                session.intent(Intent.Pause)
                time.advanceUntilIdle()
                assertNotEquals(less, session.state.value)
                frame = less
                view.settleShell()
                assertNull(takesApps)
            }
        }
    }
}
