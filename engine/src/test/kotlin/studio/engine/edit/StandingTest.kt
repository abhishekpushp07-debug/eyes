package studio.engine.edit

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.CheckedVm
import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.followNotices
import studio.engine.perform
import studio.engine.query.Cases
import studio.engine.query.argumentView
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.CallScript
import studio.script.model.story.Edit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What can be laid down as proof: what a chat says now, and of a call only the words that somebody kept. */
@Suppress("MagicNumber")
internal class StandingTest {
    private val call = ThreadId("line")
    private val title =
        studio.engine.edit.title.copy(
            cast =
                Cast(
                    cast.contacts,
                    cast.threads + ThreadDef(call, "Ann", ThreadKind.CALL, "Ann", AppId("calls"), listOf(ann.id)),
                ),
        )
    private val note = PinId("NOTE")

    private fun said(
        words: String,
        minute: Long,
    ) = Op.Say(ann.id, Body.Text(words), dusk + minute)

    private fun hungUp() = Op.Sys(SysEvent(CallScript.ENDED, mapOf("who" to ann.name, "dur" to "0 min 52 sec")))

    /** The words of a message, a change of them, and then [more]. The question comes last. */
    private fun played(
        wanted: Target,
        tool: String,
        more: List<Op>,
        fields: Map<String, JsonObject>,
        act: TitleSession.(SessionClock) -> Unit,
    ): List<Input> {
        val ops = listOf(Op.Enter(open), said("Bring the lamp", 0), edited(ann, "Bring the rope", 1)) + more + Op.Ask(0)
        val script = episode(1, ops, Edit(line(2), line(1)))
        val option = OptionDef("It", targets = listOf(wanted))
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, listOf(option))
        val asked = "choice.${ops.lastIndex}" to JsonObject(mapOf("missLimit" to JsonPrimitive(3)))
        val pack =
            EpisodePack(
                script.header,
                script.ops,
                listOf(question),
                pins = listOf(PinDef(note, "A note", "")),
                direction = script.direction + fields + asked,
            )
        return (title to pack).sessionClock().use { time ->
            for (one in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(open))) time.perform(one)
            time.followNotices()
            time.director.act(time)
            time.advanceUntilIdle()
            time.director.journal.inputs
                .toList()
        }
    }

    @Test
    fun aChangedLineIsProofInItsLastWordsAndACallOnlyWhereItWasKept() {
        val spoken = Op.Enter(OpContext.InThread(call))
        val calls =
            listOf(spoken, said("I buried the key", 2), hungUp(), spoken, said("I hid the map", 3), hungUp()) +
                Op.Enter(open)
        val kept = mapOf("call.6" to JsonObject(mapOf("kept" to JsonPrimitive(true))))
        val rope = Target.Message(well, "Bring the rope")
        val wanted = SetOf(setOf(rope, Target.Message(call, "I hid the map")))
        val taken =
            played(wanted, "cross", calls, kept) {
                val frame = state.value

                fun words(thread: ThreadId) =
                    frame.view
                        .standing(thread)
                        .filterIsInstance<Item.Bubble>()
                        .words()
                assertEquals(listOf("Bring the rope"), words(well))
                assertEquals(listOf("I hid the map"), words(call))
                val offered = checkNotNull(argumentView(frame, checkNotNull(frame.interaction))).evidence
                assertEquals(
                    listOf("Bring the rope", "I hid the map"),
                    offered.mapNotNull { it.first as? Target.Message }.filter { it.thread != yard }.map { it.fragment },
                )
                val lost = listOf(Target.Message(well, "Bring the lamp"), Target.Message(call, "I buried the key"))
                for (one in lost) {
                    val laid = Input.Submit(0, SetOf(setOf(rope, one)))
                    assertFalse(submitAnswer(frame, laid) { error("nobody judges what is not there") }, one.fragment)
                }
                assertTrue(submitAnswer(frame, Input.Submit(0, wanted)) { error("no miss") })
            }
        assertEquals(listOf<Input>(Input.Choose(0, 0)), taken, "the answer was right, and nothing else was laid")
    }

    /** She says the same thing twice and takes the second one back. The first still says it, and the robot finds it there. */
    @Test
    fun ofTwoLinesThatReadAlikeOnlyTheChangedOneIsGone() {
        val ops = listOf(Op.Enter(open), said("Yes", 0), said("Yes", 1), edited(ann, "No", 2))
        for ((changed, standing) in listOf(2 to 1, 1 to 2)) {
            val pack = episode(1, ops, Edit(line(3), line(changed)))
            val world = CheckedVm.run(pack, World.start(title, pack)).world
            assertEquals(
                standing,
                world.standingSequence(pack, Target.Message(well, "Yes")),
                "line $changed was changed",
            )
            assertEquals(3, world.standingSequence(pack, Target.Message(well, "No")))
        }
    }

    /** The writer calls the changed message exhibit NOTE, so the message laid on the table is that exhibit. */
    @Test
    fun aCaseKnowsTheExhibitBehindAChangedMessage() {
        val open = Target.Message(well, "The gate is open")
        val grounds = Grounds(listOf(SetOf(setOf(Target.Pin(note))), SetOf(setOf(open))))
        val source = """message($well, ${(dusk + 0).clock}, "Bring the rope")"""
        val taken =
            played(
                grounds,
                "case",
                listOf(said("The gate is open", 2), Op.Grant(note)),
                mapOf("pin.4" to JsonObject(mapOf("source" to JsonPrimitive(source)))),
            ) {
                val laid = listOf(Target.Message(well, "Bring the rope"), open)
                assertTrue(Cases.lay(this, state.value, null, laid) { error("the exhibit was not known: $it") })
            }
        val answer = (taken.single() as Input.Submit).target as SetOf
        assertEquals(listOf<Target>(Target.Pin(note)), answer.items.filterIsInstance<Target.Pin>())
    }

    /** The exhibit is the message as it was. He laid it in the words he kept, so the listener does not ask what it is for. */
    @Test
    fun aCaseKnowsTheExhibitBehindTheWordsHeKept() {
        val source = """message($well, ${(dusk + 0).clock}, "Bring the lamp")"""
        val taken =
            played(
                Grounds(listOf(SetOf(setOf(Target.Pin(note))))),
                "case",
                listOf(Op.Grant(note)),
                mapOf("pin.3" to JsonObject(mapOf("source" to JsonPrimitive(source)))),
            ) { time ->
                time.perform(Intent.Play(Input.SavePin(well, 1)))
                val laid = listOf(Target.Message(well, "Bring the lamp"))
                assertTrue(Cases.lay(this, state.value, null, laid) { error("the exhibit was not known: $it") })
            }
        assertTrue(Target.Pin(note) in ((taken.last() as Input.Submit).target as SetOf).items)
    }

    /** Whoever keeps no line asks the world. Two lines read alike, and only the one that the writer named was changed. */
    @Test
    fun ofTwoLinesThatReadAlikeOnlyTheOneThatWasNamedHasChanged() {
        val lamp = "Bring the lamp"
        val ops = listOf(Op.Enter(open), said(lamp, 0), said(lamp, 1), edited(ann, "Bring the rope", 2))
        val standing =
            (1..2).map { named ->
                val pack = episode(1, ops, Edit(line(3), line(named)))
                Vm.run(pack, World.start(title, pack)).world.standingSequence(pack, Target.Message(well, lamp))
            }
        assertEquals(listOf<Int?>(2, 1), standing)
    }
}
