package studio.engine.director

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import studio.engine.CheckedVm
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.rebuild
import studio.engine.session.restoring
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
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
import kotlin.test.assertNotNull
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
    fun anAbsentNoticeCannotAdvanceRestorePastThePendingSend() {
        val missing = Notice(chat, peer.id, "", NoticeKind.MESSAGE, SEND_ROW)
        val point =
            DirectorSnapshot(revealed = FIRST, completedEmits = ENTER_AND_OPEN, notices = persistentListOf(missing))
        val state = replayReplies(point, Block.NeedsSend)
        assertEquals(FIRST, state.view.raw.seq)
        assertEquals(FIRST, state.restoredThrough)
        assertTrue(state.director.notices.isEmpty())
    }

    @Test
    fun onlyTheNextReplyCanAdvanceRestoreAfterSend() {
        val next = Notice(chat, peer.id, "", NoticeKind.MESSAGE, FIRST_REPLY)
        val point = DirectorSnapshot(revealed = SEND_ROW, completedEmits = SEND_ONLY, notices = persistentListOf(next))
        val journal = Journal().append(Input.Send)
        val state = replayReplies(point, Block.Ended, journal)
        assertEquals(LAST_REPLY, state.view.raw.seq)
        assertEquals(FIRST_REPLY, state.restoredThrough)
        val preview = next.copy(preview = "First reply")
        assertEquals(preview, state.director.notices.single())

        val earlier = next.copy(seq = FIRST, preview = "Opening")
        val prompt = title.inputNotice(chat)
        val later = next.copy(seq = LAST_REPLY)
        val burst = later.copy(kind = NoticeKind.BURST, sender = null)
        val mixed =
            persistentListOf(next.copy(seq = HISTORY), next.copy(seq = ZERO), earlier, prompt, next, later, burst)
        val restored = replayReplies(point.copy(notices = mixed), Block.Ended, journal)
        assertEquals(FIRST_REPLY, restored.restoredThrough)
        assertEquals(listOf(earlier, prompt, preview), restored.director.notices)
    }

    private fun replayReplies(
        point: DirectorSnapshot,
        block: Block,
        journal: Journal = Journal(),
    ): SessionState {
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Say(peer.id, Body.Text("Opening")),
                send,
                Op.Say(peer.id, Body.Text("First reply")),
                Op.Say(peer.id, Body.Text("Last reply")),
                Op.Lock("End", true),
            )
        val episode = EpisodePack(header, ops)
        val key = World.start(title, episode).episode
        val current =
            CurrentEpisode(key, header.contentHash, header.structureHash, journal = journal, director = point)
        val file = SaveFile(manifest.id, manifest.version, current = current)
        val boot = assertNotNull(rebuild(title, episode, file, current.seed).getOrNull())
        assertNull(boot.notice)
        assertEquals(block, boot.step.block)
        val screen = assertNotNull(boot.point).restore()
        val view = RevealedWorld(boot.step.world, screen.revealed, episode)
        return SessionState(view, screen, SessionStatus.PLAYING).restoring(boot, null)
    }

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
        const val ZERO = 0
        const val SEND_ROW = 2
        const val FIRST_REPLY = 3
        const val LAST_REPLY = 4
        const val ENTER_AND_OPEN = 2
        const val SEND_ONLY = 1
        const val FIRST = 1
        const val LAST_MS = 1L
        const val YEAR = 2024
    }
}
