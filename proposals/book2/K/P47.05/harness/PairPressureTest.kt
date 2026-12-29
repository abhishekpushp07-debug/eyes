import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS
import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.ObjectPair.*
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PressureLevel
import studio.render.scene3d.api.ViewPose

/** Only the scratch borrower runs off-owner. The host serializes every platform call. */
class PairPressureTest {
    @Test fun workerReturnsBeforeEvictionLock() = replace(early = true)
    @Test fun workerReturnsAfterEvictionPressure() = replace(early = false)

    private fun replace(early: Boolean) {
        val budget = MemoryBudget(DeviceTier.Reference)
        val baseline = budget.hardBytes - 27
        val offline = IllegalStateException("Engine meter offline")
        var readable = true
        val pool = object : Pool {
            override val name = "engine-resources"
            override fun bytes() = if (readable) baseline else throw offline
            override fun trim(toBytes: Long) = Unit
        }
        budget.register(pool)
        val entered = CountDownLatch(1)
        val finish = CountDownLatch(1)
        lateinit var work: CompletableFuture<Boolean>
        lateinit var worker: MemoryBudget.Reservation
        fun finishWorker() {
            finish.countDown()
            assertTrue(work.get(60, SECONDS))
            worker.release()
        }

        val staged = mutableMapOf<Side, MemoryBudget.Reservation>()
        val visible = mutableMapOf<Side, MemoryBudget.Reservation>()
        var evictions = 0
        val slots = BufferViewer({ 109_999_980L }, { _, _ -> Growth(8, 4) }) { side, _, _, _ ->
            if (side == Side.Lower) {
                assertEquals(1, evictions)
                budget.onPressure(PressureLevel.CRITICAL)
                assertEquals(8L, visible.getValue(Side.Upper).bytes)
                assertEquals(8L, staged.getValue(Side.Upper).bytes)
                assertEquals(12L, staged.getValue(side).bytes)
                assertEquals(if (early) 0L else 7L, worker.bytes)
                assertEquals(baseline + 20 + worker.bytes, budget.check().remainingBytes)
                assertNull(budget.tryReserve(pool, 8 - worker.bytes))
            }
            true
        }
        val host = object : Viewer by slots {
            override fun <T> withStableReservations(action: () -> T): T {
                assertEquals(7L, slots.measure()?.reserved)
                if (early) finishWorker()
                return slots.withStableReservations(action)
            }

            override fun release(side: Side) {
                assertTrue(Thread.holdsLock(slots))
                assertEquals(Side.Upper, side)
                evictions++
                slots.release(side) // The draw completion is still outstanding on the host.
            }

            override fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean {
                val pin = checkNotNull(budget.tryReserve(pool, maxGrowthBytes))
                staged[side] = pin
                check(slots.open(side, asset, pin.bytes))
                check(pin.retain(8))
                visible[side] = checkNotNull(pin.share())
                return true
            }
        }
        val pose = ViewPose(0f, 0f, 1f, "s", 0f, 0f)
        val item = Item("same", 1.0, pose, listOf(Still("s", pose)), 8)
        val pair = ObjectPair(item, item, Tier.Reference, host)
        assertEquals(listOf(true, false), pair.frames(1.0).map { it.live })
        worker = checkNotNull(budget.tryReserve(pool, 7))
        work = CompletableFuture.supplyAsync {
            slots.withSharedBytes(7) {
                entered.countDown()
                check(finish.await(60, SECONDS))
            }
        }
        try {
            assertTrue(entered.await(60, SECONDS))
            pair.touch(Side.Lower)
            assertEquals(listOf(false, true), pair.frames(1.0).map { it.live })
        } finally {
            if (finish.count != 0L) finishWorker()
        }
        assertEquals(Usage(109_999_980L, 0, 8), slots.measure())
        val old = visible.getValue(Side.Upper)
        val next = visible.getValue(Side.Lower)
        readable = false
        staged.values.forEach { it.release() }
        assertSame(offline, assertThrows(IllegalStateException::class.java) { old.release() })
        assertNull(old.share())
        assertEquals(8L, old.bytes)
        assertEquals(8L, next.bytes)
        readable = true
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(baseline + 16, budget.check().remainingBytes)
        assertNull(budget.tryReserve(pool, 12))
        val other = checkNotNull(budget.tryReserve(pool, 11))
        old.release()
        assertTrue(other.tryGrow(8))
        old.release()
        worker.release()
        assertFalse(other.tryGrow(1))
        assertEquals(8L, next.bytes)
        assertEquals(8, slots.pixels(Side.Lower)?.size)
        pair.close()
        next.release()
        other.release()
        assertEquals(baseline, budget.check().remainingBytes)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }
}
