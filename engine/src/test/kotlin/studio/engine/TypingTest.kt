package studio.engine

import studio.engine.director.PacingMath
import studio.engine.director.RevealLoop
import studio.engine.director.Typing
import studio.engine.director.TypingTrack
import studio.engine.vm.Emit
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
import kotlin.test.assertTrue

internal class TypingTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val source = fixture.second
    private val pacing = PacingMath(title.manifest.pacing, title.cast)
    private val track = TypingTrack(title.cast, pacing)

    private val first = Contact(ContactId("one"), "First")
    private val other = Contact(ContactId("two"), "Second")
    private val third = Contact(ContactId("three"), "Third")
    private val player = Contact(ContactId("reader"), "Reader", kind = ContactKind.ME)
    private val system = Contact(ContactId("system"), "System", kind = ContactKind.SYSTEM)
    private val silent = Contact(ContactId("silent"), "Silent", typing = TypingProfile(indicator = false))
    private val group = OpContext.InThread(ThreadId("room"))
    private val members = listOf(first.id, other.id, third.id, player.id)
    private val direct = OpContext.InThread(ThreadId("direct"))
    private val cast =
        Cast(
            listOf(first, other, third, player, system, silent),
            listOf(
                ThreadDef(group.id, "Room", ThreadKind.GROUP, "Room", AppId("chat"), members),
                ThreadDef(direct.id, "Direct", ThreadKind.CHAT, "Direct", AppId("chat")),
            ),
        )

    private fun start(contact: Contact) = SysEvent("typing.start", mapOf("who" to contact.name))

    @Test
    fun theLiveGroupPublishesBothSendersUntilTheStopIsRevealed() {
        val local = title.copy(cast = cast)
        val profile = PacingProfile()
        val ops = listOf(Op.Enter(group), Op.Sys(start(first)), Op.Sys(start(other)), Op.Sys(SysEvent("typing.stop")))
        val pack = EpisodePack(source.header, ops + Op.Lock("End", true))
        val step = CheckedVm.run(pack, World.start(local, pack))
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, local, pack, clock, locked = false, profile = profile) },
            { it.state },
        ).use { time ->
            val loop = time.director
            val active = { loop.state.value.typing[group] }
            loop.focus(group)
            loop.onStep(step)
            time.advance(profile.bubbleGapMs)
            assertEquals(Typing(group, first.id), active())
            time.advance(profile.bubbleGapMs)
            val pair = Typing(group, first.id, other.id)
            assertEquals(pair, active())
            loop.pause()
            time.advance(profile.bubbleGapMs)
            assertNull(active())
            loop.resume()
            time.advance(profile.bubbleGapMs + profile.minTypingMs.dec())
            assertEquals(pair, active())
            time.advance(TICK)
            assertNull(active())
        }
    }

    @Test
    fun eachLiveGroupMessageClearsOnlyItsSendersDots() {
        val local = title.copy(cast = cast)
        val profile = PacingProfile()
        val ops =
            listOf(
                Op.Enter(group),
                Op.Sys(start(first)),
                Op.Sys(start(other)),
                Op.Say(third.id, Body.Text("Another line")),
                Op.Say(other.id, Body.Text("Second replies")),
                Op.Sys(start(other)),
                Op.Say(first.id, Body.Text("First replies")),
                Op.Say(other.id, Body.Text("One more line")),
                Op.Lock("End", true),
            )
        val pack = EpisodePack(source.header, ops)
        val step = CheckedVm.run(pack, World.start(local, pack))
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, local, pack, clock, locked = false, profile = profile) },
            { it.state },
        ).use { time ->
            val loop = time.director
            loop.focus(group)
            loop.onStep(step)
            val pair = Typing(group, first.id, other.id)
            val gap = profile.bubbleGapMs
            val firstAlone = Typing(group, first.id)
            val expected = listOf(firstAlone, pair, pair, firstAlone, pair, Typing(group, other.id), null)
            expected.forEachIndexed { index, dots ->
                time.advance(gap)
                assertEquals(index.inc(), loop.state.value.revealed)
                assertEquals(dots, loop.state.value.typing[group])
            }
        }
    }

    @Test
    fun repeatedAndIneligibleStartsCannotOccupyOrReplaceASlot() {
        val dots = TypingTrack(cast, PacingMath(pacing.profile, cast))

        fun show(contact: Contact) {
            val row = Item.Pill(SEQ, null, start(contact))
            dots.reveal(group, row)
            dots.reveal(direct, row)
        }
        show(first)
        show(other)
        val pair = dots.active
        for (contact in listOf(other, player, silent, system)) show(contact)
        assertEquals(pair, dots.active)
        assertEquals(Typing(group, first.id, other.id), pair[group])
        assertEquals(Typing(direct, other.id), pair[direct])
        show(third)
        assertEquals(Typing(group, other.id, third.id), dots.active[group])
        dots.reveal(group, Item.Pill(SEQ, null, SysEvent("typing.stop")))
        assertNull(dots.active[group])
        assertEquals(Typing(direct, third.id), dots.active[direct])
        show(first)
        assertEquals(Typing(group, first.id), dots.active[group])
    }

    @Test
    fun firstEpisodeHesitatesFallsSilentThenTypesBothReplies() {
        val start = source.ops.indexOfFirst { it is Op.Sys && it.event.kind == "typing.start" }
        val enter =
            source.ops
                .take(start)
                .filterIsInstance<Op.Enter>()
                .last()
        val passage = listOf(enter) + source.ops.subList(start, start + PASSAGE) + Op.Lock("End", true)
        val pack = EpisodePack(source.header, passage)
        val step = CheckedVm.run(pack, World.start(title, pack))
        val items = step.emits.filterIsInstance<Emit.ItemAdded>().map { it.item }
        assertEquals(PASSAGE, items.size)
        val (dots, stop, first, second) = items
        val context = enter.context
        val sender = (first as Item.Bubble).from
        val expected = mapOf(context to Typing(context, sender))
        assertEquals(NONE, track.begin(context, dots))
        track.reveal(context, dots)
        assertEquals(expected, track.active)
        assertEquals(pacing.profile.minTypingMs, track.begin(context, stop))
        assertEquals(expected, track.active)
        track.reveal(context, stop)
        assertTrue(track.active.isEmpty())
        assertTrue(pacing.gapBefore(first, stop) > NONE)
        for (reply in listOf(first, second)) {
            assertTrue(track.begin(context, reply) > NONE)
            assertEquals(expected, track.active)
            track.reveal(context, reply)
            assertTrue(track.active.isEmpty())
        }
    }

    @Test
    fun scriptedTypingSuppressesAutomaticDotsAndThePlayerNeverAppears() {
        val start = World.start(title, source)
        val sender = title.cast.contacts.first { it.kind == ContactKind.PERSON && it.typing.indicator }
        val context =
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            )
        val event = SysEvent("typing.start", mapOf("who" to sender.name))
        val line = Item.Bubble(SEQ, null, sender.id, Body.Text("Reply"))
        track.reveal(context, Item.Pill(SEQ, null, event))
        assertEquals(NONE, track.begin(context, line))
        track.reveal(context, line)
        assertTrue(track.active.isEmpty())
        track.reveal(context, Item.Pill(SEQ, null, SysEvent("typing.start", mapOf("me" to "true"))))
        assertEquals(NONE, track.begin(context, line.copy(from = start.player)))
        assertTrue(track.active.isEmpty())
    }

    private companion object {
        const val NONE = 0L
        const val TICK = 1L
        const val SEQ = 1
        const val PASSAGE = 4
    }
}
