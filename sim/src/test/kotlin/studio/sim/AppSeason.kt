package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals

/**
 * One evening as the app plays it, by somebody who answers at random or as [policy] says. [look] sees every frame that he
 * sees. A twin that knows only the answers has to show the same rows at every one of them, so a save tells the same story.
 */
@Suppress("LongParameterList") // All but the first three have a default.
internal fun CompiledInputs.evening(
    pack: EpisodePack,
    carry: Carry,
    seed: Long,
    pace: Pace = Pace.INSTANT,
    policy: Policy<Input> = Random(),
    look: (TitleSession, SessionState) -> Unit,
): Carry {
    val time =
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, carry = carry, dispatcher = dispatcher)
            },
            { it.state },
        )
    return time.use {
        val session = time.director
        time.observe(session.state) { look(session, it) }
        session.intent(Intent.SetPace(pace))
        var twin = Vm.run(pack, World.start(title, pack, carry))
        val same = {
            val alone = RevealedWorld(twin.world, twin.world.seq)
            assertEquals(rows(alone, twin.world), rows(session.state.value.view, twin.world), "Season $seed")
        }
        val player =
            LiveSession(session, title, pack, time::advance, Vm.run(pack, World.start(title, pack, carry))) { input ->
                same()
                twin = checkNotNull(Vm.apply(pack, twin.world, input).getOrNull())
            }
        assertEquals(Stop.ENDED, player.run(policy, Rng(seed)).stop, "Season $seed")
        same()
        checkNotNull(twin.world.result).carry
    }
}

/** Walks each road once: the answers of the last time up to the last fork that still has another one, then that one. */
internal class EveryRoad : Policy<Input> {
    private val taken = mutableListOf<Int>()
    private val ways = mutableListOf<Int>()
    private var fork = START

    override fun choose(
        moves: List<Move<Input>>,
        history: List<Input>,
        rng: Rng,
    ): Move<Input> {
        // A tap beside every answer leads nowhere and could go on for ever.
        val answers = moves.filter { it.key != null }.ifEmpty { moves }
        if (fork == taken.size) {
            taken += START
            ways += answers.size
        }
        check(ways[fork] == answers.size) { "The same answers led to another question" }
        return answers[taken[fork++]]
    }

    /** False once every road was walked. */
    fun turn(): Boolean {
        val last = taken.indices.lastOrNull { taken[it].inc() < ways[it] } ?: return false
        val next = taken[last].inc()
        taken.subList(last, taken.size).clear()
        ways.subList(last.inc(), ways.size).clear()
        taken += next
        fork = START
        return true
    }

    private companion object {
        const val START = 0
    }
}

/** Everything a phone can show of a world. */
private fun rows(
    view: RevealedWorld,
    world: World,
): List<List<Item>> = (world.threads.keys.map(OpContext::InThread) + OpContext.InScene).map { view.items(it).toList() }
