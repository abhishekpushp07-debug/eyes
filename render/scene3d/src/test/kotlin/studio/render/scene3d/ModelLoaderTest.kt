package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.filament.LoadState
import studio.render.scene3d.filament.ModelDriver
import studio.render.scene3d.filament.ModelLoader
import studio.render.scene3d.filament.SceneFault
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

internal class ModelLoaderTest {
    private class Queue : Executor {
        private val tasks = ArrayDeque<Runnable>()

        override fun execute(command: Runnable) {
            tasks += command
        }

        fun drain() {
            while (tasks.isNotEmpty()) tasks.removeFirst().run()
        }
    }

    private class Driver : ModelDriver<Int, Byte> {
        override var failure = SceneFault.MODEL
        val calls = mutableListOf<String>()
        val live = mutableSetOf<Byte>()
        var duringRead: () -> Unit = {}
        var duringCreate: () -> Unit = {}
        var duringPublish: () -> Unit = {}
        var duringDestroy: () -> Unit = {}
        var destroyFails = false
        val updates = ArrayDeque(listOf(HALFWAY, EARLY, DONE))

        override fun read(id: Int): ByteArray {
            calls += "read$id"
            duringRead()
            return byteArrayOf(id.toByte())
        }

        override fun create(bytes: ByteArray): Byte {
            calls += "create"
            duringCreate()
            return bytes.single().also { check(live.add(it)) }
        }

        override fun startResources(asset: Byte) {
            calls += "start"
        }

        override fun updateResources(asset: Byte): Float {
            calls += "pump"
            return updates.removeFirst()
        }

        override fun publishAndFrame(asset: Byte) {
            calls += "publish"
            duringPublish()
        }

        override fun destroy(asset: Byte) {
            calls += "destroy$asset"
            check(live.remove(asset))
            duringDestroy()
            if (destroyFails) throw UnsatisfiedLinkError()
        }
    }

    private val driver = Driver()
    private val io = Queue()
    private val main = Queue()
    private val states = mutableListOf<LoadState<Int>>()
    private var frames = IDLE
    private val loader = ModelLoader(io, main, driver, { frames++ }, states::add)

    @Test
    fun stagesAreOrderedAndOnlyCommittedProgressIsReported() {
        loader.load(FIRST)
        assertTrue(driver.calls.isEmpty())
        io.drain()
        assertEquals(listOf("read1"), driver.calls)
        main.drain()
        repeat(EXTRA_PUMPS) { loader.pump() }
        assertEquals("read1 create start pump pump pump publish", driver.calls.joinToString(" "))
        val progress = states.filterIsInstance<LoadState.Loading<Int>>().map { it.progress }
        assertTrue(progress.zipWithNext().all { it.first < it.second })
        assertEquals(LoadState.Ready(FIRST), states.last())
        assertEquals(REQUESTED, frames)
        loader.close()
        assertTrue(driver.live.isEmpty())
    }

    @Test
    fun cancelBeforeOrAfterEachBoundaryReleasesEverything() {
        for (stage in IDLE..EXTRA_PUMPS) {
            val local = Driver()
            val active = ModelLoader(io, main, local, {}, states::add)
            active.load(THIRD)
            if (stage > IDLE) io.drain()
            if (stage >= RECEIVED) main.drain()
            repeat((stage - RECEIVED).coerceAtLeast(IDLE)) { active.pump() }
            active.close()
            active.close()
            io.drain()
            main.drain()
            active.pump()
            assertTrue("stage $stage", local.live.isEmpty())
        }
    }

    @Test
    fun staleResultsCannotPublishOverReplacement() {
        loader.load(FIRST)
        io.drain()
        loader.load(SECOND)
        io.drain()
        main.drain()
        loader.pump()
        loader.load(THIRD)
        io.drain()
        main.drain()
        loader.pump()
        assertEquals("read1 read2 create destroy2 read3 create", driver.calls.joinToString(" "))
        loader.close()
    }

    @Test
    fun loaderErrorCarriesIdAndReleasesAsset() {
        driver.failure = SceneFault.RESOURCE
        driver.updates.addFirst(Float.NaN)
        loader.load(BROKEN)
        io.drain()
        main.drain()
        repeat(EXTRA_PUMPS) { loader.pump() }
        assertEquals(LoadState.Failed(BROKEN, SceneFault.RESOURCE), states.last())
        assertTrue(driver.live.isEmpty())
    }

    @Test
    fun linkageFailureStopsTheLoaderBeforeAnotherRequestCanStart() {
        val missing = { throw UnsatisfiedLinkError() }
        val drivers =
            listOf(
                Driver().apply { duringRead = missing },
                Driver().apply { duringCreate = missing },
                Driver().apply { duringPublish = missing },
            )
        for (local in drivers) {
            states.clear()
            val active = ModelLoader(io, main, local, {}, states::add)
            active.load(FIRST)
            io.drain()
            main.drain()
            repeat(EXTRA_PUMPS) { active.pump() }
            active.load(SECOND)
            io.drain()
            main.drain()
            val failure = LoadState.Failed(FIRST, SceneFault.NATIVE_LOAD)
            assertEquals(listOf(failure), states.filterIsInstance<LoadState.Failed<Int>>())
            assertEquals(failure, states.last())
            assertTrue("read2" !in local.calls)
            assertTrue(local.live.isEmpty())
        }
    }

    @Test
    fun queuedReplacementCannotHideANativeFailure() {
        driver.duringCreate = {
            loader.load(SECOND)
            throw UnsatisfiedLinkError()
        }
        loader.load(FIRST)
        io.drain()
        main.drain()
        loader.pump()
        io.drain()
        assertEquals(LoadState.Failed(FIRST, SceneFault.NATIVE_LOAD), states.last())
        assertEquals(listOf("read1", "create"), driver.calls)
    }

    @Test
    fun directCloseExposesNativeFailureOnceEvenAfterPublication() {
        loader.load(FIRST)
        io.drain()
        main.drain()
        repeat(EXTRA_PUMPS) { loader.pump() }
        assertEquals(LoadState.Ready(FIRST), states.last())
        driver.destroyFails = true
        states.clear()
        loader.close()
        loader.close()
        assertTrue(loader.teardownFailed)
        assertEquals(listOf(LoadState.Failed(FIRST)), states)
        assertEquals(SINGLE, driver.calls.count { it == "destroy1" })
    }

    @Test
    fun secondaryLoadCannotProceedAfterNativeDestroyFails() {
        loader.load(FIRST)
        io.drain()
        main.drain()
        loader.pump()
        driver.destroyFails = true
        loader.load(SECOND)
        loader.load(THIRD)
        io.drain()
        assertEquals(LoadState.Failed(FIRST), states.last())
        assertEquals("read1 create destroy1", driver.calls.joinToString(" "))
        assertTrue(driver.live.isEmpty())

        states.clear()
        val reentrant = ModelLoader(io, main, driver, {}, states::add)
        driver.updates.addFirst(Float.NaN)
        driver.duringDestroy = { reentrant.load(SECOND) }
        reentrant.load(BROKEN)
        io.drain()
        main.drain()
        repeat(EXTRA_PUMPS) { reentrant.pump() }
        io.drain()
        assertEquals(LoadState.Failed(BROKEN), states.last())
        assertTrue("read2" !in driver.calls)
        assertTrue(driver.live.isEmpty())
    }

    @Test
    fun rejectedDeliveryCannotStrandReadingOrStartNativeWork() {
        val rejected = Executor { throw RejectedExecutionException() }
        val isolated = ModelLoader(io, rejected, driver, { error("unexpected draw") }, states::add)
        isolated.load(FIRST)
        io.drain()
        isolated.pump()
        isolated.load(SECOND)
        io.drain()
        assertEquals(LoadState.Failed(FIRST), states.last())
        assertEquals(listOf("read1"), driver.calls)
    }

    @Test
    fun closeInsideCreateDisposesTheReturnedAssetExactlyOnce() {
        driver.duringCreate = loader::close
        loader.load(FIRST)
        io.drain()
        main.drain()
        loader.pump()
        loader.close()
        assertEquals("read1 create destroy1", driver.calls.joinToString(" "))
        assertTrue(driver.live.isEmpty())
        assertTrue(states.none { it is LoadState.Ready })
    }

    @Test
    fun replacementInsideCreateCannotOrphanTheOldAsset() {
        driver.duringCreate = { loader.load(SECOND) }
        loader.load(FIRST)
        io.drain()
        main.drain()
        loader.pump()
        driver.duringCreate = {}
        io.drain()
        main.drain()
        loader.pump()
        loader.close()
        assertEquals("read1 create destroy1 read2 create destroy2", driver.calls.joinToString(" "))
        assertTrue(driver.live.isEmpty())
    }

    @Test
    fun closingInsidePublishSuppressesReady() {
        driver.duringPublish = loader::close
        loader.load(FIRST)
        io.drain()
        main.drain()
        repeat(EXTRA_PUMPS) { loader.pump() }
        assertEquals("destroy1", driver.calls.last())
        assertTrue(driver.live.isEmpty())
        assertTrue(states.none { it is LoadState.Ready })
    }

    private companion object {
        const val IDLE = 0
        const val SINGLE = 1
        const val RECEIVED = 2
        const val REQUESTED = 6
        const val EXTRA_PUMPS = 8
        const val EARLY = 0.25f
        const val HALFWAY = 0.5f
        const val DONE = 1f
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val BROKEN = 4
    }
}
