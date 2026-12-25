package studio.engine

import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.director.PresenceTrack
import studio.engine.director.RevealLoop
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.PhoneProfile
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.TypingProfile
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class PresenceTrackTest {
    private val player = Contact(ContactId("reader"), "Player", kind = ContactKind.ME)
    private val peer = Contact(ContactId("peer"), "Visitor", typing = TypingProfile(indicator = false))
    private val chat = OpContext.InThread(ThreadId("direct"))
    private val members = listOf(player.id, peer.id)
    private val direct = ThreadDef(chat.id, "Direct", ThreadKind.CHAT, "Chat", AppId("chat"), members)
    private val cast = Cast(listOf(player, peer), listOf(direct))
    private val profile = PacingProfile(bubbleGapMs = BUBBLE_GAP)
    private val reply = Body.Text("Here")
    private val track = PresenceTrack(cast, PacingMath(profile, cast), LINGER)

    @Test
    fun theLastIncomingLineExpiresExactlyOnTheDirectorClockIncludingPause() {
        val (source, base) = sample()
        val manifest =
            with(source.manifest) {
                TitleManifest(
                    id,
                    name,
                    version,
                    engineApi,
                    seasons = seasons,
                    phone = PhoneProfile(onlineLingerMs = LINGER),
                )
            }
        val title = source.copy(manifest = manifest, cast = cast)
        val pack = EpisodePack(base.header, listOf(Op.Enter(chat), Op.Say(peer.id, reply), Op.Say(player.id, reply)))
        val pending = CheckedVm.run(pack, World.start(title, pack))
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false, profile = profile) },
            { it.state },
        ).use { time ->
            val loop = time.director
            val status = { loop.state.value.presence[chat.id] }
            loop.focus(chat)
            loop.onStep(pending)
            time.advance(BUBBLE_GAP.dec())
            assertNull(status())
            time.advance(ONE)
            assertEquals(true, status()?.online)
            loop.pause()
            time.advance(LINGER)
            assertEquals(true, status()?.online)
            loop.resume()
            time.advance(LINGER.dec())
            assertEquals(true, status()?.online)
            time.advance(ONE)
            assertNull(status())
        }
    }

    @Test
    fun replayAndHistoryNeverRestartThePulseAndRemovalFollowsTheContact() {
        val fields = mapOf("who" to peer.name, "when" to "20.52")
        val sent = Item.Bubble(FIRST, null, peer.id, reply)
        track.reveal(chat, sent.copy(seq = -FIRST), Pace.NORMAL)
        assertNull(track.states[chat.id])
        track.reveal(chat, sent, Pace.INSTANT)
        assertNull(track.states[chat.id])
        track.reveal(chat, Item.Pill(SECOND, null, SysEvent("presence.seen", fields)), Pace.INSTANT)
        assertEquals("20.52", track.states[chat.id]?.lastSeen)
        track.reveal(chat, sent.copy(seq = THIRD), Pace.NORMAL)
        assertEquals(LINGER, track.nextDelayMs)
        track.reveal(OpContext.InScene, Item.Pill(FOURTH, null, SysEvent("contact.gone", fields)), Pace.NORMAL)
        track.reveal(chat, sent.copy(seq = FIFTH), Pace.NORMAL)
        assertNull(track.states[chat.id])
        assertEquals(Long.MAX_VALUE, track.nextDelayMs)
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val FOURTH = 4
        const val FIFTH = 5
        const val ONE = 1L
        const val BUBBLE_GAP = 257L
        const val LINGER = 1_257L
    }
}
