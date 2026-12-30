package studio.engine.paper

import studio.engine.sitting.Room
import studio.engine.sitting.ash
import studio.engine.sitting.at
import studio.engine.sitting.line
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Speech
import studio.script.model.story.Speeches
import studio.script.model.story.Statement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Two breaths, and in each the room will not hear of the key. */
internal class SpeechPushedBackTest {
    private val strict =
        InteractionDef(
            Presentation.CARD,
            null,
            Resolution.RETRY,
            "Go on?",
            null,
            listOf(
                OptionDef(KEY, result = ChoiceResult.WRONG, outcome = listOf(told("Kit: \"Not that.\"", "10:05"))),
                OptionDef(HATCH, outcome = listOf(told("Kit nods.", "10:05"))),
                OptionDef(PRICE, outcome = listOf(told("Kit nods.", "10:05"))),
            ),
        )
    private val room = speech(strict, strict)

    private fun told(
        words: String,
        time: String,
    ) = Op.Narrate(listOf(words), at(time))

    private fun speech(vararg breaths: InteractionDef): Room {
        val ops =
            listOf(told("The chair nods.", "10:01"), Op.Ask(FIRST), told("And then?", "10:05"), Op.Ask(LAST)) +
                listOf(told("All rise.", "10:06"), Op.Lock("End", true))
        val paper = Statement.Paper(AssetId("closing"), "Closing words", ash)
        val written = Speech("Closing words", ops.indices.filter { ops[it] is Op.Ask }.map(::line), paper)
        return Room(ops, breaths.toList(), mapOf(Speeches.TABLE.name to Speeches.TABLE.encode(mapOf("a" to written))))
    }

    private fun card(revealed: Int = room.world.seq) = SpeechReader().view(room.frame(revealed))

    private fun SpeechReader.Card.offered() = points.filter { it.option != null }.map { it.words }

    private fun say(
        ask: Int,
        label: String,
    ) = room.play(Input.Choose(ask, strict.options.indexOfFirst { it.label == label }))

    /** He has said it aloud, so it is said for good. But the room wants something else, and the breath is still his. */
    @Test
    fun aPointTheRoomPushesBackIsSaidAndTheBreathIsStillHis() {
        say(FIRST, KEY)
        val again = assertNotNull(card())
        assertEquals(FIRST to listOf(KEY), again.ask to again.said.toList())
        assertEquals(listOf(HATCH, PRICE), again.offered())
        say(FIRST, HATCH)
        val next = assertNotNull(card())
        assertEquals(LAST to listOf(KEY, HATCH), next.ask to next.said.toList())
        assertEquals(listOf(PRICE), next.offered(), "the key was said, and nobody wanted to hear it")
        val shown = room.world.seq
        say(LAST, KEY)
        assertNull(card(shown), "he thinks that was all")
        assertEquals(LAST to listOf(PRICE), assertNotNull(card()).run { ask to offered() })
        assertEquals(emptyList(), room.frame().speeches(), "he has the floor")
        say(LAST, PRICE)
        assertNull(card())
        val lines =
            room
                .frame()
                .speeches()
                .single()
                .second.lines
        assertEquals(listOf(KEY, HATCH, KEY, PRICE), lines.map { it.text })
    }

    private companion object {
        const val KEY = "The second key"
        const val HATCH = "The hatch"
        const val PRICE = "The price"
        const val FIRST = 0
        const val LAST = 1
    }
}
