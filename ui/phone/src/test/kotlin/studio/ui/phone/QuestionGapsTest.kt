package studio.ui.phone

import android.os.Bundle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.script.model.Vocab
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.ui.phone.NoticePlayback.Companion.app
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where the question sheet still gets in his way, and where a refusal stands somewhere else than at the finger that asked. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Parts of the time it takes to read one line, and places on the glass.
internal class QuestionGapsTest : QuestionRig() {
    @Test
    fun theToolHeOpenedInTheChatIsNotIntroducedAfterwards() =
        phone { time, view ->
            assertFalse(view.sheet())
            view.tapShell(STRIP)
            assertTrue(WRONG in view.shellText())
            view.tapShell(CLOSE)
            view.pass(time, FRAMES_TO_READ * 2)
            assertFalse(view.sheet(), "he has had the tool in his hand already")
        }

    /** He looks for the answer in his own way, on the home or in another app. */
    @Test
    fun whoLeavesTheChatBeforeTheSheetComesIsNotInterruptedElsewhere() =
        phone { time, view ->
            val home = view.shellNodes().first { it.says("Home") && SemanticsActions.OnClick in it.config }
            assertTrue(home.config[SemanticsActions.OnClick].action?.invoke() == true)
            view.settleShell()
            view.pass(time, FRAMES_TO_READ * 2)
            assertFalse(view.sheet())
            view.bar()
        }

    /** The size of the letters is not among the changes the activity takes itself, so it is made anew. */
    @Test
    fun aSheetThatStoodThereStandsThereAgainAfterTheActivityWasMadeAnew() {
        val saved = Bundle()
        story().let { story ->
            story.session(story.asked()).use { time ->
                time.openChat()
                time.mount(story, save = saved) { view ->
                    view.pass(time, FRAMES_TO_READ * 2)
                    assertTrue(view.sheet())
                }
                time.advance(LONG_AGO)
                time.mount(story, restore = saved) { view ->
                    view.settleShell()
                    assertTrue(view.sheet(), "the line has been read long ago")
                }
            }
        }
    }

    /** A scene is read to its end before the phone comes back. Its words are gone from the screen when the question stands there. */
    @Test
    fun whatHeReadInASceneIsNotWaitedForOnceMore() {
        val scene = listOf(Op.Enter(OpContext.InScene), Op.Narrate(listOf(LINE)), Op.Ask(0))
        val story = NoticeProgram(scene, follow = true, vocab = Vocab(tools = mapOf(WORD to "search")))
        story.session(story.asked()).use { time ->
            time.director.intent(Intent.Unlock())
            while (time.director.state.value.director.revealed == 0) time.advance(FRAME_MS)
            val shown = time.nowMs
            while (time.director.state.value.director.mode != DirectorMode.IDLE) time.advance(FRAME_MS)
            assertTrue(time.nowMs - shown >= FRAMES_TO_READ * FRAME_MS, "he had ${time.nowMs - shown} ms")
            time.mount(story) { view ->
                assertFalse(LINE in view.shellText())
                assertTrue(view.sheet(), "he waits for a line that is gone")
            }
        }
    }

    @Test
    fun aThumbThatRestsAtTheEdgeDoesNotTakeTheRefusal() =
        opened { view ->
            val button = view.answer()
            val rest = Offset(EDGE, view.height - EDGE)
            view.touch(button.center, resting = rest)
            val hint = view.refusal().single()
            assertTrue(hint.top - button.center.y in 1f..NEAR, "$hint lies away from $button, at the thumb")
        }

    @Test
    fun theNextPressTakesTheRefusalAwayAlsoWhileAThumbRests() =
        opened { view ->
            view.touch(view.answer().center)
            assertEquals(1, view.refusal().size)
            view.touch(Offset(view.width / 2f, view.height / 2f), resting = Offset(EDGE, view.height - EDGE))
            assertTrue(view.refusal().isEmpty(), "the old refusal is still there")
        }

    @Test
    fun aRefusalOfAKeyDoesNotLieAtAnOldTouch() =
        opened { view ->
            view.touch(Offset(view.width / 2f, view.height - EDGE))
            view.settleShell(MORE_THAN_A_SECOND)
            view.tapShell(WRONG)
            val hint = view.refusal().single()
            assertTrue(hint.bottom <= view.answer().top, "$hint is not at the top, it lies where he touched before")
        }

    /** Who follows its notice finds the page of devices by itself. It waits like a sheet, and a screen reader takes the bar. */
    @Test
    fun aPageThatComesByItselfWaitsAndUnderAScreenReaderTheBarLeadsToIt() {
        byItsNotice { time, view ->
            assertFalse(WRONG in view.shellText())
            view.pass(time, FRAMES_TO_READ * 2)
            assertTrue(WRONG in view.shellText())
            view.tapShell(CLOSE)
            view.pass(time, FRAMES_TO_READ * 2)
            assertFalse(WRONG in view.shellText())
        }
        screenReader()
        byItsNotice { time, view ->
            view.pass(time, FRAMES_TO_READ * 2)
            assertFalse(WRONG in view.shellText())
            view.bar()
            view.tapShell("Where your account is open")
            assertTrue(WRONG in view.shellText())
        }
    }
}
