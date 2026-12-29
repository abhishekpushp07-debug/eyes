import org.junit.Assert.*
import org.junit.Test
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

/** One serialized host owns both the physical teardown and any outstanding global refund. */
class PreloadRefundTest {
    private val budget = MemoryBudget(DeviceTier.Mid)
    private val baseline = budget.hardBytes - 44
    private val visible = TextureChoice.CAP_BYTES - 36
    private val offline = IllegalStateException("Meter unavailable")
    private var readable = true
    private val pool = object : Pool {
        override val name = "engine-resources"
        override fun bytes() = if (readable) baseline else throw offline
        override fun trim(toBytes: Long) = Unit // The visible state and its still are pinned.
    }
    private val worker: MemoryBudget.Reservation
    private var pin: MemoryBudget.Reservation? = null
    private var hidden = 0L
    private var teardownFails = false
    private var attempts = 0
    private var uploads = 0

    init {
        budget.register(pool)
        worker = requireNotNull(budget.tryReserve(pool, 8))
    }

    private fun finishTeardown() {
        hidden = 0
        pin?.release()
        pin = null // A failed reading leaves the original handle available for retry.
    }

    private val facade = StatePreload.PlannedFacade<Int>(
        TextureCaps(false, true, 8), false, { visible + hidden },
        { id ->
            if (id == 2) throw OutOfMemoryError("Synthetic planning failure")
            StatePreload.Textures(listOf(TextureSpec(5, 3, 3, alpha = false)), 4)
        },
        { _, batch, ceiling ->
            assertEquals(TextureChoice.CAP_BYTES, ceiling)
            assertEquals(36L, batch.peakBytes)
            val slot = budget.tryReserve(pool, batch.peakBytes)
            if (slot == null) {
                Step.FAILED
            } else {
                pin = slot
                uploads++
                hidden = batch.plan.bytes
                assertEquals(32L, hidden)
                if (!teardownFails) {
                    readable = false
                    throw OutOfMemoryError("Synthetic upload failure")
                }
                check(slot.retain(hidden))
                Step.READY
            }
        },
        {
            if (pin != null) {
                attempts++
                if (teardownFails) throw OutOfMemoryError("Synthetic teardown failure")
                finishTeardown()
            }
            true
        },
    )
    private val session = StatePreload(facade, listOf(1, 2)).also { it.firstFrameDrawn() }

    @Test fun failedRefundAfterPartialWipeRetainsThePeakUntilOwnerRetry() {
        assertEquals(Route.BEHIND_WIPE, session.request(1))
        assertEquals(Route.STILLS, session.wipeFrame(1, true))
        assertEquals(0L, hidden)
        val old = requireNotNull(pin)
        assertEquals(36L, old.bytes)
        assertFalse(old.retain(32))
        assertSame(offline, assertThrows(IllegalStateException::class.java) { finishTeardown() })
        session.close()
        assertEquals(1, attempts)
        assertEquals(1, uploads)
        readable = true
        budget.onPressure(PressureLevel.CRITICAL)
        assertFalse(worker.tryGrow(1))
        finishTeardown()
        assertFalse(worker.tryGrow(37))
        assertTrue(worker.tryGrow(36))
        old.release()
        assertEquals(budget.hardBytes, budget.check().remainingBytes)
        worker.release()
        assertEquals(baseline, budget.check().remainingBytes)
    }

    @Test fun planningAndTeardownFailuresKeepStagedBytesUntilRendererCleanup() {
        teardownFails = true
        assertTrue(session.frame(true))
        assertEquals(Route.STAGED, session.request(1))
        assertFalse(session.frame(true))
        assertEquals(Route.STILLS, session.request(1))
        session.close()
        assertEquals(1, attempts)
        assertEquals(32L, hidden)
        assertEquals(32L, pin?.bytes)
        assertFalse(worker.tryGrow(5))
        assertTrue(worker.tryGrow(4))
        worker.cancel()
        worker.release()
        assertEquals(baseline + 32, budget.check().remainingBytes)
        finishTeardown()
        assertEquals(baseline, budget.check().remainingBytes)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }

    @Test fun oneByteShortGloballyStopsAnExactViewerFitBeforeAllocation() {
        assertTrue(worker.tryGrow(1))
        worker.cancel()
        assertFalse(session.frame(true))
        assertEquals(Route.STILLS, session.request(1))
        assertEquals(0, uploads)
        assertEquals(0, attempts)
        assertNull(pin)
        assertEquals(baseline + 9, budget.peakBytes)
        worker.release()
        assertEquals(baseline, budget.check().remainingBytes)
    }
}
