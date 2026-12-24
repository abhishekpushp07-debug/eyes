package studio.engine

import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.director.Receipt
import studio.engine.director.ReceiptTrack
import studio.engine.director.RevealLoop
import studio.engine.director.TypingTrack
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ReceiptsTest {
    private val player = ContactId("player")
    private val first = ContactId("friend")
    private val second = ContactId("neighbor")
    private val chat = OpContext.InThread(ThreadId("chat"))
    private val group = OpContext.InThread(ThreadId("group"))
    private val host = AppId("phone")
    private val cast =
        Cast(
            listOf(
                Contact(player, "Player", kind = ContactKind.ME),
                Contact(first, "Friend"),
                Contact(second, "Other"),
            ),
            listOf(
                ThreadDef(chat.id, "Chat", ThreadKind.CHAT, "Chat", host, listOf(player, first)),
                ThreadDef(group.id, "Group", ThreadKind.GROUP, "Group", host, listOf(player, first, second)),
            ),
        )
    private val profile = PacingProfile()
    private val pacing = PacingMath(profile, cast)
    private val messages = ReceiptTrack(cast, pacing)
    private val sent = Item.Bubble(FIRST, null, player, Body.Text("Sent"))
    private val reply = Item.Bubble(SECOND, null, first, Body.Text("Reply"))

    @Test
    fun theDirectorPublishesReadWithTheFirstTypingStateBeforeTheReply() {
        val (sample, base) = sample()
        val title = sample.copy(cast = cast)
        val ops = listOf(Op.Enter(chat), Op.Say(player, sent.body), Op.Say(first, reply.body), Op.Ask(CHOICE))
        val pack = EpisodePack(base.header, ops, base.interactions)
        val pending = CheckedVm.run(pack, World.start(title, pack))
        val step = validStep(pack, pending.world, Input.Send)
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false, profile = profile) },
            { it.state },
        ).use { v ->
            v.director.focus(chat)
            v.director.onStep(step)
            v.advanceUntilIdle()
            val timeline = v.timeline()
            val sentAt = timeline.first { it.state.receipts[FIRST] == Receipt.SENT }.atMs
            val deliveredAt = timeline.first { it.state.receipts[FIRST] == Receipt.DELIVERED }.atMs
            val typedAt = timeline.first { it.state.typing[chat]?.contact == first }.atMs
            val read = timeline.first { it.state.receipts[FIRST] == Receipt.READ }
            assertEquals(profile.minReadMs, deliveredAt - sentAt)
            assertEquals(typedAt, read.atMs)
            assertEquals(FIRST, read.state.revealed)
            assertEquals(SECOND, v.director.state.value.revealed)
        }
    }

    @Test
    fun typingReadsPreviousMessagesAndTheLastUnansweredMessageStaysDelivered() {
        messages.reveal(chat, sent)
        assertEquals(Receipt.SENT, messages.states[FIRST])
        assertEquals(profile.minReadMs, messages.nextDelayMs)
        messages.elapse(profile.minReadMs.dec())
        assertEquals(Receipt.SENT, messages.states[FIRST])
        messages.elapse(ONE)
        assertEquals(Receipt.DELIVERED, messages.states[FIRST])
        val typing = TypingTrack(cast, pacing)
        assertTrue(typing.begin(chat, reply) > NONE)
        messages.typing(chat, typing.active.getValue(chat).contact)
        assertEquals(Receipt.READ, messages.states[FIRST])
        messages.reveal(chat, reply)
        messages.reveal(chat, sent.copy(seq = THIRD))
        messages.elapse(LONG_WAIT)
        assertEquals(Receipt.DELIVERED, messages.states[THIRD])
        assertNull(messages.nextDelayMs)
    }

    @Test
    fun onlineWaitsForTheReadDelayAndGoneCancelsTheTimer() {
        messages.reveal(chat, event("presence.online"))
        messages.reveal(chat, sent)
        messages.elapse(profile.maxReadMs.dec())
        assertEquals(Receipt.DELIVERED, messages.states[FIRST])
        assertEquals(ONE, messages.nextDelayMs)
        messages.elapse(ONE)
        assertEquals(Receipt.READ, messages.states[FIRST])
        messages.reveal(chat, sent.copy(seq = SECOND))
        messages.reveal(chat, event("presence.gone"))
        messages.typing(chat, first)
        messages.reveal(chat, reply.copy(seq = THIRD))
        messages.elapse(LONG_WAIT)
        assertEquals(Receipt.DELIVERED, messages.states[SECOND])
        assertNull(messages.nextDelayMs)
    }

    @Test
    fun groupsNeedAReplyFromACurrentMember() {
        messages.reveal(group, sent, Pace.FAST)
        messages.elapse(pacing.scale(profile.minReadMs, Pace.FAST))
        messages.reveal(group, event("group.removed"))
        messages.reveal(group, reply)
        messages.typing(group, second)
        assertEquals(Receipt.DELIVERED, messages.states[FIRST])
        messages.reveal(group, reply.copy(seq = THIRD, from = second))
        assertEquals(Receipt.READ, messages.states[FIRST])
        assertNull(messages.nextDelayMs)
    }

    private fun event(kind: String) = Item.Pill(FIRST, null, SysEvent(kind, mapOf("who" to first.value)))

    private companion object {
        const val CHOICE = 0
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val NONE = 0L
        const val ONE = 1L
        const val LONG_WAIT = 120_000L
    }
}
