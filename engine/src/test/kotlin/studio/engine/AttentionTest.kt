package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.RevealLoop
import studio.engine.director.SceneStarts
import studio.engine.director.attention
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.PlaceId
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class AttentionTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val pack = fixture.second

    @Test
    fun onlyMovingToTheNextThreadCanRevealIt() {
        val step = CheckedVm.run(pack, World.start(title, pack))
        val messages = step.emits.filterIsInstance<Emit.ItemAdded>()
        val first = messages.first()
        val next = messages.first { it.context != first.context }
        VirtualDirector({ scope, clock -> RevealLoop(scope, title, pack, clock) }, { it.state }).use { time ->
            val loop = time.director
            loop.onStep(step)
            time.advance(ZERO)
            loop.unlock(
                loop.state.value.notices
                    .first(),
            )
            time.advanceUntilIdle()
            val waiting = loop.state.value
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            assertEquals(next.item.seq.dec(), waiting.revealed)
            assertEquals(next.context, waiting.notices.last().context)
            loop.focus(next.context)
            time.advanceUntilIdle()
            assertTrue(loop.state.value.revealed >= next.item.seq)
            assertFalse(
                loop.state.value.notices
                    .any { it.context == next.context },
            )
        }
    }

    @Test
    fun leavingAfterSendOnlyNotifiesForTheReply() {
        val player = title.cast.contacts.first { it.kind == ContactKind.ME }.id
        val thread = title.cast.threads.first { it.kind == ThreadKind.CHAT && player in it.members }
        val contact = thread.members.first { it != player }
        val chat = OpContext.InThread(thread.id)
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Say(player, Body.Text("Sent")),
                Op.Say(contact, Body.Text("Reply")),
                Op.Lock("End", true),
            )
        val episode = EpisodePack(pack.header, ops)
        val draft = CheckedVm.run(episode, World.start(title, episode))
        val sent = validStep(episode, draft.world, Input.Send)
        val profile = title.manifest.pacing.copy(bubbleGapMs = GAP_MS)
        lateinit var loop: RevealLoop
        VirtualDirector(
            { scope, clock ->
                RevealLoop(
                    scope,
                    title,
                    episode,
                    clock,
                    locked = false,
                    send = { loop.onStep(sent) },
                    profile = profile,
                )
            },
            { it.state },
        ).use { time ->
            loop = time.director
            val cues = mutableListOf<String>()
            time.observe(loop.cues) { cues.add(it.id) }
            loop.focus(chat)
            loop.onStep(draft)
            time.advanceUntilIdle()
            assertEquals("Sent", loop.state.value.ready?.text)

            loop.tapSend()
            time.advance(ZERO)
            assertEquals(FIRST.dec(), loop.state.value.revealed)
            loop.focus(null)
            time.advance(GAP_MS)

            val waiting = loop.state.value
            assertEquals(FIRST, waiting.revealed)
            assertEquals(listOf("message.sent"), cues)
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            val notice = waiting.notices.single()
            assertEquals(contact, notice.sender)
            assertEquals(chat, notice.context)
            assertEquals("Reply", notice.preview)

            loop.focus(chat)
            time.advanceUntilIdle()
            assertEquals(FIRST.inc(), loop.state.value.revealed)
            assertTrue(loop.state.value.notices.isEmpty())
        }
    }

    @Test
    fun scenesStartWithoutNotifyingOrWaiting() {
        val place = PlaceId("desk")
        val scene = Item.SceneHeader(FIRST, null, place)
        val start = title.attention(OpContext.InScene, scene, null)
        assertEquals(SceneStarts(place, FIRST), start.scene)
        assertFalse(start.notify)
        assertFalse(start.waitForFocus)
    }

    private companion object {
        const val FIRST = 1
        const val ZERO = 0L
        const val GAP_MS = 500L
    }
}
