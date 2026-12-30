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
import studio.render.scene3d.filament.ObjectStates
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

    @Test fun idleDrawSurvivesStagedCloseAndWorkerRetry() = replace(51, false)
    @Test fun idleDrawAfterStillsSurvivesWorkerRetry() = replace(50, false)
    @Test fun coveredDrawSurvivesStagedCloseAndWorkerRetry() = replace(51, true)
    @Test fun coveredDrawAfterStillsSurvivesWorkerRetry() = replace(50, true)

    @Test fun idlePreloadFitsWhileBothRefundsAreOwed() = compete(75, false)
    @Test fun idlePreloadOneByteShortWaitsForOnlyTheWorker() = compete(74, false)
    @Test fun coveredPreloadFitsWhileBothRefundsAreOwed() = compete(75, true)
    @Test fun coveredPreloadOneByteShortWaitsForOnlyTheWorker() = compete(74, true)

    @Test fun idleInterruptionRefundsUploadBeforeDraw() = interrupt(covered = false, uploadFirst = true)
    @Test fun idleInterruptionRefundsDrawBeforeUpload() = interrupt(covered = false, uploadFirst = false)
    @Test fun coveredInterruptionRefundsUploadBeforeDraw() = interrupt(covered = true, uploadFirst = true)
    @Test fun coveredInterruptionRefundsDrawBeforeUpload() = interrupt(covered = true, uploadFirst = false)

    @Test fun idleRetentionFailureRejectsSmallerDeliveryAndCompetingLoad() = failRetention(false)
    @Test fun coveredRetentionFailureRejectsSmallerDeliveryAndCompetingLoad() = failRetention(true)

    @Test fun idleMeterLossBeforeFirstFrameKeepsIndependentDraw() = loseBeforeFrame(false)
    @Test fun coveredMeterLossBeforeFirstFrameKeepsIndependentDraw() = loseBeforeFrame(true)

    @Test fun immediateMeterRecoveryCannotReviveARejectedTransfer() {
        for (covered in listOf(false, true)) with(ViewerClose(83, 7)) {
            val (original, retired) = failDraw(covered, keepDraw = true)
            charged(47)
            val pin = checkNotNull(budget.tryReserve(pool, 36))
            val failures = failedReads
            val viewer = BufferViewer({ if (readable) 0L else null }, { _, _ -> Growth(32, 4) }) { _, _, data, _ ->
                charged(83)
                readable = false
                // The loader must return its actual retention result, even when reporting recovers immediately.
                try {
                    pin.retain(data.size.toLong())
                } catch (error: IllegalStateException) {
                    assertSame(offline, error)
                    false
                } finally {
                    readable = true
                }
            }
            assertEquals(Growth(32, 4), viewer.peakGrowth(Side.Lower, "s"))
            assertFalse(viewer.open(Side.Lower, "s", pin.bytes))
            assertEquals(failures + 1, failedReads)
            assertEquals(Usage(0, 0, 0), viewer.measure())
            assertNull(viewer.pixels(Side.Lower))
            assertFalse(viewer.open(Side.Lower, "s", pin.bytes))
            assertFalse(pin.retain(1))
            assertNull(pin.share())
            assertEquals(36L, pin.bytes)
            budget.onPressure(PressureLevel.CRITICAL)
            charged(83)
            assertNull(budget.tryReserve(pool, 1))
            viewer.close()
            pin.release()
            charged(47)
            val fresh = publish(covered)
            val current = checkNotNull(visible)
            charged(79)
            val rival = checkNotNull(budget.tryReserve(pool, 4))
            pin.release()
            assertFalse(rival.tryGrow(1))
            charged(83)
            worker.release()
            charged(76)
            retired.release()
            charged(44)
            rival.release()
            charged(40)
            original.close()
            fresh.close()
            draw.release()
            charged(32)
            current.release()
            charged(0)
        }
    }

    @Test fun idleCloseDuringValidMeasurementStopsTheNextQuote() = closeDuringMeasure(false)
    @Test fun coveredCloseDuringValidMeasurementStopsTheNextQuote() = closeDuringMeasure(true)

    private fun closeDuringMeasure(covered: Boolean) = with(ViewerClose(83, 7)) {
        val (original, retired) = failDraw(covered, keepDraw = true)
        val rig = checkNotNull(budget.tryReserve(pool, 36))
        check(rig.retain(32))
        val rival = checkNotNull(budget.tryReserve(pool, 4))
        val pose = ViewPose(0f, 0f, 1f, "s", 0f, 0f)
        val item = Item("s", 1.0, pose, listOf(Still("s", pose)), 8)
        lateinit var pair: ObjectPair
        var closes = 0
        val host = object : Viewer {
            override fun measure(): Usage {
                assertEquals(0, closes)
                val current = Usage(rig.bytes, 0, 0)
                pair.close()
                return current
            }

            override fun close() {
                assertEquals(1, ++closes)
                readable = false
                assertSame(offline, assertThrows(IllegalStateException::class.java) { rig.release() })
                readable = true
            }

            override fun peakGrowth(side: Side, asset: String): Growth = throw AssertionError("quote after close")
            override fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean =
                throw AssertionError("open after close")
            override fun release(side: Side): Unit = throw AssertionError("release after close")
        }
        pair = ObjectPair(item, item, Tier.Reference, host)
        repeat(2) { assertTrue(pair.frames(1.0).isEmpty()) }
        budget.onPressure(PressureLevel.CRITICAL)
        assertNull(rig.share())
        assertFalse(rival.tryGrow(1))
        charged(83)
        rig.release()
        charged(51)
        assertTrue(rival.tryGrow(32))
        pair.close()
        rig.release()
        assertEquals(1, closes)
        assertFalse(rival.tryGrow(1))
        charged(83)
        worker.release()
        retired.release()
        rival.release()
        original.close()
        charged(8)
        draw.release()
        charged(0)
    }

    @Test fun idleRigDowngradeKeepsTheQuestionThroughAnInterruptedRefund() = downgrade(false)
    @Test fun coveredRigDowngradeKeepsTheQuestionThroughAnInterruptedRefund() = downgrade(true)

    private fun downgrade(covered: Boolean) = with(ViewerClose(83, 7)) {
        val (original, retired) = failDraw(covered, keepDraw = true)
        val pose = ViewPose(0f, 0f, 1f, "s", 0f, 0f)
        val upper = Item("a", 1.0, pose, listOf(Still("a0", pose)), 32)
        val lower = upper.copy(asset = "b", stills = listOf(Still("b0", pose)))
        val rig = checkNotNull(budget.tryReserve(pool, 36))
        lateinit var rival: MemoryBudget.Reservation
        lateinit var pair: ObjectPair
        val slots = BufferViewer({ 0L }, { _, _ -> Growth(32, 4) }) { _, _, _, _ -> true }
        var closes = 0
        var quotes = 0
        val host = object : Viewer by slots {
            override fun measure(): Usage? {
                assertEquals("read after downgrade", 0, closes)
                return slots.measure()
            }

            override fun peakGrowth(side: Side, asset: String): Growth? {
                assertEquals(1, ++quotes)
                return slots.peakGrowth(side, asset)
            }

            override fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean {
                assertTrue(slots.open(side, asset, maxGrowthBytes))
                assertTrue(rig.retain(32))
                rival = checkNotNull(budget.tryReserve(pool, 4))
                pair.useStills()
                return true
            }

            override fun close() {
                assertEquals(1, ++closes)
                slots.close()
                readable = false
                assertSame(offline, assertThrows(IllegalStateException::class.java) { rig.release() })
                assertSame(offline, assertThrows(IllegalStateException::class.java) {
                    budget.onPressure(PressureLevel.CRITICAL)
                })
                readable = true
            }
        }
        pair = ObjectPair(upper, lower, Tier.Reference, host)
        fun checkQuestion() {
            assertEquals(listOf("a0", "b0"), pair.frames(1.0).map { it.still })
            val answers = mutableListOf<String>()
            pair.pick(Side.Lower, 1.0, { it.still }) { asset, id -> answers.add("$asset/$id") }
            assertEquals(listOf("b/b0"), answers)
        }
        checkQuestion()
        budget.onPressure(PressureLevel.MODERATE)
        charged(83)
        assertNull(rig.share())
        assertFalse(rival.tryGrow(1))
        rig.release()
        charged(51)
        assertTrue(rival.tryGrow(32))
        assertTrue(rival.retain(36))
        val fresh = BufferViewer({ 0L }, { _, _ -> Growth(16, 4) }) { _, _, _, _ -> true }
        ObjectPair(upper, lower, Tier.Reference, fresh).use { next ->
            assertEquals(listOf(true, true), next.frames(1.0).map { it.live })
            checkQuestion()
            pair.close()
            rig.release()
            assertEquals(1, quotes)
            assertEquals(1, closes)
            assertEquals(Usage(0, 16, 16), fresh.measure())
            assertNull(budget.tryReserve(pool, 1))
            charged(83)
        }
        rival.release()
        worker.release()
        retired.release()
        original.close()
        charged(8)
        draw.release()
        charged(0)
    }

    @Test fun idleCloseInsideLastReadCannotSpendReusedStaging() = closeOnRead(false)
    @Test fun coveredCloseInsideLastReadCannotSpendReusedStaging() = closeOnRead(true)

    @Test fun idleTerminalRefundFailsAfterLastReadClose() = closeOnRead(false, failRefund = true)
    @Test fun coveredTerminalRefundFailsAfterLastReadClose() = closeOnRead(true, failRefund = true)

    private fun closeOnRead(covered: Boolean, failRefund: Boolean = false) = with(ViewerClose(83, 7)) {
        val (original, retired) = failDraw(covered, keepDraw = true)
        val pin = checkNotNull(budget.tryReserve(pool, 36))
        lateinit var viewer: BufferViewer
        lateinit var rival: MemoryBudget.Reservation
        var loaded = false
        val fault = IllegalStateException("Shared read interrupted")
        viewer = BufferViewer({
            if (loaded) {
                loaded = false
                viewer.close()
                rival = checkNotNull(budget.tryReserve(pool, 4))
                charged(83)
                throw fault
            }
            0L
        }, { _, _ -> Growth(32, 4) }) { _, _, data, _ ->
            charged(83)
            check(pin.retain(data.size.toLong()))
            loaded = true
            true
        }
        assertEquals(Growth(32, 4), viewer.peakGrowth(Side.Lower, "s"))
        assertSame(fault, assertThrows(IllegalStateException::class.java) {
            viewer.open(Side.Lower, "s", pin.bytes)
        })
        assertEquals(Usage(0, 0, 0), viewer.measure())
        assertNull(viewer.pixels(Side.Lower))
        assertNull(viewer.peakGrowth(Side.Lower, "s"))
        if (failRefund) {
            // Teardown finished. A failed final release must itself revoke further sharing.
            val before = failedReads
            readable = false
            assertSame(offline, assertThrows(IllegalStateException::class.java) { pin.release() })
            assertEquals(before + 1, failedReads)
            assertNull(pin.share())
            assertFalse(pin.tryGrow(1))
            readable = true
            budget.onPressure(PressureLevel.CRITICAL)
            assertEquals(32L, pin.bytes)
            assertEquals(32L, retired.bytes)
            assertEquals(7L, worker.bytes)
            assertEquals(4L, rival.bytes)
            assertEquals(8L, draw.bytes)
            assertNull(budget.tryReserve(pool, 1))
        } else pin.cancel()
        assertNull(pin.share())
        assertFalse(pin.retain(1))
        assertFalse(rival.tryGrow(1))
        charged(83)
        val first = if (failRefund) retired else pin
        val last = if (failRefund) pin else retired
        first.release()
        assertEquals(0L, first.bytes)
        assertEquals(32L, last.bytes)
        charged(51)
        publish(covered).close()
        assertEquals(1, fallbacks)
        assertEquals(1, frames)
        assertNull(visible)
        assertNull(staged)
        worker.release()
        charged(44)
        val fresh = publish(covered)
        val current = checkNotNull(visible)
        val spare = checkNotNull(budget.tryReserve(pool, 7))
        assertFalse(viewer.open(Side.Lower, "s", 36))
        viewer.close()
        first.release()
        worker.release()
        if (failRefund) {
            readable = false
            assertSame(offline, assertThrows(IllegalStateException::class.java) { pin.release() })
            assertNull(pin.share())
            readable = true
            assertEquals(32L, pin.bytes)
            assertEquals(32L, current.bytes)
        }
        budget.onPressure(PressureLevel.CRITICAL)
        assertFalse(spare.tryGrow(1))
        assertSame(current, visible)
        assertEquals(2, frames)
        assertEquals(2, uploads)
        assertEquals(4L, rival.bytes)
        charged(83)
        repeat(2) { last.release() }
        assertEquals(0L, last.bytes)
        charged(51)
        assertEquals(32L, current.bytes)
        assertTrue(spare.tryGrow(32))
        repeat(2) { last.release() }
        assertFalse(spare.tryGrow(1))
        charged(83)
        rival.release()
        spare.release()
        fresh.close()
        original.close()
        charged(40)
        current.release()
        draw.release()
        charged(0)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }

    private fun close(capacity: Long, covered: Boolean) = with(ViewerClose(capacity, 4)) {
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

        closeAndFailRefund { preload(12, capacity == 24L) }
        preload(12, capacity == 24L)
        repeat(2) { worker.release() }
        assertEquals(0L, worker.bytes)
        preload(capacity - 7, false)
        preload(capacity - 8, true)
        draw.release()
        assertEquals(baseline, budget.check().remainingBytes)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }

    private class ViewerClose(capacity: Long, private val scratch: Long) {
        val budget = MemoryBudget(DeviceTier.Reference)
        val baseline = budget.hardBytes - capacity
        val offline = IllegalStateException("Engine meter offline")
        var readable = true
        var failedReads = 0
        val pool = object : Pool {
            override val name = "engine-resources"
            override fun bytes(): Long {
                if (readable) return baseline
                failedReads++
                throw offline
            }
            override fun trim(toBytes: Long) = Unit
        }
        init { budget.register(pool) }
        private val slots = BufferViewer({ 0 }, { _, _ -> Growth(8, 4) }) { _, _, _, _ -> true }
        private val upper = checkNotNull(budget.tryReserve(pool, 12))
        init {
            assertEquals(Growth(8, 4), slots.peakGrowth(Side.Upper, "s"))
            check(slots.open(Side.Upper, "s", upper.bytes))
            check(upper.retain(8))
        }
        val draw = checkNotNull(upper.share())
        val worker = checkNotNull(budget.tryReserve(pool, scratch))

        fun closeAndFailRefund(whileBorrowed: () -> Unit = {}) {
            val entered = CountDownLatch(1)
            val finish = CountDownLatch(1)
            val work = CompletableFuture.supplyAsync {
                slots.withSharedBytes(scratch) {
                    entered.countDown()
                    check(finish.await(60, SECONDS))
                }
            }
            try {
                check(entered.await(60, SECONDS))
                worker.cancel()
                slots.close()
                upper.release()
                assertEquals(Usage(0, 0, 0, scratch), slots.measure())
                whileBorrowed()
            } finally {
                finish.countDown()
                check(work.get(60, SECONDS))
            }
            assertEquals(Usage(0, 0, 0), slots.measure())
            readable = false
            assertSame(offline, assertThrows(IllegalStateException::class.java) { worker.release() })
            readable = true
            assertEquals(scratch, worker.bytes)
            assertFalse(worker.retain(1))
        }

        var loading: MemoryBudget.Reservation? = null
        var staged: MemoryBudget.Reservation? = null
        var visible: MemoryBudget.Reservation? = null
        var attempts = 0
        var uploads = 0
        var fallbacks = 0
        var frames = 0
        val host = object : ObjectStates.Facade<String> {
            override val applicableVariants = emptySet<String>()
            override fun swap(asset: String, nodes: Set<String>?, variant: String?): Boolean {
                assertEquals("s", asset)
                visible = staged?.share() ?: return false
                return true
            }
            override fun dirty() { frames++ }
            override fun stills() { fallbacks++ }
        }

        fun preload(pause: Boolean = false): StatePreload<String> {
            check(loading == null && staged == null && visible == null)
            val facade = StatePreload.PlannedFacade<String>(
                TextureCaps(false, true, 4), true,
                {
                    // The final staged check needs a live renderer meter before publication.
                    if (staged != null) pool.bytes()
                    TextureChoice.CAP_BYTES - 36 + (loading?.bytes ?: staged?.bytes ?: visible?.bytes ?: 0L)
                },
                { StatePreload.Textures(listOf(TextureSpec(5, 3, 3, false)), 4) },
                { id, batch, ceiling ->
                    assertEquals("s", id)
                    assertEquals(TextureChoice.CAP_BYTES, ceiling)
                    assertEquals(36L, batch.peakBytes)
                    val slot = loading ?: run {
                        attempts++
                        budget.tryReserve(pool, batch.peakBytes)?.also { uploads++ }
                    }
                    if (slot == null) Step.FAILED else if (loading == null && pause) {
                        loading = slot
                        Step.LOADING
                    } else {
                        loading = null // A terminal result is no longer a cancellable upload.
                        check(slot.retain(batch.plan.bytes))
                        staged = slot
                        Step.READY
                    }
                },
                {
                    loading?.cancel() // The upload owner still owes terminal cleanup.
                    loading = null
                    staged?.release()
                    staged = null
                    true
                },
            )
            return StatePreload(facade, listOf("s")).also { it.firstFrameDrawn() }
        }

        fun publish(covered: Boolean): ObjectStates<String> {
            val session = preload()
            val states = ObjectStates(host, session, "base", emptySet())
            if (!covered) assertFalse(session.frame(true))
            states.select(ObjectStates.Moment("s"))?.let { request ->
                if (covered) states.wipeFrame(request, true)
                states.firstFrame(request, true)
            }
            return states
        }
    }

    private fun replace(capacity: Long, covered: Boolean) = with(ViewerClose(capacity, 7)) {
        closeAndFailRefund()
        var states = publish(covered)
        if (capacity == 50L) {
            assertEquals(1, fallbacks)
            assertEquals(0, uploads)
            assertNull(visible)
            assertNull(staged)
            assertEquals(baseline + 15, budget.check().remainingBytes)
            states.close()
            draw.release() // The matching still now covers the completed old draw.
            states = publish(covered)
        }
        val hidden = checkNotNull(staged)
        val replacement = checkNotNull(visible)
        assertEquals(1, uploads)
        assertEquals(1, frames)
        assertEquals(if (capacity == 50L) 1 else 0, fallbacks)
        val free = if (capacity == 50L) 11L else 4L
        assertEquals(budget.hardBytes - free, budget.check().remainingBytes)

        readable = false
        repeat(2) { states.close() }
        assertNull(staged)
        assertNull(hidden.share())
        assertEquals(0L, hidden.bytes)
        assertSame(offline, assertThrows(IllegalStateException::class.java) { worker.release() })
        readable = true
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(32L, replacement.bytes)
        assertNull(budget.tryReserve(pool, free + 1))
        val probe = checkNotNull(budget.tryReserve(pool, free))
        repeat(2) { worker.release() }
        assertTrue(probe.tryGrow(7))
        assertFalse(probe.tryGrow(1))
        draw.release()
        if (capacity == 51L) assertTrue(probe.tryGrow(8))
        hidden.release()
        worker.release()
        draw.release()
        assertFalse(probe.tryGrow(1))
        assertEquals(budget.hardBytes, budget.check().remainingBytes)
        replacement.release()
        assertTrue(probe.tryGrow(32))
        assertFalse(probe.tryGrow(1))
        probe.release()
        assertEquals(baseline, budget.check().remainingBytes)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }

    private fun ViewerClose.charged(bytes: Long) = assertEquals(baseline + bytes, budget.check().remainingBytes)

    private fun ViewerClose.failDraw(
        covered: Boolean, keepDraw: Boolean,
    ): Pair<ObjectStates<String>, MemoryBudget.Reservation> {
        closeAndFailRefund()
        val first = publish(covered)
        if (!keepDraw) draw.release()
        charged(39 + draw.bytes)
        val retired = checkNotNull(visible)
        first.close()
        visible = null // The matching still covers the completed draw. Keep its refund handle.
        readable = false
        assertSame(offline, assertThrows(IllegalStateException::class.java) { retired.release() })
        assertEquals(32L, retired.bytes)
        assertNull(retired.share())
        assertFalse(retired.tryGrow(1))
        assertFalse(retired.retain(1))
        readable = true
        budget.onPressure(PressureLevel.CRITICAL)
        charged(39 + draw.bytes)
        return first to retired
    }

    private fun compete(capacity: Long, covered: Boolean) = with(ViewerClose(capacity, 7)) {
        val (first, retired) = failDraw(covered, keepDraw = false)
        charged(39)

        var next = publish(covered)
        if (capacity == 74L) {
            assertEquals(1, fallbacks)
            assertEquals(1, uploads)
            assertEquals(1, frames)
            assertEquals(2, attempts)
            assertNull(staged)
            assertNull(visible)
            charged(39)
            worker.release()
            charged(32)
            next.close()
            next = publish(covered)
        }
        val current = checkNotNull(visible)
        assertNotSame(retired, current)
        assertEquals(if (capacity == 74L) 3 else 2, attempts)
        assertEquals(2, uploads)
        assertEquals(2, frames)
        assertEquals(if (capacity == 74L) 1 else 0, fallbacks)
        assertEquals(baseline + if (capacity == 74L) 68 else 75, budget.peakBytes)
        val owed = if (capacity == 74L) 0L else 7L
        assertEquals(owed, worker.bytes)
        charged(64 + owed)

        readable = false
        next.close()
        assertNull(staged)
        assertSame(offline, assertThrows(IllegalStateException::class.java) { retired.release() })
        readable = true
        budget.onPressure(PressureLevel.CRITICAL)
        charged(64 + owed)
        retired.release()
        assertEquals(0L, retired.bytes)
        charged(32 + owed)
        worker.release()
        charged(32)

        val reused = checkNotNull(budget.tryReserve(pool, capacity - 32))
        val lastDraw = checkNotNull(current.share())
        current.release()
        first.close()
        retired.release()
        worker.release()
        assertFalse(reused.tryGrow(1))
        assertEquals(32L, lastDraw.bytes)
        charged(capacity)
        lastDraw.release()
        charged(capacity - 32)
        reused.release()
        charged(0)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }

    private fun failRetention(covered: Boolean) = with(ViewerClose(83, 7)) {
        val (original, retired) = failDraw(covered, keepDraw = true)
        charged(47)
        val session = preload(pause = true)
        val states = ObjectStates(host, session, "base", emptySet())
        val target = ObjectStates.Moment("s")
        val request = if (covered) checkNotNull(states.select(target)) else null
        if (request == null) assertTrue(session.frame(true)) else states.wipeFrame(request, true)
        val pending = checkNotNull(loading)
        assertEquals(36L, pending.bytes)
        assertNull(budget.tryReserve(pool, 1))
        charged(83)

        // The last upload step succeeds, but measuring the 36 -> 32 transfer fails.
        readable = false
        if (request == null) {
            assertFalse(session.frame(true))
            assertNull(states.select(target))
        } else {
            states.wipeFrame(request, true)
            states.firstFrame(request, true)
        }
        assertNull(loading)
        assertNull(staged)
        assertNull(visible)
        assertEquals(1, fallbacks)
        assertEquals(1, frames)
        assertEquals(2, attempts)
        assertEquals(2, uploads)
        assertFalse(pending.retain(1))
        assertFalse(pending.tryGrow(1))
        assertSame(offline, assertThrows(IllegalStateException::class.java) { pending.release() })
        readable = true
        budget.onPressure(PressureLevel.CRITICAL)
        assertFalse(pending.retain(1))
        assertNull(pending.share())
        assertEquals(36L, pending.bytes)
        assertEquals(32L, retired.bytes)
        assertEquals(7L, worker.bytes)
        assertEquals(8L, draw.bytes)
        charged(83)
        assertNull(budget.tryReserve(pool, 1))

        pending.release()
        val competitor = checkNotNull(budget.tryReserve(pool, 1))
        publish(covered).close()
        assertEquals(2, fallbacks)
        assertEquals(2, uploads)
        charged(48)
        competitor.release()
        val fresh = publish(covered)
        val current = checkNotNull(visible)
        assertEquals(3, uploads)
        assertEquals(2, frames)
        charged(79)
        val spare = checkNotNull(budget.tryReserve(pool, 4))
        if (request != null) {
            states.wipeFrame(request, true)
            states.firstFrame(request, true)
        }
        states.close()
        assertFalse(pending.retain(1))
        pending.release()
        assertSame(current, visible)
        assertFalse(spare.tryGrow(1))
        charged(83)
        fresh.close()
        original.close()
        retired.release()
        worker.release()
        spare.release()
        charged(40)
        current.release()
        charged(8)
        draw.release()
        charged(0)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }

    private fun loseBeforeFrame(covered: Boolean) = with(ViewerClose(83, 7)) {
        val (original, retired) = failDraw(covered, keepDraw = true)
        charged(47)
        val session = preload(pause = true)
        val states = ObjectStates(host, session, "base", emptySet())
        val target = ObjectStates.Moment("s")
        val request = if (covered) checkNotNull(states.select(target)) else null
        if (request == null) assertTrue(session.frame(true)) else states.wipeFrame(request, true)
        val hidden = checkNotNull(loading)
        assertEquals(36L, hidden.bytes)
        assertNull(budget.tryReserve(pool, 1))
        charged(83)
        if (request == null) assertFalse(session.frame(true)) else states.wipeFrame(request, true)
        val ready = request ?: checkNotNull(states.select(target))
        assertNull(loading)
        assertSame(hidden, staged)
        assertEquals(32L, hidden.bytes)
        charged(79)
        val reader = checkNotNull(hidden.share())
        visible = reader // A different draw already owns this allocation.
        val rival = checkNotNull(budget.tryReserve(pool, 4))
        assertFalse(rival.tryGrow(1))
        charged(83)

        val failures = failedReads
        readable = false
        states.firstFrame(ready, true)
        assertEquals(failures + 1, failedReads)
        assertEquals(1, fallbacks)
        assertEquals(1, frames)
        assertNull(staged)
        assertNull(hidden.share())
        assertEquals(0L, hidden.bytes)
        assertSame(reader, visible)
        assertEquals(32L, reader.bytes)
        assertSame(offline, assertThrows(IllegalStateException::class.java) { worker.release() })
        assertSame(offline, assertThrows(IllegalStateException::class.java) {
            budget.onPressure(PressureLevel.CRITICAL)
        })
        readable = true
        budget.onPressure(PressureLevel.MODERATE)
        charged(83)
        repeat(2) { worker.release() }
        assertEquals(4L, rival.bytes)
        charged(76)
        assertNull(budget.tryReserve(pool, 8))
        val spare = checkNotNull(budget.tryReserve(pool, 7))
        states.firstFrame(ready, true)
        assertSame(reader, visible)
        assertFalse(spare.tryGrow(1))
        charged(83)

        // Keep the reader through its last draw while a fresh viewer publishes the same asset.
        visible = null
        retired.release()
        spare.release()
        charged(44)
        val fresh = publish(covered)
        val current = checkNotNull(visible)
        assertNotSame(reader, current)
        charged(76)
        val reused = checkNotNull(budget.tryReserve(pool, 7))
        states.wipeFrame(ready, true)
        states.firstFrame(ready, true)
        assertNull(states.select(target))
        states.close()
        hidden.release()
        worker.release()
        assertSame(current, visible)
        assertEquals(2, frames)
        assertEquals(1, fallbacks)
        assertEquals(3, uploads)
        assertFalse(reused.tryGrow(1))
        fresh.close()
        original.close()
        readable = false
        assertSame(offline, assertThrows(IllegalStateException::class.java) { reader.release() })
        assertNull(reader.share())
        readable = true
        budget.onPressure(PressureLevel.CRITICAL)
        charged(83)
        repeat(2) { reader.release() }
        assertTrue(reused.tryGrow(32))
        assertFalse(reused.tryGrow(1))
        assertEquals(32L, current.bytes)
        rival.release()
        reused.release()
        charged(40)
        current.release()
        charged(8)
        draw.release()
        charged(0)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }

    private fun interrupt(covered: Boolean, uploadFirst: Boolean) = with(ViewerClose(83, 7)) {
        val (original, retired) = failDraw(covered, keepDraw = true)
        charged(47)
        val one = checkNotNull(budget.tryReserve(pool, 1))
        publish(covered).close() // Only 35 bytes free. No partial allocation.
        assertEquals(1, fallbacks)
        assertEquals(1, uploads)
        charged(48)
        one.release()

        val session = preload(pause = true)
        val interrupted = ObjectStates(host, session, "base", emptySet())
        val target = ObjectStates.Moment("s")
        val request = if (covered) checkNotNull(interrupted.select(target)) else null
        if (request == null) assertTrue(session.frame(true)) else interrupted.wipeFrame(request, true)
        val pending = checkNotNull(loading)
        assertEquals(36L, pending.bytes)
        assertNull(pending.share())
        charged(83)
        repeat(2) { interrupted.close() }
        assertNull(loading)
        assertFalse("Cancelled upload accepted late success", pending.retain(32))
        assertNull(staged)
        assertNull(visible)
        assertEquals(1, frames)
        charged(83)

        // The worker has returned its scratch and the cancelled upload has finished teardown.
        readable = false
        for (pin in listOf(pending, worker, retired)) {
            assertSame(offline, assertThrows(IllegalStateException::class.java) { pin.release() })
        }
        readable = true
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(8L, draw.bytes)
        assertEquals(7L, worker.bytes)
        assertEquals(32L, retired.bytes)
        assertEquals(36L, pending.bytes)
        assertFalse(pending.retain(1))
        assertNull(pending.share())
        assertNull(budget.tryReserve(pool, 1))
        charged(83)

        val first = if (uploadFirst) pending else retired
        val last = if (uploadFirst) retired else pending
        repeat(2) { first.release() }
        assertEquals(0L, first.bytes)
        assertEquals(if (uploadFirst) 32L else 36L, last.bytes)
        charged(if (uploadFirst) 47 else 51)
        if (!uploadFirst) {
            publish(covered).close() // The 32-byte draw cannot fund a 36-byte upload alone.
            assertEquals(2, fallbacks)
            assertEquals(2, uploads)
            worker.release()
            charged(44)
        }
        val fresh = publish(covered)
        val current = checkNotNull(visible)
        assertEquals(3, uploads)
        assertEquals(if (uploadFirst) 4 else 5, attempts)
        assertEquals(2, frames)
        charged(if (uploadFirst) 79 else 76)

        // Replay the interrupted viewer's callbacks while the same key is live again.
        assertFalse(pending.retain(32))
        assertFalse(pending.tryGrow(1))
        if (request != null) {
            interrupted.wipeFrame(request, true)
            interrupted.firstFrame(request, true)
        }
        assertFalse(session.frame(true))
        assertNull(interrupted.select(target))
        assertEquals(Route.STILLS, session.request("s"))
        interrupted.close()
        assertSame(current, visible)
        assertEquals(2, frames)
        assertEquals(if (uploadFirst) 1 else 2, fallbacks)
        fresh.close()
        last.release()
        assertEquals(0L, last.bytes)
        charged(if (uploadFirst) 47 else 40)
        worker.release()
        charged(40)
        val reused = checkNotNull(budget.tryReserve(pool, 43))
        original.close()
        for (pin in listOf(worker, retired, pending, one)) pin.release()
        assertFalse(reused.tryGrow(1))
        assertEquals(32L, current.bytes)
        assertEquals(8L, draw.bytes)
        charged(83)
        draw.release()
        assertTrue(reused.tryGrow(8))
        assertFalse(reused.tryGrow(1))
        current.release()
        reused.release()
        charged(0)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }
}
