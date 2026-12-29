package studio.apps.evidence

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
import studio.render.scene3d.filament.StatePreload
import studio.render.scene3d.filament.StatePreload.Route
import studio.render.scene3d.filament.StatePreload.Step
import studio.render.scene3d.filament.TextureCaps
import studio.render.scene3d.filament.TextureSpec

/** Serialized budget callbacks. The worker can use only its own viewer scratch space. */
class ReferenceCloseTest {
    @Test fun stagedPreloadAndDrawOutliveThePair() = closeWithWorker(59, stageFirst = true)
    @Test fun preloadFitsWhileTheRefundIsPending() = closeWithWorker(51, stageFirst = false)
    @Test fun oneByteShortWaitsForTheRefund() = closeWithWorker(50, stageFirst = false)

    private fun closeWithWorker(room: Long, stageFirst: Boolean) {
        val budget = MemoryBudget(DeviceTier.Reference)
        val baseline = budget.hardBytes - room
        val pool = object : Pool {
            override val name = "engine-resources"
            override fun bytes() = baseline
            override fun trim(toBytes: Long) = Unit
        }
        budget.register(pool)
        fun charged(bytes: Long) = assertEquals(baseline + bytes, budget.check().remainingBytes)

        val shared = 109_999_976L
        val slots = BufferViewer({ shared }, { _, _ -> Growth(8, 4) }) { _, _, _, _ -> true }
        val pins = mutableListOf<MemoryBudget.Reservation>()
        val host = object : Viewer by slots {
            override fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean {
                val pin = checkNotNull(budget.tryReserve(pool, maxGrowthBytes))
                check(slots.open(side, asset, pin.bytes))
                check(pin.retain(8))
                pins += pin
                return true
            }

            override fun close() {
                slots.close()
                pins.forEach { it.release() }
            }
        }
        val pose = ViewPose(0f, 0f, 1f, "s", 0f, 0f)
        val item = Item("a", 1.0, pose, listOf(Still("s", pose)), 8)
        val pair = ObjectPair(item, item.copy(asset = "b"), Tier.Reference, host)
        assertEquals(listOf(true, true), pair.frames(1.0).map { it.live })
        val draw = checkNotNull(pins.first().share())
        val worker = checkNotNull(budget.tryReserve(pool, 7))
        charged(23)

        var hidden: MemoryBudget.Reservation? = null
        fun preload(): StatePreload<Int> {
            val facade = StatePreload.PlannedFacade<Int>(
                TextureCaps(false, true, 4), true, { hidden?.bytes ?: 0L },
                { StatePreload.Textures(listOf(TextureSpec(5, 3, 3, alpha = false)), 4) },
                { _, batch, _ ->
                    assertEquals(36L, batch.peakBytes)
                    val pin = budget.tryReserve(pool, batch.peakBytes)
                    if (pin == null) Step.FAILED else {
                        check(pin.retain(batch.plan.bytes))
                        hidden = pin
                        Step.READY
                    }
                },
                {
                    hidden?.release()
                    hidden = null
                    true
                },
            )
            return StatePreload(facade, listOf(1)).also {
                it.firstFrameDrawn()
                it.frame(true)
            }
        }

        val entered = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val work = CompletableFuture.supplyAsync {
            slots.withSharedBytes(7) {
                entered.countDown()
                check(finish.await(15, SECONDS))
            }
        }
        var staged: StatePreload<Int>? = null
        try {
            assertTrue(entered.await(15, SECONDS))
            if (stageFirst) {
                staged = preload()
                assertEquals(Route.STAGED, staged.request(1))
                charged(55)
            }
            worker.cancel()
            pair.close()
            assertEquals(Usage(shared, 0, 0, 7), slots.measure())
            budget.onPressure(PressureLevel.CRITICAL)
            charged(if (stageFirst) 47 else 15)
        } finally {
            finish.countDown()
            assertTrue(work.get(15, SECONDS))
        }

        // Scratch has returned. The platform charge awaits its owning callback.
        assertEquals(Usage(shared, 0, 0), slots.measure())
        var session = staged ?: preload()
        if (room == 50L) {
            assertEquals(Route.STILLS, session.request(1))
            assertNull(hidden)
            charged(15)
            worker.release()
            charged(8)
            session = preload()
        }
        assertEquals(Route.STAGED, session.request(1))
        assertEquals(32L, hidden?.bytes)
        pair.close()
        worker.release()
        worker.release()
        charged(40)
        if (stageFirst) {
            draw.release()
            charged(32)
            assertEquals(Route.STAGED, session.request(1))
        } else {
            session.close()
            charged(8)
        }
        draw.release()
        session.close()
        charged(0)
        assertEquals(baseline + if (room == 50L) 44 else room, budget.peakBytes)
    }
}
