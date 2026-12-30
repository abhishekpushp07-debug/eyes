package studio.engine.sitting

import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals

/** The phone hosts the tools, and for them the scene gives way. What is asked in a room is answered in it. */
internal class RoomSceneTest {
    @Test
    fun aQuestionOfTheRoomLeavesTheRoomStanding() {
        val stands = listOf("exhibit", "chain", "objection", "plea", "cross", "compare").associateWith(::sceneAt)
        assertEquals(listOf("exhibit", "chain", "objection", "plea"), stands.filterValues { it }.keys.toList())
    }

    private fun sceneAt(tool: String): Boolean {
        val options = listOf(OptionDef("Go on"))
        val asked = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, options)
        val ops =
            listOf(
                Op.Enter(OpContext.InScene),
                Op.Narrate(listOf("Rain on the glass.")),
                Op.Ask(ASK),
                Op.Narrate(listOf("Later.")),
                Op.Lock("End", true),
            )
        val room = Room(ops, listOf(asked))
        return (room.title to room.pack).sessionClock().use { time ->
            time.perform(Intent.Unlock())
            time.perform(Intent.SetPace(Pace.INSTANT))
            val frame = time.director.state.value
            assertEquals(ASK, frame.interaction?.index)
            (frame.director.scene != null).also { time.perform(Intent.Play(Input.Choose(ASK, ASK))) }
        }
    }

    private companion object {
        const val ASK = 0
    }
}
