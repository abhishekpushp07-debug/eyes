package studio.sim

import org.junit.Test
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
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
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

    /** The right moves of the robot, each of which must end the episode. */
    private fun solved(
        target: Target,
        vararg lines: String,
    ): Boolean {
        val question =
            InteractionDef(
                Presentation.TOOL,
                "cross",
                Resolution.COMMIT,
                "Show",
                null,
                listOf(OptionDef("It", targets = listOf(target))),
            )
        val ops =
            listOf(Op.Enter(OpContext.InThread(room))) + lines.map { Op.Say(ash.id, Body.Text(it)) } +
                listOf(Op.Ask(0), Op.Lock("", true))
        val header = PackHeader(manifest.id, SeasonId("s1"), 1, "", StoryDate(2028, 2, 28), "")
        val pack = EpisodePack(header, ops, listOf(question))
        val waiting = Vm.run(pack, World.start(title, pack))
        val moves = VmMoves.valid(pack, waiting, Rng(1L)).filter { it.right == true }
        return moves.any { assertNotNull(Vm.apply(pack, waiting.world, it.input).getOrNull()).world.result != null }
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
}
