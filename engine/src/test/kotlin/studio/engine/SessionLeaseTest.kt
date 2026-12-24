package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

internal class SessionLeaseTest {
    @Test
    fun aTimedOutFlushRetainsOwnershipUntilTheWriterStops() {
        val disk = AtomicStore(MemoryFileSpace())
        val title = sample().first.manifest.id
        SaveRig(disk).use { rig ->
            val time = rig.time
            val actor = time.scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            val io = HeldIo()
            val loader = Loader(time.scope, SamplePacks(), { disk }, time.clock, io, actor)
            var first: TitleSession? = null
            time.scope.launch { first = loader.open(title).getOrNull() }
            time.advance(NOW)
            io.runOne()
            time.advance(NOW)
            val session = assertNotNull(first)
            session.intent(Intent.Close)
            time.advance(TIMEOUT)
            var second: Outcome<TitleSession>? = null
            time.scope.launch { second = time.director.open(title) }
            time.advance(NOW)
            val rejected = assertIs<Outcome.Err>(second)
            assertEquals(ProblemCode.SAVE_SESSION_OPEN, rejected.problems.single().code)
            io.drain()
            time.advance(NOW)
            assertEquals(SessionStatus.CLOSED, session.state.value.status)
            rig.close(rig.open())
        }
    }

    private class HeldIo : CoroutineDispatcher() {
        private val queue = ArrayDeque<Runnable>()

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            queue.addLast(block)
        }

        fun runOne() {
            queue.removeFirst().run()
        }

        fun drain() {
            while (queue.isNotEmpty()) runOne()
        }
    }

    private companion object {
        const val NOW = 0L
        const val TIMEOUT = 500L
    }
}
