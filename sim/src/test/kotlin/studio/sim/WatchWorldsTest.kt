package studio.sim

import org.junit.Test
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** `p53` as the app plays it: somebody reads along, and only the way of one message decides where he stands at night. */
internal class WatchWorldsTest {
    private val inputs =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p53")).getOrNull())
    private val threads =
        inputs.title.cast.threads
            .map { it.id }

    @Test
    fun whoReadsTheKeyStandsOnTheJetty() {
        val worlds = mutableMapOf<Set<String>, Boolean>()
        for (first in ends(inputs.episodes.first(), Carry())) {
            val carry = checkNotNull(first.result).carry
            val seen = carry.flags.map { it.value }.toSet()
            val nights = ends(inputs.episodes.last(), carry).map { LAMP in it.flags }.toSet()
            worlds[seen] = nights.single()
        }
        val chosen = worlds.keys.map { it intersect ways }.toSet()
        assertEquals(setOf(setOf("TYPED"), setOf("TEXTED"), setOf("SAID")), chosen)
        for ((flags, burns) in worlds) {
            val typed = "TYPED" in flags && "CUT" !in flags
            assertEquals(typed || ("TEXTED" in flags && "GRANTED" in flags), burns, "$flags")
        }
    }

    /** Every world in which one episode can end, whatever the player answers. */
    private fun ends(
        pack: EpisodePack,
        carry: Carry,
    ): List<World> {
        val open = ArrayDeque(listOf(Vm.run(pack, World.start(inputs.title, pack, carry))))
        val ends = mutableMapOf<Any, World>()
        while (open.isNotEmpty()) {
            val step = open.removeLast()
            if (step.world.result != null) {
                ends[WorldHash.of(step.world)] = step.world
                continue
            }
            val moves = VmMoves.valid(pack, step, Rng(SEED), inputs.title.manifest.vocab)
            assertTrue(moves.isNotEmpty(), "Stuck: ${step.block}")
            // A tap beside every answer leads nowhere and could go on for ever.
            for (move in moves
                .filter {
                    it.key != null
                }.ifEmpty { moves }) {
                open.addLast(checkNotNull(Vm.apply(pack, step.world, move.input).getOrNull()))
            }
        }
        return ends.values.toList()
    }

    @Test
    fun everySignIsTrueAndCameBeforeTheQuestion() {
        val nights = List(SEASONS) { Season(it.toLong()).play() }
        assertEquals(setOf(true, false), nights.toSet())
    }

    /** One player's two evenings. He decides by the seed and sees only what the session shows. */
    private inner class Season(
        private val seed: Long,
    ) {
        private val noticed = mutableSetOf<ThreadId>()
        private var readers = emptyMap<Target, Set<ContactId>>()

        /** Whether the lamp burns. It burns when somebody could read the way that the player took, and never else. */
        fun play(): Boolean {
            val before = inputs.evening(inputs.episodes.first(), Carry(), seed) { _, frame -> look(frame) }
            val taken = readers.filterKeys { way -> flag(way) in before.flags }.values.single()
            val night = inputs.evening(inputs.episodes.last(), before, seed) { _, frame -> look(frame) }
            val burns = LAMP in night.flags
            assertEquals(taken.isNotEmpty(), burns, "Season $seed, ${before.flags}")
            return burns
        }

        private fun flag(way: Target): FlagId =
            inputs.episodes
                .first()
                .interactions
                .single { it.tool == "channel" }
                .options
                .single { way in it.targets }
                .flags
                .single()

        private fun look(frame: SessionState) {
            for (thread in threads) {
                if (Watch.sign(frame, thread) == null) continue
                noticed.add(thread)
                assertTrue(Watch.readersOf(frame, thread).isNotEmpty(), "Season $seed: a sign and nobody there")
            }
            val asked = Watch.channel(frame) ?: return
            readers =
                asked.ways.associateWith { way ->
                    (way as? Target.Thread)?.let { Watch.readersOf(frame, it.id) }.orEmpty()
                }
            if (readers.getValue(Target.Thread(CHAT)).isNotEmpty()) assertTrue(CHAT in noticed, "Season $seed: no sign")
        }
    }

    private companion object {
        const val SEED = 53L
        const val SEASONS = 2_000
        val CHAT = ThreadId("chat")
        val LAMP = FlagId("LAMP")
        val ways = setOf("TYPED", "TEXTED", "SAID")
    }
}
