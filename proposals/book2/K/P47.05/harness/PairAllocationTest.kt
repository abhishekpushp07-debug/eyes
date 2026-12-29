import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.ObjectPair.Side
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PressureLevel
import studio.render.scene3d.api.ViewPose

/** Hold scratch through a Mid swap. Give each ceiling its own chance to refuse the first array. */
class PairAllocationTest {
    @Test fun exactPeakCoversBothRequests() = swap(3, 44, 44)
    @Test fun pairRefusesBeforePlatformAdmission() = swap(4, 44, 45)
    @Test fun platformRefusesBeforeAllocation() = swap(4, 45, 44)
    @Test fun failedLoaderKeepsTheEntireChargeUntilReportingRecovers() = swap(3, 44, 44, Loss.LOADER)
    @Test fun failedPreflightLeavesOnlyTheWorkerCharged() = swap(3, 44, 44, Loss.PREFLIGHT)
    @Test fun failedVerificationLeavesOnlyTheWorkerCharged() = swap(3, 44, 44, Loss.VERIFY)
    @Test fun lostMeterVetoesRetainedArray() = swap(3, 44, 44, Loss.RETAINED)
    @Test fun lostMeterVetoesStagingArray() = swap(3, 44, 44, Loss.STAGING)
    @Test fun criticalTrimBeforeStagingKeepsBothPins() = swap(3, 44, 44, pressure = true)
    @Test fun interruptedTrimBeforeStagingSurvivesWorkerRefund() = swap(3, 44, 44, Loss.STAGING, pressure = true)

    private enum class Loss { PREFLIGHT, VERIFY, RETAINED, STAGING, LOADER }

    private fun swap(worker: Long, pairFree: Long, globalFree: Long, loss: Loss? = null, pressure: Boolean = false) {
        val budget = MemoryBudget(DeviceTier.Mid)
        val baseline = budget.hardBytes - globalFree
        val shared = 109_999_999L - pairFree
        val outage = IllegalStateException("Engine meter offline")
        var readsLeft = -1
        var failedReads = 0
        var resident = baseline
        var cold = false
        val engine = object : Pool {
            override val name = "engine-resources"
            override fun bytes(): Long {
                if (readsLeft == 0) {
                    failedReads++
                    throw outage
                }
                if (readsLeft > 0) readsLeft--
                return resident
            }
            override fun trim(toBytes: Long) {
                if (cold && toBytes == 0L) {
                    resident--
                    cold = false
                }
            }
        }
        budget.register(engine)
        val requests = mutableListOf<Triple<Long, Long, Long>>()
        val loads = mutableListOf<Side>()
        val attempts = mutableListOf<Side>()
        var slot: MemoryBudget.Reservation? = null
        lateinit var scratch: MemoryBudget.Reservation
        lateinit var viewer: ObjectPair.BufferViewer
        viewer = ObjectPair.BufferViewer({ shared }, { side, _ ->
            val replaced = side == Side.Lower && viewer.pixels(Side.Upper) == null
            ObjectPair.Growth(32, if (replaced) 9 else 8)
        }, { bytes, reserved ->
            for (side in Side.entries) assertNull(viewer.pixels(side))
            val veto = reserved == 44L && (loss == Loss.RETAINED && bytes == 32L || loss == Loss.STAGING && bytes == 9L)
            if (veto) readsLeft = 0
            if (pressure && bytes == 9L) {
                // One engine byte becomes evictable after the retained array but before staging.
                cold = true
                if (veto) {
                    assertSame(outage, assertThrows(IllegalStateException::class.java) {
                        budget.onPressure(PressureLevel.CRITICAL)
                    })
                } else {
                    budget.onPressure(PressureLevel.CRITICAL)
                }
                assertEquals(if (veto) baseline else baseline - 1, resident)
                assertEquals(44L, reserved)
                assertEquals(41L, slot?.bytes)
                assertEquals(worker, scratch.bytes)
            } else if (veto) {
                assertSame(outage, assertThrows(IllegalStateException::class.java) { budget.check() })
            }
            if (!veto) {
                requests += Triple(bytes, reserved, budget.check().remainingBytes - baseline)
            }
            !veto
        }) { side, _, data, _ ->
            loads += side
            data[0] = 1
            if (loss == Loss.LOADER && side == Side.Lower) readsLeft = 0
            readsLeft != 0
        }
        val host = object : ObjectPair.Viewer by viewer {
            override fun release(side: Side) {
                viewer.release(side)
                requireNotNull(slot).release()
                slot = null
            }

            override fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean {
                attempts += side
                if (side == Side.Lower) {
                    if (loss == Loss.PREFLIGHT) readsLeft = 0
                    if (loss == Loss.VERIFY) readsLeft = 1
                }
                val pin = budget.tryReserve(engine, maxGrowthBytes) ?: return false
                slot = pin
                if (viewer.open(side, asset, pin.bytes)) return pin.retain(32L)
                assertSame(outage, assertThrows(IllegalStateException::class.java) { pin.release() })
                return false
            }
        }
        val pose = ViewPose(0f, 0f, 1f, "s1", 0f, 0f)
        fun item(id: String) = ObjectPair.Item(id, 1.0, pose, listOf(ObjectPair.Still(id, pose)), 32L)
        val pair = ObjectPair(item("a"), item("b"), ObjectPair.Tier.Mid, host)
        assertTrue(pair.frames(1.0).first().live)
        scratch = requireNotNull(budget.tryReserve(engine, worker))
        val interrupted = loss == Loss.PREFLIGHT || loss == Loss.VERIFY
        val admitted = minOf(pairFree, globalFree) >= worker + 41 && !interrupted
        val loaded = admitted && loss != Loss.RETAINED && loss != Loss.STAGING
        val live = loaded && loss == null
        val failedRefund = admitted && !live
        assertTrue(viewer.withSharedBytes(worker) {
            pair.touch(Side.Lower)
            val frames = pair.frames(1.0)
            val expected = mutableListOf(Triple(32L, 40L, 40L), Triple(8L, 40L, 40L))
            if (admitted && loss != Loss.RETAINED) expected += Triple(32L, 44L, 44L)
            if (loaded) expected += Triple(9L, 44L, if (pressure) 43L else 44L)
            assertEquals(expected, requests)
            assertEquals(if (pairFree >= worker + 41) Side.entries else listOf(Side.Upper), attempts)
            assertEquals(if (loaded) Side.entries else listOf(Side.Upper), loads)
            assertEquals(listOf(false, live), frames.map { it.live })
            assertEquals(listOf("a", if (live) null else "b"), frames.map { it.still })
            assertEquals(listOf(pose, pose), frames.map { it.pose })
            assertEquals(ObjectPair.Usage(shared, 0, if (live) 32 else 0, worker), viewer.measure())
            if (pressure && live) {
                assertEquals(32L, slot?.bytes)
                assertEquals(budget.hardBytes - 10, budget.check().remainingBytes)
                assertNull(budget.tryReserve(engine, 11))
            }
            if (interrupted) {
                assertEquals(1, failedReads)
                assertNull(slot)
                readsLeft = -1
                assertEquals(baseline + worker, budget.check().remainingBytes)
                assertEquals(baseline + 40, budget.peakBytes)
                assertNull(budget.tryReserve(engine, 42))
                val retry = requireNotNull(budget.tryReserve(engine, 41))
                assertEquals(budget.hardBytes, budget.check().remainingBytes)
                assertEquals(worker, scratch.bytes)
                retry.release()
                assertEquals(frames, pair.frames(1.0))
            }
            scratch.cancel()
            pair.close()
            assertEquals(ObjectPair.Usage(shared, 0, 0, worker), viewer.measure())
            if (failedRefund) {
                assertEquals(41L, slot?.bytes)
                assertFalse(requireNotNull(slot).retain(32L))
                if (!pressure) assertSame(outage, assertThrows(IllegalStateException::class.java) {
                    budget.onPressure(PressureLevel.CRITICAL)
                })
            }
        })
        assertEquals(ObjectPair.Usage(shared, 0, 0), viewer.measure())
        if (failedRefund) {
            assertSame(outage, assertThrows(IllegalStateException::class.java) { scratch.release() })
            assertEquals(worker, scratch.bytes)
            readsLeft = -1
            if (!pressure) assertEquals(budget.hardBytes, budget.check().remainingBytes)
        }
        val workerFirst = pressure && failedRefund
        if (workerFirst) {
            scratch.release()
            assertEquals(41L, slot?.bytes)
            assertEquals(baseline, resident)
            budget.onPressure(PressureLevel.MODERATE)
            assertEquals(baseline - 1, resident)
            assertEquals(budget.hardBytes - 4, budget.check().remainingBytes)
        } else {
            slot?.release()
        }
        val lastBytes = if (workerFirst) 41L else worker
        val available = globalFree - lastBytes + if (pressure) 1 else 0
        assertNull(budget.tryReserve(engine, available + 1))
        val next = requireNotNull(budget.tryReserve(engine, available))
        if (workerFirst) requireNotNull(slot).release() else scratch.release()
        assertTrue(next.tryGrow(lastBytes))
        slot?.release()
        scratch.release()
        assertNull(budget.tryReserve(engine, 1))
        next.release()
        val action = budget.check()
        assertEquals(if (pressure) baseline - 1 else baseline, action.remainingBytes)
        assertFalse(action.requestStills || action.dropBackdrops)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }
}
