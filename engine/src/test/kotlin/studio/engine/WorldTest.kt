package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Inventory
import studio.engine.world.Item
import studio.engine.world.PinState
import studio.engine.world.Status
import studio.engine.world.World
import studio.engine.world.append
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SayMeta
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class WorldTest {
    @Test
    fun interfaceDefaultsDoNotChangeReplaysAndTitleWordsStillDo() {
        val (title, pack) = sample()
        val full = Lexicons.defaults.snapshot()
        val key = LexKeys.LIVE_SEND

        fun start(words: Map<String, String>) = World.start(title.copy(lexicon = words), pack)
        val initial = start(full)
        assertEquals(WorldHash.of(start(full - key)), WorldHash.of(initial))
        assertEquals(full[LexKeys.CHAT_TYPING], initial.lexicon[LexKeys.CHAT_TYPING])
        assertTrue(key !in initial.lexicon)
        val custom = start(full + (key to "Dispatch"))
        assertEquals("Dispatch", custom.lexicon[key])
        assertEquals("More", start(full + ("extra" to "More")).lexicon["extra"])
        assertNotEquals(WorldHash.of(initial), WorldHash.of(custom))
    }

    @Test
    fun deletionKeepsNoTextAndOnlyExplicitRetentionChangesTheReplay() {
        val (title, pack) = sample()
        val start = World.start(title, pack)
        val (id, thread) = start.threads.entries.first()
        val message = Item.Bubble(start.seq.inc(), null, start.player, Body.Text("Prior"))
        val deleted = Item.Deleted(message)
        val kept = Item.Deleted(message.copy(meta = SayMeta(lockKeeps = true)))
        assertEquals(deleted.copy(lockKeeps = true), kept)

        fun hash(item: Item.Deleted) =
            WorldHash.of(start.copy(threads = start.threads.putting(id, thread.append(item))))
        assertEquals(hash(deleted.copy(lockKeeps = false)), hash(deleted))
        assertNotEquals(hash(deleted.copy(lockKeeps = true)), hash(deleted))
    }

    @Test fun startsFromDeclaredDefaults() {
        val (sampleTitle, pack) = sample()
        startsFromDeclaredDefaults(sampleTitle, pack)
        startsFromDeclaredDefaults(sampleTitle.copy(seeds = null), pack)
    }

    private fun startsFromDeclaredDefaults(
        title: TitlePack,
        pack: EpisodePack,
    ) {
        val world = World.start(title, pack, seed = SEED)
        assertEquals(Status.RUNNING, world.status)
        assertTrue(world.flags.isEmpty())
        assertEquals(Rng(SEED), world.rng)
        assertEquals(title.manifest.meters.associate { it.id to it.start }, world.meters)
        val known = title.cast.threads.filter { it.preexisting }
        assertEquals(known.map { it.id }, world.threads.keys.toList())
        for (def in known) {
            val state = world.threads.getValue(def.id)
            assertEquals(def.members.toSet(), state.members)
            val history =
                title.seeds
                    ?.entries
                    .orEmpty()
                    .filter { it.thread == def.id }
            assertEquals(history.map { it.seq }, state.items.map { it.seq.toLong() })
            if (history.isEmpty()) assertTrue(state.items.isEmpty())
        }
    }

    @Test fun nextEpisodeStartsWithEarlierDecisions() {
        val (title, pack) = sample(episode = SECOND)
        val meter = title.manifest.meters.first()
        val inventory = Inventory(persistentMapOf(PinId("P01") to PinState(SECOND)))
        val carry = Carry(persistentSetOf(FlagId("OPEN")), inventory, persistentMapOf(meter.id to meter.max))
        val world = World.start(title, pack, carry)
        assertEquals(carry.flags, world.flags)
        assertEquals(carry.inventory, world.inventory)
        assertEquals(meter.max, world.meters[meter.id])
        assertEquals(SECOND, world.episode.episode)
    }

    private companion object {
        const val SECOND = 2
        const val SEED = 42L
    }
}
