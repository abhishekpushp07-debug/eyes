import java.util.concurrent.CancellationException
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.`object`.KeptViews
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PressureLevel
import studio.platform.memory.ThumbnailPool
import studio.render.scene3d.api.ViewPose

class StripTest {
    @Test fun terminalDrawAndRefundCanReportTheSameCancellation() {
        val budget = MemoryBudget(DeviceTier.Lite)
        val cancelled = CancellationException()
        var failure: Throwable? = null
        val pictures = object : Pool {
            override val name = "decoded-pictures"
            override fun bytes() = failure?.let { throw it } ?: (budget.hardBytes - 1L)
            override fun trim(toBytes: Long) = Unit
        }
        val pool = ThumbnailPool(budget, pictures)
        budget.register(pool)
        val strip = requireNotNull(pool.reserve(1L))
        lateinit var pending: Continuation<Boolean>
        var result: Result<Boolean>? = null
        val draw: suspend () -> Boolean = { strip.draw { suspendCoroutine { pending = it } } }
        draw.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        strip.retire {}
        failure = cancelled
        pending.resumeWithException(cancelled)
        assertSame(cancelled, result?.exceptionOrNull())
        assertTrue(cancelled.suppressed.isEmpty())
        failure = null
        assertNull(pool.reserve(1L))
        repeat(2) { strip.retire { error("Already invalidated") } }
        val next = requireNotNull(pool.reserve(1L))
        assertEquals(budget.hardBytes, budget.check().remainingBytes)
        next.retire {}
    }

    @Test fun failedInvalidationRefusesNewDrawsAndWaitsForRetryAndTerminalReturn() {
        for (retryFirst in listOf(false, true)) {
            val budget = MemoryBudget(DeviceTier.Lite)
            val pictures = object : Pool {
                override val name = "decoded-pictures"
                override fun bytes() = 0L
                override fun trim(toBytes: Long) = Unit
            }
            val pool = ThumbnailPool(budget, pictures)
            budget.register(pool)
            val strip = requireNotNull(pool.reserve(32L))
            val pin = requireNotNull(budget.tryReserve(pool, budget.hardBytes - 40L))
            assertTrue(pin.tryGrow(8L))
            lateinit var pending: Continuation<Boolean>
            var old: Result<Boolean>? = null
            val active: suspend () -> Boolean = { strip.draw { suspendCoroutine { pending = it } } }
            active.startCoroutine(Continuation(EmptyCoroutineContext) { old = it })
            assertThrows(CancellationException::class.java) {
                strip.retire { throw CancellationException() }
            }
            pin.cancel()
            budget.onPressure(PressureLevel.CRITICAL)
            fun assertClosed() {
                var late: Result<Boolean>? = null
                val draw: suspend () -> Boolean = { strip.draw { true } }
                draw.startCoroutine(Continuation(EmptyCoroutineContext) { late = it })
                assertEquals(false, late?.getOrThrow())
            }
            assertClosed()
            fun retry() = strip.retire { strip.retire { error("Nested retirement") } }
            fun finish() = pending.resumeWithException(CancellationException())
            if (retryFirst) retry() else finish()
            assertClosed()
            assertNull(pool.reserve(1L))
            assertEquals(budget.hardBytes, budget.check().remainingBytes)
            if (retryFirst) finish() else retry()
            assertTrue(old?.exceptionOrNull() is CancellationException)
            assertClosed()
            assertEquals(0L, pool.reservedBytes)
            assertNull(pool.reserve(33L))
            val next = requireNotNull(pool.reserve(32L))
            strip.retire { error("Stale invalidation") }
            pin.release()
            assertEquals(32L, budget.check().remainingBytes)
            next.retire {}
            assertEquals(0L, budget.check().remainingBytes)
        }
    }

    @Test fun twoStripsShareOneCeilingAcrossPressureRetirementAndTerminalCompletion() {
        for (cancelled in listOf(false, true)) {
            val budget = MemoryBudget(DeviceTier.Lite)
            val pinned = budget.hardBytes - 48L
            val pictures = object : Pool {
                override val name = "decoded-pictures"
                override fun bytes() = pinned
                override fun trim(toBytes: Long) = Unit
            }
            val pool = ThumbnailPool(budget, pictures)
            budget.register(pool)
            val first = requireNotNull(pool.reserve(32))
            val second = requireNotNull(pool.reserve(16))
            assertNull(pool.reserve(1))
            val views = KeptViews(1, emptyMap(), "full", first.payloadBytes)
            val pose = ViewPose(0f, 0f, 1f, null, 0f, 0f)
            views.keep(1L, pose)
            views.keep(1L, pose.copy(yaw = 1f))
            lateinit var pending: Continuation<IntArray?>
            var result: Result<Boolean>? = null
            var draws = 0
            val task: suspend () -> Boolean = {
                first.draw {
                    check(views.drawThumbnail(1, 0, 2, 2, emptyList(), { _, _, _ -> IntArray(4) }, { draws++ }, {}))
                    views.drawThumbnail(1, 1, 2, 2, emptyList(), { _, _, _ ->
                        suspendCoroutine { pending = it }
                    }, { draws++ }, {})
                }
            }
            task.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
            assertNull(result)
            assertEquals(16L, views.thumbnailBytes)
            budget.onPressure(PressureLevel.CRITICAL)
            first.retire { views.trimThumbnails() }
            first.retire { error("double trim") }
            assertEquals(0L, views.thumbnailBytes)
            assertEquals(budget.hardBytes, budget.check().remainingBytes)
            assertNull(pool.reserve(1))
            if (cancelled) {
                pending.resumeWithException(CancellationException())
                assertTrue(result?.exceptionOrNull() is CancellationException)
            } else {
                pending.resume(IntArray(4))
                assertEquals(false, result?.getOrThrow())
            }
            assertEquals(1, draws)
            assertEquals(16L, pool.reservedBytes)
            assertThrows(IllegalStateException::class.java) { second.retire { error("failed trim") } }
            assertEquals(16L, pool.reservedBytes)
            second.retire { second.retire { error("nested trim") } }
            assertEquals(0L, pool.reservedBytes)
            assertEquals(pinned, budget.check().remainingBytes)
            assertEquals(budget.hardBytes, budget.peakBytes)
        }
    }
}
