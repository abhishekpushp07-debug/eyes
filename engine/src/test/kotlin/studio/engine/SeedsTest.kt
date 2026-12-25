package studio.engine

import studio.engine.director.RevealedWorld
import studio.engine.query.ThreadRows
import studio.engine.query.ThreadSelection
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.Seeds
import studio.engine.world.World
import studio.engine.world.resolveAnchor
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class SeedsTest {
    private val thread = ThreadId("existing")
    private val entries = (-3L..-1L).map { SeedEntry(it, thread, StoryInstant(it), ContactId("a"), "Old $it") }
    private val history = SeedHistory(entries.reversed(), mapOf(thread to 12))

    @Test
    fun seedsAreSearchableReadAndAddressableWithoutNewActivity() {
        val seeds = Seeds.start(history)
        assertEquals(entries, seeds.entries(thread))
        assertEquals(12, seeds.earlierCount(thread))
        assertEquals(entries[1], seeds.anchor(thread, -2L))
        assertNull(seeds.anchor(ThreadId("other"), -2L))
        assertNull(seeds.anchor(thread, 0L))
        assertEquals(entries, seeds.search(thread, "OLD"))
        assertEquals(listOf(-3L, -2L, -1L), seeds.activities(thread).map { it.seq })
        assertTrue(seeds.activities(thread).none { it.countsAsUnread })
    }

    @Test
    fun inheritanceDoesNotReseedOrCreateCountOnlyMessages() {
        val onlyCount = SeedHistory(emptyList(), mapOf(thread to 90))
        val first = Seeds.start(onlyCount)
        assertSame(first, Seeds.start(history, first))
        assertEquals(90, first.earlierCount(thread))
        assertTrue(first.activities(thread).isEmpty())
        assertTrue(first.search(thread, "old").isEmpty())
    }

    @Test
    fun emittedMiniArchiveIsVisibleAtStartupAndNeverReplayedAsArrivals() {
        val (title, first) = sample()
        val archived = assertNotNull(title.seeds).entries
        assertTrue(archived.isNotEmpty())
        val world = World.start(title, first)
        val ended = playFirstRight(first, world).world
        for ((id, expected) in archived.groupBy { it.thread }) {
            val items = world.threads.getValue(id).items
            assertEquals<List<Item>>(
                expected.map { Item.Bubble(it.seq.toInt(), it.at, it.sender, Body.Text(it.text)) },
                items,
            )
            val anchor = Anchor.ByText(id, expected.last().text)
            assertEquals<Item?>(items.last(), world.resolveAnchor(anchor))
            val bubbles =
                ended.threads
                    .getValue(id)
                    .items
                    .filterIsInstance<Item.Bubble>()
            assertEquals<List<Item>>(items, bubbles)
        }
        val next = World.start(title, sample(episode = 2).second, assertNotNull(ended.result).carry)
        assertEquals(world.threads, next.threads)
        assertNull(next.clock)
        assertEquals(0, next.seq)
    }

    @Test
    fun threeSeededChatMessagesAreReadBeforeAnyRevealAndAnchorToTheRightThread() {
        val title = miniChat()
        val world = World.start(title, sample().second)
        val chat = title.cast.threads.single { it.preexisting && it.kind == ThreadKind.CHAT }
        val items = world.threads.getValue(chat.id).items
        assertEquals(listOf(-3, -2, -1), items.map { it.seq })
        assertNull(world.clock)
        assertNull(RevealedWorld(world, 0).storyClock)
        assertEquals(1, world.nextSeq)
        val activity = assertNotNull(Seeds.from(title)).activities(chat.id)
        val row = ThreadSelection(chat, null, activity, Long.MIN_VALUE)
        val now = StoryInstant(5L)
        assertEquals(
            0,
            ThreadRows
                .project(listOf(row), now)
                .single()
                .activity.unread,
        )
        val incoming = row.copy(activities = activity.map { it.copy(countsAsUnread = true) })
        assertEquals(
            0,
            ThreadRows
                .project(listOf(incoming), now)
                .single()
                .activity.unread,
        )
        val named = Anchor.ByText(chat.id, "SAMPLE TWO")
        assertEquals<Item?>(items[1], world.resolveAnchor(named, revealedThrough = 0))
        assertEquals<Item?>(items[1], world.resolveAnchor(Anchor.LastFromContact(chat.id)))
        assertNull(world.resolveAnchor(Anchor.ByText(ThreadId("other"), named.fragment)))
        assertNull(world.resolveAnchor(Anchor.ByText(chat.id, " ")))
    }

    @Test
    fun savingASeedAndReceivingALiveReplyPreservesOrderAndTheBookmarkAcrossEpisodes() {
        val title = miniChat()
        val line = assertNotNull(title.seeds).entries[1]
        val thread = line.thread
        val live = StoryInstant(30L)
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(thread)),
                Op.Say(line.sender, Body.Text(line.text), at = live),
                Op.Lock("Done", true),
            )
        val pack = EpisodePack(sample().second.header, ops)
        val start = World.start(title, pack)
        val saved = Input.SavePin(thread, line.seq.toInt())
        val step = assertNotNull(CheckedVm.apply(pack, start, saved).getOrNull())
        assertEquals(Block.Ended, step.block)
        val world = step.world
        assertEquals(
            listOf(-3, -2, -1, 1),
            world.threads
                .getValue(thread)
                .items
                .map { it.seq },
        )
        assertEquals(listOf(1), step.emits.filterIsInstance<Emit.ItemAdded>().map { it.item.seq })
        assertEquals(live, world.clock)
        val beforeReveal = RevealedWorld(world, 0)
        assertNull(beforeReveal.storyClock)
        assertEquals(live, beforeReveal.nextTimed)
        assertEquals(live, RevealedWorld(world, 1).storyClock)
        val anchor = Anchor.ByText(thread, line.text)
        assertEquals(-2, world.resolveAnchor(anchor, revealedThrough = 0)?.seq)
        assertEquals(1, world.resolveAnchor(anchor)?.seq)
        assertEquals(1, world.resolveAnchor(Anchor.LastFromContact(thread))?.seq)
        val next = World.start(title, sample(episode = 2).second, assertNotNull(world.result).carry)
        assertEquals(setOf(PlayerPin(thread, -2, pack.header.episode)), next.inventory.playerPins)
        assertEquals(start.threads, next.threads)
        assertNull(RevealedWorld(next, 0).storyClock)
        assertEquals(-2, next.resolveAnchor(anchor)?.seq)
    }

    @Test
    fun malformedHistoryCannotAliasSequencesOrLeaveAPartialThread() {
        val title = miniChat()
        val entries = assertNotNull(title.seeds).entries
        val first = entries.first()
        val invalid =
            listOf(
                first.copy(seq = 0L),
                first.copy(seq = -2L),
                first.copy(seq = Long.MIN_VALUE),
                first.copy(seq = -3L - (1L shl 32)),
                first.copy(thread = ThreadId("unbound")),
                first.copy(sender = ContactId("unbound")),
                first.copy(at = StoryInstant(99L)),
            )
        val pack = sample().second
        val empty = World.start(title.copy(seeds = null), pack)
        val histories = invalid.map { listOf(it) + entries.drop(1) } + listOf(entries.reversed())
        for (rows in histories) {
            val malformed = title.copy(seeds = SeedHistory(rows))
            assertEquals(empty, World.start(malformed, pack))
        }
        val countOnly = title.copy(seeds = SeedHistory(emptyList(), mapOf(first.thread to 10)))
        assertEquals(empty.threads, World.start(countOnly, pack).threads)
    }

    private fun miniChat(): TitlePack {
        val title = sample().first
        val chat = title.cast.threads.first { it.kind == ThreadKind.CHAT }
        val existing = ThreadDef(chat.id, chat.written, chat.kind, chat.title, chat.host, chat.members, true)
        val cast = Cast(title.cast.contacts, title.cast.threads.map { if (it.id == chat.id) existing else it })
        val me = cast.contacts.single { it.kind == ContactKind.ME }.id
        val sender = chat.members.first { it != me }
        val entries =
            listOf(
                SeedEntry(-3L, chat.id, StoryInstant(1L), sender, "Sample one"),
                SeedEntry(-2L, chat.id, StoryInstant(2L), sender, "Sample two"),
                SeedEntry(-1L, chat.id, StoryInstant(3L), me, "Sample three"),
            )
        val bytes = title.copy(cast = cast, seeds = SeedHistory(entries)).encode()
        return assertNotNull(TitlePack.decode(bytes).getOrNull())
    }
}
