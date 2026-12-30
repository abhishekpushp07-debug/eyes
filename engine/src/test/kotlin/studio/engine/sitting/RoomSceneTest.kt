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
import kotlin.test.assertTrue

/** The phone hosts the tools, and for them the scene gives way. What is asked in a room is answered in it. */
internal class RoomSceneTest {
    @Test
    fun aQuestionOfTheRoomLeavesTheRoomStanding() {
        val tools = listOf("exhibit", "chain", "objection", "plea", "cross", "compare", "timeline", "case")
        val stands = tools.associateWith(::sceneAt)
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

    /** From his files he goes on to a conversation, for the paper may lie there. The room still stands. */
    @Test
    fun theRoomStandsHoweverFarHeWalksInHisPhone() {
        val kept =
            at("chain") { time ->
                val director = time.director.state
                val room = assertNotNull(director.value.director.scene)
                for (place in listOf(files, OpContext.InThread(desk), files)) {
                    time.perform(Intent.Focus(place))
                    assertEquals<Any?>(place, director.value.director.focus)
                    assertEquals(room, director.value.director.scene)
                }
                time.perform(Intent.Focus(OpContext.InScene))
                room == director.value.director.scene
            }
        assertTrue(kept, "back in the room")
    }

    /** A table may stay open while he is asked something else. He goes for the paper then too. */
    @Test
    fun aTableBesideAQuestionLetsHimGoForAPaper() {
        val table = asking("exhibit", Resolution.OPTIONAL)
        val asked =
            InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Who else?", null, listOf(OptionDef("Go on")))
        val ops = leading + Op.Ask(ASK.inc()) + Op.Ask(ASK.inc().inc()) + Op.Lock("End", true)
        val evening = Room(ops, listOf(table, asked, asked))
        (evening.title to evening.pack).sessionClock().use { time ->
            val director = time.director.state
            time.perform(Intent.Unlock())
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Focus(files))
            assertEquals<Any?>(files, director.value.director.focus)
            assertNotNull(director.value.director.scene)
            time.perform(Intent.Focus(OpContext.InScene))
            time.perform(Intent.Play(Input.Choose(ASK, ASK)))
            time.perform(Intent.Play(Input.Choose(ASK.inc(), ASK)))
            time.perform(Intent.Focus(files))
            assertNotEquals<Any?>(files, director.value.director.focus, "nobody waits for a paper now")
        }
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

    private fun asking(
        tool: String,
        resolution: Resolution = Resolution.COMMIT,
    ) = InteractionDef(Presentation.TOOL, tool, resolution, "Which?", null, listOf(OptionDef("Go on")))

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
