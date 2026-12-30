package studio.ui.phone

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.call
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Somebody on the line asks him to look at something. The phone and the session are real, the room and the tool are not. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class CallErrandTest {
    private val chat = NoticePlayback.chat
    private val jo = NoticePlayback.sender
    private val ring = Op.Sys(SysEvent("call.incoming", mapOf("kind" to "voice", "who" to "Jo Carter")))
    private val end = Op.Sys(SysEvent("call.ended", mapOf("who" to "Jo Carter", "dur" to "0 min 20 sec")))
    private val ask = Op.Ask(NoticePlayback.LOOK)
    private val asks = listOf(Op.Enter(joLine), Op.Say(jo, Body.Text("Look at the tape.")), ask)
    private val rest =
        listOf(Op.Say(jo, Body.Text("Thank you.")), end, Op.Enter(chat), Op.Say(jo, Body.Text("Good night")))

    @Test
    fun heLooksWhileSheWaitsAndTheCallComesBackByItself() =
        asked {
            assertTrue(LOOK in view.readAloud())
            val before = story()
            tapChip(LOOK)
            assertEquals(before, story(), "The story knows nothing of it")
            assertEquals(joLine, state.director.focus, "He is still on the line")
            assertEquals(emptyList(), shown())
            val aloud = view.readAloud()
            assertTrue(TAPE_STOPS in aloud, "$aloud")
            assertNotNull(chip(), "The chip keeps the call")
            pass(A_MINUTE_MS)
            assertFalse(looks.last())
            tapChip(TAPE_STOPS)
            assertEquals(listOf(CALL_ROOM), shown())
            assertFalse(TAPE_STOPS in view.shellText())
            until { state.call == CallState.Idle }
            settle()
            assertEquals(listOf(OPEN_CHAT), shown(), "The phone is where he left it")
        }

    /** Had the phone told of its page for one moment only, she would have stopped and the tool would have gone again. */
    @Test
    fun heNeverLeavesTheLineForWhatHeLooksAt() =
        asked {
            assertEquals(setOf(joLine), places { tapChip(LOOK) })
            assertTrue(TAPE_STOPS in view.readAloud())
        }

    /** Back belongs to the call, and not to a page that nobody sees. An answer is said on the line, so then he is there. */
    @Test
    fun aCallThatHeMadeSmallHimselfStaysSmallUntilHeAnswers() =
        asked {
            press()
            assertFalse(looks.last(), "${view.shellText()}")
            tapWord(TOOL)
            pass(A_MINUTE_MS)
            assertFalse(looks.last())
            assertIs<CallState.Connected>(state.call)
            assertNotNull(chip())
            tapChip(TAPE_STOPS)
            assertEquals(listOf(CALL_ROOM), shown())
            assertIs<CallState.Connected>(state.call)
        }

    /** He looks at the call for a moment. The tool lies underneath as he left it, and Back goes there too. */
    @Test
    fun heGoesBackAndForthAndNothingIsLost() =
        asked {
            val before = story()
            tapChip(LOOK)
            tapChip("$TAPE_MARK 0")
            assertNotNull(chip("$TAPE_MARK 1"))
            tapChip()
            assertEquals(listOf(CALL_ROOM), shown())
            assertFalse(TAPE_STOPS in view.readAloud())
            tapChip(LOOK)
            assertNotNull(chip("$TAPE_MARK 1"), "${view.shellText()}")
            tapChip()
            press()
            assertFalse(looks.last())
            assertNotNull(chip("$TAPE_MARK 1"))
            assertEquals(before, story())
        }

    /** A tape without a sound does not hear that the call has come back to the front (decision 139). */
    @Test
    fun whatRunsInTheToolRestsWhileTheCallStandsInFront() =
        asked {
            tapChip(LOOK)
            assertTrue(TAPE_RUNS in view.shellText())
            tapChip()
            assertEquals(listOf(CALL_ROOM), shown())
            assertFalse(TAPE_RUNS in view.shellText(), "It runs on behind the call")
            press()
            assertFalse(TAPE_RUNS in view.shellText(), "Nobody has touched it")
        }

    /** The same for what runs in an app, such as a silent film in the feed. */
    @Test
    fun whatRunsInAnAppRestsWhileTheCallStandsInFront() =
        asked {
            tapChip(LOOK)
            press()
            tapChip(REEL)
            assertTrue(REEL_RUNS in view.shellText())
            tapChip()
            assertEquals(listOf(CALL_ROOM), shown())
            press()
            assertEquals(listOf(OPEN_CHAT), shown())
            assertFalse(REEL_RUNS in view.shellText(), "Nobody has touched it")
        }

    /** He puts the tool away and walks through his phone. The question is still hers, and so is the call. */
    @Test
    fun whoeverPutsTheToolAwayIsStillOnHisErrand() =
        asked {
            tapChip(LOOK)
            press()
            assertEquals(listOf(OPEN_CHAT), shown())
            assertEquals(joLine, state.director.focus)
            tapChip(BAR)
            tapWord(TOOL)
            tapChip(TAPE_STOPS)
            assertEquals(listOf(CALL_ROOM), shown())
        }

    /** He puts the tool away and stands in his chat. The story must not hear of that page, not for one moment. */
    @Test
    fun heNeverLeavesTheLineForThePageBehindTheTool() =
        asked {
            tapChip(LOOK)
            assertEquals(setOf(joLine), places { press() })
            assertEquals(listOf(OPEN_CHAT), shown())
        }

    /** He puts the tool away and then the phone. The page underneath wakes up, and he is on the line all the same. */
    @Test
    fun aPhoneThatWasPutAwayDuringHisErrandWakesUpOnTheLine() =
        asked {
            tapChip(LOOK)
            press()
            activity.pause().stop()
            settle()
            activity.start().resume()
            settle()
            assertEquals(joLine, state.director.focus)
            assertFalse(looks.last())
        }

    /** He came back to the call by himself. It stays in front of him, whatever the story publishes meanwhile. */
    @Test
    fun aCallThatHeCameBackToStaysOpen() =
        asked {
            tapChip(LOOK)
            tapChip()
            owner.intent(Intent.SetPace(Pace.FAST))
            settle()
            assertEquals(Pace.FAST, state.director.pace)
            assertEquals(listOf(CALL_ROOM), shown())
        }

    @Test
    fun whenTheTimeOfTheQuestionIsOverTheCallComesBackToo() {
        val at = story.indexOf(ask)
        val clock = JsonObject(mapOf("deadline" to JsonPrimitive(SECONDS), "onTimeout" to JsonPrimitive(0)))
        asked(mapOf("choice.$at" to clock)) {
            tapChip(LOOK)
            assertFalse(looks.last())
            until { state.interaction == null }
            settle()
            assertEquals(listOf(CALL_ROOM), shown())
        }
    }

    /** She has something to say when he is wrong. She says it to him, and he may look again. */
    @Test
    fun aWrongAnswerIsAnsweredOnTheLine() =
        asked {
            tapChip(LOOK)
            tapChip(TAPE_WRONG)
            assertEquals(listOf(CALL_ROOM), shown())
            until { chip(LOOK) != null && state.director.mode == DirectorMode.IDLE }
            tapChip(LOOK)
            tapChip(TAPE_STOPS)
            assertEquals(listOf(CALL_ROOM), shown())
            until { state.call == CallState.Idle }
        }

    @Test
    fun onALockedPhoneTheToolWaitsBehindTheLock() =
        asked(locked = true) {
            tapChip(LOOK)
            assertFalse(looks.last())
            assertFalse(TAPE_STOPS in view.shellText())
            owner.intent(Intent.Unlock())
            settle()
            assertTrue(TAPE_STOPS in view.readAloud(), "${view.readAloud()}")
            tapChip(TAPE_STOPS)
            assertEquals(listOf(CALL_ROOM), shown())
        }

    /** A button of the phone itself, which says what is written on it. */
    private fun CallScene.tapWord(word: String) {
        val button =
            view.shellNodes().first { node ->
                val written = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                SemanticsActions.OnClick in node.config && written.any { it.text == word }
            }
        assertEquals(true, button.config[SemanticsActions.OnClick].action?.invoke())
        settle()
    }

    private val story = listOf(Op.Enter(chat), Op.Say(jo, Body.Text("Pick up")), ring) + asks + rest

    private fun asked(
        direction: Map<String, JsonObject> = emptyMap(),
        locked: Boolean = false,
        play: CallScene.() -> Unit,
    ) {
        // Nobody reads a chat on a locked phone, and the story would wait for him.
        val ops = if (locked) story.filterIndexed { index, _ -> index != SECOND } else story
        withCall(ops, locked, direction = direction) {
            untilCall()
            owner.intent(Intent.Focus(joLine))
            // Nobody answers her in the middle of her sentence.
            until { state.interaction != null && state.director.mode == DirectorMode.IDLE }
            settle()
            assertEquals(listOf(CALL_ROOM), shown())
            play()
        }
    }

    private companion object {
        const val LOOK = "TAPE: Where does it stop?"
        const val TOOL = "TAPE"
        const val BAR = "TAPE · Where does it stop?"
        const val SECONDS = 40
        const val SECOND = 1
    }
}
