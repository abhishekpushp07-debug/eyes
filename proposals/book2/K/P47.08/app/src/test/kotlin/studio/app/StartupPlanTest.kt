package studio.app

import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import studio.app.startup.StartupPlan
import studio.app.startup.StartupPlan.Access

class StartupPlanTest {
    private val before = listOf("settings", "tier", "crash", "store")
    private val after = listOf("purchases", "delivery", "configuration", "sync", "exit", "profile")

    private class Boot(debug: Boolean = true, val inject: Access? = null) : StartupPlan.Host {
        private val queue = ArrayDeque<Runnable>()
        private var onMain = false

        private inner class Lane(val main: Boolean) : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                queue.addLast(Runnable {
                    onMain = main
                    block.run()
                })
            }
        }

        private val main = Lane(true)
        private val plan = StartupPlan(main, Lane(false), debug)
        private val frame = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        var monitor: ((Access) -> Nothing)? = null
        var restores = 0

        var cancelAt: String? = null
        var onFault: ((IllegalStateException) -> Unit)? = null
        private lateinit var current: Job

        fun start() = CoroutineScope(main).async { plan.boot(this@Boot) }.also {
            current = it
            drain()
        }

        private fun drain() {
            while (queue.isNotEmpty()) queue.removeFirst().run()
        }

        fun draw() {
            frame.complete(Unit)
            drain()
        }

        override fun monitorMainThread(onAccess: (Access) -> Nothing): AutoCloseable {
            check(onMain && monitor == null && events.isEmpty())
            monitor = onAccess
            return AutoCloseable {
                check(onMain && monitor != null)
                monitor = null
                restores++
            }
        }

        private fun record(name: String, expectedMain: Boolean = false) {
            check(expectedMain == onMain) { "Wrong dispatcher for $name" }
            events.add(name)
            if (cancelAt == name) current.cancel()
        }

        override suspend fun readSettings() = record("settings")
        override suspend fun probeTier() = record("tier")
        override fun armCrashGuard() = record("crash", true)
        override fun initializeStore() {
            record("store", true)
            if (inject != null) try {
                monitor?.invoke(inject)
            } catch (failure: IllegalStateException) {
                val handler = onFault ?: throw failure
                handler(failure)
            }
        }

        override suspend fun awaitFirstFrame() {
            check(onMain)
            frame.await()
            record("frame", true)
        }

        override fun queryPurchases() = record("purchases")
        override fun startDelivery() = record("delivery")
        override fun loadConfiguration() = record("configuration")
        override fun startSync() = record("sync")
        override fun readExitHistory() = record("exit")
        override fun installProfile() = record("profile")
    }

    @Test
    fun coldBootDrainsBothQueuesBeforeAnIndependentFrameSignal() {
        val boot = Boot()
        assertTrue(boot.events.isEmpty())
        val run = boot.start()
        assertEquals(before, boot.events)
        assertFalse(run.isCompleted)
        assertTrue(boot.monitor != null)
        boot.draw()
        boot.draw()
        assertTrue(run.isCompleted)
        runBlocking { run.await() }
        assertEquals(before + "frame" + after, boot.events)
        assertEquals(1, boot.restores)
        assertNull(boot.monitor)
    }

    @Test
    fun everyMainIoViolationStopsBootAndRestoresPolicy() {
        for (access in Access.entries) {
            val boot = Boot(inject = access)
            val run = boot.start()
            assertTrue(run.isCompleted)
            val fault = assertFailsWith<IllegalStateException> { runBlocking { run.await() } }
            assertTrue(fault.message.orEmpty().contains(access.name))
            boot.draw()
            assertEquals(before, boot.events)
            assertEquals(1, boot.restores)
            assertNull(boot.monitor)
        }
    }

    @Test
    fun cancellationWhileWaitingInvalidatesTheFrame() {
        val boot = Boot()
        val run = boot.start()
        run.cancel()
        boot.draw()
        assertTrue(run.isCancelled && run.isCompleted)
        assertEquals(before, boot.events)
        assertEquals(1, boot.restores)
    }

    @Test
    fun cancellationInsideALaunchStopsTheNextOneAndCannotRestartBoot() {
        val sequence = before + "frame" + after
        val unexpected = mutableListOf<String>()
        for (step in sequence.dropLast(1)) {
            val boot = Boot().apply { cancelAt = step }
            val run = boot.start()
            boot.draw()
            assertTrue(run.isCancelled && run.isCompleted)
            assertEquals(1, boot.restores)
            assertNull(boot.monitor)
            val expected = sequence.take(sequence.indexOf(step) + 1)
            if (boot.events != expected) unexpected += "$step started ${boot.events.drop(expected.size)}"
            val duplicate = boot.start()
            assertFailsWith<IllegalStateException> { runBlocking { duplicate.await() } }
            assertEquals(1, boot.restores)
        }
        assertTrue(unexpected.isEmpty(), unexpected.joinToString())
    }

    @Test
    fun interceptedMainAccessStillFailsBeforeTheFrame() {
        for (access in Access.entries) {
            var caught: IllegalStateException? = null
            val boot = Boot(inject = access).apply { onFault = { caught = it } }
            val run = boot.start()
            boot.draw()
            assertTrue(caught != null)
            assertEquals(before, boot.events)
            val fault = assertFailsWith<IllegalStateException> { runBlocking { run.await() } }
            assertSame(caught, fault)
            assertEquals(1, boot.restores)
            assertNull(boot.monitor)
        }
    }

    @Test
    fun hostFailureAfterInterceptingAccessStaysPrimary() {
        val primary = UnsupportedOperationException("Host failed")
        val boot = Boot(inject = Access.NETWORK).apply { onFault = { throw primary } }
        val run = boot.start()
        val failure = assertFailsWith<UnsupportedOperationException> { runBlocking { run.await() } }
        assertSame(primary, failure)
        assertEquals(before, boot.events)
        assertEquals(1, boot.restores)
        assertNull(boot.monitor)
    }

    @Test
    fun competingBootCannotStartASecondChain() {
        val boot = Boot()
        val original = boot.start()
        val duplicate = boot.start()
        assertTrue(duplicate.isCompleted)
        assertFailsWith<IllegalStateException> { runBlocking { duplicate.await() } }
        boot.draw()
        assertTrue(original.isCompleted)
        runBlocking { original.await() }
        assertEquals(before + "frame" + after, boot.events)
    }

    @Test
    fun releaseStillWaitsWithoutInstallingTheDebugMonitor() {
        val boot = Boot(debug = false)
        val run = boot.start()
        assertNull(boot.monitor)
        assertEquals(before, boot.events)
        boot.draw()
        assertTrue(run.isCompleted)
        runBlocking { run.await() }
        assertEquals(before + "frame" + after, boot.events)
        assertEquals(0, boot.restores)
    }
}
