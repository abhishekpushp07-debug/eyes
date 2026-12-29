package studio.render.scene3d

import org.junit.Assert.*
import org.junit.Test
import studio.platform.device.DeviceTier
import studio.platform.device.ThermalSignal.Level
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PressureLevel
import studio.render.scene3d.filament.StatePreload
import studio.render.scene3d.filament.StatePreload.Route
import studio.render.scene3d.filament.StatePreload.Step
import studio.render.scene3d.filament.TextureChoice
import studio.render.scene3d.host.ThermalGuard

/** A serialized synthetic owner. The viewer and a worker compete for the last 20 global bytes. */
internal class PreloadPressureTest : Pool, StatePreload.Facade<Int>, ThermalGuard.Host {
    private val global = MemoryBudget(DeviceTier.Mid)
    private val baseline = global.hardBytes - 20
    private var evictable = 0L
    private var online = true
    private var hidden: MemoryBudget.Reservation? = null
    private var uploads = 0
    private var releases = 0
    private var failUpload = false
    private var still = false
    private val session = StatePreload(this, listOf(1))

    override val name = "engine-resources"
    override fun bytes() = if (online) baseline + evictable else error("meter offline")
    override fun trim(toBytes: Long) { evictable = 0 }

    init { global.register(this) }

    override fun viewerBytes() = TextureChoice.CAP_BYTES - 12 + (hidden?.bytes ?: 0L)
    override fun peakGrowth(id: Int) = 12L

    override fun pump(id: Int, viewerCeiling: Long): Step {
        assertEquals(12L, viewerCeiling - viewerBytes())
        hidden = global.tryReserve(this, 12) ?: return Step.FAILED
        uploads++
        if (failUpload) {
            online = false
            throw OutOfMemoryError("synthetic upload")
        }
        return Step.LOADING
    }

    override fun releasePreloads(): Boolean {
        releases++
        hidden?.release() // A failed refund remains the owner's responsibility.
        return true
    }

    override fun live(idleTurnAllowed: Boolean, scaleCeiling: Double, effectsAllowed: Boolean) = true
    override fun showNearestStill() { still = true }
    override fun releaseRenderer() {
        assertTrue(still)
        session.close()
    }

    @Test fun cancelledWorkerStillLeavesTheUploadOneByteShort() {
        val worker = checkNotNull(global.tryReserve(this, 9))
        worker.cancel()
        session.firstFrameDrawn()
        assertFalse(session.frame(true))
        assertEquals(0, uploads)
        assertEquals(baseline + 9, global.peakBytes)
        worker.release()
        assertEquals(Route.STILLS, session.request(1))
        assertEquals(1, releases)
        assertEquals(baseline, global.check().remainingBytes)
    }

    @Test fun trimmedHardCrossingRetiresAnInFlightUploadOnlyAtLift() {
        val worker = checkNotNull(global.tryReserve(this, 8))
        val guard = ThermalGuard { Level.NORMAL }
        guard.open(this, true, 0, 0)
        session.firstFrameDrawn()
        assertTrue(session.frame(true))
        assertEquals(global.hardBytes, global.check().remainingBytes)
        evictable = 1 // A late observation of already-resident, unpinned memory.
        global.onPressure(PressureLevel.CRITICAL)
        val action = global.check()
        assertEquals(global.hardBytes + 1, global.peakBytes)
        assertEquals(0L, action.overHardByBytes)
        assertTrue(action.requestStills)
        guard.update(1, 0, gestureActive = true, requestStills = action.requestStills)
        assertFalse(session.frame(false))
        assertFalse(still)
        assertFalse(worker.tryGrow(1))
        val next = global.check()
        assertFalse(next.requestStills)
        guard.update(2, 0, gestureActive = false, requestStills = next.requestStills)
        assertTrue(still)
        assertEquals(Route.STILLS, session.request(1))
        guard.close()
        assertEquals(1, uploads)
        assertEquals(1, releases)
        assertTrue(worker.tryGrow(12))
        assertFalse(worker.tryGrow(1))
        worker.release()
        assertEquals(baseline, global.check().remainingBytes)
    }

    @Test fun failedUploadAndOfflineRefundLeaveThePermitWithTheOwner() {
        val worker = checkNotNull(global.tryReserve(this, 8))
        failUpload = true
        session.firstFrameDrawn()
        assertFalse(session.frame(true))
        session.close()
        assertEquals(Route.STILLS, session.request(1))
        assertEquals(1, uploads)
        assertEquals(1, releases)
        val retired = checkNotNull(hidden)
        assertEquals(12L, retired.bytes)
        online = true
        assertFalse(worker.tryGrow(1))
        retired.release()
        assertTrue(worker.tryGrow(12))
        retired.release()
        assertFalse(worker.tryGrow(1))
        worker.release()
        assertEquals(baseline, global.check().remainingBytes)
    }
}
