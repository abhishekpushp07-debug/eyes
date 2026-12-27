package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.history
import studio.engine.world.AttemptState
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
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
import studio.script.model.ir.SayMeta
import studio.script.model.ir.SysEvent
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
    private val peer = Contact(ContactId("peer"), "Peer")
    private val thread = ThreadDef(ThreadId("chat"), "Chat", ThreadKind.CHAT, "Chat", AppId("chat"))
    private val cast = Cast(listOf(player, peer), listOf(thread))
    private val title =
        TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
    private val send = Op.Say(player.id, Body.Text("Send"))
    private val line = Op.Say(peer.id, Body.Text("Reply"))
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
        assertEquals(saved.world, Replayer.history(pack, start, journal))
        val dropped = journal.append(Input.DropPin(thread.id, ONE))
        val restored = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, dropped))
        assertTrue(
            restored.step.world.inventory.playerPins
                .isEmpty(),
        )
        assertEquals(restored.step.world, Replayer.history(pack, start, dropped))
        assertNull(Replayer.history(pack, start, journal.append(pin)))
        assertNull(Replayer.history(pack, start, journal.append(Input.Send)))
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
        assertNull(Replayer.history(pack, edge, first.append(Input.Send)))
    }

    @Test
    fun consecutiveMessagesKeepTheClockPresenceAndEndingBookmarkAcrossASend() {
        val now = StoryInstant(NOW)
        val old = StoryInstant(PAST)
        val messages =
            listOf(
                Op.Enter(OpContext.InThread(thread.id)),
                line.copy(at = now),
                line.copy(at = old, meta = SayMeta(dated = true)),
                line,
                send.copy(at = old, meta = SayMeta(dated = true)),
                send,
                Op.Sys(SysEvent("presence.online", mapOf("who" to peer.id.value))),
                line,
                line,
                line.copy(body = Body.Text("Last")),
                Op.Lock("End", true),
            )
        val conversation = EpisodePack(header, messages)
        val journal = first.append(Input.SavePin(thread.id, FINAL_ROW))
        val step = assertIs<ReplayResult.Finished>(Replayer.replay(conversation, start, journal)).step
        assertEquals(Block.Ended, step.block)
        assertNull(Replayer.history(conversation, start, Journal()))
        val history = assertNotNull(Replayer.history(conversation, start, journal))
        assertEquals(step.world, history)
        val state = history.threads.getValue(thread.id)
        assertTrue(peer.id in state.online)
        assertEquals(listOf(now, old, now, old, now, now, now, now, now), state.items.map { it.at })
        assertEquals(
            FINAL_ROW,
            history.inventory.playerPins
                .single()
                .seq,
        )
    }

    @Test
    fun mixedDeliveriesResumeAfterTheChoiceAndWaitForTheNextSend() {
        val chat = OpContext.InThread(thread.id)
        val now = StoryInstant(NOW)
        val online = Op.Sys(SysEvent("presence.online", mapOf("who" to peer.id.value)))
        val seen = Op.Sys(SysEvent("presence.seen", online.event.fields), now)
        val hold = Op.Hold(ONE)
        val beat = Op.Narrate(listOf("Beat"))
        val reply = OptionDef("Send", say = "Send", outcome = listOf(send, hold, seen, beat))
        val ask = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Ask", null, listOf(reply))
        val route = listOf(Op.Enter(chat), line, online, hold, beat, Op.Ask(FIRST), line, send, Op.Lock("End", true))
        val episode = EpisodePack(header, route, listOf(ask))
        val choose = Input.Choose(FIRST, FIRST)
        val opening = Vm.run(episode, start)
        assertEquals(Block.NeedsChoice(FIRST), opening.block)
        val opened = opening.world.threads.getValue(thread.id)
        assertTrue(peer.id in opened.online)
        val waiting = assertNotNull(Vm.apply(episode, opening.world, choose).getOrNull())
        val sendAt = route.indexOf(send)
        assertEquals(Block.NeedsSend, waiting.block)
        assertEquals(sendAt, waiting.world.cursor.pc)
        assertEquals(listOf(sendAt.dec()), waiting.visited)
        val ended = assertNotNull(Vm.apply(episode, waiting.world, Input.Send).getOrNull())
        assertEquals(Block.Ended, ended.block)
        assertEquals(route.indices.toList(), opening.visited + waiting.visited + ended.visited)
        val events = opening.emits + waiting.emits + ended.emits
        assertEquals(Emit.ContextEntered(chat), events.first())
        assertEquals(listOf(Emit.Held(ONE), Emit.Held(ONE)), events.filterIsInstance<Emit.Held>())
        val added = events.filterIsInstance<Emit.ItemAdded>()
        val origins = listOf(ONE, route.indexOf(online), route.indexOf(beat), null, null, null, sendAt.dec(), sendAt)
        assertEquals(origins, added.map { it.pc })
        assertTrue(added.all { it.context == chat })
        val state = ended.world.threads.getValue(thread.id)
        assertEquals(state.items, added.map { it.item })
        assertEquals(listOf(null, null, null, null, now, now, now, now), state.items.map { it.at })
        assertTrue(peer.id !in state.online)
        assertEquals(now, state.lastSeen[peer.id])
        assertEquals(ended.world, Replayer.history(episode, start, Journal().append(choose).append(Input.Send)))
    }

    @Test
    fun groupedNarrationsAdvanceTheClockAndRespectTheActionSettingAcrossAHold() {
        val now = StoryInstant(NOW)
        val enter = Op.Enter(OpContext.InThread(thread.id))
        val timed = Op.Narrate(listOf("Timed"), now, ONE)
        val next = Op.Narrate(listOf("Next"), forwardedCount = ONE)
        val route = listOf(enter, line, line, line, timed, line, Op.Hold(ONE), next, line, send, Op.Lock("End", true))
        val episode = EpisodePack(header, route)
        for (enabled in listOf(true, false)) {
            val initial = start.copy(showActions = enabled)
            val live = assertIs<ReplayResult.Finished>(Replayer.replay(episode, initial, first)).step
            val history = assertNotNull(Replayer.history(episode, initial, first))
            assertEquals(live.world, history)
            val items = history.threads.getValue(thread.id).items
            assertEquals(listOf(null, null, null, now, now, now, now, now), items.map { it.at })
            val count = ONE.takeIf { enabled }
            assertEquals(listOf(count, count), items.filterIsInstance<Item.Narration>().map { it.forwardedCount })
        }
    }

    @Test
    fun aBadSpeakerOrOverflowInsideASequenceDiscardsAllRows() {
        val enter = Op.Enter(OpContext.InThread(thread.id))
        val missing = line.copy(from = ContactId("missing"))
        for ((middle, initial) in listOf(missing to start, line to start.copy(seq = Int.MAX_VALUE.dec().dec()))) {
            val broken = EpisodePack(header, listOf(enter, line, line, middle, line, Op.Lock("End", true)))
            val failed = Replayer.replay(broken, initial, Journal()).step
            assertEquals(Block.Faulted, failed.block)
            assertEquals(ProblemCode.ENGINE_OP_INVALID, failed.world.fault?.code)
            assertNull(Replayer.history(broken, initial, Journal()))
        }
    }

    @Test
    fun optionalChoicesExpiringWithinConsecutiveLinesAreClosedBeforeTheSend() {
        val options = listOf(OptionDef("Answer"))
        val ask =
            InteractionDef(Presentation.REPLY, null, Resolution.OPTIONAL, "Ask", null, options, closesAt = SECOND_LINE)
        val enter = Op.Enter(OpContext.InThread(thread.id))
        val lines = listOf(enter, Op.Ask(FIRST), line, line, line, send, Op.Lock("End", true))
        val timed = EpisodePack(header, lines, listOf(ask))
        val stale = Journal().append(Input.Choose(FIRST, FIRST)).append(Input.Send)
        assertIs<ReplayResult.Rejected>(Replayer.replay(timed, start, stale))
        assertNull(Replayer.history(timed, start, stale))
        val step = assertIs<ReplayResult.Finished>(Replayer.replay(timed, start, first)).step
        assertEquals(
            AttemptState.EXPIRED,
            step.world.pending
                .attempt(FIRST)
                .state,
        )
        assertEquals(step.world, Replayer.history(timed, start, first))
    }

    @Test
    fun groupedDeliveriesChargeEveryInstructionIncludingTheWaitForSend() {
        val enter = Op.Enter(OpContext.InThread(thread.id))
        val prefix = listOf(enter) + List(MAX_OPS_PER_INPUT - ENTER_AND_SEND) { line }
        val suffix = listOf(send, Op.Lock("End", true))
        val exact = EpisodePack(header, prefix + suffix)
        val history = assertNotNull(Replayer.history(exact, start, first))
        assertEquals(MAX_OPS_PER_INPUT.dec(), history.seq)

        val excess = EpisodePack(header, prefix + line + suffix)
        assertTrue(Replayer.history(excess, start, first) == null)
        val extraHold = EpisodePack(header, prefix.dropLast(ONE) + Op.Hold(ONE) + line + suffix)
        assertTrue(Replayer.history(extraHold, start, first) == null)
    }

    private companion object {
        const val ENTER_AND_SEND = 2
        const val NOW = 90L
        const val PAST = 10L
        const val FINAL_ROW = 9
        const val SECOND_LINE = 3
        const val FIRST = 0
        const val YEAR = 2026
        const val ONE = 1
    }
}
