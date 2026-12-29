import org.junit.Assert.*
import org.junit.Test
import studio.platform.device.DeviceTier
import studio.platform.device.ThermalSignal
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PressureLevel
import studio.render.scene3d.host.ThermalGuard

/** Outstanding worker and live viewer share a single serialized platform owner. */
class SensorFallbackTest {
    private val global = MemoryBudget(DeviceTier.Mid)
    private val baseline = global.hardBytes - 20
    private val offline = IllegalStateException("Meter offline")
    private var readable = true
    private val pictures = object : Pool {
        override val name = "decoded-pictures"
        override fun bytes() = if (readable) baseline else throw offline
        override fun trim(toBytes: Long) = Unit // Visible pictures include the four-byte ready still.
    }
    private val engine = object : Pool {
        override val name = "engine-resources"
        override fun bytes() = 0L
        override fun trim(toBytes: Long) = Unit
    }
    private val worker: MemoryBudget.Reservation
    private var sensorFailed = false
    private val guard = ThermalGuard {
        if (sensorFailed) throw OutOfMemoryError("Synthetic sensor failure")
        ThermalSignal.Level.NORMAL
    }
    private var renderer: MemoryBudget.Reservation? = null
    private var retired: MemoryBudget.Reservation? = null
    private var still = false
    private var attempts = 0
    private var releases = 0
    private val host = object : ThermalGuard.Host {
        override val budget = ThermalGuard.Budget(16, { 4L + (renderer?.bytes ?: 0L) }, { 12L })

        override fun live(idleTurnAllowed: Boolean, scaleCeiling: Double, effectsAllowed: Boolean): Boolean {
            attempts++
            val pin = global.tryReserve(engine, 12) ?: return false
            renderer = pin
            still = false
            return pin.retain(12)
        }

        override fun showNearestStill() { still = true }

        override fun releaseRenderer() {
            // No fallible sampling inside the guard's non-throwing release callback.
            retired = renderer
            renderer = null
            releases++
        }
    }

    init {
        global.register(pictures)
        global.register(engine)
        worker = requireNotNull(global.tryReserve(pictures, 8))
    }

    @Test fun failedOpenSkipsAdmissionAndFreshOpenStillNeedsGlobalRoom() {
        sensorFailed = true
        guard.open(host, true, 0, 0)
        sensorFailed = false
        guard.update(1, 0, false)
        guard.close()
        assertTrue(still)
        assertEquals(0, attempts)
        assertEquals(0, releases)
        assertEquals(baseline + 8, global.peakBytes)

        assertTrue(worker.tryGrow(1))
        worker.cancel()
        guard.open(host, true, 2, 0)
        assertTrue(still)
        assertEquals(1, attempts)
        assertNull(renderer)
        assertEquals(baseline + 9, global.check().remainingBytes)
        worker.release()
        guard.update(3, 0, false)
        assertEquals(1, attempts)
        guard.close()

        guard.open(host, true, 4, 0)
        assertFalse(still)
        assertEquals(12L, renderer?.bytes)
        guard.close()
        requireNotNull(retired).release()
        assertEquals(baseline, global.check().remainingBytes)
    }

    @Test fun sensorFailureAtFullBudgetDefersRetirementAndFailedRefundKeepsBothPins() {
        guard.open(host, true, 0, 0)
        val slot = requireNotNull(renderer)
        sensorFailed = true
        guard.update(1, 0, true)
        global.onPressure(PressureLevel.CRITICAL)
        assertFalse(still)
        assertSame(slot, renderer)
        assertEquals(0, releases)
        assertEquals(global.hardBytes, global.check().remainingBytes)
        assertFalse(worker.tryGrow(1))

        sensorFailed = false
        readable = false
        guard.update(2, 0, false)
        assertTrue(still)
        assertSame(slot, retired)
        assertSame(offline, assertThrows(IllegalStateException::class.java) { slot.release() })
        guard.update(3, 0, false)
        guard.close()
        assertEquals(1, attempts)
        assertEquals(1, releases)
        assertEquals(12L, slot.bytes)
        assertEquals(8L, worker.bytes)

        readable = true
        assertFalse(worker.tryGrow(1))
        slot.release()
        assertFalse(worker.tryGrow(13))
        assertTrue(worker.tryGrow(12))
        slot.release()
        assertFalse(worker.tryGrow(1))
        assertEquals(global.hardBytes, global.peakBytes)
        worker.release()
        assertEquals(baseline, global.check().remainingBytes)
    }
}
