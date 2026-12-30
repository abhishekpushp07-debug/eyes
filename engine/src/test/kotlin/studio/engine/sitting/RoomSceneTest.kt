package studio.engine.sitting

import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.kernel.AppId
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

    /** He looks for a paper in his phone: the app he opens has the focus, and the room stands behind it until he is back. */
    @Test
    fun whoLooksForAPaperFindsTheRoomAsHeLeftIt() {
        val files = OpContext.InApp(AppId("files"))
        val seen =
            listOf("exhibit", "chain", "objection", "plea").associateWith { tool ->
                at(tool) { time ->
                    val director = time.director.state
                    time.perform(Intent.Focus(files))
                    val away = director.value.director
                    time.perform(Intent.Focus(OpContext.InScene))
                    val back = director.value.director
                    assertEquals(OpContext.InScene, back.focus, tool)
                    assertEquals(away.scene, back.scene, tool)
                    away.scene != null && away.focus == files
                }
            }
        assertEquals(listOf("exhibit", "chain"), seen.filterValues { it }.keys.toList())
    }

    private fun sceneAt(tool: String): Boolean = at(tool) { it.director.state.value.director.scene != null }

    private fun at(
        tool: String,
        look: (SessionClock) -> Boolean,
    ): Boolean {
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
            assertEquals(
                ASK,
                time.director.state.value.interaction
                    ?.index,
            )
            look(time).also { time.perform(Intent.Play(Input.Choose(ASK, ASK))) }
        }
    }

    private companion object {
        const val ASK = 0
    }
}
