package studio.sim

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Carry
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

/** The real session of an episode, its clock turned by hand. The same turns always give the same story. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SessionClock(
    val title: TitlePack,
    val pack: EpisodePack,
    val carry: Carry = Carry(),
    pace: Pace = Pace.NORMAL,
) : AutoCloseable {
    private val time = TestCoroutineScheduler()
    private val dispatcher = StandardTestDispatcher(time)
    private val scope = CoroutineScope(dispatcher)
    private val clock =
        object : WallClock {
            override fun monotonicMs() = time.currentTime

            override fun epochMs() = time.currentTime
        }
    val session = TitleSession(scope, title, pack, clock, carry = carry, dispatcher = dispatcher)

    init {
        session.intent(Intent.SetPace(pace))
        session.intent(Intent.Resume)
        advance(NOW)
    }

    fun advance(ms: Long) {
        time.advanceTimeBy(ms)
        time.runCurrent()
    }

    override fun close() {
        session.intent(Intent.Close)
        advance(NOW)
        scope.cancel()
    }

    private companion object {
        const val NOW = 0L
    }
}
