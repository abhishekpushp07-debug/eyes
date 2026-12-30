package studio.sim

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.StoryLine
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class RobotTargetsTest {
    private val room = ThreadId("room")
    private val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val ash = Contact(ContactId("ash"), "Ash")
    private val chat = ThreadDef(room, "Room", ThreadKind.CHAT, "Ash", AppId("messages"), listOf(me.id, ash.id))
    private val manifest = TitleManifest(TitleId("sample"), "Sample", 1, 1, seasons = emptyList())
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(me, ash), listOf(chat)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )

    private fun said(words: String) = Target.Message(room, words)

    private fun solved(
        target: Target,
        vararg lines: String,
    ): Boolean = solved(target, lines.map { Op.Say(ash.id, Body.Text(it)) })

    /** The right moves of the robot, each of which must end the episode. */
    private fun solved(
        target: Target,
        lines: List<Op>,
        edits: List<Edit> = emptyList(),
        vararg others: OptionDef,
        tool: String = "cross",
    ): Boolean {
        val pack = asking(listOf(OptionDef("It", targets = listOf(target))) + others, lines, edits, tool)
        val waiting = Vm.run(pack, World.start(title, pack))
        val moves = VmMoves.valid(pack, waiting, Rng(1L)).filter { it.right == true }
        return moves.any { assertNotNull(Vm.apply(pack, waiting.world, it.input).getOrNull()).world.result != null }
    }

    /** One chat and one question after it. The operations of the chat count from 1. */
    private fun asking(
        options: List<OptionDef>,
        lines: List<Op>,
        edits: List<Edit>,
        tool: String = "cross",
        direction: Map<String, JsonObject> = emptyMap(),
    ): EpisodePack {
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Show", null, options)
        val ops = listOf(Op.Enter(OpContext.InThread(room))) + lines + listOf(Op.Ask(0), Op.Lock("", true))
        val header = PackHeader(manifest.id, SeasonId("s1"), 1, "", StoryDate(2028, 2, 28), "")
        val changes = EditTable.TABLE.run { mapOf(name to encode(EditTable(edits))) }
        return EpisodePack(header, ops, listOf(question), direction = direction + changes)
    }

    @Test
    fun nestedFormsAreSolved() {
        val lamp = said("lamp")
        for (target in listOf(
            Phrase(lamp, "lamp"),
            Details(lamp),
            Details(Details(lamp)),
            SetOf(setOf(Phrase(lamp, "lamp"), Details(lamp))),
            Target.Sequence(listOf(SetOf(setOf(lamp)), Details(lamp)), openTail = false),
            SetOf(setOf(Target.Sequence(listOf(lamp, said("door")), openTail = true))),
            Target.Against(ClaimId("x"), SetOf(setOf(lamp, said("door")))),
        )) {
            assertTrue(solved(target, "the lamp", "the door"), "$target")
            assertEquals(false, solved(target, "nothing here"), "undelivered: $target")
        }
    }

    @Test
    fun twoOfThreeAreEnoughForTheRobotToo() {
        val declared = SetOf(setOf(said("lamp"), said("door"), said("wall")), enough = 2)
        assertTrue(solved(declared, "the lamp", "the door"))
    }

    @Test
    fun aSetWithALoosePartIsSolved() {
        assertTrue(
            solved(SetOf(linkedSetOf(said("lamp"), said("the lamp was off"))), "the lamp was off", "a second lamp"),
        )
    }

    @Test
    fun anArgumentOnUndeliveredThingsIsNotOffered() {
        for (part in listOf(
            SetOf(setOf(said("lamp"), said("door"))),
            Phrase(said("lamp"), "lamp"),
            Details(said("lamp")),
        )) {
            assertEquals(false, solved(Target.Against(ClaimId("x"), part), "nothing here"), "$part")
        }
    }

    /** One bubble holds both loose parts, and one is enough. */
    @Test
    fun oneBubbleIsEnoughWhenOneIsAsked() {
        val declared = SetOf(linkedSetOf(said("lamp"), said("the lamp was off")), enough = 1)
        assertTrue(solved(declared, "the lamp was off"))
    }

    /** Three parts, two asked, two bubbles: the robot hands in two things and not three. */
    @Test
    fun twoBubblesForThreeLooseParts() {
        val declared = SetOf(linkedSetOf(said("lamp"), said("the lamp was off"), said("door")), enough = 2)
        assertTrue(solved(declared, "the lamp was off", "the door"))
    }

    private val lamp = Op.Say(ash.id, Body.Text("the lamp was off"))
    private val door = Op.Say(ash.id, Body.Text("the door was shut"))

    private fun says(words: String) = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to "Ash", Edit.WORDS to words)))

    private fun deletes() = Op.Sys(SysEvent(Edit.DELETED))

    private fun edit(
        at: Int,
        of: Int,
    ) = StoryLine(SeasonId("s1"), 1, at).let { Edit(it, it.copy(pc = of)) }

    /** The robot keeps nothing. Words that were changed or came down since are gone for it, in every form of an answer. */
    @Test
    fun wordsFromBeforeAChangeAreNoAnswerOfTheRobot() {
        val lines = listOf(lamp, door, says("the lamp was on"))
        val changed = listOf(edit(3, 1))
        val old = said("the lamp was off")
        for (target in listOf(
            old,
            Phrase(old, "off"),
            Details(old),
            SetOf(setOf(old, said("door"))),
            Target.Sequence(listOf(old, said("door")), openTail = false),
            Target.Against(ClaimId("x"), old),
            Target.Against(ClaimId("x"), SetOf(setOf(old))),
        )) {
            assertTrue(solved(target, listOf(lamp, door)), "$target")
            assertEquals(false, solved(target, lines, changed), "$target")
            assertEquals(
                false,
                solved(target, lines, changed, OptionDef("I forgot", result = ChoiceResult.WRONG)),
                "$target",
            )
        }
        val case = Grounds(listOf(SetOf(setOf(old))))
        assertTrue(solved(case, listOf(lamp, door), tool = "case"))
        assertEquals(false, solved(case, lines, changed, tool = "case"))
        assertTrue(solved(said("the door was shut"), lines, changed), "Another message was changed")
        assertTrue(solved(said("the lamp was on"), lines, changed), "These words stand there now")
        assertTrue(solved(said("the lamp"), lines, changed), "They stand in the old words and in the new ones")
        assertTrue(solved(SetOf(setOf(old, said("door")), enough = 1), lines, changed), "The door is enough")
    }

    /** In a sitting he lays down what he can have read there, and nothing that says something else by now. */
    @Test
    fun aSittingTakesNoWordsFromBeforeAChange() {
        val exhibit = Target.Against(ClaimId("x"), said("the lamp was off"))

        fun laid(
            lines: List<Op>,
            edits: List<Edit> = emptyList(),
        ): List<Target?> {
            val ask = StoryLine(SeasonId("s1"), 1, lines.size.inc())
            val move = Sitting.Move(ask, Sitting.MoveKind.EXHIBIT)
            val talk = Sitting("Talk", Sitting.Kind.HEARING, ask, ask, emptyList(), listOf(move), emptyList())
            val claim = JsonArray(listOf(JsonObject(mapOf("id" to JsonPrimitive("x")))))
            val rows = Sittings.TABLE.run { mapOf(name to encode(mapOf("talk" to talk))) }
            val more = rows + ("choice.${ask.pc}" to JsonObject(mapOf("claim" to claim)))
            val pack = asking(listOf(OptionDef("It", targets = listOf(exhibit))), lines, edits, direction = more)
            val start = World.start(title, pack)
            val step = Vm.run(pack, start)
            val papers =
                listOf(null, Vm.hand(title, pack, start).after(step)).map { hand ->
                    SittingMoves.moves(pack, step, hand).map { (it.input as? Input.Submit)?.target }
                }
            assertEquals(papers.first(), papers.last(), "The phone in his hand says the same")
            return papers.last()
        }
        assertEquals(listOf<Target?>(exhibit), laid(listOf(lamp, door)))
        assertEquals(emptyList(), laid(listOf(lamp, door, says("the lamp was on")), listOf(edit(3, 1))))
    }

    /** Two lines can read alike. Each one takes its own message down, and one that names nobody takes none. */
    @Test
    fun aDeletedMessageIsNoAnswerOfTheRobot() {
        val lines = listOf(lamp, door, Op.Say(ash.id, Body.Text("so")), deletes(), deletes())
        assertEquals(false, solved(said("lamp"), lines, listOf(edit(4, 1), edit(5, 3))))
        assertTrue(solved(said("door"), lines, listOf(edit(4, 1), edit(5, 3))))
        assertEquals(false, solved(said("door"), lines, listOf(edit(4, 1), edit(5, 2))))
        assertTrue(solved(said("lamp"), lines, emptyList()))
    }

    /** Nobody names the message. The phone then changes the last one of its writer, and the robot reads it so. */
    @Test
    fun aChangeWithoutARowIsReadAsOnThePhone() {
        val lines = listOf(lamp, door, says("the door was open"))
        assertEquals(false, solved(said("shut"), lines))
        assertTrue(solved(said("lamp"), lines))
        assertTrue(solved(said("the door was open"), lines))
    }
}
