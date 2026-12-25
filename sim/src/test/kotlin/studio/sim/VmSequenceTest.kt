package studio.sim

import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.PinId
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
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class VmSequenceTest {
    private val sender = Contact(ContactId("caller"), "Caller")
    private val player = Contact(ContactId("self"), "ME", kind = ContactKind.ME)
    private val thread = ThreadId("caller")
    private val pin = PinId("receipt")
    private val sequence = Target.Sequence(listOf(Target.Message(thread, "Receipt"), Target.Pin(pin)))
    private val manifest = TitleManifest(TitleId("demo"), "Demo", ONE, ONE, seasons = emptyList())
    private val chat =
        ThreadDef(thread, "Caller", ThreadKind.CHAT, "Caller", AppId("messages"), listOf(player.id, sender.id))
    private val cast = Cast(listOf(player, sender), listOf(chat))
    private val title =
        TitlePack(
            manifest = manifest,
            cast = cast,
            lexicon = emptyMap(),
            catalog = CatalogEntry.from(manifest),
            places = emptyMap(),
            assets = emptyMap(),
            release = false,
        )

    @Test
    fun submitsTheOrderedEvidenceThatHasAlreadyArrived() {
        val pack = episode(message = true, held = true)
        val waiting = Vm.run(pack, World.start(title, pack))
        assertEquals(Block.NeedsChoice(FIRST), waiting.block)
        val answer = VmMoves.valid(pack, waiting, Rng(SEED)).single { it.right == true }
        assertEquals(Input.Submit(FIRST, sequence), answer.input)
        val done = assertNotNull(Vm.apply(pack, waiting.world, answer.input).getOrNull())
        assertEquals(Block.Ended, done.block)
    }

    @Test
    fun cannotSubmitASequenceWithAnUndeliveredMessageOrMissingPin() {
        for (message in listOf(true, false)) {
            val pack = episode(message, held = !message)
            val waiting = Vm.run(pack, World.start(title, pack))
            assertEquals(Block.NeedsChoice(FIRST), waiting.block)
            assertTrue(VmMoves.valid(pack, waiting, Rng(SEED)).isEmpty())
        }
    }

    @Test
    fun aSequenceAgainstAClaimCannotUseAnAnswerNumber() {
        val target = Target.Against(ClaimId("desk"), sequence)
        val full = episode(message = true, held = true, target = target)
        val waiting = Vm.run(full, World.start(title, full))
        val answer = VmMoves.valid(full, waiting, Rng(SEED)).single { it.right == true }
        assertEquals(Input.Submit(FIRST, target), answer.input)
        assertEquals(Block.Ended, Vm.apply(full, waiting.world, answer.input).getOrNull()?.block)

        val missing = episode(message = true, held = false, target = target)
        val blocked = Vm.run(missing, World.start(title, missing))
        assertEquals(Block.NeedsChoice(FIRST), blocked.block)
        assertTrue(VmMoves.valid(missing, blocked, Rng(SEED)).isEmpty())
    }

    @Test
    fun anUnboundOptionDoesNotTurnMissingEvidenceIntoANumberedAnswer() {
        val fallback = OptionDef("Not now", result = ChoiceResult.WRONG)
        val pack = episode(message = true, held = false, fallback = listOf(fallback))
        val waiting = Vm.run(pack, World.start(title, pack))
        assertEquals(Block.NeedsChoice(FIRST), waiting.block)
        val inputs = VmMoves.valid(pack, waiting, Rng(SEED)).map { it.input }
        assertEquals(listOf(Input.Choose(FIRST, ONE)), inputs)
    }

    private fun episode(
        message: Boolean,
        held: Boolean,
        target: Target = sequence,
        fallback: List<OptionDef> = emptyList(),
    ): EpisodePack {
        val header = PackHeader(manifest.id, SeasonId("s1"), ONE, "Demo", StoryDate(YEAR, ONE, ONE), "Demo")
        val ops =
            buildList {
                add(Op.Enter(OpContext.InThread(thread)))
                if (message) add(Op.Say(sender.id, Body.Text("Receipt arrived.")))
                if (held) add(Op.Grant(pin))
                add(Op.Ask(FIRST))
                add(Op.Lock("Done", true))
            }
        val answers = listOf(OptionDef("Show the receipt", targets = listOf(target))) + fallback
        val question = InteractionDef(Presentation.TOOL, "cross", Resolution.COMMIT, "Show the evidence", null, answers)
        return EpisodePack(header, ops, listOf(question), pins = listOf(PinDef(pin, "Receipt", "A receipt")))
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val SEED = 1L
        const val YEAR = 2030
    }
}
