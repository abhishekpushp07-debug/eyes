package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import studio.engine.world.Carry
import studio.engine.world.PlayerPin
import studio.engine.world.SeasonState
import studio.engine.world.Stats
import studio.engine.world.Status
import studio.engine.world.World
import studio.engine.world.hints
import studio.engine.world.inputs
import studio.engine.world.pins
import studio.engine.world.playerPins
import studio.engine.world.save
import studio.engine.world.wrongAttempts
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class CarryTest {
    @Test fun theFirstEndingEnablesTheSecondEpisodesBranch() {
        val (sampleTitle, first) = sample()
        theFirstEndingEnablesTheSecondEpisodesBranch(sampleTitle, first)
        theFirstEndingEnablesTheSecondEpisodesBranch(sampleTitle.copy(seeds = null), first)
    }

    private fun theFirstEndingEnablesTheSecondEpisodesBranch(
        title: TitlePack,
        first: EpisodePack,
    ) {
        val empty = SeasonState()
        val start = World.start(title, first, empty.carryFor(FIRST))
        val ended = playFirstRight(first, start).world
        assertEquals(Status.ENDED, ended.status)
        val result = assertNotNull(ended.result)
        val season = empty.record(result)
        assertTrue(empty.results.isEmpty())
        assertEquals(Carry(), season.carryFor(FIRST))
        assertFailsWith<IllegalArgumentException> { empty.carryFor(SECOND) }
        val second = sample(episode = SECOND).second
        val next = World.start(title, second, season.carryFor(SECOND))
        assertTrue(result.flags.isNotEmpty())
        assertTrue(result.carry.pins.isNotEmpty())
        assertEquals(ended.inventory, next.inventory)
        assertEquals(ended.flags, next.flags)
        assertEquals(ended.meters, next.meters)
        assertEquals(ended.cards, next.cards)
        assertEquals(start.threads.mapValues { it.value.items }, next.threads.mapValues { it.value.items })
        if (title.seeds == null) assertTrue(next.threads.values.all { it.items.isEmpty() })
        assertTrue(next.patience.values.all { it == title.manifest.proof.patience })
        val gate =
            second.ops.indexOfFirst { op ->
                op is Op.JumpUnless && op.expr.holds(next.flags) && !op.expr.holds(emptySet())
            }
        assertTrue(gate >= ZERO)
        val branch = second.ops[gate] as Op.JumpUnless
        val visited = visit(second, next)
        assertTrue((gate.inc() until branch.to).all { it in visited })
    }

    @Test
    fun episodeTwoKeepsOnePointOfPatienceWhenTheTitleDisablesReset() {
        val (title, first) = sample()
        val codec = TitleManifest.serializer()
        val manifest = Json.encodeToJsonElement(codec, title.manifest).jsonObject
        val proof = manifest["proof"]?.jsonObject.orEmpty() + ("resetEachEpisode" to JsonPrimitive(false))
        val changed = JsonObject(manifest + ("proof" to JsonObject(proof)))
        val continuous = title.copy(manifest = Json.decodeFromJsonElement(codec, changed))
        val start = World.start(continuous, first)
        val contact = start.patience.keys.first { it != start.player }
        assertTrue(start.patience.getValue(contact) > FIRST)
        val ended = start.copy(patience = start.patience.putting(contact, FIRST)).finish()
        val next = World.start(continuous, sample(episode = SECOND).second, ended.carry)
        assertEquals(FIRST, next.patience[contact])
    }

    @Test fun bookmarksAndTotalsPersistButAttemptsAndPatienceRestart() {
        val (title, pack) = sample()
        val start = World.start(title, pack, Carry(counters = Stats(inputs = FIRST)))
        val contact = start.player
        val thread =
            title.cast.threads
                .first()
                .id
        val used =
            start.copy(
                patience = persistentMapOf(contact to ZERO),
                inventory = start.inventory.save(PlayerPin(thread, FIRST, FIRST)),
                stats =
                    Stats(
                        inputs = SECOND,
                        wrong = FIRST,
                        hints = FIRST,
                        attempts = persistentMapOf(ZERO to SECOND),
                    ),
            )
        val result = used.finish()
        assertEquals(SECOND, result.inputs)
        assertEquals(FIRST, result.wrongAttempts)
        assertEquals(FIRST, result.hints)
        assertEquals(
            thread,
            result.carry.playerPins
                .single()
                .thread,
        )
        val next = World.start(title, sample(episode = SECOND).second, result.carry)
        assertEquals(FIRST + SECOND, next.counters.inputs)
        assertTrue(next.stats.attempts.isEmpty())
        assertEquals(title.manifest.proof.patience, next.patience[contact])
        val continuous = used.copy(proof = used.proof.copy(resetEachEpisode = false)).finish()
        assertEquals(ZERO, continuous.carry.patience[contact])
    }

    private fun visit(
        pack: EpisodePack,
        start: World,
    ): Set<Int> {
        var step = CheckedVm.run(pack, start)
        val visited = step.visited.toMutableSet()
        repeat(INPUT_LIMIT) {
            val input = firstRightInput(pack, step.block)
            if (input == null) {
                assertEquals(Status.ENDED, step.world.status)
                return visited
            }
            step = validStep(pack, step.world, input)
            visited.addAll(step.visited)
        }
        error("Episode did not reach its final lock")
    }

    private companion object {
        const val ZERO = 0
        const val FIRST = 1
        const val SECOND = 2
    }
}
