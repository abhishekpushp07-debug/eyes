package studio.app

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.app.debug.StallDetector

class StallDetectorTest {
    private class Queue : CoroutineDispatcher() {
        val work = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            work.addLast(block)
        }

        fun drain() {
            while (work.isNotEmpty()) work.removeFirst().run()
        }
    }

    private val main = Queue()
    private val worker = Queue()
    private val ticks = Channel<Unit>(Channel.RENDEZVOUS)
    private val stalls = mutableListOf<StallDetector.Stall>()
    private val receivers = mutableListOf<Pair<String, Long>>()
    private var now = 0L
    private val detector = StallDetector({ now }, stalls::add) { name, ms -> receivers.add(name to ms) }

    private fun start(
        debug: Boolean = true,
        interfaceTest: Boolean = false,
        dispatcher: CoroutineDispatcher = main,
        target: Thread = Thread.currentThread(),
    ) = CoroutineScope(worker).launch {
        detector.watch(debug, interfaceTest, dispatcher, worker, target) {
            assertEquals(10L, it)
            ticks.receive()
        }
    }.also { worker.drain() }

    private fun advance(ms: Long) {
        now += ms
        assertTrue(ticks.trySend(Unit).isSuccess)
        worker.drain()
    }

    private fun syntheticDecode(entered: CompletableDeferred<Thread>, release: CountDownLatch) {
        entered.complete(Thread.currentThread())
        check(release.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun capturesBlockedMainStackAt150VirtualMilliseconds() = runBlocking {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { lane ->
            val entered = CompletableDeferred<Thread>()
            val release = CountDownLatch(1)
            val blocked = launch(lane) { syntheticDecode(entered, release) }
            val job = start(dispatcher = lane, target = entered.await())
            try {
                advance(150)
                val report = stalls.single()
                assertEquals(150L, report.waitMs)
                assertTrue(report.stack.any { it.methodName == "syntheticDecode" })
            } finally {
                job.cancel()
                release.countDown()
                blocked.join()
                // Flush the cancelled ping before draining the watchdog's completion.
                launch(lane) {}.join()
                worker.drain()
                assertTrue(job.isCompleted)
            }
        }
    }

    @Test
    fun interfaceTestDetectsAt100OnlyOnceAndRearmsAfterRecovery() {
        val job = start(debug = false, interfaceTest = true)
        advance(99)
        assertTrue(stalls.isEmpty())
        advance(1)
        now += 500
        worker.drain()
        assertEquals(1, main.work.size)
        assertEquals(100L, stalls.single().waitMs)
        main.drain()
        worker.drain()
        advance(100)
        assertEquals(listOf(100L, 100L), stalls.map { it.waitMs })
        job.cancel()
        main.drain()
        worker.drain()
        assertTrue(job.isCompleted)
        assertTrue(main.work.isEmpty())
    }

    @Test
    fun timelyMainAckSurvivesSlowWatchdogAndLateAckHasNoFabricatedStack() {
        val job = start()
        now = 99
        main.drain()
        advance(300)
        assertTrue(stalls.isEmpty())
        now += 120
        main.drain()
        advance(5)
        assertEquals(StallDetector.Stall(120L, emptyList()), stalls.single())
        job.cancel()
        main.drain()
        worker.drain()
        assertTrue(job.isCompleted)
    }

    @Test
    fun releasePostsNothing() {
        assertTrue(start(debug = false).isCompleted)
        assertTrue(main.work.isEmpty())
        assertTrue(stalls.isEmpty())
    }

    @Test
    fun receiversRetainResultAndFailureAndAlwaysRecordDuration() {
        val result = detector.timeReceiver("first") {
            now += 7
            "value"
        }
        assertEquals("value", result)
        val failure = IllegalStateException()
        assertSame(failure, assertFailsWith<IllegalStateException> {
            detector.timeReceiver("second") {
                now += 120
                throw failure
            }
        })
        assertEquals(listOf("first" to 7L, "second" to 120L), receivers)
    }
}
