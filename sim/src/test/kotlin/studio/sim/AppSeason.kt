package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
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
 * One evening as the app plays it, by somebody who answers at random. [look] sees every frame that he sees. A twin that
 * knows only the answers has to show the same rows at every one of them, so a save tells the same story.
 */
internal fun CompiledInputs.evening(
    pack: EpisodePack,
    carry: Carry,
    seed: Long,
    pace: Pace = Pace.INSTANT,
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
        assertEquals(Stop.ENDED, player.run(Random(), Rng(seed)).stop, "Season $seed")
        same()
        checkNotNull(twin.world.result).carry
    }
}

/** Everything a phone can show of a world. */
private fun rows(
    view: RevealedWorld,
    world: World,
): List<List<Item>> = (world.threads.keys.map(OpContext::InThread) + OpContext.InScene).map { view.items(it).toList() }
