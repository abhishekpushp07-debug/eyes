import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.ObjectPair.*
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import org.junit.Assert.*
import org.junit.Test
import studio.platform.memory.PressureLevel
import studio.platform.memory.Pool
import studio.render.scene3d.api.ViewPose

class ClosingViewerTest {
    @Test fun refundedWorkerLeavesRoomForBothDraws() = closeWithWorker(20, 20)
    @Test fun viewerOneByteShortEvictsOnlyTheBuffer() = closeWithWorker(19, 20)
    @Test fun platformOneByteShortRejectsWithoutEviction() = closeWithWorker(20, 19)
    @Test fun bothOneByteShortEvictButCannotSpendOutstandingDraw() = closeWithWorker(19, 19)

    private fun closeWithWorker(viewerBytes: Long, platformBytes: Long) {
        val offline = IllegalStateException("Engine meter offline")
        var readable = true
        val shared = 109_999_999L - viewerBytes
        val loads = mutableListOf<Side>()
        val budget = MemoryBudget(DeviceTier.Reference)
        val pool = object : Pool {
            override val name = "engine-resources"
            override fun bytes() = if (readable) budget.hardBytes - platformBytes else throw offline
            override fun trim(toBytes: Long) = Unit
        }
        budget.register(pool)
        var swapping = false
        val slots = BufferViewer({ shared }, { side, _ ->
            if (side == Side.Lower && !swapping) null else Growth(8, 4)
        }) { side, _, _, _ ->
            loads += side
            true
        }
        val entered = CountDownLatch(1)
        val finish = CountDownLatch(1)
        lateinit var work: CompletableFuture<Boolean>
        lateinit var worker: MemoryBudget.Reservation
        fun refund() {
            finish.countDown()
            check(work.get(60, SECONDS))
            worker.release()
            assertEquals(viewerBytes - 8, slots.measure()?.free)
        }
        val staged = mutableListOf<MemoryBudget.Reservation>()
        val visible = mutableListOf<MemoryBudget.Reservation>()
        val requests = mutableListOf<Side>()
        val evictions = mutableListOf<Side>()
        val host = object : Viewer by slots {
            override fun <T> withStableReservations(action: () -> T): T {
                assertEquals(7L, slots.measure()?.reserved)
                refund()
                return slots.withStableReservations(action)
            }
            override fun release(side: Side) {
                assertTrue(Thread.holdsLock(slots))
                evictions += side
                slots.release(side)
            }
            override fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean {
                assertEquals(12L, maxGrowthBytes)
                requests += side
                val pin = budget.tryReserve(pool, maxGrowthBytes) ?: return false
                staged += pin
                check(slots.open(side, asset, pin.bytes))
                check(pin.retain(8))
                visible += checkNotNull(pin.share())
                return true
            }
        }
        val pose = ViewPose(0f, 0f, 1f, "s", 0f, 0f)
        val item = Item("same", 1.0, pose, listOf(Still("s", pose)), 8)
        ObjectPair(item, item, Tier.Reference, host).use { pair ->
            check(pair.frames(1.0).map { it.live } == listOf(true, false))
            worker = checkNotNull(budget.tryReserve(pool, 7))
            work = CompletableFuture.supplyAsync {
                slots.withSharedBytes(7) {
                    entered.countDown()
                    check(finish.await(60, SECONDS))
                }
            }
            try {
                check(entered.await(60, SECONDS))
                swapping = true
                pair.touch(Side.Lower)
                val frames = pair.frames(1.0)
                val admitted = platformBytes == 20L
                assertEquals(listOf(admitted && viewerBytes == 20L, admitted), frames.map { it.live })
                assertTrue(frames.all { it.pose == pose && (it.live || it.still == "s") })
                assertEquals(if (viewerBytes == 19L) listOf(Side.Upper) else emptyList(), evictions)
                assertEquals(listOf(Side.Upper, Side.Lower), requests)
                assertEquals(if (admitted) requests else listOf(Side.Upper), loads)
                assertEquals(0L, worker.bytes)
            } finally {
                finish.countDown()
                check(work.get(60, SECONDS))
            }

            // A separate worker still owns its charge when the viewer closes.
            val outstanding = platformBytes - loads.size * 8L
            val pending = checkNotNull(budget.tryReserve(pool, outstanding))
            pending.cancel()
            pair.close()
            assertTrue(pair.frames(1.0).isEmpty())
            assertEquals(Usage(shared, 0, 0), slots.measure())
            readable = false
            staged.forEach { it.release() }
            val draw = visible.first()
            assertSame(offline, assertThrows(IllegalStateException::class.java) { draw.release() })
            assertNull(draw.share())
            readable = true
            budget.onPressure(PressureLevel.CRITICAL)
            assertEquals(budget.hardBytes, budget.check().remainingBytes)
            assertNull(budget.tryReserve(pool, 1))
            assertFalse(pending.retain(1))
            draw.release()
            val replacement = checkNotNull(budget.tryReserve(pool, 8))
            pair.close()
            draw.release()
            worker.release()
            assertFalse(replacement.tryGrow(1))
            pending.release()
            assertTrue(replacement.tryGrow(outstanding))
            pending.release()
            assertFalse(replacement.tryGrow(1))
            visible.drop(1).forEach { it.release() }
            replacement.release()
        }
        assertEquals(pool.bytes(), budget.check().remainingBytes)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }
}
