package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.world.Carry
import studio.engine.world.Inventory
import studio.engine.world.PinState
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class WorldTest {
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
