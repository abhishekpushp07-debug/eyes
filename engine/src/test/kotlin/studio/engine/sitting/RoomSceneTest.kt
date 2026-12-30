package studio.engine.sitting

import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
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
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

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

    /** Once the paper lies there nobody waits for one: he does not walk out before his own words are said. */
    @Test
    fun heStaysInTheRoomWhenNothingIsAskedOfHim() {
        val evening = Room(leading + says(ash, "I have it here.") + Op.Lock("End", true), listOf(asking("chain")))
        (evening.title to evening.pack).sessionClock().use { time ->
            val director = time.director.state
            time.perform(Intent.Unlock())
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Play(Input.Choose(ASK, ASK)))
            assertNotNull(director.value.director.ready, "his own words wait")
            assertNotNull(director.value.director.scene)
            time.perform(Intent.Focus(files))
            assertNotEquals<Any?>(files, director.value.director.focus)
            assertNotNull(director.value.director.scene)
        }
    }

    /** The phone is put away and killed while he looks for the paper. The room asks him the same when he is back, and he may go again. */
    @Test
    fun aPhoneThatDiesWhileHeLooksOpensInTheRoom() {
        val evening = Room(leading + Op.Lock("End", true), listOf(asking("chain")))
        val packs = SamplePacks { _, _ -> evening.title to evening.pack.withHashes() }
        SaveRig(AtomicStore(MemoryFileSpace()), source = packs).use { rig ->
            val first = rig.open()
            rig.tell(first, Intent.Unlock(), Intent.SetPace(Pace.INSTANT), Intent.Focus(files))
            val away = first.state.value
            assertEquals<Any?>(files, away.director.focus)
            rig.close(first)
            val session = rig.open()
            assertEquals(
                away.interaction?.index,
                session.state.value.interaction
                    ?.index,
            )
            assertEquals(
                away.director.scene?.place,
                session.state.value.director.scene
                    ?.place,
            )
            rig.tell(session, Intent.Unlock(), Intent.Resume, Intent.Focus(OpContext.InScene))
            assertEquals(OpContext.InScene, session.state.value.director.focus)
            assertNotNull(session.state.value.director.scene, "he is in the room again")
            rig.tell(session, Intent.Focus(files))
            assertEquals<Any?>(files, session.state.value.director.focus, "and may look once more")
            assertNotNull(session.state.value.director.scene)
            rig.close(session)
        }
    }

    private fun SaveRig.tell(
        session: TitleSession,
        vararg intents: Intent,
    ) {
        for (intent in intents) session.intent(intent)
        time.advanceUntilIdle()
    }

    private val files = OpContext.InApp(AppId("files"))
    private val leading =
        listOf(Op.Enter(OpContext.InScene), Op.Narrate(listOf("Rain on the glass.")), Op.Ask(ASK))

    private fun asking(tool: String) =
        InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, listOf(OptionDef("Go on")))

    private fun sceneAt(tool: String): Boolean = at(tool) { it.director.state.value.director.scene != null }

    private fun at(
        tool: String,
        look: (SessionClock) -> Boolean,
    ): Boolean {
        val room = Room(leading + Op.Narrate(listOf("Later.")) + Op.Lock("End", true), listOf(asking(tool)))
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
