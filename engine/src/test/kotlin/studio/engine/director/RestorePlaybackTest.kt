package studio.engine.director

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import studio.engine.CheckedVm
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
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
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.testkit.FakeWallClock
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class RestorePlaybackTest {
    private val player = Contact(ContactId("self"), "Player", kind = ContactKind.ME)
    private val peer = Contact(ContactId("peer"), "Peer")
    private val chat = OpContext.InThread(ThreadId("direct"))
    private val members = listOf(player.id, peer.id)
    private val thread = ThreadDef(chat.id, "Chat", ThreadKind.CHAT, "Chat", AppId("chat"), members, preexisting = true)
    private val cast = Cast(listOf(player, peer), listOf(thread))
    private val manifest = TitleManifest(TitleId("sample"), "A", FIRST, FIRST, seasons = emptyList())
    private val seed = SeedEntry(HISTORY.toLong(), chat.id, StoryInstant(ZERO_MS), player.id, "Earlier")
    private val title =
        TitlePack(
            manifest,
            cast,
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            seeds = SeedHistory(listOf(seed)),
        )
    private val header = PackHeader(manifest.id, SeasonId("s"), FIRST, "", StoryDate(YEAR, FIRST, FIRST), "")
    private val send = Op.Say(player.id, Body.Text("Send"))
    private val pack = EpisodePack(header, listOf(Op.Enter(chat), send, send, Op.Lock("", true)))
    private val opening = CheckedVm.run(pack, World.start(title, pack))
    private val sent = checkNotNull(CheckedVm.apply(pack, opening.world, Input.Send).getOrNull())

    @Test
    fun historyStaysVisibleWithoutStartingAReceiptBeforeTheFirstSend() =
        runTest {
            val live = play(opening)
            val point = live.playback.capture()
            assertEquals(HISTORY, RevealedWorld(opening.world, point.revealed).items(chat).single().seq)
            assertNull(live.playback.previous)
            assertNull(live.playback.lastContext)
            assertTrue(
                live.playback.receipts.states
                    .isEmpty(),
            )
            assertEquals(manifest.pacing.nudgeMs, live.delay)
            val result = compare(live, play(opening, point))
            assertEquals(Nudge(chat), result.nudge)
            assertTrue(result.receipts.isEmpty())
        }

    @Test
    fun onlyTheFirstLiveSendIsDeliveredOnTheFirstWake() =
        runTest {
            val live = play(sent)
            val point = live.playback.capture()
            assertEquals(FIRST, live.playback.previous?.seq)
            assertEquals(chat, live.playback.lastContext)
            assertEquals(persistentMapOf(FIRST to Receipt.SENT), point.receipts)
            assertEquals(manifest.pacing.minReadMs, live.delay)
            val result = compare(live, play(sent, point))
            assertEquals(persistentMapOf(FIRST to Receipt.DELIVERED), result.receipts)
        }

    @Test
    fun legacyHistoryReceiptsCannotChangeLiveStatesOrDeadlines() =
        runTest {
            val point = play(sent).playback.capture()
            for (status in Receipt.entries) {
                val saved = persistentMapOf(HISTORY to Receipt.SENT, FIRST to status)
                val restored = play(sent, point.copy(receipts = saved))
                val expected = persistentMapOf(FIRST to status)
                assertEquals(expected, restored.playback.current.receipts)
                assertEquals(expected, restored.playback.receipts.states)
                val delivery = manifest.pacing.minReadMs.takeIf { status == Receipt.SENT }
                assertEquals(delivery, restored.playback.receipts.nextDelayMs)
                assertEquals(delivery ?: manifest.pacing.nudgeMs, restored.delay)
            }
        }

    @Test
    fun aQueuedPositiveRowCannotContributeBeforeItsReveal() {
        val point = DirectorSnapshot(receipts = persistentMapOf(HISTORY to Receipt.READ, FIRST to Receipt.SENT))
        val restored = playback(point, Sleeper { error("Unexpected wake") })
        assertTrue(restored.current.receipts.isEmpty())
        restored.enqueue(sent)
        assertEquals(HISTORY, RevealedWorld(sent.world, restored.current.revealed).items(chat).single().seq)
        assertNull(restored.previous)
        assertNull(restored.lastContext)
        assertTrue(restored.receipts.states.isEmpty())
        assertNull(restored.receipts.nextDelayMs)
    }

    @Test
    fun legacyHistoryLeavesTheOnlinePeersReadTimerIntact() {
        val online = Op.Sys(SysEvent("presence.online", mapOf("who" to peer.id.value)))
        val episode = EpisodePack(header, listOf(Op.Enter(chat), online, send, send, Op.Lock("", true)))
        val pending = CheckedVm.run(episode, World.start(title, episode))
        val step = checkNotNull(CheckedVm.apply(episode, pending.world, Input.Send).getOrNull())
        val seq = step.world.seq
        val delivered = persistentMapOf(seq to Receipt.DELIVERED)
        val point =
            DirectorSnapshot(
                revealed = seq,
                locked = false,
                receipts = delivered.putting(HISTORY, Receipt.SENT),
                completedEmits = step.emits.size,
            )
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, episode, clock, restored = point) },
            { it.state },
        ).use { time ->
            val loop = time.director
            assertEquals(delivered, loop.state.value.receipts)
            loop.onStep(step)
            time.advance(manifest.pacing.maxReadMs.dec())
            assertEquals(delivered, loop.state.value.receipts)
            time.advance(LAST_MS)
            assertEquals(persistentMapOf(seq to Receipt.READ), loop.snapshot().receipts)
        }
    }

    private fun compare(
        live: Turn,
        restored: Turn,
    ): DirectorState {
        val before = live.playback
        val after = restored.playback
        assertEquals(DirectorMode.WAITING_FOCUS, before.current.mode)
        assertEquals(chat, before.target)
        assertEquals(before.current, after.current)
        assertEquals(before.previous, after.previous)
        assertEquals(before.lastContext, after.lastContext)
        assertEquals(before.target, after.target)
        assertEquals(before.nudgeIn, after.nudgeIn)
        assertEquals(before.receipts.states, after.receipts.states)
        assertEquals(before.receipts.nextDelayMs, after.receipts.nextDelayMs)
        assertEquals(live.delay, restored.delay)
        live.wake(before)
        restored.wake(after)
        assertEquals(before.current, after.current)
        return after.current
    }

    private fun TestScope.play(
        step: Step,
        point: DirectorSnapshot? = null,
    ): Turn {
        val delays = mutableListOf<Long>()
        val playback = playback(point, Sleeper { delays.add(it) })
        val mailbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        playback.enqueue(step)
        playback.pump(this, mailbox)
        testScheduler.runCurrent()
        return Turn(playback, delays.single(), mailbox.tryReceive().getOrThrow())
    }

    private fun playback(
        point: DirectorSnapshot?,
        sleeper: Sleeper,
    ) = Playback(
        title,
        pack,
        FakeWallClock(),
        sleeper,
        point?.restore() ?: DirectorState(locked = false),
        autoSend = false,
        send = {},
        profile = manifest.pacing,
        progress = Progress(point),
    )

    private class Turn(
        val playback: Playback,
        val delay: Long,
        val wake: Playback.() -> Unit,
    )

    private companion object {
        const val HISTORY = -1
        const val FIRST = 1
        const val LAST_MS = 1L
        const val YEAR = 2024
    }
}
