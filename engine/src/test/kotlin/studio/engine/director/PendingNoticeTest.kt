package studio.engine.director

import kotlinx.collections.immutable.persistentListOf
import studio.engine.sample
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.rebuild
import studio.engine.session.restoring
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.World
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.FakeWallClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class PendingNoticeTest {
    private val fixture = sample()
    private val title = fixture.first
    private val header = fixture.second.header
    private val start = World.start(title, fixture.second)
    private val thread = title.cast.threads.first { it.kind == ThreadKind.CHAT }
    private val chat = OpContext.InThread(thread.id)
    private val peer = thread.members.first { it != start.player }
    private val next = Notice(chat, peer, "", NoticeKind.MESSAGE, FIRST_REPLY)
    private val preview = next.copy(preview = REPLY)
    private val announced = Recovery(FIRST_REPLY, listOf(preview))

    @Test
    fun aDifferentSenderCannotClaimTheReply() {
        verify(afterSend(next.copy(sender = start.player)))
    }

    @Test
    fun aDifferentContextCannotClaimTheReply() {
        verify(afterSend(next.copy(context = OpContext.InScene)))
    }

    @Test
    fun aDifferentKindCannotClaimTheReply() {
        verify(afterSend(next.copy(kind = NoticeKind.GROUP)))
    }

    @Test
    fun oneReplyCanFillOnlyOneSavedNotice() {
        verify(afterSend(next, next), announced)
    }

    @Test
    fun onlyPartZeroCanLeadDelivery() {
        verify(afterSend(next.copy(part = SECOND_PART), next), announced)
    }

    @Test
    fun onlyAnAnnouncedReplyAdvancesTheRecordedPositionEvenWhenEmpty() {
        verify(afterSend())
        verify(afterSend(next), announced)
        verify(afterSend(next), Recovery(FIRST_REPLY, listOf(next)), text = "")
    }

    @Test
    fun theAcceptedSendCannotAnnounceItself() {
        val own = next.copy(sender = start.player, seq = SEND_ROW)
        verify(DirectorSnapshot(revealed = OPENING, notices = persistentListOf(own)))
    }

    @Test
    fun aPriorNoticeAndAnUnnumberedPromptSurviveARejectedReply() {
        val earlier = next.copy(seq = OPENING)
        val prompt = title.inputNotice(chat)
        val blank = prompt.copy(preview = "")
        val point = afterSend(earlier, blank, next.copy(sender = start.player))
        verify(point, Recovery(SEND_ROW, listOf(earlier, blank), listOf(earlier, prompt)))
    }

    @Test
    fun anUnnumberedReplyGainsItsLabelOnlyOnEnqueue() {
        val legacy = next.copy(seq = null)
        verify(afterSend(legacy), Recovery(SEND_ROW, listOf(legacy), listOf(preview)))
    }

    private fun afterSend(vararg notices: Notice) =
        DirectorSnapshot(revealed = SEND_ROW, completedEmits = SEND_ONLY, notices = persistentListOf(*notices))

    private fun verify(
        point: DirectorSnapshot,
        expected: Recovery = Recovery(point.revealed, emptyList()),
        text: String = REPLY,
    ) {
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Say(peer, Body.Text("Opening")),
                Op.Say(start.player, Body.Text("Send")),
                Op.Say(peer, Body.Text(text)),
                Op.Say(peer, Body.Text("Last reply")),
                Op.Lock("End", true),
            )
        val episode = EpisodePack(header, ops)
        val current =
            CurrentEpisode(
                start.episode,
                header.contentHash,
                header.structureHash,
                journal = Journal().append(Input.Send),
                director = point,
            )
        val file = SaveFile(title.manifest.id, title.manifest.version, current = current)
        val decoded = assertNotNull(SaveCodec.decode(SaveCodec.encode(file)).getOrNull())
        val actual = listOf(file, decoded).map { recover(episode, it) }
        assertEquals(listOf(expected, expected), actual, "Direct and decoded recovery")
    }

    private fun recover(
        episode: EpisodePack,
        file: SaveFile,
    ): Recovery {
        val boot = assertNotNull(rebuild(title, episode, file, assertNotNull(file.current).seed).getOrNull())
        assertNull(boot.notice)
        assertEquals(Block.Ended, boot.step.block)
        assertEquals(LAST_REPLY, boot.step.world.seq)
        val point = assertNotNull(boot.point)
        val screen = point.restore()
        val view = RevealedWorld(boot.step.world, screen.revealed, episode)
        val state = SessionState(view, screen, SessionStatus.PLAYING).restoring(boot, null)
        val playback =
            Playback(
                title,
                episode,
                FakeWallClock(),
                Sleeper { error("Unexpected wake") },
                screen,
                autoSend = false,
                send = {},
                profile = title.manifest.pacing,
                progress = Progress(point),
            )
        playback.enqueue(boot.step)
        return Recovery(state.restoredThrough, state.director.notices, playback.current.notices)
    }

    private data class Recovery(
        val through: Int,
        val restored: List<Notice>,
        val enqueued: List<Notice> = restored,
    )

    private companion object {
        const val OPENING = 1
        const val SEND_ROW = 2
        const val FIRST_REPLY = 3
        const val LAST_REPLY = 4
        const val SECOND_PART = 1
        const val SEND_ONLY = 1
        const val REPLY = "First reply"
    }
}
