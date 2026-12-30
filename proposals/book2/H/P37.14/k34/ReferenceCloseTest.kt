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
    @Test fun failedRefundAllowsAnExactPreloadAndItsDrawToSurviveRetry() =
        closeWithWorker(51, stageFirst = false, failRefund = true)
    @Test fun failedRefundOneByteShortKeepsStillsUntilRetry() =
        closeWithWorker(50, stageFirst = false, failRefund = true)

    @Test fun retiredViewerKeepsTheStillPickableWhileTheWorkerRefundBlocksPreload() =
        closeWithWorker(50, stageFirst = false, failRefund = true, retireBeforeTap = true)

    @Test fun finalRefundPendingAllowsExactIdleUpload() = compete(83, Fresh.Idle)
    @Test fun finalRefundPendingAllowsExactCoveredUpload() = compete(83, Fresh.Covered)
    @Test fun idleUploadOneByteShortWaitsForFinalRefund() = compete(82, Fresh.Idle)
    @Test fun coveredUploadOneByteShortWaitsForFinalRefund() = compete(82, Fresh.Covered)
    @Test fun lateWorkerCannotRetireReacquiredIdleDraw() = compete(83, Fresh.Idle, workerFirst = true)
    @Test fun lateWorkerCannotRetireReacquiredCoveredDraw() = compete(83, Fresh.Covered, workerFirst = true)
    @Test fun idleRetryNeedsOnlyWorkerRefundAndSurvivesLateDelivery() = compete(82, Fresh.Idle, workerFirst = true)
    @Test fun coveredRetryNeedsOnlyWorkerRefundAndSurvivesLateDelivery() =
        compete(82, Fresh.Covered, workerFirst = true)

    @Test fun idleUploadClosedBeforeRetentionCannotReplaceALiveDraw() =
        closeWithWorker(83, false, true, Fresh.Idle, interruption = Interruption.Close)

    @Test fun coveredUploadClosedBeforeRetentionCannotReplaceALiveDraw() =
        closeWithWorker(83, false, true, Fresh.Covered, interruption = Interruption.Close)

    @Test fun lostMeterDuringIdleRetentionCannotReplaceALiveDraw() =
        closeWithWorker(83, false, true, Fresh.Idle, interruption = Interruption.Meter)

    @Test fun lostMeterDuringCoveredRetentionCannotReplaceALiveDraw() =
        closeWithWorker(83, false, true, Fresh.Covered, interruption = Interruption.Meter)

    @Test fun recoveredMeterCannotPublishRejectedIdlePixelsOrSpendRivalStaging() =
        closeWithWorker(83, false, true, Fresh.Idle, interruption = Interruption.Recovered)

    @Test fun recoveredMeterCannotPublishRejectedCoveredPixelsOrSpendRivalStaging() =
        closeWithWorker(83, false, true, Fresh.Covered, interruption = Interruption.Recovered)

    @Test fun idleLastReadCloseWithAFailedRefundCannotSpendRivalStaging() =
        closeWithWorker(83, false, true, Fresh.Idle, interruption = Interruption.LastRead)

    @Test fun coveredLastReadCloseWithAFailedRefundCannotSpendRivalStaging() =
        closeWithWorker(83, false, true, Fresh.Covered, interruption = Interruption.LastRead)

    private enum class Fresh { Idle, Covered }
    private enum class Interruption { Close, Meter, Recovered, LastRead }

    private fun compete(room: Long, fresh: Fresh, workerFirst: Boolean = false) =
        closeWithWorker(room, stageFirst = false, failRefund = true, fresh = fresh, workerFirst = workerFirst)

    private fun closeWithWorker(
        room: Long,
        stageFirst: Boolean,
        failRefund: Boolean = false,
        fresh: Fresh? = null,
        workerFirst: Boolean = false,
        interruption: Interruption? = null,
        retireBeforeTap: Boolean = false,
    ) {
        val budget = MemoryBudget(DeviceTier.Reference)
        val baseline = budget.hardBytes - room
        val fault = IllegalStateException("Synthetic meter failure")
        var readable = true
        val pool = object : Pool {
            override val name = "engine-resources"
            override fun bytes() = if (readable) baseline else throw fault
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
        var attempts = 0
        var interrupted: MemoryBudget.Reservation? = null
        var rivalStaging: MemoryBudget.Reservation? = null
        fun preload(mode: Fresh = Fresh.Idle, interrupt: Interruption? = null): StatePreload<Int> {
            val facade = StatePreload.PlannedFacade<Int>(
                TextureCaps(false, true, 4), true, { hidden?.bytes ?: 0L },
                { StatePreload.Textures(listOf(TextureSpec(5, 3, 3, alpha = false)), 4) },
                { _, batch, _ ->
                    assertEquals(36L, batch.peakBytes)
                    attempts++
                    val pin = budget.tryReserve(pool, batch.peakBytes)
                    if (pin == null) Step.FAILED else if (interrupt != null) {
                        val layout = Growth(batch.plan.bytes, batch.peakBytes - batch.plan.bytes)
                        lateinit var upload: BufferViewer
                        var retainedBeforeClose = false
                        upload = BufferViewer({
                            if (retainedBeforeClose) {
                                retainedBeforeClose = false
                                upload.close()
                                rivalStaging = checkNotNull(budget.tryReserve(pool, 4))
                                charged(83)
                                throw fault
                            }
                            if (readable) 0L else null
                        }, { _, _ -> layout }) { _, _, pixels, _ ->
                            charged(83)
                            assertNull(pin.share())
                            assertEquals(Usage(0, 0, 0, 36), upload.measure())
                            if (interrupt == Interruption.LastRead) {
                                check(pin.retain(pixels.size.toLong()))
                                charged(79)
                                retainedBeforeClose = true
                                true
                            } else if (interrupt == Interruption.Close) {
                                upload.close()
                                true
                            } else {
                                readable = false
                                val retained = try {
                                    pin.retain(pixels.size.toLong())
                                } catch (failure: IllegalStateException) {
                                    assertSame(fault, failure)
                                    false
                                }
                                assertFalse(retained)
                                assertFalse(pin.retain(1))
                                assertNull(pin.share())
                                assertEquals(36L, pin.bytes)
                                // The recovered host reports retention, even after a successful decode.
                                readable = interrupt == Interruption.Recovered
                                if (readable) retained else true
                            }
                        }
                        assertEquals(layout, upload.peakGrowth(Side.Lower, "b"))
                        if (interrupt == Interruption.LastRead) {
                            assertSame(fault, assertThrows(IllegalStateException::class.java) {
                                upload.open(Side.Lower, "b", pin.bytes)
                            })
                            assertEquals(32L, pin.bytes)
                            assertEquals(4L, rivalStaging?.bytes)
                        } else assertFalse(upload.open(Side.Lower, "b", pin.bytes))
                        readable = true
                        assertFalse(upload.open(Side.Lower, "b", pin.bytes))
                        assertNull(upload.pixels(Side.Lower))
                        assertEquals(Usage(0, 0, 0), upload.measure())
                        upload.close()
                        if (interrupt == Interruption.Close || interrupt == Interruption.LastRead) {
                            pin.cancel()
                        }
                        interrupted = pin
                        Step.FAILED
                    } else {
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
                if (mode == Fresh.Idle) it.frame(true) else {
                    assertEquals(Route.BEHIND_WIPE, it.request(1))
                    assertEquals(Route.BEHIND_WIPE, it.wipeFrame(1, false))
                    it.wipeFrame(1, true)
                }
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
            if (retireBeforeTap) {
                slots.close()
                pair.pick(Side.Lower, 1.0, { error("hit on released pixels") }) { _, _ -> fail() }
                charged(15)
                assertEquals(listOf("s", "s"), pair.frames(1.0).map { it.still })
            } else pair.close()
            assertEquals(Usage(shared, 0, 0, 7), slots.measure())
            budget.onPressure(PressureLevel.CRITICAL)
            charged(if (stageFirst) 47 else 15)
        } finally {
            finish.countDown()
            assertTrue(work.get(15, SECONDS))
        }

        // Scratch has returned. The platform charge awaits its owning callback.
        assertEquals(Usage(shared, 0, 0), slots.measure())
        fun failedRelease(pin: MemoryBudget.Reservation, bytes: Long) {
            readable = false
            assertSame(fault, assertThrows(IllegalStateException::class.java) { pin.release() })
            readable = true
            assertEquals(bytes, pin.bytes)
            assertFalse(pin.tryGrow(1))
            assertFalse(pin.retain(1))
            assertNull(pin.share())
            budget.onPressure(PressureLevel.CRITICAL)
        }
        if (failRefund) {
            failedRelease(worker, 7)
            if (retireBeforeTap) {
                val picks = mutableListOf<String>()
                pair.pick(Side.Lower, 1.0, { it.still }) { asset, id -> picks.add("$asset/$id") }
                assertEquals(listOf("b/s"), picks)
            }
            charged(15)
        }
        var session = staged ?: preload()
        if (room == 50L) {
            assertEquals(Route.STILLS, session.request(1))
            assertEquals(1, attempts)
            assertNull(hidden)
            charged(15)
            worker.release()
            charged(8)
            val refused = session
            session = preload()
            refused.close()
            assertEquals(Route.STILLS, refused.request(1))
        }
        assertEquals(Route.STAGED, session.request(1))
        assertEquals(32L, hidden?.bytes)
        assertEquals(if (room == 50L) 2 else 1, attempts)
        val firstPeak = if (stageFirst) 59L else if (room == 50L) 44L else 51L
        assertEquals(baseline + firstPeak, budget.peakBytes)
        pair.close()
        if (failRefund) {
            val nextDraw = checkNotNull(hidden?.share())
            session.close()
            assertNull(hidden)
            charged(if (room == 50L) 40 else 47)
            if (fresh != null) {
                // The last owner of the replacement draw fails separately from the cancelled worker.
                failedRelease(nextDraw, 32)
                charged(47)
                if (interruption != null) {
                    val stale = preload(fresh, interruption)
                    assertEquals(Route.STILLS, stale.request(1))
                    assertNull(hidden)
                    val cancelled = checkNotNull(interrupted)
                    assertFalse(cancelled.retain(32))
                    assertFalse(cancelled.retain(1))
                    assertNull(cancelled.share())
                    failedRelease(cancelled, if (interruption == Interruption.LastRead) 32 else 36)
                    assertEquals(7L, worker.bytes)
                    assertEquals(32L, nextDraw.bytes)
                    assertEquals(8L, draw.bytes)
                    charged(83)
                    assertNull(budget.tryReserve(pool, 1))
                    val current = checkNotNull(draw.share())
                    draw.release()
                    stale.close()
                    assertFalse(stale.frame(true))
                    assertEquals(Route.STILLS, stale.wipeFrame(1, true))
                    assertEquals(2, attempts)
                    assertEquals(8L, current.bytes)
                    charged(83)

                    // The last read already returned staging. A retry may refund only the retained 32.
                    cancelled.release()
                    charged(if (interruption == Interruption.LastRead) 51 else 47)
                    val contend = interruption == Interruption.Recovered || interruption == Interruption.LastRead
                    if (contend) {
                        val rival = rivalStaging ?: checkNotNull(budget.tryReserve(pool, 4))
                        assertEquals(4L, rival.bytes)
                        val refused = preload(fresh)
                        assertEquals(Route.STILLS, refused.request(1))
                        assertNull(hidden)
                        cancelled.release()
                        assertEquals(8L, current.bytes)
                        charged(51)
                        rival.release()
                        charged(47)
                        assertEquals(Route.STILLS, refused.request(1))
                        refused.close()
                    }
                    val retry = preload(fresh)
                    assertEquals(Route.STAGED, retry.request(1))
                    assertEquals(if (contend) 4 else 3, attempts)
                    val visible = checkNotNull(hidden?.share())
                    retry.close()
                    charged(79)
                    val reused = checkNotNull(budget.tryReserve(pool, 4))
                    for (pin in listOf(cancelled, draw)) pin.release()
                    assertFalse(cancelled.retain(32))
                    assertFalse(cancelled.retain(1))
                    assertFalse(reused.tryGrow(1))
                    charged(83)
                    worker.release()
                    charged(76)
                    nextDraw.release()
                    charged(44)
                    readable = false
                    for (pin in listOf(cancelled, worker, nextDraw)) pin.release()
                    readable = true
                    budget.onPressure(PressureLevel.CRITICAL)
                    assertEquals(8L, current.bytes)
                    assertEquals(32L, visible.bytes)
                    charged(44)
                    reused.release()
                    charged(40)
                    current.release()
                    charged(32)
                    visible.release()
                    charged(0)
                    assertEquals(budget.hardBytes, budget.peakBytes)
                    return
                }
                val first = if (workerFirst) worker else nextDraw
                val last = if (workerFirst) nextDraw else worker
                val owed = if (workerFirst) 32L else 7L
                var latest = preload(fresh)
                if (room == 82L) {
                    assertEquals(Route.STILLS, latest.request(1))
                    assertNull(hidden)
                    charged(47)
                    first.release()
                    charged(8 + owed)
                    val refused = latest
                    latest = preload(fresh)
                    refused.close()
                    assertEquals(Route.STILLS, refused.request(1))
                } else {
                    charged(79)
                    first.release()
                }
                assertEquals(Route.STAGED, latest.request(1))
                assertEquals(if (room == 82L) 3 else 2, attempts)
                val peak = if (room == 82L) 8 + owed + 36 else 83L
                assertEquals(baseline + peak, budget.peakBytes)
                charged(40 + owed)
                val visible = checkNotNull(hidden?.share())
                latest.close()
                assertNull(hidden)
                first.release()
                session.close()
                budget.onPressure(PressureLevel.CRITICAL)
                assertEquals(32L, visible.bytes)
                assertEquals(0L, first.bytes)
                assertEquals(owed, last.bytes)
                assertEquals(8L, draw.bytes)
                charged(40 + owed)
                last.release()
                assertEquals(0L, last.bytes)
                charged(40)

                // The next frame owns the draw and a new worker owns the returned scratch capacity.
                val current = checkNotNull(visible.share())
                visible.release()
                val replacement = checkNotNull(budget.tryReserve(pool, 7))
                charged(47)
                readable = false
                assertFalse(worker.retain(7))
                assertFalse(worker.tryGrow(1))
                assertNull(worker.share())
                worker.release()
                nextDraw.release()
                visible.release()
                latest.close()
                readable = true
                budget.onPressure(PressureLevel.CRITICAL)
                assertEquals(7L, replacement.bytes)
                assertEquals(32L, current.bytes)
                assertEquals(8L, draw.bytes)
                charged(47)
                assertFalse(replacement.tryGrow(room - 47 + 1))
                assertEquals(baseline + peak, budget.peakBytes)
                replacement.release()
                charged(40)
                draw.release()
                charged(32)
                current.release()
                charged(0)
                return
            }
            if (room == 51L) worker.release()
            assertEquals(0L, worker.bytes)
            charged(40)

            // Reuse the seven bytes before delivering the old completion a second time.
            val replacement = checkNotNull(budget.tryReserve(pool, 7))
            worker.release()
            budget.onPressure(PressureLevel.CRITICAL)
            assertEquals(7L, replacement.bytes)
            assertEquals(32L, nextDraw.bytes)
            assertEquals(8L, draw.bytes)
            charged(47)
            assertNull(budget.tryReserve(pool, room - 47 + 1))
            draw.release()
            charged(39)
            replacement.release()
            charged(32)
            nextDraw.release()
            charged(0)
            assertEquals(baseline + if (room == 50L) 47 else 51, budget.peakBytes)
            return
        }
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
