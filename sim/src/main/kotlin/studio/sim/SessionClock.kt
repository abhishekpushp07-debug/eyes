package studio.sim

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.suspendCancellableCoroutine
import studio.engine.director.Pace
import studio.engine.director.Sleeper
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Carry
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.util.PriorityQueue
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.resume

/** The real session of an episode, its clock turned by hand. The same turns always give the same story. */
internal class SessionClock(
    val title: TitlePack,
    val pack: EpisodePack,
    val carry: Carry = Carry(),
    pace: Pace = Pace.NORMAL,
) : AutoCloseable {
    private val time = HandTime()
    private val scope = CoroutineScope(time)
    val now: Long get() = time.monotonicMs()
    val session = TitleSession(scope, title, pack, time, time, carry, dispatcher = time)

    init {
        session.intent(Intent.SetPace(pace))
        session.intent(Intent.Resume)
        advance(NOW)
    }

    fun advance(ms: Long) = time.advance(ms)

    override fun close() {
        session.intent(Intent.Close)
        advance(NOW)
        scope.cancel()
    }
}

/** Whoever sleeps wakes in the order of his time, and of two at the same time the one who lay down first. */
private class HandTime :
    CoroutineDispatcher(),
    WallClock,
    Sleeper {
    private class Asleep(
        val until: Long,
        val order: Int,
        val wake: CancellableContinuation<Unit>,
    )

    private val ready = ArrayDeque<Runnable>()
    private val asleep = PriorityQueue(compareBy<Asleep>({ it.until }, { it.order }))
    private var now = NOW
    private var order = FIRST

    override fun monotonicMs() = now

    override fun epochMs() = now

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        ready += block
    }

    override suspend fun sleep(ms: Long) {
        if (ms > NOW) suspendCancellableCoroutine { asleep += Asleep(now + ms, order++, it) }
    }

    fun advance(ms: Long) {
        val end = now + ms
        work()
        while (true) {
            val next = asleep.peek()?.takeIf { it.until <= end } ?: break
            asleep.remove(next)
            now = next.until
            next.wake.resume(Unit)
            work()
        }
        now = end
    }

    private fun work() {
        while (true) (ready.removeFirstOrNull() ?: return).run()
    }
}

private const val NOW = 0L
private const val FIRST = 0
