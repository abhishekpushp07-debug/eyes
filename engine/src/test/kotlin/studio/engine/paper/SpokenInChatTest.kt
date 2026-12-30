package studio.engine.paper

import studio.engine.sitting.Room
import studio.engine.sitting.ash
import studio.engine.sitting.desk
import studio.engine.sitting.enter
import studio.engine.sitting.line
import studio.engine.sitting.nell
import studio.engine.sitting.says
import studio.engine.vm.Input
import studio.kernel.AssetId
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

/** In a chat his own bubbles are what he said. */
internal class SpokenInChatTest {
    private val paper = Statement.Paper(AssetId("closing"), "Closing words", ash)
    private val nothing = OptionDef("Say nothing")

    private fun breath(point: OptionDef) =
        InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Go on?", null, listOf(point, nothing))

    private fun room(
        first: OptionDef,
        second: OptionDef,
    ): Room {
        val ops =
            listOf(
                enter(desk),
                Op.Ask(FIRST),
                says(nell, "And?"),
                Op.Ask(SECOND),
                says(nell, "Well."),
                says(nell, "So."),
                Op.Lock("End", true),
            )
        val asked = listOf(FIRST, SECOND).map { line(ops.indexOf(Op.Ask(it))) }
        val table = Speeches.TABLE.encode(mapOf("chat" to Speech("In the chat", asked, paper)))
        return Room(ops, listOf(breath(first), breath(second)), mapOf(Speeches.TABLE.name to table))
    }

    private fun Room.said(): List<String> {
        for (ask in listOf(FIRST, SECOND)) play(Input.Choose(ask, FIRST))
        return frame()
            .speeches()
            .single()
            .second.lines
            .map { it.text }
    }

    @Test
    fun hisMessagesAreHisWordsAndTheOthersAreNot() {
        val sent = listOf(says(nell, "Go on."), says(ash, "It was wet."), says(ash, "All of it."))
        assertEquals(
            listOf("It was wet. All of it.", "Ask about the key."),
            room(OptionDef("Wet", outcome = sent), OptionDef("The key", say = "Ask about the key.")).said(),
        )
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
    }
}
