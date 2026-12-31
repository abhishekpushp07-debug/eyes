package studio.surfaces

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What he is about to give stays in his hand, whatever the story publishes meanwhile, and counts as the story stands when he lets
 * go of it. A question that has moved on tells him so.
 */
@Suppress("MagicNumber") // Sizes of the letters and moments of one evening.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AnswerInHandTest {
    @Test
    fun thePhoneGoesOnAskingWhetherHeMeansIt() =
        inTheRoom(heavy, plain) {
            press("Stop")
            publish()
            press(CONFIRM)
            answer()
            assertEquals(1, asked, "The story has not heard his yes")
        }

    /** His finger is faster than the next picture. */
    @Test
    fun aPaperLaidOnAPageThatIsAMomentOldCounts() =
        inTheRoom(paperQuestion(vanLine), plain) {
            takeTheVan()
            val lay = button(LAY)
            publish()
            lay.activate()
            answer()
            assertEquals(listOf("D-1"), marks)
        }

    /** He may lay a paper beside every question, and here the question is answered while his paper lies before the bench. */
    @Test
    fun whatTheStoryDoesInTheQuietTakesNoPaperBack() =
        inTheRoom(window(closes = NEVER), plain, plain) {
            layTheVan()
            hearing.choose(FIRST)
            assertEquals(2, asked)
            answer()
            assertEquals(listOf("D-1"), marks)
            assertFalse(PASSED in labels())
        }

    @Test
    fun aPaperForAQuestionThatHasPassedIsRefusedAloud() =
        inTheRoom(window(closes = 2), plain, plain) {
            layTheVan()
            hearing.choose(FIRST)
            answer()
            assertEquals(emptyList(), marks)
            assertTrue(PASSED in labels(), "Nobody told him: ${labels()}")
            assertTrue(screen.nodes().any { it.label == GATE_BOOK && it.clickable }, "It is his paper again")
        }

    /** The question went by between the last picture and his finger. The next one must not get his paper. */
    @Test
    fun aPaperIsNeverPutToAQuestionHeHasNotSeen() =
        inTheRoom(paperQuestion(vanLine), paperQuestion(vanLine), plain) {
            takeTheVan()
            val lay = button(LAY)
            hearing.play(Target.Against(atHome, vanLine))
            lay.activate()
            answer()
            assertEquals(1, asked)
            assertEquals(listOf("D-1"), marks, "Laid once by somebody else")
            assertTrue(PASSED in labels(), "Nobody told him: ${labels()}")
        }

    @Test
    fun aWordForAQuestionThatHasPassedIsRefusedAloud() =
        inTheRoom(plain, plain) {
            val stop = button("Stop")
            hearing.choose(FIRST)
            stop.activate()
            answer()
            assertEquals(1, asked, "The next question waits for a word of its own")
            assertTrue(PASSED in labels(), "Nobody told him: ${labels()}")
        }

    @Test
    fun aFingerThatTapsTwiceIsNotTooLate() =
        inTheRoom(plain, plain) {
            val stop = button("Stop")
            stop.activate()
            stop.activate()
            answer()
            assertEquals(1, asked)
            assertFalse(PASSED in labels())
        }

    /** The word under his thumb while the witness draws breath. */
    @Test
    fun hisObjectionStopsTheAnswerWhateverWasPublished() =
        inTheRoom(objection, plain) {
            screen.advance(BREATH)
            val word = button(words("hearing.breath.object"))
            hearing.session.intent(Intent.Play(Input.Hint(FIRST)))
            hearing.settle()
            assertEquals(1, hearing.state.interaction?.hints, "The story has a new picture of the same question")
            word.activate()
            answer()
            assertEquals(1, asked, "She was not stopped")
        }

    /** Whoever goes through his phone moves the story's picture with every step. */
    @Test
    fun aMessageHeFetchesComesBackInHisHand() {
        val chat =
            listOf(Op.Enter(OpContext.InThread(ownChat)), Op.Say(nell, Body.Text(SAID)), Op.Enter(OpContext.InScene))
        inTheRoom(paperQuestion(vanLine), talk = chat + testimony) {
            press(words("hearing.table.all"))
            publish()
            assertEquals(true, attach?.invoke(Target.Message(ownChat, SAID)))
            assertTrue(LAY in labels() && SAID in labels(), "${labels()}")
        }
    }

    /** After three misses the answers stand there in words, and one of them is his. */
    @Test
    fun whatIsOfferedAfterThreeMissesIsTaken() =
        inTheRoom(paperQuestion(vanLine), plain) {
            repeat(MISSES) {
                assertFalse(OFFER in labels())
                press(TICKET)
                press(LAY)
                answer()
            }
            press(OFFER)
            answer()
            assertEquals(1, asked, "${labels()}")
            assertEquals(listOf("D-1"), marks)
        }

    private fun RoomHands.takeTheVan() {
        press(GATE_BOOK)
        press("21:12, in, one van")
    }

    private fun RoomHands.layTheVan() {
        takeTheVan()
        press(LAY)
        val _ = screen.initialNodes()
    }

    private companion object {
        const val FIRST = 0
        const val NEVER = 9
        const val MISSES = 3
        const val BREATH = 1_200L
        const val SAID = "I had the keys on Tuesday."
        val CONFIRM = words(LexKeys.DECISION_CONFIRM)
        val PASSED = words("hearing.bench.passed")
        val OFFER = "$atHome $vanLine"
        val plain = HearingQuestion(plainQuestion())
        val heavy = HearingQuestion(plainQuestion(), note = JsonObject(mapOf("weight" to JsonPrimitive("heavy"))))

        fun window(closes: Int) =
            with(paperQuestion(vanLine)) { HearingQuestion(def, Sitting.MoveKind.EXHIBIT, note, closes = closes) }

        val objection: HearingQuestion =
            HearingQuestion(
                InteractionDef(
                    Presentation.TOOL,
                    "objection",
                    Resolution.COMMIT,
                    "Do you let her answer?",
                    null,
                    listOf(OptionDef("Object", result = ChoiceResult.RIGHT), OptionDef("Let her")),
                ),
                Sitting.MoveKind.OBJECTION,
                JsonObject(mapOf("onTimeout" to JsonPrimitive(1), "hints" to JsonArray(listOf(JsonPrimitive("Now."))))),
            )
    }
}
