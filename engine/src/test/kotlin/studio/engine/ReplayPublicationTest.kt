package studio.engine

import kotlinx.collections.immutable.toPersistentList
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.history
import studio.engine.world.EngineFault
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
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
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// The exact instruction offsets and event order are part of the director's replay queue.
@Suppress("MagicNumber")
internal class ReplayPublicationTest {
    private val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val peer = Contact(ContactId("peer"), "Peer")
    private val thread = ThreadDef(ThreadId("chat"), "Chat", ThreadKind.CHAT, "Chat", AppId("chat"))
    private val chat = OpContext.InThread(thread.id)
    private val cast = Cast(listOf(me, peer), listOf(thread))
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList())
    private val entry = CatalogEntry.from(manifest)
    private val title = TitlePack(manifest, cast, emptyMap(), entry, emptyMap(), emptyMap(), false)
    private val header = PackHeader(manifest.id, SeasonId("s"), 1, "", StoryDate(2026, 1, 1), "")
    private val send = Op.Say(me.id, Body.Text("Send"))
    private val line = Op.Say(peer.id, Body.Text("Reply"))
    private val opening = listOf(Op.Enter(chat), line, line, send, line, Op.Hold(1), line)
    private val delivery = listOf(send, line, Op.Narrate(listOf("Beat")), Op.Hold(1))
    private val closing = listOf(line, Op.Lock("End", true))

    @Test
    fun everyPrefixAndRejectedTailKeepsTheLatestDeliveryThroughClosingBookmarks() {
        val pack = EpisodePack(header, opening + delivery + line + closing)
        val inputs = listOf(Input.Send, Input.Send, Input.SavePin(thread.id, 1), Input.DropPin(thread.id, 1))
        val steps = checkPrefixes(pack, inputs)
        assertEquals(Block.Ended, steps[2].block)
        assertIs<Emit.Ended>(steps[2].emits.last())
    }

    @Test
    fun missingSpeakerInsideAnIntermediateGroupRetainsPriorRowsAndTheFaultQueue() {
        val missing = line.copy(from = ContactId("missing"))
        val pack = EpisodePack(header, opening + delivery + missing + closing)
        val steps = checkPrefixes(pack, listOf(Input.Send, Input.Send))
        val journal = Journal().append(Input.Send).append(Input.Send)
        assertNull(Replayer.history(pack, World.start(title, pack), journal))
        val failed = steps.last()
        val prior = steps[1].world
        val fault = EngineFault(ProblemCode.ENGINE_OP_INVALID, 11, "Compiled speaker is absent from the cast")
        assertEquals(Block.Faulted, failed.block)
        assertEquals(fault, failed.world.fault)
        assertEquals(prior, failed.lastGood)
        assertEquals(listOf(7, 8, 9, 10), failed.visited)
        val items =
            failed.world.threads
                .getValue(thread.id)
                .items
        val rows = items.drop(prior.seq)
        assertEquals(3, rows.size)
        val queue = rows.mapIndexed { index, row -> Emit.ItemAdded(chat, row, pc = 7 + index) }
        assertEquals(queue + Emit.Held(1) + Emit.Faulted(fault), failed.emits)
    }

    @Test
    fun privateChoiceOutcomeKeepsThePublicSendAndTheSameHistory() {
        val reply = OptionDef("Choose", say = "Send", outcome = listOf(send, line, Op.Hold(1), line))
        val choice = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Ask", null, listOf(reply))
        val ops = opening + Op.Ask(0) + line + delivery + closing
        val pack = EpisodePack(header, ops, listOf(choice))
        val inputs = listOf(Input.Send, Input.Choose(0, 0), Input.Send)
        val last = checkPrefixes(pack, inputs).last()
        assertEquals(Block.Ended, last.block)
        val history = Replayer.history(pack, World.start(title, pack), Journal(inputs.toPersistentList()))
        assertEquals(last.world, history)
    }

    @Test
    fun acceptedSendStartsAFreshBudgetAndStopsBeforeTheNextSend() {
        val prefix = listOf(Op.Enter(chat), line, send) + List(MAX_OPS_PER_INPUT.dec()) { Op.Hold(1) }
        val suffix = listOf(send, Op.Enter(chat), line, send, Op.Lock("End", true))
        val pack = EpisodePack(header, prefix + suffix)
        val start = World.start(title, pack)
        val two = Journal().append(Input.Send).append(Input.Send)
        val full = two.append(Input.Send)
        val live = Replayer.replay(pack, start, full) {}
        assertEquals(Block.Ended, live.step.block)
        assertEquals(5, live.step.world.seq)
        assertEquals(live, Replayer.replay(pack, start, full))
        assertEquals(live.step.world, Replayer.history(pack, start, full))
        assertNull(Replayer.history(pack, start, two))

        val excess = EpisodePack(header, prefix + Op.Hold(1) + suffix)
        val rejected = assertIs<ReplayResult.Rejected>(Replayer.replay(excess, start, full))
        assertEquals(1, rejected.index)
        val fault = assertNotNull(rejected.step.world.fault)
        assertEquals(ProblemCode.ENGINE_RUNAWAY, fault.code)
        assertNull(Replayer.history(excess, start, full))
    }

    private fun checkPrefixes(
        pack: EpisodePack,
        inputs: List<Input>,
    ): List<Step> {
        val start = World.start(title, pack)
        val steps =
            inputs.runningFold(Vm.run(pack, start)) { previous, input ->
                assertNotNull(Vm.applyRecorded(pack, previous.world, input).getOrNull())
            }
        val ending = steps.firstOrNull { it.block == Block.Ended }
        for ((index, step) in steps.withIndex()) {
            val journal = Journal(inputs.take(index).toPersistentList())
            val visible = if (step.block == Block.Ended) assertNotNull(ending).copy(world = step.world) else step
            for (tail in listOf(journal, journal.append(Input.Choose(Int.MAX_VALUE, 0)).append(Input.Send))) {
                val observed = mutableListOf<Step>()
                val result = Replayer.replay(pack, start, tail)
                assertEquals(result, Replayer.replay(pack, start, tail) { observed.add(it) })
                assertEquals(steps.take(index.inc()), observed)
                assertEquals(visible, result.step)
                if (tail == journal) {
                    assertIs<ReplayResult.Finished>(result)
                } else {
                    assertEquals(index, assertIs<ReplayResult.Rejected>(result).index)
                    assertEquals(ProblemCode.ENGINE_INPUT_INVALID, result.problems.single().code)
                }
            }
        }
        return steps
    }
}
