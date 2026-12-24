package studio.engine

import studio.engine.query.Presence
import studio.engine.query.PresenceEvent
import studio.engine.query.PresenceLabel
import studio.engine.query.ThreadPresence
import studio.engine.query.subtitle
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class PresenceTest {
    @Test
    fun restoringHistoryCannotMakeAnArchiveSenderOnline() {
        val (title, pack) = sample()
        val world = World.start(title, pack)
        val seed = checkNotNull(title.seeds).entries.first()
        val query = ThreadPresence(seed.thread, seed.sender, 300)
        val restored = query.restore(world, world.seq) { error("History has no reveal time") }
        assertEquals(PresenceLabel.Blank, restored.at(0))
    }

    @Test
    fun writtenValuePersistsAndRemovalIsFinal() {
        val online = Presence().apply(PresenceEvent.Online, 0L, 300L)
        assertEquals(PresenceLabel.Online, online.at(30_000L))
        assertEquals(PresenceLabel.Blank, online.apply(PresenceEvent.Seen(""), 30_100L, 300L).at(30_100L))
        val seen = online.apply(PresenceEvent.Seen("18.47"), 30_100L, 300L)
        assertEquals(PresenceLabel.Seen("18.47"), seen.at(30_100L))
        val gone = seen.apply(PresenceEvent.Removed, 30_200L, 300L)
        assertEquals(PresenceLabel.Blank, gone.apply(PresenceEvent.Online, 30_300L, 300L).at(30_300L))
        assertEquals(PresenceLabel.Blank, gone.apply(PresenceEvent.Sent, 30_300L, 300L).at(30_300L))
    }

    @Test
    fun noSyntheticPresenceOutsideTheLingerWindow() {
        val none = Presence()
        assertEquals(PresenceLabel.Blank, none.at(500L))
        val sent = none.apply(PresenceEvent.Sent, 500L, 300L)
        assertEquals(PresenceLabel.Online, sent.at(799L))
        assertEquals(PresenceLabel.Blank, sent.at(800L))
        val seen = sent.apply(PresenceEvent.Seen("yesterday"), 600L, 300L)
        assertEquals(PresenceLabel.Seen("yesterday"), seen.at(600L))
        val again = seen.apply(PresenceEvent.Sent, 700L, 300L)
        assertEquals(PresenceLabel.Blank, again.at(1_000L))
        val online = Presence().apply(PresenceEvent.Online, 100L, 300L)
        assertEquals(PresenceLabel.Online, online.apply(PresenceEvent.Sent, 700L, 300L).at(1_000L))
    }

    @Test
    fun episodeOneRetainsTheWrittenTimeThroughTheRevealedPrefix() {
        val world = firstEpisode()
        val requestedClock = StoryClock(20 * 60 + 52)
        var matched = false
        for ((thread, state) in world.threads) {
            for (item in state.items.filterIsInstance<Item.Pill>()) {
                if (item.event.kind != "presence.seen") continue
                val written = checkNotNull(item.event.fields["when"])
                val speaker = checkNotNull(item.event.fields["who"]).trim()
                val contact = checkNotNull(world.cast.resolve(speaker))
                val cursor = ThreadPresence(thread, contact.id, 300)
                val snapshot = cursor.restore(world, item.seq) { it.toLong() }
                val label = snapshot.at(item.seq.toLong())
                assertTrue(label is PresenceLabel.Seen && label.written == written)
                val words = Lexicons.defaults
                val expected = words.text(LexKeys.CHAT_LAST_SEEN, "when" to written)
                assertTrue(label.subtitle(words) == expected)
                if (StoryClock.parse(written).getOrNull() == requestedClock) {
                    assertTrue(written != requestedClock.format())
                    assertTrue(expected.endsWith(written))
                    matched = true
                }
            }
        }
        assertTrue(matched, "Missing the required episode presence event")
    }

    @Test
    fun episodeOneIncomingMessageUsesTheDirectorLingerWindow() {
        val world = firstEpisode()
        val people =
            world.cast.contacts
                .filter { it.kind == ContactKind.PERSON }
                .map { it.id }
                .toSet()
        for ((thread, state) in world.threads) {
            val row = state.items.firstOrNull { it is Item.Bubble && it.from in people } as? Item.Bubble ?: continue
            val query = ThreadPresence(thread, row.from, 300)
            val before = query.restore(world, row.seq - 1) { 0 }
            if (before.at(500) == PresenceLabel.Online) continue
            val sent =
                query.restore(world, row.seq) { seq ->
                    check(seq <= row.seq)
                    if (seq == row.seq) 500 else 0
                }
            val words = Lexicons.defaults
            assertTrue(sent.at(500).subtitle(words) == words.text(LexKeys.CHAT_ONLINE))
            assertTrue(sent.at(799) == PresenceLabel.Online)
            assertTrue(sent.at(800).subtitle(words).isEmpty())
            return
        }
        error("No eligible incoming message")
    }

    private fun firstEpisode(): World {
        val (title, pack) = sample(referenceId, 1)
        val step = playFirstRight(pack, World.start(title, pack))
        assertTrue(step.block == Block.Ended)
        return step.world
    }

    @Test
    fun realVmItemsUseDirectorTimeAndIgnoreHiddenOrForeignEvents() {
        val (title, source) = sample()
        val start = World.start(title, source)
        val contact = start.cast.contacts.first { it.id != start.player }
        val thread = start.cast.threads.first { contact.id in it.members }
        val who = mapOf("who" to contact.name)
        val written = "9 Jan 2029 · 04.07"
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(thread.id)),
                Op.Sys(SysEvent("presence.seen", who + ("when" to written))),
                Op.Say(contact.id, Body.Text("Sample")),
                Op.Sys(SysEvent("group.removed", mapOf("target" to contact.id.value))),
                Op.Sys(SysEvent("presence.online", who)),
                Op.Lock("Stop", true),
            )
        val step = CheckedVm.run(EpisodePack(source.header, ops), start)
        val world = step.world
        val events = step.emits.filterIsInstance<Emit.ItemAdded>()
        assertEquals(4, events.size)
        val empty = ThreadPresence(thread.id, contact.id, 300)
        val seen = empty.reveal(world, events[0], 50)
        assertEquals(PresenceLabel.Seen(written), seen.at(50))
        val sent = seen.reveal(world, events[1], 500)
        assertEquals(PresenceLabel.Online, sent.at(799))
        assertEquals(PresenceLabel.Blank, sent.reveal(world, events[1], 700).at(800))
        val gone = sent.reveal(world, events[2], 600)
        assertEquals(PresenceLabel.Blank, gone.reveal(world, events[3], 610).at(610))
        val hidden = gone.restore(world, world.seq) { if (it == events.first().item.seq) 50L else null }
        assertEquals(PresenceLabel.Seen(written), hidden.at(900))
        val other = ThreadPresence(ThreadId("different"), contact.id, 300)
        assertEquals(PresenceLabel.Blank, other.reveal(world, events[1], 500).at(500))
        assertEquals(
            PresenceLabel.Blank,
            ThreadPresence(thread.id, start.player, 300).restore(world, world.seq) { 0 }.at(0),
        )
    }
}
