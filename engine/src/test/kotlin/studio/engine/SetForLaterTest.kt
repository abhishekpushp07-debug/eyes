package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.append
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SayMeta
import studio.script.model.pack.StructureHash
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/** Nobody taps when a line goes that was set beforehand. */
internal class SetForLaterTest {
    private val fixture = sample()
    private val start = World.start(fixture.first, fixture.second)
    private val set = StoryInstant(SET)
    private val waiting = say("Waiting", set)
    private val typed = say("Typed")
    private val end = Op.Lock("End", true)

    @Test
    fun itGoesWithoutATapAndTheNextLineStillWaitsForOne() {
        val pack = pack(waiting, say("Second", set), typed, end)
        val step = CheckedVm.run(pack, start)
        assertEquals(listOf("Waiting", "Second"), step.words())
        assertEquals(listOf(FIRST, SECOND), step.visited.toList())
        assertEquals(Block.NeedsSend, step.block)
        val sent = assertNotNull(CheckedVm.apply(pack, step.world, Input.Send).getOrNull())
        assertEquals(listOf("Typed"), sent.words())
        assertEquals(Block.Ended, sent.block)
    }

    @Test
    fun aTapSendsOnlyTheLineThatWaitsAndTheOneBehindItGoesByItself() {
        val pack = pack(typed, waiting, typed, end)
        val step = CheckedVm.run(pack, start)
        assertEquals(emptyList(), step.words())
        val sent = assertNotNull(CheckedVm.apply(pack, step.world, Input.Send).getOrNull())
        assertEquals(listOf("Typed", "Waiting"), sent.words())
        assertEquals(Block.NeedsSend, sent.block)
    }

    @Test
    fun theLineKnowsWhenItWasSetAndSoDoesTheWorld() {
        val (id, thread) = start.threads.entries.first()

        fun hash(meta: SayMeta): String {
            val line = Item.Bubble(start.seq.inc(), StoryInstant(SENT), start.player, Body.Text("Waiting"), meta)
            return WorldHash.of(start.copy(threads = start.threads.putting(id, thread.append(line))))
        }
        val step = CheckedVm.run(pack(waiting, end), start)
        val bubble = assertIs<Item.Bubble>(assertIs<Emit.ItemAdded>(step.emits.first()).item)
        assertEquals(set, bubble.meta.setAt)
        assertNotEquals(hash(SayMeta()), hash(SayMeta(setAt = set)))
        assertNotEquals(hash(SayMeta(setAt = StoryInstant(SENT))), hash(SayMeta(setAt = set)))
    }

    @Test
    fun aSavedEpisodeStartsAgainWhenALineBeginsToSendItself() {
        val before = StructureHash.of(pack(typed, typed, end))
        assertEquals(before, StructureHash.of(pack(say("Other words"), typed, end)))
        assertNotEquals(before, StructureHash.of(pack(waiting, typed, end)))
    }

    @Test
    fun anybodyMaySetALineForLater() {
        val peer =
            fixture.first.cast.contacts
                .first { it.id != start.player }
                .id
        val step =
            CheckedVm.run(
                pack(Op.Say(peer, Body.Text("Waiting"), null, SayMeta(setAt = set)), typed, end),
                start,
            )
        assertEquals(listOf("Waiting"), step.words())
        assertEquals(Block.NeedsSend, step.block)
    }

    private fun say(
        words: String,
        set: StoryInstant? = null,
    ) = Op.Say(start.player, Body.Text(words), StoryInstant(SENT), SayMeta(setAt = set))

    private fun pack(vararg ops: Op) = EpisodePack(fixture.second.header, ops.toList())

    private fun Step.words() =
        emits.filterIsInstance<Emit.ItemAdded>().mapNotNull { ((it.item as? Item.Bubble)?.body as? Body.Text)?.text }

    private companion object {
        const val SET = 850L
        const val SENT = 1_432L
        const val FIRST = 0
        const val SECOND = 1
    }
}
