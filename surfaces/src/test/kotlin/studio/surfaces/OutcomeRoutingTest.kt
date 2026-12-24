package studio.surfaces

import org.junit.Test
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.surfaces.card.outcomeOrigin
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class OutcomeRoutingTest {
    @Test
    fun onlyThePublishedPromptCanRouteToItsThreadAppOrScene() {
        for (place in Place.entries) {
            ToolSession { fixture(it, place) }.use { phone ->
                val frame = phone.state
                val prompt = assertNotNull(frame.interaction)
                val context = (phone.pack.ops.first() as Op.Enter).context
                assertEquals(context, frame.outcomeOrigin(prompt))
                assertNull(frame.outcomeOrigin(prompt.copy(index = prompt.index.inc())))
                assertNull(frame.copy(director = frame.director.copy(locked = true)).outcomeOrigin(prompt))
                val busy = frame.director.copy(mode = DirectorMode.REVEALING)
                assertNull(frame.copy(director = busy).outcomeOrigin(prompt))
            }
        }
    }

    @Test
    fun theOptionalQuestionKeepsItsOwnThreadWhileAnotherSendIsWaiting() {
        ToolSession().use { phone ->
            phone.reachOptional()
            val frame = phone.state
            val prompt = assertNotNull(frame.interaction)
            val waiting = assertNotNull(frame.director.ready).context
            assertNotEquals(waiting, prompt.context)
            assertEquals(prompt.context, frame.outcomeOrigin(prompt))
            phone.session.intent(Intent.Focus(null))
            phone.time.advanceUntilIdle()
            assertEquals(DirectorMode.WAITING_FOCUS, phone.state.director.mode)
            assertEquals(prompt.context, phone.state.outcomeOrigin(prompt))
            assertNull(phone.state.outcomeOrigin(prompt.copy(context = waiting)))
            phone.verify()
        }
    }

    private fun ToolSession.reachOptional() {
        repeat(PREFIX_LIMIT) {
            if (state.interaction?.present == Presentation.ACTION) return
            if (state.director.ready != null) {
                play(Input.Send)
            } else {
                val next = choice.options.indexOfFirst { it.result == ChoiceResult.RIGHT }
                play(Input.Choose(index, next))
            }
        }
        error("No optional action in the opening")
    }

    @Test
    fun retryOnlyReturnsAfterBothNarrationRowsHaveBeenRevealed() {
        ToolSession { fixture(it, Place.APP) }.use { phone ->
            val first = assertNotNull(phone.state.interaction)
            val origin = assertNotNull(phone.state.outcomeOrigin(first))
            val before = phone.state.view.revealed
            var ready = false
            phone.time.observe(phone.session.state) { frame ->
                val retry = frame.interaction
                if (retry != null && retry.options.first().tried && frame.outcomeOrigin(retry) != null) {
                    assertEquals(before + ROWS, frame.view.revealed)
                    val rows = frame.view.items(origin).toList()
                    assertEquals(ROWS, rows.size)
                    assertEquals("First", (rows.first() as Item.PlayerAction).label)
                    val lines = rows.filterIsInstance<Item.Narration>().map { it.beats.single() }
                    assertEquals(listOf("Step back", "Try again"), lines)
                    ready = true
                }
            }
            phone.play(Input.Choose(FIRST, FIRST))
            check(ready)
            assertNull(phone.state.outcomeOrigin(first))
            phone.verify()
        }
    }

    private fun fixture(
        source: EpisodePack,
        place: Place,
    ): EpisodePack {
        val where =
            when (place) {
                Place.THREAD -> {
                    source.ops
                        .filterIsInstance<Op.Enter>()
                        .first { it.context is OpContext.InThread }
                        .context
                }

                Place.APP -> {
                    OpContext.InApp(AppId("files"))
                }

                Place.SCENE -> {
                    OpContext.InScene
                }
            }
        val feedback = listOf(Op.Narrate(listOf("Step back")), Op.Narrate(listOf("Try again")))
        val wrong = OptionDef("First", result = ChoiceResult.WRONG, outcome = feedback)
        val rows = listOf(wrong, OptionDef("Next"))
        val card = InteractionDef(Presentation.CARD, null, Resolution.RETRY, "Which?", null, rows)
        return EpisodePack(source.header, listOf(Op.Enter(where), Op.Ask(FIRST), Op.Lock("End", true)), listOf(card))
    }

    private enum class Place { THREAD, APP, SCENE }

    private companion object {
        const val FIRST = 0
        const val ROWS = 3
        const val PREFIX_LIMIT = 100
    }
}
