package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.query.Watch
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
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
            val before = episode(inputs.episodes.first(), Carry())
            val taken = readers.filterKeys { way -> flag(way) in before.flags }.values.single()
            val burns = LAMP in episode(inputs.episodes.last(), before).flags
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

        private fun episode(
            pack: EpisodePack,
            carry: Carry,
        ): Carry {
            val time =
                VirtualDirector<TitleSession, SessionState>(
                    { scope, clock ->
                        val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                        TitleSession(scope, inputs.title, pack, clock, carry = carry, dispatcher = dispatcher)
                    },
                    { it.state },
                )
            return time.use {
                val session = time.director
                time.observe(session.state, ::look)
                session.intent(Intent.SetPace(Pace.INSTANT))
                var twin = Vm.run(pack, World.start(inputs.title, pack, carry))
                val same = {
                    assertEquals(
                        rows(RevealedWorld(twin.world, twin.world.seq), twin.world),
                        rows(session.state.value.view, twin.world),
                    )
                }
                val player =
                    LiveSession(session, inputs.title, pack, time::advance, carry) { input ->
                        same()
                        twin = checkNotNull(Vm.apply(pack, twin.world, input).getOrNull())
                    }
                assertEquals(Stop.ENDED, player.run(Random(), Rng(seed)).stop, "Season $seed")
                same()
                checkNotNull(twin.world.result).carry
            }
        }

        /** Everything a phone can show of a world. */
        private fun rows(
            view: RevealedWorld,
            world: World,
        ): List<List<Item>> =
            (world.threads.keys.map(OpContext::InThread) + OpContext.InScene).map { view.items(it).toList() }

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
