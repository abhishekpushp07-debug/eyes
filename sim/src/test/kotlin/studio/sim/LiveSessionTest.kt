package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Rng
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class LiveSessionTest {
    @Test
    fun sameSeedFollowsTheSameScheduleAtNormalPace() {
        val data = LocalSimulation.mini
        val normal = runLiveSession(data, SEED, Pace.NORMAL)
        assertEquals(normal, runLiveSession(data, SEED, Pace.NORMAL))
        assertTrue(normal.virtualMs > runLiveSession(data, SEED, Pace.INSTANT).virtualMs)
    }
}

internal fun runLiveSession(
    data: CompiledInputs,
    seed: Long,
    pace: Pace,
    watch: (SessionState) -> Unit = {},
    observe: (SessionState, Input) -> Unit = { _, _ -> },
): SessionRun {
    val pack = data.episodes.first()
    return data.liveSession().use { time ->
        val session = time.director
        session.intent(Intent.SetPace(pace))
        val bot = LiveSession(session, data.title, pack, time::advance) { observe(session.state.value, it) }
        val record = bot.run(Random<Input>(), Rng(seed))
        val state = session.state.value
        val summary = "$record ${state.status} ${state.director.mode} ${state.director.locked}"
        assertEquals(Stop.ENDED, record.stop, "Session run $seed $summary")
        assertTrue(record.revealed > ZERO)
        time.timeline().forEach { watch(it.state) }
        session.intent(Intent.Close)
        time.advance(NOW)
        record
    }
}

internal fun CompiledInputs.liveSession(): VirtualDirector<TitleSession, SessionState> =
    VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, episodes.first(), clock, dispatcher = dispatcher)
        },
        { it.state },
    )

private const val NOW = 0L
private const val SEED = 0L
private const val ZERO = 0
