package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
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
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ReplayBoundaryTest {
    private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList())
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", StoryDate(YEAR, ONE, ONE), "")
    private val player = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val thread = ThreadDef(ThreadId("chat"), "Chat", ThreadKind.CHAT, "Chat", AppId("chat"))
    private val cast = Cast(listOf(player), listOf(thread))
    private val title =
        TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
    private val send = Op.Say(player.id, Body.Text("Send"))
    private val ops = listOf(Op.Enter(OpContext.InThread(thread.id)), send, Op.Hold(ONE), send)
    private val pack = EpisodePack(header, ops + Op.Lock("End", true))
    private val start = World.start(title, pack)
    private val first = Journal().append(Input.Send)

    @Test
    fun rejectedEntryKeepsTheWholePreviousStepAndPublishesNothing() {
        val opening = Vm.run(pack, start)
        val previous = assertNotNull(Vm.apply(pack, opening.world, Input.Send).getOrNull())
        val invalid = first.append(Input.Choose(Int.MAX_VALUE, Int.MAX_VALUE))
        val observed = mutableListOf<Step>()
        val result = assertIs<ReplayResult.Rejected>(Replayer.replay(pack, start, invalid))
        assertEquals(ONE, result.index)
        assertEquals(ProblemCode.ENGINE_INPUT_INVALID, result.problems.single().code)
        assertEquals(previous, result.step)
        assertEquals(result, Replayer.replay(pack, start, invalid) { observed.add(it) })
        assertEquals(listOf(opening, previous), observed)
    }

    @Test
    fun closingBookmarksChangeTheWorldAndKeepTheEndingQueue() {
        val sent = first.append(Input.Send)
        val ending = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, sent)).step
        val pin = Input.SavePin(thread.id, ONE)
        val saved = assertNotNull(Vm.applyRecorded(pack, ending.world, pin).getOrNull())
        assertNull(Vm.apply(pack, ending.world, pin).getOrNull())
        assertTrue(
            saved.world.inventory.playerPins
                .isNotEmpty(),
        )
        val journal = sent.append(pin)
        val observed = mutableListOf<Step>()
        val result = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal))
        assertEquals(ending.copy(world = saved.world), result.step)
        assertEquals(result, Replayer.replay(pack, start, journal) { observed.add(it) })
        assertEquals(saved, observed.last())
        val rejected = assertIs<ReplayResult.Rejected>(Replayer.replay(pack, start, journal.append(Input.Send)))
        assertEquals(result.step, rejected.step)
    }

    @Test
    fun faultAfterTheSecondSendKeepsTheFirstCheckpoint() {
        val broken = EpisodePack(header, ops + Op.Ask(Int.MAX_VALUE))
        val previous = Replayer.replay(broken, start, first).step
        val result = assertIs<ReplayResult.Finished>(Replayer.replay(broken, start, first.append(Input.Send)))
        assertEquals(Block.Faulted, result.step.block)
        assertEquals(previous.world, result.step.lastGood)
        assertEquals(assertNotNull(Vm.apply(broken, previous.world, Input.Send).getOrNull()), result.step)
    }

    @Test
    fun aSequenceOverflowReturnsTheCheckpointBeforeTheRejectedRow() {
        val edge = start.copy(seq = Int.MAX_VALUE.dec())
        val prior = Replayer.replay(pack, edge, first).step
        assertEquals(Int.MAX_VALUE, prior.world.seq)
        val failed = Replayer.replay(pack, edge, first.append(Input.Send)).step
        assertEquals(Block.Faulted, failed.block)
        assertEquals(ProblemCode.ENGINE_OP_INVALID, failed.world.fault?.code)
        assertEquals(prior.world, failed.lastGood)
    }

    private companion object {
        const val YEAR = 2026
        const val ONE = 1
    }
}
