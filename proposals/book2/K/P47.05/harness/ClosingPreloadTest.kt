import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS
import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.`object`.ObjectPair.*
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PressureLevel
import studio.render.scene3d.filament.StatePreload
import studio.render.scene3d.filament.StatePreload.Route
import studio.render.scene3d.filament.StatePreload.Step
import studio.render.scene3d.filament.TextureCaps
import studio.render.scene3d.filament.TextureChoice
import studio.render.scene3d.filament.TextureSpec

class ClosingPreloadTest {
    @Test fun idlePreloadFitsBesideClosingWorkerAndDraw() = close(24, false)
    @Test fun idlePreloadOneByteShortWaitsForRefund() = close(23, false)
    @Test fun coveredPreloadFitsBesideClosingWorkerAndDraw() = close(24, true)
    @Test fun coveredPreloadOneByteShortWaitsForRefund() = close(23, true)

    private fun close(capacity: Long, covered: Boolean) {
        val budget = MemoryBudget(DeviceTier.Reference)
        val baseline = budget.hardBytes - capacity
        val offline = IllegalStateException("Engine meter offline")
        var readable = true
        val pool = object : Pool {
            override val name = "engine-resources"
            override fun bytes() = if (readable) baseline else throw offline
            override fun trim(toBytes: Long) = Unit
        }
        budget.register(pool)
        val slots = BufferViewer({ 0 }, { _, _ -> Growth(8, 4) }) { _, _, _, _ -> true }
        val upper = checkNotNull(budget.tryReserve(pool, 12))
        assertEquals(Growth(8, 4), slots.peakGrowth(Side.Upper, "s"))
        check(slots.open(Side.Upper, "s", upper.bytes))
        check(upper.retain(8))
        val draw = checkNotNull(upper.share())
        val worker = checkNotNull(budget.tryReserve(pool, 4))

        // Each attempt uses a fresh viewer. Pressure must leave a refused load on stills.
        fun preload(peak: Long, fits: Boolean) {
            var pin: MemoryBudget.Reservation? = null
            var requests = 0
            var uploads = 0
            val facade = StatePreload.PlannedFacade<Int>(
                TextureCaps(false, true, 4), true, { TextureChoice.CAP_BYTES - peak + (pin?.bytes ?: 0) },
                { StatePreload.Textures(listOf(TextureSpec(4, 4, 1, false)), peak - 8) },
                { _, batch, ceiling ->
                    assertEquals(TextureChoice.CAP_BYTES, ceiling)
                    assertEquals(peak, batch.peakBytes)
                    requests++
                    val slot = budget.tryReserve(pool, batch.peakBytes)
                    if (slot == null) Step.FAILED else {
                        uploads++
                        pin = slot
                        check(slot.retain(batch.plan.bytes))
                        Step.READY
                    }
                },
                {
                    pin?.release()
                    pin = null
                    true
                },
            )
            StatePreload(facade, listOf(1)).use { session ->
                session.firstFrameDrawn()
                val route = if (covered) {
                    assertEquals(Route.BEHIND_WIPE, session.request(1))
                    session.wipeFrame(1, true)
                } else {
                    assertFalse(session.frame(true))
                    session.request(1)
                }
                assertEquals(if (fits) Route.STAGED else Route.STILLS, route)
                assertEquals(1, requests)
                assertEquals(if (fits) 1 else 0, uploads)
                assertEquals(if (fits) 8L else null, pin?.bytes)
                budget.onPressure(PressureLevel.CRITICAL)
                assertEquals(route, session.request(1))
                assertEquals(baseline + 8 + worker.bytes + (pin?.bytes ?: 0), budget.check().remainingBytes)
            }
            assertNull(pin)
            assertEquals(8L, draw.bytes)
        }

        val entered = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val work = CompletableFuture.supplyAsync {
            slots.withSharedBytes(4) {
                entered.countDown()
                check(finish.await(60, SECONDS))
            }
        }
        try {
            check(entered.await(60, SECONDS))
            worker.cancel()
            slots.close()
            upper.release()
            assertEquals(Usage(0, 0, 0, 4), slots.measure())
            preload(12, capacity == 24L)
        } finally {
            finish.countDown()
            check(work.get(60, SECONDS))
        }
        assertEquals(Usage(0, 0, 0), slots.measure())
        readable = false
        assertSame(offline, assertThrows(IllegalStateException::class.java) { worker.release() })
        readable = true
        assertEquals(4L, worker.bytes)
        assertFalse(worker.retain(1))
        preload(12, capacity == 24L)
        repeat(2) { worker.release() }
        assertEquals(0L, worker.bytes)
        preload(capacity - 7, false)
        preload(capacity - 8, true)
        draw.release()
        assertEquals(baseline, budget.check().remainingBytes)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }
}
