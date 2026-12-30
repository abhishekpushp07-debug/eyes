package studio.apps.evidence

import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.ObjectPair.*
import studio.render.scene3d.api.ViewPose

internal class ObjectPairTest {
    private val pose = ViewPose(0f, 0f, 1f, "s", 20f, 10f)
    private val upper = Item("a", 0.10, pose, listOf(Still("a0", pose)), 50L shl 20)
    private val lower = Item("b", 0.05, pose.copy(yaw = 30f, pitch = 10f, lightAzimuth = 5f), listOf(
        Still("wrong", pose.copy(state = "x")), Still("b0", pose.copy(yaw = 359f)), Still("b1", pose.copy(yaw = 30f)),
    ), 50L shl 20)

    private class Fake(var shared: Long = 0) : Viewer {
        val bytes = LongArray(2) { 50L shl 20 }
        val used = LongArray(2)
        val events = mutableListOf<String>()
        val allowances = mutableListOf<Long>()
        var unknown = false
        var reject: Side? = null
        var lost: Side? = null
        var retained = false
        var quote: (Side) -> Growth? = { Growth(bytes[it.ordinal], 0) }
        var sharedChange = 0L

        override fun measure() = if (unknown) null else Usage(shared, used[0], used[1])

        override fun peakGrowth(side: Side, asset: String) = quote(side)

        override fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean {
            events.add("open/$asset")
            allowances.add(maxGrowthBytes)
            shared += sharedChange
            used[side.ordinal] = bytes[side.ordinal]
            if (side == lost) error("viewer lost")
            return side != reject
        }

        override fun release(side: Side) {
            events.add("drop/$side")
            if (!retained) used[side.ordinal] = 0
        }

        override fun close() {
            events.add("close")
            used.fill(0)
        }
    }

    private fun pair(tier: Tier = Tier.Reference, bytes: Long = 0L) = ObjectPair(upper, lower, tier, Fake(bytes))
    private fun ObjectPair.live() = frames(400.0).map { it.live }

    @Test fun linkedOrbitAndSharedPitchStop() {
        val p = pair()
        p.orbit(Side.Lower, 15f, 100f)
        assertEquals(listOf(15f, 45f), p.frames(400.0).map { it.pose.yaw })
        assertEquals(listOf(80f, 90f), p.frames(400.0).map { it.pose.pitch })
    }

    @Test fun independentOrbitSharedLightAndScale() {
        val p = pair()
        p.linked = false
        p.orbit(Side.Upper, 20f, -8f)
        p.light(10f, -5f)
        val frames = p.frames(400.0)
        assertEquals(listOf(20f, 30f), frames.map { it.pose.yaw })
        assertEquals(listOf(-8f, 10f), frames.map { it.pose.pitch })
        assertTrue(frames.all { it.pose.lightAzimuth == 10f && it.pose.lightElevation == -5f })
        assertEquals(listOf(400.0, 200.0), frames.map { it.spanPx })
    }

    @Test fun tierArrangementsAndTouch() {
        assertEquals(listOf(true, true), pair().live())
        assertEquals(listOf(false, false), pair(Tier.Floor).live())
        val p = pair(Tier.Mid)
        assertEquals(listOf(true, false), p.live())
        p.touch(Side.Lower)
        assertEquals(listOf(false, true), p.live())
        p.touch(Side.Upper)
        assertEquals(listOf(true, false), p.live())
    }

    @Test fun pickUsesDisplayedLowerStillThenSwaps() {
        val p = pair(Tier.Mid)
        val events = mutableListOf<String>()
        p.pick(Side.Lower, 400.0, {
            events.add("hit/${it.still}")
            "h"
        }) { asset, id ->
            events.add("$asset/$id")
        }
        assertEquals(listOf("hit/b1", "b/h"), events)
        assertEquals(listOf(false, true), p.live())
    }

    @Test fun closingDuringTheHitDiscardsTheReturnedHotspot() {
        val p = pair(Tier.Mid)
        var hits = 0
        p.pick(Side.Lower, 400.0, {
            hits++
            assertEquals("b1", it.still)
            p.close()
            "h"
        }) { _, _ -> fail("submitted after close") }
        assertEquals(1, hits)
        assertTrue(p.live().isEmpty())
    }

    @Test fun noFallbackForDifferentStateAndNoSubmissionOnMiss() {
        val p = ObjectPair(upper, lower.copy(pose = pose.copy(state = null)), Tier.Floor, Fake())
        p.pick(Side.Lower, 400.0, { error("no matching still") }) { _, _ -> fail() }
        p.pick(Side.Upper, 400.0, { null }) { _, _ -> fail() }
    }

    @Test fun linkedStillFollowsOrbitAcrossZero() {
        val p = pair(Tier.Mid)
        p.orbit(Side.Upper, -30f, -10f)
        assertEquals("b0", p.frames(400.0).last().still)
    }

    @Test fun stillsFollowTheSharedLightAfterLossAndSubmitTheDisplayedLowerAnswer() {
        val side = lower.copy(stills = listOf(
            Still("a", lower.pose), Still("z", lower.pose.copy(lightAzimuth = 359f)),
        ))
        val pair = ObjectPair(upper, side, Tier.Reference, Fake())
        assertEquals(listOf(true, true), pair.live())
        pair.light(-1f, 10f)
        pair.useStills()
        assertEquals("z", pair.frames(400.0).last().still)
        pair.light(5f, 10f)
        val answers = mutableListOf<Pair<String, String>>()
        pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add(asset to id) }
        assertEquals(listOf("b" to "z"), answers)
        assertEquals("a", pair.frames(400.0).last().still)
    }

    @Test fun fallbackRanksCameraThenZoomThenLightThenIdRegardlessOfInputOrder() {
        val candidates = listOf(
            Still("a", pose.copy(yaw = 1e-7f)),
            Still("b", pose.copy(distance = 2f)),
            Still("c", pose.copy(lightElevation = 50f)),
            Still("d", pose.copy(lightElevation = 12f)),
            Still("e", pose.copy(lightElevation = 12f)),
        )
        for (stills in listOf(candidates, candidates.reversed())) {
            val pair = ObjectPair(upper.copy(stills = stills), lower, Tier.Floor, Fake())
            assertEquals("d", pair.frames(400.0).first().still)
        }
    }

    @Test fun atThePoleYawCannotOutrankTheCloserLight() {
        val pole = pose.copy(pitch = 90f)
        val item = upper.copy(pose = pole, stills = listOf(
            Still("a", pole.copy(lightAzimuth = 130f)), Still("b", pole.copy(yaw = 180f)),
        ))
        val pair = ObjectPair(item, lower, Tier.Mid, Fake())
        pair.touch(Side.Lower)
        assertEquals("b", pair.frames(400.0).first().still)
    }

    @Test fun malformedStillPosesCannotDisplaceAValidStillOrAnswerByThemselves() {
        val bad = listOf(
            pose.copy(distance = 0f), pose.copy(distance = Float.POSITIVE_INFINITY),
            pose.copy(lightElevation = -91f), pose.copy(lightAzimuth = Float.NaN),
        ).mapIndexed { i, p -> Still("bad$i", p) }
        val item = upper.copy(stills = bad + Still("ok", pose.copy(yaw = 10f)))
        val pair = ObjectPair(item, lower.copy(stills = bad), Tier.Floor, Fake())
        assertEquals(listOf("ok", null), pair.frames(400.0).map { it.still })
        pair.pick(Side.Lower, 400.0, { error("no usable still") }) { _, _ -> fail() }
    }

    @Test fun strictBudgetCountsSharedBaselineAndPrefersTouchedSide() {
        val free = 110_000_000L - (100L shl 20)
        assertEquals(listOf(true, true), pair(bytes = free - 1).live())
        val p = pair(bytes = free)
        assertEquals(listOf(true, false), p.live())
        p.touch(Side.Lower)
        assertEquals(listOf(false, true), p.live())
        assertEquals(listOf(true, false), pair(bytes = free + 1).live())
    }

    @Test fun invalidSizesNeverWrapIntoAdmission() {
        for (bad in listOf(Long.MIN_VALUE, -1L, 0L, Long.MAX_VALUE, null)) {
            val p = ObjectPair(upper.copy(liveBytes = bad), lower, Tier.Reference, Fake())
            assertEquals(listOf(false, true), p.live())
        }
        assertEquals(listOf(false, false), pair(bytes = Long.MIN_VALUE).live())
    }

    @Test fun malformedPosesAndZeroWidthAreNotPickable() {
        val p = ObjectPair(upper.copy(pose = pose.copy(pitch = 100f)),
            lower.copy(pose = pose.copy(pitch = -100f)), Tier.Reference, Fake())
        p.orbit(Side.Lower, 1f, 1f)
        assertEquals(listOf(false, false), p.live())
        p.pick(Side.Lower, 400.0, { error("bad pose") }) { _, _ -> fail() }
        pair().pick(Side.Upper, 0.0, { error("zero span") }) { _, _ -> fail() }
    }

    @Test fun midReleasesBeforeSwapAndDoesNotReopenEachFrame() {
        val viewer = Fake(2_000_000)
        val pair = ObjectPair(upper, lower, Tier.Mid, viewer)
        repeat(3) { pair.frames(400.0) }
        pair.touch(Side.Lower)
        repeat(3) { pair.frames(400.0) }
        assertEquals(listOf("open/a", "drop/Upper", "open/b"), viewer.events)
        assertEquals(listOf(50L shl 20, 50L shl 20), viewer.allowances)
        pair.close()
        pair.close()
        assertTrue(pair.frames(400.0).isEmpty())
        pair.pick(Side.Lower, 400.0, { error("closed") }) { _, _ -> fail() }
        assertEquals(1, viewer.events.count { it == "close" })
        assertEquals(0L, viewer.used.sum())
    }

    @Test fun remeasureBeforeSecondOpenAndChargeSharedOnce() {
        val viewer = Fake(5_000_000)
        viewer.bytes[0] = 65_000_000
        viewer.bytes[1] = 40_000_000
        val pair = ObjectPair(upper, lower.copy(liveBytes = 40_000_000), Tier.Reference, viewer)
        assertEquals(listOf(true, false), pair.live())
        assertEquals(listOf("open/a"), viewer.events)
        viewer.shared--
        assertEquals(listOf(true, true), pair.live())
        assertEquals(listOf(65_000_000L, 40_000_000L), viewer.allowances)
        viewer.shared++
        assertEquals(listOf(false, false), pair.live())
        assertEquals(listOf("open/a", "open/b", "close"), viewer.events)
        assertEquals(0L, viewer.used.sum())
    }

    @Test fun failedSecondOpenRetiresWholeRigButKeepsTheLowerAnswer() {
        for (failure in listOf("reject", "lost", "overrun")) {
            val viewer = Fake()
            when (failure) {
                "reject" -> viewer.reject = Side.Lower
                "lost" -> viewer.lost = Side.Lower
                "overrun" -> {
                    viewer.quote = { Growth(50L shl 20, 0L) }
                    viewer.bytes[1] = 110_000_000L - viewer.bytes[0]
                }
            }
            val pair = ObjectPair(upper, lower, Tier.Reference, viewer)
            assertEquals(listOf(false, false), pair.live())
            assertEquals(0L, viewer.used.sum())
            val answers = mutableListOf<String>()
            pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add("$asset/$id") }
            assertEquals(listOf("b/b1"), answers)
            pair.close()
            assertEquals(listOf("open/a", "open/b", "close"), viewer.events)
        }
    }

    @Test fun peakIncludesStagingButOnlyRetainedBytesCarryForward() {
        val viewer = Fake(4_000_000L)
        viewer.bytes[0] = 65_000_000L
        viewer.bytes[1] = 40_000_000L
        viewer.quote = {
            if (it == Side.Upper) Growth(65_000_000L, 40_999_999L)
            else Growth(40_000_000L, 1_000_000L)
        }
        val pair = ObjectPair(upper, lower, Tier.Reference, viewer)
        assertEquals(listOf(true, false), pair.live())
        assertEquals(listOf("open/a"), viewer.events)
        viewer.shared--
        assertEquals(listOf(true, true), pair.live())
        assertEquals(listOf(105_999_999L, 41_000_000L), viewer.allowances)
    }

    @Test fun missingInvalidOrOverflowingQuoteCannotEvictALivePeer() {
        for (quote in listOf(null, Growth(0, 1), Growth(-1, 0), Growth(1, -1),
                Growth(1, Long.MAX_VALUE), Growth(Long.MAX_VALUE, 1), Growth(1, 109_999_999))) {
            val viewer = Fake()
            viewer.quote = { if (it == Side.Upper) Growth(50L shl 20, 0) else quote }
            val pair = ObjectPair(upper, lower, Tier.Mid, viewer)
            assertEquals(listOf(true, false), pair.live())
            pair.touch(Side.Lower)
            assertEquals(listOf(true, false), pair.live())
            assertEquals(listOf("open/a"), viewer.events)
        }
    }

    @Test fun midRequotesAfterReleaseAndNeverSpendsAStaleAllowance() {
        val viewer = Fake()
        viewer.quote = {
            if (it == Side.Lower && viewer.used[0] == 0L) Growth(40_000_000L, 70_000_000L)
            else Growth(50L shl 20, 0)
        }
        val pair = ObjectPair(upper, lower, Tier.Mid, viewer)
        assertEquals(listOf(true, false), pair.live())
        pair.touch(Side.Lower)
        repeat(2) { assertEquals(listOf(false, false), pair.live()) }
        assertEquals(listOf("open/a", "drop/Upper", "close"), viewer.events)
        pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> viewer.events.add("$asset/$id") }
        assertEquals("b/b1", viewer.events.last())
    }

    @Test fun stagingCannotCoverRetainedGrowthOrHideItBehindASharedRefund() {
        for (change in listOf(-1L, 1L)) {
            val viewer = Fake(1_000_000L)
            viewer.sharedChange = change
            viewer.bytes[0] = if (change < 0) 50_000_001L else 50_000_000L
            viewer.quote = { Growth(50_000_000L, 1_000_000L) }
            val pair = ObjectPair(upper, lower, Tier.Reference, viewer)
            assertEquals(listOf(false, false), pair.live())
            assertEquals(listOf("open/a", "close"), viewer.events)
            assertEquals(0L, viewer.used.sum())
        }
    }

    @Test fun staleReleaseOrMissingMeasurementNeverOpensReplacement() {
        for (stale in listOf(true, false)) {
            val viewer = Fake()
            val pair = ObjectPair(upper, lower, Tier.Mid, viewer)
            assertEquals(listOf(true, false), pair.live())
            viewer.retained = stale
            viewer.unknown = !stale
            pair.touch(Side.Lower)
            assertEquals(listOf(false, false), pair.live())
            assertFalse("open/b" in viewer.events)
            assertEquals("close", viewer.events.last())
        }
    }

    @Test fun trimPreservesLinkedPoseAndNearestStillWithoutRestartingTheRig() {
        val viewer = Fake()
        val pair = ObjectPair(upper, lower, Tier.Reference, viewer)
        pair.orbit(Side.Upper, -30f, -10f)
        val before = pair.frames(400.0)
        pair.useStills()
        pair.useStills()
        val after = pair.frames(400.0)
        assertEquals(before.map { it.pose }, after.map { it.pose })
        assertEquals(listOf("a0", "b0"), after.map { it.still })
        assertEquals(listOf("open/a", "open/b", "close"), viewer.events)
    }

    @Test fun floorAndMixedBindingsAvoidUnneededOpens() {
        val viewer = Fake()
        val floor = ObjectPair(upper, lower, Tier.Floor, viewer)
        assertEquals(listOf("a0", "b1"), floor.frames(400.0).map { it.still })
        assertTrue(viewer.events.isEmpty())
        for (side in Side.entries) {
            val rig = Fake()
            val a = if (side == Side.Upper) upper else upper.copy(liveBytes = null)
            val b = if (side == Side.Lower) lower else lower.copy(liveBytes = null)
            val pair = ObjectPair(a, b, Tier.Reference, rig)
            assertEquals(side, Side.entries.single { pair.live()[it.ordinal] })
            assertEquals(1, rig.events.size)
        }
    }

    @Test fun malformedPeerCannotHideOrCorruptTheOtherSide() {
        val broken = upper.copy(metres = Double.NaN, pose = pose.copy(lightAzimuth = Float.NaN))
        val pair = ObjectPair(broken, lower, Tier.Reference, Fake())
        val frames = pair.frames(400.0)
        assertFalse(frames.first().live)
        assertEquals(lower.pose, frames.last().pose)
        assertEquals(400.0, frames.last().spanPx, 0.0)
        pair.useStills()
        val picks = mutableListOf<String>()
        pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> picks.add("$asset/$id") }
        assertEquals(listOf("b/b1"), picks)
    }

    @Test fun pickingDoesNotReconcileOrReplaceTheDisplayedFrame() {
        val viewer = Fake()
        val pair = ObjectPair(upper, lower, Tier.Mid, viewer)
        val displayed = pair.frames(400.0).last()
        pair.touch(Side.Lower)
        pair.pick(Side.Lower, 300.0, { error("stale size") }) { _, _ -> fail() }
        val hits = mutableListOf<Frame>()
        pair.pick(Side.Lower, 400.0, {
            hits.add(it)
            null
        }) { _, _ -> fail() }
        assertEquals(listOf(displayed), hits)
        assertEquals(listOf("open/a"), viewer.events)
        assertEquals(listOf(false, true), pair.live())
    }

    @Test fun malformedPoolsCannotWrapOrCancelAndAnOverBudgetReadingStaysVisible() {
        for (usage in listOf(
            Usage(-1, 1, 1), Usage(1, -1, 1), Usage(1, 1, Long.MIN_VALUE),
            Usage(Long.MAX_VALUE, 1, 0), Usage(1, Long.MAX_VALUE - 1, 1),
        )) assertNull(usage.retainedBytes)
        assertEquals(Long.MAX_VALUE, Usage(1, Long.MAX_VALUE - 2, 1).retainedBytes)
        assertEquals(110_000_000L, Usage(109_999_936, 32, 32).retainedBytes)
        assertEquals(listOf(false, false), pair(bytes = Long.MAX_VALUE).live())
    }

    @Test fun busyMidVetoLeavesOnlySharedBytesRetainedUntilTheHostDropsTheStills() {
        for (veto in listOf(32L, 9L)) {
            var shared = 109_999_955L
            var swapping = false
            val requests = mutableListOf<Long>()
            lateinit var slots: BufferViewer
            slots = BufferViewer({ shared }, { side, _ -> Growth(32, if (side == Side.Upper) 8 else 9) },
                { bytes, reserved ->
                    if (swapping) {
                        requests.add(bytes)
                        assertEquals(44L, reserved)
                        assertEquals(shared, slots.measure()!!.retainedBytes)
                    }
                    !swapping || bytes != veto
                },
            ) { side, _, _, _ ->
                assertEquals(Side.Upper, side)
                true
            }
            ObjectPair(upper.copy(liveBytes = 32), lower.copy(liveBytes = 32), Tier.Mid, slots).use { pair ->
                assertEquals(listOf(true, false), pair.live())
                swapping = true
                whileWorkerHolds(slots, 3) {
                    assertEquals(shared + 32, slots.measure()!!.retainedBytes)
                    pair.touch(Side.Lower)
                    assertEquals(listOf("a0", "b1"), pair.frames(400.0).map { it.still })
                    assertEquals(Usage(shared, 0, 0, 3), slots.measure())
                    assertEquals(shared, slots.measure()!!.retainedBytes)
                }
            }
            assertEquals(if (veto == 32L) listOf(32L) else listOf(32L, 9L), requests)
            assertEquals(Usage(shared, 0, 0), slots.measure())
            shared = 0
            assertEquals(0L, slots.measure()!!.retainedBytes)
        }
    }

    @Test fun bufferViewerChargesActualRetainedBytesAndReusesTemporaryCapacity() {
        val viewer = BufferViewer({ 109_999_900L }, { _, _ -> Growth(40, 19) }) { side, _, pixels, temp ->
            assertEquals(40, pixels.size)
            assertEquals(19, temp.size)
            temp[0] = (side.ordinal + 1).toByte()
            pixels[39] = temp[0]
            true
        }
        val pair = ObjectPair(upper.copy(liveBytes = 1), lower.copy(liveBytes = 1), Tier.Reference, viewer)
        assertEquals(listOf(true, true), pair.live())
        assertEquals(Usage(109_999_900, 40, 40), viewer.measure())
        assertEquals(listOf(1, 2), Side.entries.map { viewer.pixels(it)!!.last().toInt() })
        pair.useStills()
        assertTrue(Side.entries.all { viewer.pixels(it) == null })
        assertNull(viewer.peakGrowth(Side.Upper, "a"))
    }

    @Test fun bufferViewerConsumesOnlyAnExactSingleUseQuoteWithinTheApprovedLimit() {
        val viewer = BufferViewer({ 0 }, { _, _ -> Growth(10, 5) }) { _, _, _, _ -> error("unapproved") }
        fun quote() = assertEquals(Growth(10, 5), viewer.peakGrowth(Side.Upper, "a"))
        quote()
        assertFalse(viewer.open(Side.Upper, "a", 14))
        assertFalse(viewer.open(Side.Upper, "a", 15))
        quote()
        assertFalse(viewer.open(Side.Upper, "b", 15))
        quote()
        assertFalse(viewer.open(Side.Lower, "a", 15))
        quote()
        viewer.release(Side.Lower)
        assertFalse(viewer.open(Side.Upper, "a", 15))
        assertEquals(Usage(0, 0, 0), viewer.measure())
    }

    @Test fun bufferViewerChecksSharedGrowthBeforeEachAllocation() {
        for (failedRead in 1..2) {
            var reads = 0
            val viewer = BufferViewer(
                { if (++reads == failedRead) 109_999_985L else 109_999_984L },
                { _, _ -> Growth(10, 5) },
            ) { _, _, _, _ -> error("over budget") }
            viewer.peakGrowth(Side.Upper, "a")
            assertFalse(viewer.open(Side.Upper, "a", 15))
            assertEquals(failedRead, reads)
            assertNull(viewer.pixels(Side.Upper))
        }
    }

    @Test fun allocationFailureConsumesTheQuoteAndRefundsTheEntirePeak() {
        for (failedBytes in listOf(8L, 4L)) {
            val requests = mutableListOf<Long>()
            val slots = BufferViewer({ 109_999_987 }, { _, _ -> Growth(8, 4) }, { bytes, reserved ->
                assertEquals(12L, reserved)
                requests.add(bytes)
                if (bytes == failedBytes) throw OutOfMemoryError("array")
                true
            }) { _, _, _, _ -> error("incomplete buffers") }
            assertEquals(Growth(8, 4), slots.peakGrowth(Side.Upper, "a"))
            repeat(2) { assertFalse(slots.open(Side.Upper, "a", 12)) }
            assertEquals(if (failedBytes == 8L) listOf(8L) else listOf(8L, 4L), requests)
            assertNull(slots.pixels(Side.Upper))
            assertEquals(Usage(109_999_987, 0, 0), slots.measure())
            assertTrue(slots.withSharedBytes(12) {})
            slots.close()
        }
    }

    @Test fun deniedLowerArrayPreservesWorkerChargeAndStillAnswerInBothLiveTiers() {
        for (tier in listOf(Tier.Reference, Tier.Mid)) for (failedBytes in listOf(8L, 4L)) {
            val loads = mutableListOf<Side>()
            val requests = mutableListOf<Long>()
            lateinit var slots: BufferViewer
            slots = BufferViewer({ 109_999_976 }, { _, _ -> Growth(8, 4) }, { bytes, reserved ->
                assertEquals(15L, reserved)
                if (loads.isEmpty()) true else {
                    requests.add(bytes)
                    val upperBytes = if (tier == Tier.Reference) 8L else 0L
                    assertEquals(Usage(109_999_976, upperBytes, 0, 15), slots.measure())
                    bytes != failedBytes
                }
            }) { side, _, _, _ -> loads.add(side) }
            ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), tier, slots).use { pair ->
                pair.orbit(Side.Upper, -30f, -10f)
                whileWorkerHolds(slots, 3) {
                    if (tier == Tier.Mid) {
                        assertEquals(listOf(true, false), pair.live())
                        pair.touch(Side.Lower)
                    }
                    val fallback = pair.frames(400.0)
                    assertEquals(listOf("a0", "b0"), fallback.map { it.still })
                    assertEquals(Usage(109_999_976, 0, 0, 3), slots.measure())
                    assertFalse(slots.withSharedBytes(1) { fail() })
                    val answers = mutableListOf<Pair<String, String>>()
                    pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add(asset to id) }
                    assertEquals(listOf("b" to "b0"), answers)
                }
                assertEquals(Usage(109_999_976, 0, 0), slots.measure())
                assertEquals(listOf(false, false), pair.live())
                assertEquals(listOf(Side.Upper), loads)
                assertEquals(if (failedBytes == 8L) listOf(8L) else listOf(8L, 4L), requests)
            }
        }
    }

    @Test fun sharedWorkerCannotSpendTheSecondSlotsStagingBytes() {
        lateinit var slots: BufferViewer
        slots = BufferViewer({ 109_999_976L }, { _, _ -> Growth(8, 4) }) { side, _, _, _ ->
            if (side == Side.Lower) {
                // 23 free at entry, minus the first 8 and the second 8 + 4. Only 3 remain.
                val worker = CompletableFuture.supplyAsync {
                    assertFalse(slots.withSharedBytes(4) { fail() })
                    slots.withSharedBytes(3) { assertEquals(0L, slots.measure()!!.free) }
                }
                assertTrue(worker.get(5, TimeUnit.SECONDS))
            }
            true
        }
        ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), Tier.Reference, slots).use { pair ->
            assertEquals(listOf(true, true), pair.live())
            assertEquals(Usage(109_999_976, 8, 8), slots.measure())
            assertTrue(slots.withSharedBytes(7) { assertEquals(0L, slots.measure()!!.free) })
            assertFalse(slots.withSharedBytes(8) { fail() })
        }
        assertEquals(Usage(109_999_976, 0, 0), slots.measure())
    }

    @Test fun closeDuringLoadRejectsLateSuccessAndReturnsOnlyTheOpeningPeak() {
        lateinit var slots: BufferViewer
        slots = BufferViewer({ 0 }, { _, _ -> Growth(32, 4) }) { _, _, _, _ ->
            CompletableFuture.runAsync { slots.close() }.get(15, TimeUnit.SECONDS)
            assertEquals(Usage(0, 0, 0, 43), slots.measure())
            true
        }
        whileWorkerHolds(slots, 7) {
            assertEquals(Growth(32, 4), slots.peakGrowth(Side.Lower, "b"))
            assertFalse(slots.open(Side.Lower, "b", 36))
            assertNull(slots.pixels(Side.Lower))
            assertEquals(Usage(0, 0, 0, 7), slots.measure())
            assertNull(slots.peakGrowth(Side.Lower, "b"))
        }
        assertEquals(Usage(0, 0, 0, 0), slots.measure())
    }

    @Test fun closingDuringStagingApprovalCannotStartTheLoader() {
        lateinit var slots: BufferViewer
        slots = BufferViewer({ 0 }, { _, _ -> Growth(32, 4) }, { bytes, reserved ->
            assertEquals(43L, reserved)
            if (bytes == 4L) CompletableFuture.runAsync { slots.close() }.get(15, TimeUnit.SECONDS)
            true
        }) { _, _, _, _ -> error("load after close") }
        whileWorkerHolds(slots, 7) {
            assertEquals(Growth(32, 4), slots.peakGrowth(Side.Lower, "b"))
            assertFalse(slots.open(Side.Lower, "b", 36))
            assertNull(slots.pixels(Side.Lower))
            assertEquals(Usage(0, 0, 0, 7), slots.measure())
        }
        assertEquals(Usage(0, 0, 0), slots.measure())
    }

    @Test fun closeReturningAValidMeasurementCannotStartAnotherQuote() = retireOnSuccess(duringOpen = false)

    @Test fun closeReturningASuccessfulOpenCannotReadOrPriceThePeer() = retireOnSuccess(duringOpen = true)

    @Test fun validMeasurementAfterDowngradeCannotStartAnotherQuote() =
        retireOnSuccess(duringOpen = false, stills = true)

    @Test fun successfulOpenAfterDowngradeCannotReadOrPriceThePeer() =
        retireOnSuccess(duringOpen = true, stills = true)

    private fun ObjectPair.retire(stills: Boolean) = if (stills) useStills() else close()

    private fun ObjectPair.checkRetired(stills: Boolean) {
        if (stills) {
            val frames = frames(400.0)
            assertTrue(frames.none { it.live })
            assertEquals(listOf("a0", "b1"), frames.map { it.still })
            val answers = mutableListOf<String>()
            pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add("$asset/$id") }
            assertEquals(listOf("b/b1"), answers)
            useStills()
            close()
        }
        assertTrue(live().isEmpty())
    }

    private fun retireOnSuccess(duringOpen: Boolean, stills: Boolean = false) {
        val fake = Fake()
        lateinit var pair: ObjectPair
        val host = object : Viewer by fake {
            override fun measure(): Usage? {
                assertFalse("read a retired viewer", "close" in fake.events)
                return fake.measure().also { if (!duringOpen) pair.retire(stills) }
            }

            override fun open(side: Side, asset: String, maxGrowthBytes: Long) =
                fake.open(side, asset, maxGrowthBytes).also { pair.retire(stills) }
        }
        if (!duringOpen) fake.quote = { throw AssertionError("priced a slot after close") }
        pair = ObjectPair(upper, lower, Tier.Reference, host)
        pair.checkRetired(stills)
        assertEquals(if (duringOpen) listOf("open/a", "close") else listOf("close"), fake.events)
        assertEquals(Usage(0, 0, 0), fake.measure())
    }

    @Test fun closeInsideAQuoteCannotReopenTheRigOrPriceThePeer() = retireDuringQuote(stills = false)

    @Test fun downgradeDuringEitherQuoteCannotOpenOrPriceThePeer() = retireDuringQuote(stills = true)

    private fun retireDuringQuote(stills: Boolean) {
        for (result in listOf(Growth(8, 4), null)) {
            val fake = Fake()
            val pair = ObjectPair(upper, lower, Tier.Reference, fake)
            fake.quote = {
                assertEquals(Side.Upper, it)
                pair.retire(stills)
                result
            }
            pair.checkRetired(stills)
            assertEquals(listOf("close"), fake.events)
            assertEquals(Usage(0, 0, 0), fake.measure())
        }
    }

    @Test fun terminalMidReleaseCannotReadOrOpenTheReplacement() = retireDuringRelease(stills = false)

    @Test fun downgradeDuringMidReleaseCannotReadOrOpenTheReplacement() = retireDuringRelease(stills = true)

    private fun retireDuringRelease(stills: Boolean) {
        val fake = Fake()
        lateinit var pair: ObjectPair
        val host = object : Viewer by fake {
            override fun measure(): Usage? {
                assertFalse("read a retired viewer", "close" in fake.events)
                return fake.measure()
            }

            override fun release(side: Side) {
                fake.release(side)
                pair.retire(stills)
            }
        }
        pair = ObjectPair(upper, lower, Tier.Mid, host)
        assertEquals(listOf(true, false), pair.live())
        pair.touch(Side.Lower)
        pair.checkRetired(stills)
        assertEquals(listOf("open/a", "drop/Upper", "close"), fake.events)
        assertEquals(Usage(0, 0, 0), fake.measure())
    }

    @Test fun bufferLayoutCannotReturnAQuoteAfterClose() {
        lateinit var slots: BufferViewer
        slots = BufferViewer({ 0L }, { _, _ ->
            slots.close()
            Growth(8, 4)
        }) { _, _, _, _ -> error("load after close") }
        assertNull(slots.peakGrowth(Side.Upper, "a"))
        assertFalse(slots.open(Side.Upper, "a", 12))
        assertEquals(Usage(0, 0, 0), slots.measure())
    }

    @Test fun terminalMeterFailureCannotReturnAFrameForTheClosedPair() =
        closeOnLastRead { assertTrue(it.frames(400.0).isEmpty()) }

    @Test fun terminalMeterFailureDuringFirstPickCannotHitOrSubmitAStill() =
        closeOnLastRead { pair ->
            pair.pick(Side.Lower, 400.0, { error("closed pick") }) { _, _ -> fail() }
        }

    private fun closeOnLastRead(refresh: (ObjectPair) -> Unit) {
        lateinit var pair: ObjectPair
        var loaded = false
        val loads = mutableListOf<Side>()
        val slots = BufferViewer({
            if (loaded) {
                loaded = false
                pair.close()
                error("shared counter lost after close")
            }
            0L
        }, { _, _ -> Growth(32, 4) }) { side, _, _, _ ->
            loads.add(side)
            loaded = side == Side.Lower
            true
        }
        pair = ObjectPair(upper.copy(liveBytes = 32), lower.copy(liveBytes = 32), Tier.Reference, slots)
        refresh(pair)
        assertEquals(listOf(Side.Upper, Side.Lower), loads)
        for (side in Side.entries) assertNull(slots.pixels(side))
        assertEquals(Usage(0, 0, 0), slots.measure())
        assertFalse(slots.withSharedBytes(1) { fail() })
        assertTrue(pair.frames(400.0).isEmpty())
    }

    @Test fun viewerRetiredBeforeLowerTapCannotHitReleasedPixels() = tapAfterLoss(beforeHit = true)

    @Test fun viewerRetiredDuringLowerHitCannotSubmitItsHotspot() = tapAfterLoss(beforeHit = false)

    private fun tapAfterLoss(beforeHit: Boolean) {
        val slots = BufferViewer({ 0L }, { _, _ -> Growth(8, 4) }) { _, _, _, _ -> true }
        var closes = 0
        val host = object : Viewer by slots {
            override fun close() {
                closes++
                slots.close()
            }
        }
        val pair = ObjectPair(upper, lower, Tier.Reference, host)
        assertEquals(listOf(true, true), pair.live())
        whileWorkerHolds(slots, 7) {
            if (beforeHit) slots.close()
            var hits = 0
            val answers = mutableListOf<String>()
            pair.pick(Side.Lower, 400.0, {
                hits++
                assertNotNull("released pixels", slots.pixels(Side.Lower))
                slots.close()
                "stale"
            }) { asset, id -> answers.add("$asset/$id") }
            assertTrue("submitted $answers", answers.isEmpty())
            assertEquals(if (beforeHit) 0 else 1, hits)
            assertEquals(1, closes)
            assertEquals(Usage(0, 0, 0, 7), slots.measure())
            pair.checkRetired(stills = true)
            assertEquals(1, closes)
            assertEquals(Usage(0, 0, 0, 7), slots.measure())
        }
        assertEquals(Usage(0, 0, 0), slots.measure())
    }

    @Test fun aTrimInsideTheLastViewerStatusReadCancelsTheHit() {
        val fake = Fake()
        lateinit var pair: ObjectPair
        var trim = false
        val host = object : Viewer by fake {
            override val retired: Boolean
                get() {
                    if (trim) pair.useStills()
                    return false
                }
        }
        pair = ObjectPair(upper, lower, Tier.Reference, host)
        assertEquals(listOf(true, true), pair.live())
        pair.pick(Side.Lower, 400.0, {
            trim = true
            "stale"
        }) { _, _ -> fail("submitted after trim") }
        assertEquals(listOf("open/a", "open/b", "close"), fake.events)
        pair.checkRetired(stills = true)
    }

    @Test fun aFailedViewerStatusReadDropsOnlyLivePicks() {
        for (failure in listOf(IllegalStateException(), OutOfMemoryError(), AssertionError())) {
            val fake = Fake()
            var armed = false
            val host = object : Viewer by fake {
                override val retired: Boolean get() = if (armed) throw failure else false
            }
            val pair = ObjectPair(upper, lower, Tier.Mid, host)
            assertEquals(listOf(true, false), pair.live())
            armed = true
            val picks = mutableListOf<String>()
            pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> picks.add("$asset/$id") }
            assertEquals(listOf("b/b1"), picks)
            fun tap() = pair.pick(Side.Upper, 400.0, { error("unverified pixels") }) { _, _ -> fail() }
            if (failure is AssertionError) {
                assertSame(failure, assertThrows(AssertionError::class.java) { tap() })
                pair.close()
            } else {
                tap()
                pair.checkRetired(stills = true)
            }
            assertEquals(listOf("open/a", "close"), fake.events)
        }
    }

    @Test fun viewerClosingInsideFirstMeasurementStopsAllQuotes() = interruptViewer(Stop.Measure)

    @Test fun viewerClosingInsidePostQuoteMeasurementStopsOpen() = interruptViewer(Stop.Recheck)

    @Test fun viewerClosingInsideLayoutCannotPriceThePeerOrRetry() = interruptViewer(Stop.Layout)

    @Test fun viewerClosingInsideLastLayoutCannotLeaveDeadUpperFrame() = interruptViewer(Stop.Peer)

    private enum class Stop { Measure, Layout, Recheck, Peer }

    private fun interruptViewer(stop: Stop) {
        var interrupt = false
        var closes = 0
        val quotes = mutableListOf<Side>()
        lateinit var slots: BufferViewer
        slots = BufferViewer({
            if (interrupt) {
                interrupt = false
                slots.close()
            }
            0L
        }, { side, _ ->
            if (stop == Stop.Layout || (stop == Stop.Peer && side == Side.Lower)) slots.close()
            interrupt = stop == Stop.Recheck
            Growth(8, 4)
        }) { _, _, _, _ -> true }
        val host = object : Viewer by slots {
            override fun peakGrowth(side: Side, asset: String): Growth? {
                quotes.add(side)
                return slots.peakGrowth(side, asset)
            }

            override fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean {
                assertTrue("opened after close", stop == Stop.Peer && side == Side.Upper)
                return slots.open(side, asset, maxGrowthBytes)
            }

            override fun close() {
                closes++
                slots.close()
            }
        }
        val pair = ObjectPair(upper, lower, Tier.Reference, host)
        whileWorkerHolds(slots, 7) {
            interrupt = stop == Stop.Measure
            assertEquals(listOf(false, false), pair.live())
            assertEquals(1, closes)
            assertEquals(Usage(0, 0, 0, 7), slots.measure())
        }
        assertEquals(Usage(0, 0, 0), slots.measure())
        pair.touch(Side.Lower)
        pair.checkRetired(stills = true)
        val expected = when (stop) {
            Stop.Measure -> emptyList()
            Stop.Peer -> listOf(Side.Upper, Side.Lower)
            else -> listOf(Side.Upper)
        }
        assertEquals(expected, quotes)
        assertEquals(1, closes)
        assertEquals(listOf(true, true), pair().use { it.live() })
    }

    @Test fun closeInsideSharedReadCannotStartScratchOrAnotherLoadStep() {
        for (stop in 0..3) {
            var reads = 0
            val events = mutableListOf<String>()
            lateinit var slots: BufferViewer
            slots = BufferViewer({
                if (++reads == maxOf(1, stop)) slots.close()
                109_999_963L
            }, { _, _ -> Growth(32, 4) }, { bytes, _ -> events.add("allocate $bytes") }) { _, _, _, _ ->
                events.add("load")
            }
            if (stop == 0) {
                assertFalse(slots.withSharedBytes(36) { fail("Scratch started after close") })
            } else {
                assertEquals(Growth(32, 4), slots.peakGrowth(Side.Lower, "b"))
                assertFalse(slots.open(Side.Lower, "b", 36))
                val expected = listOf("allocate 32", "allocate 4", "load")
                assertEquals(expected.take(if (stop == 3) 3 else stop - 1), events)
            }
            assertNull(slots.pixels(Side.Lower))
            assertEquals(Usage(109_999_963, 0, 0), slots.measure())
            assertNull(slots.peakGrowth(Side.Lower, "b"))
        }
    }

    @Test fun meterLossAtRetentionRejectsLoadedPixelsAndKeepsThePeerAndWorker() {
        val baseline = 109_999_948L
        for (invalid in listOf(null, baseline + 1)) {
            var shared: Long? = baseline
            val slots = BufferViewer({ shared }, { side, _ ->
                if (side == Side.Upper) Growth(8, 0) else Growth(32, 4)
            }) { side, _, pixels, _ ->
                pixels[0] = 42
                if (side == Side.Lower) shared = invalid
                true
            }
            assertEquals(Growth(8, 0), slots.peakGrowth(Side.Upper, "a"))
            assertTrue(slots.open(Side.Upper, "a", 8))
            whileWorkerHolds(slots, 7) {
                assertEquals(Growth(32, 4), slots.peakGrowth(Side.Lower, "b"))
                assertFalse(slots.open(Side.Lower, "b", 36))
                shared = baseline
                assertFalse(slots.open(Side.Lower, "b", 36))
                assertNull(slots.pixels(Side.Lower))
                assertEquals(42, slots.pixels(Side.Upper)!!.first().toInt())
                assertEquals(Usage(baseline, 8, 0, 7), slots.measure())
                assertTrue(slots.withSharedBytes(36) { assertEquals(0L, slots.measure()?.free) })
            }
            assertEquals(Usage(baseline, 8, 0), slots.measure())
            slots.close()
        }
    }

    private fun borrowUntil(slots: BufferViewer, bytes: Long, release: CountDownLatch): CompletableFuture<Boolean> {
        val acquired = CountDownLatch(1)
        val worker = CompletableFuture.supplyAsync {
            slots.withSharedBytes(bytes) {
                acquired.countDown()
                assertTrue(release.await(5, TimeUnit.SECONDS))
            }
        }
        assertTrue(acquired.await(5, TimeUnit.SECONDS))
        return worker
    }

    private fun whileWorkerHolds(slots: BufferViewer, bytes: Long, check: () -> Unit) {
        val release = CountDownLatch(1)
        val worker = borrowUntil(slots, bytes, release)
        try {
            check()
        } finally {
            release.countDown()
            assertTrue(worker.get(5, TimeUnit.SECONDS))
        }
    }

    @Test fun workerStartingDuringLoadIsNotAnOverrunOfTheRetainedQuote() {
        val release = CountDownLatch(1)
        lateinit var worker: CompletableFuture<Boolean>
        lateinit var slots: BufferViewer
        slots = BufferViewer({ 109_999_976L }, { _, _ -> Growth(8, 4) }) { side, _, _, _ ->
            if (side == Side.Lower) worker = borrowUntil(slots, 3, release)
            true
        }
        ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), Tier.Reference, slots).use { pair ->
            try {
                assertEquals(listOf(true, true), pair.live())
                assertEquals(Usage(109_999_976, 8, 8, 3), slots.measure())
            } finally {
                release.countDown()
            }
            assertTrue(worker.get(5, TimeUnit.SECONDS))
            assertEquals(Usage(109_999_976, 8, 8), slots.measure())
        }
    }

    @Test fun blockedLowerSlotRecoversOnlyAfterSharedWorkFinishes() {
        val loads = mutableListOf<Side>()
        val slots = BufferViewer({ 109_999_976L }, { _, _ -> Growth(8, 4) }) { side, _, _, _ -> loads.add(side) }
        ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), Tier.Reference, slots).use { pair ->
            whileWorkerHolds(slots, 4) {
                assertEquals(listOf(true, false), pair.live())
                assertEquals("b1", pair.frames(400.0).last().still)
                assertEquals(listOf(Side.Upper), loads)
            }
            assertEquals(listOf(true, true), pair.live())
            assertEquals(listOf(Side.Upper, Side.Lower), loads)
        }
    }

    @Test fun pressureDuringQuoteKeepsTheCurrentSlotUnlessTheReplacementFits() {
        for (tier in listOf(Tier.Mid, Tier.Reference)) for (bytes in 12L downTo 11L) {
            val release = CountDownLatch(1)
            var swapping = false
            var worker: CompletableFuture<Boolean>? = null
            lateinit var slots: BufferViewer
            slots = BufferViewer({ 109_999_976L }, { side, _ ->
                if (side == Side.Lower && !swapping) null else {
                    if (side == Side.Lower && worker == null) worker = borrowUntil(slots, bytes, release)
                    Growth(8, 4)
                }
            }) { _, _, _, _ -> true }
            ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), tier, slots).use { pair ->
                pair.orbit(Side.Upper, -30f, -10f)
                assertEquals(listOf(true, false), pair.live())
                val original = slots.pixels(Side.Upper)
                swapping = true
                pair.touch(Side.Lower)
                try {
                    val fits = bytes == 11L
                    assertEquals(listOf(!fits, fits), pair.live())
                    assertEquals(Usage(109_999_976, if (fits) 0 else 8, if (fits) 8 else 0, bytes), slots.measure())
                    if (!fits) {
                        assertSame(original, slots.pixels(Side.Upper))
                        val answers = mutableListOf<String>()
                        pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add("$asset/$id") }
                        assertEquals(listOf("b/b0"), answers)
                    }
                } finally {
                    release.countDown()
                    assertTrue(checkNotNull(worker).get(5, TimeUnit.SECONDS))
                }
                assertEquals(listOf(tier == Tier.Reference, true), pair.live())
            }
            assertEquals(Usage(109_999_976, 0, 0), slots.measure())
        }
    }

    @Test fun refundBeforeEvictionLockKeepsTheReferencePeerWhenBothFit() {
        for (tier in listOf(Tier.Reference, Tier.Mid)) {
            val loads = mutableListOf<Side>()
            val slots = BufferViewer({ 109_999_979L }, { _, _ -> Growth(8, 4) }) { side, _, _, _ -> loads.add(side) }
            val release = CountDownLatch(1)
            val worker = borrowUntil(slots, 7, release)
            val host = object : Viewer by slots {
                override fun <T> withStableReservations(action: () -> T): T {
                    assertEquals(5L, slots.measure()?.free)
                    release.countDown()
                    assertTrue(worker.get(5, TimeUnit.SECONDS))
                    assertEquals(12L, slots.measure()?.free)
                    return slots.withStableReservations(action)
                }
            }
            try {
                ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), tier, host).use { pair ->
                    assertEquals(listOf(true, false), pair.live())
                    val original = checkNotNull(slots.pixels(Side.Upper))
                    pair.touch(Side.Lower)
                    assertEquals(listOf(tier == Tier.Reference, true), pair.live())
                    assertEquals(listOf(Side.Upper, Side.Lower), loads)
                    if (tier == Tier.Reference) assertSame(original, slots.pixels(Side.Upper))
                    else assertNull(slots.pixels(Side.Upper))
                }
            } finally {
                release.countDown()
                assertTrue(worker.get(5, TimeUnit.SECONDS))
            }
            assertEquals(Usage(109_999_979, 0, 0), slots.measure())
        }
    }

    @Test fun workerAfterTheLastUsageReadCanBlockEvictionButCannotTakeThePeersBytes() {
        for (tier in listOf(Tier.Mid, Tier.Reference)) for (bytes in 8L downTo 7L) {
            val release = CountDownLatch(1)
            var worker: CompletableFuture<Boolean>? = null
            var swapping = false
            var quoted = false
            val slots = BufferViewer({ 109_999_980L }, { side, _ ->
                if (side == Side.Lower && swapping) quoted = true
                Growth(8, 4)
            }) { _, _, _, _ -> true }
            val host = object : Viewer by slots {
                override fun measure(): Usage? {
                    val measured = slots.measure()
                    if (quoted && worker == null) worker = borrowUntil(slots, bytes, release)
                    return measured
                }
            }
            ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), tier, host).use { pair ->
                assertEquals(listOf(true, false), pair.live())
                val original = slots.pixels(Side.Upper)
                swapping = true
                pair.touch(Side.Lower)
                try {
                    val fits = bytes == 7L
                    assertEquals(listOf(!fits, fits), pair.live())
                    assertEquals(Usage(109_999_980, if (fits) 0 else 8, if (fits) 8 else 0, bytes), slots.measure())
                    if (!fits) {
                        assertSame(original, slots.pixels(Side.Upper))
                        val answers = mutableListOf<String>()
                        pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add("$asset/$id") }
                        assertEquals(listOf("b/b1"), answers)
                    }
                } finally {
                    release.countDown()
                    assertTrue(checkNotNull(worker).get(5, TimeUnit.SECONDS))
                }
                assertEquals(listOf(false, true), pair.live())
            }
            assertEquals(Usage(109_999_980, 0, 0), slots.measure())
        }
    }

    @Test fun pressureDuringMidRequoteRetiresTheRigWithoutRefundingTheWorker() {
        val release = CountDownLatch(1)
        lateinit var worker: CompletableFuture<Boolean>
        lateinit var slots: BufferViewer
        var lowerQuotes = 0
        slots = BufferViewer({ 109_999_976L }, { side, _ ->
            if (side == Side.Lower && ++lowerQuotes == 2) worker = borrowUntil(slots, 12, release)
            Growth(8, 4)
        }) { side, _, _, _ ->
            assertEquals(Side.Upper, side)
            true
        }
        ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), Tier.Mid, slots).use { pair ->
            assertEquals(listOf(true, false), pair.live())
            pair.touch(Side.Lower)
            try {
                assertEquals(listOf("a0", "b1"), pair.frames(400.0).map { it.still })
                assertEquals(Usage(109_999_976, 0, 0, 12), slots.measure())
                assertFalse(slots.withSharedBytes(1) { fail() })
            } finally {
                release.countDown()
            }
            assertTrue(worker.get(5, TimeUnit.SECONDS))
            assertEquals(listOf(false, false), pair.live())
            assertEquals(Usage(109_999_976, 0, 0), slots.measure())
        }
    }

    @Test fun failedOpenRetiresBothSlotsWithoutRefundingAWorkersReservation() {
        val slots = BufferViewer({ 109_999_976L }, { _, _ -> Growth(8, 4) }) { side, _, _, _ ->
            if (side == Side.Lower) throw OutOfMemoryError("lower load")
            true
        }
        ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), Tier.Reference, slots).use { pair ->
            pair.orbit(Side.Upper, -30f, -10f)
            whileWorkerHolds(slots, 3) {
                assertEquals(listOf("a0", "b0"), pair.frames(400.0).map { it.still })
                assertEquals(Usage(109_999_976, 0, 0, 3), slots.measure())
                assertFalse(slots.withSharedBytes(1) { fail() })
            }
            assertEquals(Usage(109_999_976, 0, 0), slots.measure())
            assertEquals(listOf(false, false), pair.live())
            val answers = mutableListOf<Pair<String, String>>()
            pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add(asset to id) }
            assertEquals(listOf("b" to "b0"), answers)
        }
    }

    @Test fun closingBothLiveSlotsDoesNotRefundAnOutstandingWorker() {
        val shared = 109_999_976L
        val slots = BufferViewer({ shared }, { _, _ -> Growth(8, 4) }) { _, _, _, _ -> true }
        val pair = ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), Tier.Reference, slots)
        assertEquals(listOf(true, true), pair.live())
        whileWorkerHolds(slots, 7) {
            assertEquals(Usage(shared, 8, 8, 7), slots.measure())
            repeat(2) {
                pair.close()
                assertTrue(pair.frames(400.0).isEmpty())
                pair.pick(Side.Lower, 400.0, { error("closed pick") }) { _, _ -> fail() }
                assertEquals(Usage(shared, 0, 0, 7), slots.measure())
                assertFalse(slots.withSharedBytes(1) { fail() })
            }
        }
        assertEquals(Usage(shared, 0, 0), slots.measure())
        assertFalse(slots.withSharedBytes(1) { fail() })
    }

    @Test fun sharedReservationsRejectInvalidBoundsAndRefundOnFailure() {
        val slots = BufferViewer({ 109_999_998L }, { _, _ -> null }) { _, _, _, _ -> false }
        for (bytes in listOf(Long.MIN_VALUE, -1L, 0L, 2L, Long.MAX_VALUE)) {
            assertFalse(slots.withSharedBytes(bytes) { fail() })
        }
        assertThrows(IllegalStateException::class.java) {
            slots.withSharedBytes(1) { error("scratch failed") }
        }
        assertTrue(slots.withSharedBytes(1) { assertEquals(0L, slots.measure()!!.free) })
        assertEquals(1L, slots.measure()!!.free)
        slots.close()
    }

    @Test fun bufferViewerFailedMidSwapDropsBothBuffersAndKeepsTheAnswer() {
        lateinit var viewer: BufferViewer
        viewer = BufferViewer({ 0 }, { _, _ -> Growth(8, 0) }) { side, _, pixels, _ ->
            assertTrue(Side.entries.all { viewer.pixels(it) == null })
            pixels.fill(1)
            side == Side.Upper
        }
        val pair = ObjectPair(upper, lower, Tier.Mid, viewer)
        assertEquals(listOf(true, false), pair.live())
        pair.touch(Side.Lower)
        assertEquals(listOf("a0", "b1"), pair.frames(400.0).map { it.still })
        assertEquals(Usage(0, 0, 0), viewer.measure())
        val answers = mutableListOf<String>()
        pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add("$asset/$id") }
        assertEquals(listOf("b/b1"), answers)
    }

    private fun failedMidRelease(retained: Boolean, drop: (BufferViewer, Side) -> Unit) {
        val loads = mutableListOf<Side>()
        val slots = BufferViewer({ 12L }, { _, _ -> Growth(8, 4) }) { side, _, _, _ -> loads.add(side) }
        val releases = mutableListOf<Side>()
        val closing = mutableListOf<Usage?>()
        val host = object : Viewer by slots {
            override fun release(side: Side) {
                releases.add(side)
                drop(slots, side)
            }

            override fun close() {
                closing.add(slots.measure())
                slots.close()
            }
        }
        ObjectPair(upper, lower, Tier.Mid, host).use { pair ->
            pair.orbit(Side.Upper, -30f, -10f)
            val before = pair.frames(400.0)
            assertEquals(Usage(12, 8, 0), slots.measure())
            pair.touch(Side.Lower)
            val fallback = pair.frames(400.0)
            assertTrue(fallback.none { it.live })
            assertEquals(before.map { it.pose }, fallback.map { it.pose })
            assertEquals(listOf("a0", "b0"), fallback.map { it.still })
            assertEquals(Usage(12, 0, 0), slots.measure())
            val answers = mutableListOf<Pair<String, String>>()
            pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add(asset to id) }
            assertEquals(listOf("b" to "b0"), answers)
            pair.touch(Side.Upper)
            assertEquals(fallback, pair.frames(400.0))
        }
        assertEquals(listOf(Side.Upper), loads)
        assertEquals(listOf(Side.Upper), releases)
        assertEquals(listOf(Usage(12, if (retained) 8 else 0, 0)), closing)
    }

    @Test fun silentMidReleaseFailureKeepsOldBytesChargedUntilClose() {
        failedMidRelease(retained = true) { _, _ -> }
    }

    @Test fun midReleaseExceptionBeforeFreeKeepsOldBytesChargedUntilClose() {
        failedMidRelease(retained = true) { _, _ -> error("slot busy") }
    }

    @Test fun midReleaseMemoryExhaustionRetiresTheChargedSlot() {
        failedMidRelease(retained = true) { _, _ -> throw OutOfMemoryError("release") }
    }

    @Test fun midReleaseExceptionAfterFreeCannotOpenReplacement() {
        failedMidRelease(retained = false) { slots, side ->
            slots.release(side)
            error("lost rig")
        }
    }

    @Test fun missingMeasurementAfterMidReleaseStopsBeforeReplacementQuote() {
        var readable = true
        val quotes = mutableListOf<Side>()
        val slots = BufferViewer({ if (readable) 12L else null }, { side, _ ->
            quotes.add(side)
            Growth(8, 4)
        }) { _, _, _, _ -> true }
        val host = object : Viewer by slots {
            override fun release(side: Side) {
                slots.release(side)
                readable = false
            }
        }
        ObjectPair(upper, lower, Tier.Mid, host).use { pair ->
            assertEquals(listOf(true, false), pair.live())
            pair.touch(Side.Lower)
            assertEquals(listOf("a0", "b1"), pair.frames(400.0).map { it.still })
            assertFalse(readable)
            readable = true
            assertEquals(Usage(12, 0, 0), slots.measure())
            assertEquals(listOf(false, false), pair.live())
            assertEquals(listOf(Side.Upper, Side.Lower), quotes)
            assertNull(slots.peakGrowth(Side.Lower, "b"))
        }
    }

    @Test fun midReleaseRechecksSharedUsageBeforeSpendingTheOldSlotsBytes() {
        for (increase in 1L..2L) {
            var shared = 109_999_986L
            val loads = mutableListOf<Side>()
            val slots = BufferViewer({ shared }, { _, _ -> Growth(8, 4) }) { side, _, _, _ -> loads.add(side) }
            val host = object : Viewer by slots {
                override fun release(side: Side) {
                    slots.release(side)
                    shared += increase
                }
            }
            ObjectPair(upper.copy(liveBytes = 8), lower.copy(liveBytes = 8), Tier.Mid, host).use { pair ->
                pair.touch(Side.Lower)
                assertEquals(listOf(false, true), pair.live())
                pair.touch(Side.Upper)
                val fits = increase == 1L
                assertEquals(listOf(fits, false), pair.live())
                assertEquals(Usage(shared, if (fits) 8 else 0, 0), slots.measure())
                assertEquals(if (fits) listOf(Side.Lower, Side.Upper) else listOf(Side.Lower), loads)
            }
            assertEquals(Usage(shared, 0, 0), slots.measure())
        }
    }

    @Test fun outOfMemoryReadingLiveUsageRetiresBothSlotsUntilClose() {
        var unavailable = false
        val viewer = BufferViewer(
            { if (unavailable) throw OutOfMemoryError("shared counter") else 12L },
            { _, _ -> Growth(8, 0) },
        ) { _, _, _, _ -> true }
        val pair = ObjectPair(upper, lower, Tier.Reference, viewer)
        pair.orbit(Side.Upper, -30f, -10f)
        val before = pair.frames(400.0)
        assertTrue(before.all { it.live })
        assertEquals(Usage(12, 8, 8), viewer.measure())
        unavailable = true
        val fallback = pair.frames(400.0)
        assertEquals(before.map { it.pose }, fallback.map { it.pose })
        assertEquals(listOf("a0", "b0"), fallback.map { it.still })
        for (side in Side.entries) assertNull(viewer.pixels(side))
        unavailable = false
        assertEquals(Usage(12, 0, 0), viewer.measure())
        assertEquals(fallback, pair.frames(400.0))
        pair.close()
    }

    @Test fun outOfMemoryDuringSecondLoadReleasesFirstSlotAndPreservesLowerPick() {
        val viewer = BufferViewer({ 0L }, { _, _ -> Growth(8, 4) }) { side, _, _, _ ->
            if (side == Side.Lower) throw OutOfMemoryError("lower load")
            true
        }
        val pair = ObjectPair(upper, lower, Tier.Reference, viewer)
        assertEquals(listOf(false, false), pair.live())
        assertEquals(Usage(0, 0, 0), viewer.measure())
        val answers = mutableListOf<String>()
        pair.pick(Side.Lower, 400.0, { it.still }) { asset, id -> answers.add("$asset/$id") }
        assertEquals(listOf("b/b1"), answers)
        pair.close()
    }

    @Test fun unrelatedErrorsAreNotViewerFailures() {
        val viewer = Fake()
        viewer.quote = { throw AssertionError("broken quote") }
        val pair = ObjectPair(upper, lower, Tier.Reference, viewer)
        assertThrows(AssertionError::class.java) { pair.frames(400.0) }
        pair.close()
    }
}
