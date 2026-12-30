package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.query.OptionView
import studio.engine.query.confirmLocalToolOption
import studio.engine.query.localToolOptions
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The bench waits for papers, and he has none that answers. "I have nothing more" is all that lets him go. */
internal class RoomWayOutTest : ToolOptionsRig() {
    private val patience = buildJsonObject { put("missLimit", LIMIT) }
    private val later = Target.Pin(PinId("later"))
    private val nothing = OptionDef("I have nothing more")
    private val both = option("The letter and the map", SetOf(setOf(later, Target.Pin(map))))
    private val letter = option("The letter", later)

    private fun rows(
        tool: String,
        misses: Int,
        vararg options: OptionDef,
    ): List<String> =
        open(tool, options.toList(), patience).use { time ->
            time.director.localToolOptions(time.director.state.value, misses, NO_TIME).map { it.label }
        }

    /** Nothing that he could lay would ever fit, so three misses would only be three humiliations. */
    @Test
    fun whoHoldsNoPaperOfAnyAnswerCanSayThatHeHasNothingMore() {
        for ((tool, wanted) in listOf("chain" to both, "exhibit" to letter)) {
            open(tool, listOf(wanted, nothing), patience).use { time ->
                val session = time.director
                val frame = session.state.value
                val way = OptionView(SECOND, nothing.label, false)
                assertEquals(listOf(way), session.localToolOptions(frame, NONE, NO_TIME), tool)
                assertEquals(
                    listOf(way),
                    frame.interaction?.options?.toList(),
                    "the card shows no paper that he does not have",
                )
                val receipts = mutableListOf<Boolean>()
                val forged = OptionView(FIRST, wanted.label, false)
                assertFalse(session.confirmLocalToolOption(frame, forged, NONE, NO_TIME, receipts::add))
                assertTrue(session.confirmLocalToolOption(frame, way, NONE, NO_TIME, receipts::add))
                time.advanceUntilIdle()
                assertEquals(listOf(true), receipts)
                assertEquals(Input.Choose(FIRST, SECOND), session.journal.inputs.single())
                assertNull(session.state.value.interaction, "the story goes on")
            }
        }
    }

    /** The answer behind a paper that he does not hold is not his to take from the list either. */
    @Test
    fun theLabelOfAPaperHeDoesNotHoldCannotBeChosen() {
        for (misses in listOf(NONE, LIMIT)) {
            open("exhibit", listOf(letter, option("The map", Target.Pin(map)), nothing), patience).use { time ->
                val session = time.director
                repeat(misses) {
                    time.perform(Intent.Play(Input.Submit(FIRST, Target.Pin(ticket))))
                }
                val shown = session.state.value.interaction
                assertFalse(shown?.options.orEmpty().any { it.label == letter.label }, "after $misses misses")
                session.playFrom(session.state.value, Input.Choose(FIRST, FIRST)) { _, _ -> }
                time.advanceUntilIdle()
                assertEquals(misses, session.journal.inputs.size, "after $misses misses")
            }
        }
    }

    /** While he has something that fits, he is asked to lay it. The list opens after the misses, as it always did. */
    @Test
    fun whoHoldsAPaperHasTheListAfterHisMisses() {
        val paper = option("The map", Target.Pin(map))
        for (tool in listOf("exhibit", "cross")) assertEquals(emptyList(), rows(tool, NONE, letter, paper, nothing))
        assertEquals(listOf(paper.label, nothing.label), rows("exhibit", LIMIT, letter, paper, nothing))
        assertEquals(listOf(paper.label), rows("cross", LIMIT, letter, paper, nothing), "elsewhere a row is a paper")
        assertEquals(emptyList(), rows("exhibit", LIMIT, letter), "there is no way out that nobody wrote")
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val LIMIT = 2
        const val NONE = 0
        const val NO_TIME = 0L
    }
}
