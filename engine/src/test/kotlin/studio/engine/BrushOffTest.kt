package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.grant
import studio.kernel.Rng
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.LexKeys
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class BrushOffTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val base = fixture.second
    private val initial = World.start(title, base, seed = SEED)
    private val group = title.cast.threads.first { it.members.size > PAIR }
    private val people = group.members.filterNot { it == initial.player }
    private val speaker = people.last()
    private val other = people.first()
    private val context = OpContext.InThread(group.id)
    private val choices =
        InteractionDef(
            Presentation.PROOF,
            null,
            Resolution.PATIENCE,
            "Which?",
            Anchor.ByText(group.id, "orIgIN"),
            listOf(OptionDef("Show", pins = listOf(base.pins.last().id))),
        )
    private val pack =
        EpisodePack(
            base.header,
            listOf(
                Op.Enter(context),
                Op.Say(speaker, Body.Text("The origin.")),
                Op.Say(other, Body.Text("Another message.")),
                Op.Ask(INDEX),
                Op.Lock("End", true),
            ),
            listOf(choices),
            pins = base.pins,
        )

    @Test
    fun groupUsesTheAnchoredSpeakerAndCyclesWithoutConsumingTheMainStream() {
        val lines = listOf("One", "Two", "Three")
        val replies = replies(lines)
        val first = Rng(SEED).fork(speaker.value).nextInt(lines.size).first
        assertEquals(lines.drop(first) + lines.take(first) + lines[first], replies)
        assertEquals(replies, replies(lines))
    }

    @Test
    fun noWrittenLinesUsesTheTitleLexicon() {
        val key = LexKeys.PROOF_BRUSHOFF_DEFAULT
        val line = "Try a different pin."
        val custom = initial.copy(lexicon = initial.lexicon.putting(key, line))
        assertEquals(listOf(line), replies(emptyList(), custom).distinct())
    }

    private fun replies(
        lines: List<String>,
        start: World = initial,
    ): List<String> {
        val author = Contact(speaker, "Sender", brushOffs = lines)
        val cast = Cast(start.cast.contacts.map { if (it.id == speaker) author else it }, start.cast.threads)
        val pins = base.pins.take(SHOWS).map { it.id }
        val held = pins.fold(start.inventory) { inventory, id -> inventory.grant(id, start.seq) }
        val rules = start.proof.copy(unlistedCostsPatience = false)
        var step = CheckedVm.run(pack, start.copy(cast = cast, inventory = held, proof = rules))
        val anchor =
            assertNotNull(
                step.world.pending
                    .attempt(INDEX)
                    .anchor,
            )
        assertEquals(speaker, anchor.contact)
        return pins.map { pin ->
            step = validStep(pack, step.world, Input.Present(INDEX, pin))
            assertEquals(Block.NeedsChoice(INDEX), step.block)
            assertEquals(
                anchor,
                step.world.pending
                    .attempt(INDEX)
                    .anchor,
            )
            assertEquals(start.patience, step.world.patience)
            assertEquals(start.rng, step.world.rng)
            val added = step.emits.filterIsInstance<Emit.ItemAdded>().single()
            assertEquals(context, added.context)
            val bubble = added.item as Item.Bubble
            assertEquals(speaker, bubble.from)
            (bubble.body as Body.Text).text
        }
    }

    private companion object {
        const val INDEX = 0
        const val PAIR = 2
        const val SHOWS = 4
        const val SEED = 87L
    }
}
