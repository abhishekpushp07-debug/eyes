package studio.engine.social

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.query.isSilent
import studio.engine.query.submitAnswer
import studio.engine.query.takesSilence
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.vm.ToolKinds
import studio.engine.vm.saysNothing
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Nothing
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Decision 141: he says nothing with a button, or the clock says it for him. Whatever the tool is, silence is heard. */
@Suppress("MagicNumber")
internal class SilenceTest {
    private val here = OpContext.InThread(talk)
    private val tools =
        with(ToolKinds) {
            argued + counted + roaming + quiet + inRoom +
                setOf("devices", "field", "search")
        }

    private fun evening(
        present: Presentation,
        tool: String?,
        clock: Boolean = false,
        right: Boolean = true,
        silence: Target = Nothing,
    ): EpisodePack {
        val results = listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG).run { if (right) this else reversed() }
        val options =
            listOf(silence, Target.Thread(pond)).zip(results) { target, result ->
                OptionDef("$target", result = result, targets = listOf(target))
            }
        val resolve = if (clock) Resolution.COMMIT else Resolution.RETRY
        val asked = InteractionDef(present, tool, resolve, "What do you say?", null, options)
        val fields = if (clock) mapOf("deadline" to JsonPrimitive(10), "onTimeout" to JsonPrimitive(0)) else emptyMap()
        val ops = listOf(Op.Enter(here), say("Well?", day(1, 20)), Op.Ask(0), Op.Lock("Night", true))
        val told = pack(1, ops)
        return EpisodePack(told.header, ops, listOf(asked), direction = mapOf("choice.2" to JsonObject(fields)))
    }

    /** The question stands there, and hardly a moment of its time is gone. */
    private fun EpisodePack.asked(
        policy: TimePolicy = TimePolicy.Standard,
        act: (SessionClock) -> Unit,
    ) = (villageTitle to this).sessionClock().use { time ->
        time.director.setTimePolicy(policy)
        for (one in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(here))) {
            time.director.intent(one)
            time.advance(100)
        }
        assertEquals(0, assertNotNull(time.director.state.value.interaction).index)
        act(time)
    }

    /** Hands silence in as the button does, and says whether the story took it. */
    private fun SessionClock.silent(): Boolean {
        val taken = director.submitAnswer(director.state.value, Input.Submit(0, Nothing)) {}
        advanceUntilIdle()
        return taken
    }

    @Test
    fun everyToolThatTheLineOverThePhoneAsksForTakesIt() {
        val own = ToolKinds.inRoom + setOf("case", "envelope", "field")
        for (tool in tools) {
            evening(Presentation.TOOL, tool).asked { time ->
                val open = time.director.takesSilence(time.director.state.value)
                assertEquals(tool !in own, open, tool)
                assertEquals(open, time.silent(), tool)
                assertEquals(open, time.director.state.value.interaction == null, tool)
            }
        }
    }

    @Test
    fun anActTakesItToo() =
        evening(Presentation.ACTION, null).asked { time ->
            assertTrue(time.director.takesSilence(time.director.state.value))
            assertTrue(time.silent())
        }

    /** The clock says it. A button beside it would be the same answer twice. */
    @Test
    fun whereAClockRunsThereIsNoButton() =
        evening(Presentation.TOOL, "search", clock = true).asked { time ->
            assertFalse(time.director.takesSilence(time.director.state.value))
            assertFalse(time.silent())
        }

    /** Whoever listens to the screen has no clock at first. He would wait for ever for it to say that he says nothing. */
    @Test
    fun whoeverTurnedTheClockOffHasTheButton() =
        evening(Presentation.TOOL, "search", clock = true).asked(TimePolicy.Untimed) { time ->
            assertTrue(time.director.takesSilence(time.director.state.value))
            assertTrue(time.silent())
        }

    /** The bar stays as it is, and the word is gone: nobody errs twice in the same way. */
    @Test
    fun aWrongSilenceIsNotOfferedTwice() =
        evening(Presentation.TOOL, "search", right = false).asked { time ->
            assertTrue(time.silent())
            val now = time.director.state.value
            assertTrue(now.isSilent(0))
            assertFalse(time.director.takesSilence(now))
        }

    /** Else the line over the phone would lie open at every question and promise a way that leads nowhere. */
    @Test
    fun whereSilenceIsNoOptionThereIsNoButton() =
        evening(Presentation.TOOL, "search", silence = Target.Thread(talk)).asked { time ->
            assertFalse(
                time.director.state.value
                    .isSilent(0),
            )
            assertFalse(time.director.takesSilence(time.director.state.value))
            assertFalse(time.silent())
        }

    @Test
    fun aCardHasItsOwnButtons() {
        val own = listOf(Presentation.CARD, Presentation.DIALOG, Presentation.REPLY, Presentation.PROOF)
        assertEquals(emptyList(), own.filter { evening(it, null).saysNothing(0) })
    }
}
