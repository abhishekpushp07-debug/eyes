package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.filament.StatePreload
import studio.render.scene3d.filament.StatePreload.Route
import studio.render.scene3d.filament.StatePreload.Step
import studio.render.scene3d.filament.StatePreload.Textures
import studio.render.scene3d.filament.TextureCaps
import studio.render.scene3d.filament.TextureChoice
import studio.render.scene3d.filament.TextureFormat
import studio.render.scene3d.filament.TextureSpec

internal class StatePreloadTest {
    private val cap = TextureChoice.CAP_BYTES
    private val base = cap - 100
    private val quotes = mutableMapOf(1 to 40L, 2 to 61L, 3 to 60L, 4 to 0L)
    private val calls = mutableListOf<Int>()
    private var viewer = base
    private var active: Int? = null
    private var objects = 0
    private var releases = 0
    private var measured = true
    private var releaseOk = true
    private var afterRelease: () -> Unit = {}
    private var duringLoad: () -> Step = { Step.LOADING }

    private val facade = object : StatePreload.Facade<Int> {
        override fun viewerBytes(): Long? = if (measured) viewer else null
        override fun peakGrowth(id: Int) = quotes[id]

        override fun pump(id: Int, viewerCeiling: Long): Step {
            calls.add(id)
            assertTrue(viewerCeiling in viewer..cap)
            if (active == null) {
                val bytes = quotes.getValue(id)
                assertTrue(bytes in 0..(viewerCeiling - viewer))
                viewer += bytes
                active = id
                objects++
                return duringLoad()
            }
            assertEquals(id, active)
            active = null
            return Step.READY
        }

        override fun releasePreloads(): Boolean {
            releases++
            active = null
            objects = 0
            viewer = base
            afterRelease()
            return releaseOk
        }
    }

    private fun start(vararg ids: Int) = StatePreload(facade, ids.toList()).also { it.firstFrameDrawn() }

    private fun assertReleased(session: StatePreload<Int>, expectedReleases: Int = 1) {
        session.close()
        session.firstFrameDrawn()
        assertFalse(session.frame(atRest = true))
        assertEquals(Route.STILLS, session.request(1))
        assertEquals(Route.STILLS, session.wipeFrame(1, true))
        assertEquals(expectedReleases, releases)
        assertEquals(0, objects)
        assertEquals(null, active)
        assertEquals(base, viewer)
    }

    @Test
    fun waitsForFirstDrawThenLoadsThePairAndUniqueAssetsInBoundOrder() {
        val inputs = mutableListOf(3, 4, 3, 1)
        val session = StatePreload(facade, inputs, secondObject = 1)
        inputs.clear()
        assertFalse(session.frame(true))
        assertEquals(Route.STILLS, session.request(1))
        assertTrue(calls.isEmpty())
        session.firstFrameDrawn()
        repeat(5) { assertTrue(session.frame(true)) }
        assertFalse(session.frame(true))
        assertEquals(listOf(1, 1, 3, 3, 4, 4), calls)
        assertEquals(Route.STAGED, session.request(4))
        assertReleased(session)
    }

    @Test
    fun touchPausesNewAndInFlightWorkUntilRest() {
        val session = start(1, 2)
        assertFalse(session.frame(false))
        assertTrue(calls.isEmpty())
        assertTrue(session.frame(true))
        repeat(30) { assertFalse(session.frame(false)) }
        assertEquals(listOf(1), calls)
        assertEquals(1, active)
        assertTrue(session.frame(true))
        assertEquals(Route.STAGED, session.request(1))
        assertEquals(listOf(1, 1), calls)
        assertReleased(session)
    }

    @Test
    fun oneByteOverDefersButALaterExactFitAndZeroStillStage() {
        assertEquals(48_000_000L, cap)
        val session = start(1, 2, 3, 4)
        repeat(8) { session.frame(true) }
        assertEquals(listOf(1, 1, 3, 3, 4, 4), calls)
        assertEquals(cap, viewer)
        assertEquals(Route.STAGED, session.request(3))
        assertEquals(Route.BEHIND_WIPE, session.request(2))
        assertEquals(base, viewer)
        assertEquals(Route.BEHIND_WIPE, session.request(3))
        assertReleased(session)
    }

    @Test
    fun malformedUnknownAndOverflowingGrowthNeverReachTheLoader() {
        quotes[1] = -1
        quotes[2] = Long.MAX_VALUE
        val session = start(1, 2, 99, 3)
        repeat(5) { session.frame(true) }
        assertEquals(listOf(3, 3), calls)
        assertEquals(Route.STILLS, session.request(77))
        assertEquals(Route.STAGED, session.request(3))
        assertReleased(session)
    }

    @Test
    fun aPeakRefundCountsOnlyOnceAndTheNextQuoteUsesActualBytes() {
        val session = start(1, 2)
        session.frame(true)
        viewer--
        repeat(3) { session.frame(true) }
        assertEquals(cap, viewer)
        assertEquals(Route.STAGED, session.request(2))
        assertReleased(session)
    }

    @Test
    fun aDemandDuringLoadCancelsBeforeHandingOff() {
        val session = start(1, 3)
        repeat(3) { session.frame(true) }
        assertEquals(3, active)
        assertEquals(Route.BEHIND_WIPE, session.request(3))
        assertEquals(0, objects)
        assertFalse(session.frame(true))
        assertReleased(session)
    }

    @Test
    fun missReplansAfterEvictionAndNeverPumpsUntilCoveredAndAtRest() {
        val session = start(1, 2)
        repeat(3) { session.frame(true) }
        assertEquals(listOf(1, 1), calls)
        assertEquals(Route.STILLS, session.wipeFrame(2, true))
        assertEquals(Route.BEHIND_WIPE, session.request(2))
        assertEquals(base, viewer)
        quotes[2] = 100
        assertFalse(session.frame(true))
        assertEquals(Route.BEHIND_WIPE, session.wipeFrame(2, false))
        assertEquals(listOf(1, 1), calls)
        assertEquals(Route.BEHIND_WIPE, session.wipeFrame(2, true))
        assertEquals(cap, viewer)
        assertEquals(Route.BEHIND_WIPE, session.request(2))
        assertEquals(Route.BEHIND_WIPE, session.wipeFrame(2, false))
        assertEquals(Route.STAGED, session.wipeFrame(2, true))
        assertEquals(Route.STAGED, session.request(2))
        assertEquals(Route.STAGED, session.wipeFrame(2, true))
        assertEquals(listOf(1, 1, 2, 2), calls)
        assertReleased(session, 2)
    }

    @Test
    fun unknownOverflowAndAnotherByteAtWipeTimeSelectStillsWithoutAnUpload() {
        for (bytes in listOf(null, -1L, Long.MAX_VALUE, 101L, 100L)) {
            releases = 0
            val session = start(1)
            assertEquals(Route.BEHIND_WIPE, session.request(1))
            if (bytes == null) quotes.remove(1) else quotes[1] = bytes
            if (bytes == 100L) viewer++
            assertEquals(Route.STILLS, session.wipeFrame(1, true))
            assertTrue(calls.isEmpty())
            assertReleased(session, 2)
        }
    }

    @Test
    fun replacementCancelsPartialWipeLoadAndOldCallbackCannotPublish() {
        val session = start(1, 2)
        assertEquals(Route.BEHIND_WIPE, session.request(1))
        assertEquals(Route.BEHIND_WIPE, session.wipeFrame(1, true))
        assertEquals(1, objects)
        assertEquals(Route.BEHIND_WIPE, session.request(2))
        assertEquals(0, objects)
        assertEquals(base, viewer)
        assertEquals(Route.STILLS, session.wipeFrame(1, true))
        assertEquals(Route.BEHIND_WIPE, session.wipeFrame(2, true))
        assertEquals(listOf(1, 2), calls)
        assertReleased(session, 3)
    }

    @Test
    fun returningToNodesCancelsWaitingPartialAndReadyDemandAndCanRetryTheSameAsset() {
        for (frames in 0..2) {
            releases = 0
            calls.clear()
            quotes[1] = 40
            val session = start(1)
            assertEquals(Route.BEHIND_WIPE, session.request(1))
            repeat(frames) { session.wipeFrame(1, true) }
            session.cancelDemand()
            session.cancelDemand()
            val expected = if (frames == 0) 1 else 2
            assertEquals(expected, releases)
            assertEquals(0, objects)
            assertEquals(base, viewer)
            assertEquals(Route.STILLS, session.wipeFrame(1, true))
            assertFalse(session.frame(true))
            assertEquals(frames, calls.size)
            quotes[1] = 100
            assertEquals(Route.BEHIND_WIPE, session.request(1))
            assertEquals(Route.BEHIND_WIPE, session.wipeFrame(1, true))
            assertEquals(cap, viewer)
            assertEquals(Route.STAGED, session.wipeFrame(1, true))
            assertReleased(session, expected + 1)
        }
    }

    @Test
    fun switchingNodeSetsLeavesSpeculativeWorkIntact() {
        val session = start(1, 3)
        repeat(3) { session.frame(true) }
        session.cancelDemand()
        assertEquals(Route.STAGED, session.request(1))
        assertEquals(3, active)
        assertFalse(session.frame(true))
        assertEquals(Route.STAGED, session.request(3))
        assertEquals(0, releases)
        assertReleased(session)
    }

    @Test
    fun cancellationInsideUploadDefersTeardownAndNeverPublishes() {
        val session = start(1)
        assertEquals(Route.BEHIND_WIPE, session.request(1))
        duringLoad = {
            session.cancelDemand()
            assertEquals(1, releases)
            assertEquals(1, active)
            Step.READY
        }
        assertEquals(Route.STILLS, session.wipeFrame(1, true))
        assertReleased(session, 2)
    }

    @Test
    fun failedDemandCancellationOrLostMeasurementForcesStills() {
        for (ok in listOf(false, true)) {
            releases = 0
            measured = true
            releaseOk = true
            val session = start(1, 2)
            assertEquals(Route.BEHIND_WIPE, session.request(1))
            assertEquals(Route.BEHIND_WIPE, session.wipeFrame(1, true))
            releaseOk = ok
            measured = !ok
            session.cancelDemand()
            assertEquals(Route.STILLS, session.request(2))
            assertReleased(session, 2)
        }
    }

    @Test
    fun closeFailureAndReservationBreachInsideWipeReturnToBaseline() {
        for (failure in 0..3) {
            releases = 0
            val session = start(1)
            assertEquals(Route.BEHIND_WIPE, session.request(1))
            duringLoad = {
                when (failure) {
                    0 -> session.close()
                    1 -> error("read")
                    2 -> viewer++
                    else -> measured = false
                }
                Step.READY
            }
            assertEquals(Route.STILLS, session.wipeFrame(1, true))
            assertReleased(session, 2)
        }
    }

    @Test
    fun failedTeardownNeverPermitsAnotherUpload() {
        releaseOk = false
        val session = start(1)
        session.frame(true)
        assertEquals(Route.STILLS, session.request(1))
        assertReleased(session)
    }

    @Test
    fun closeAtEveryStageReleasesReadyAndInFlightCountsExactlyOnce() {
        for (frames in 0..4) {
            releases = 0
            val session = start(1, 3)
            repeat(frames) { session.frame(true) }
            assertReleased(session)
        }
    }

    @Test
    fun closeInsidePumpDefersDestructionAndCannotPublish() {
        val session = start(1)
        duringLoad = {
            session.close()
            assertEquals(0, releases)
            Step.READY
        }
        assertFalse(session.frame(true))
        assertReleased(session)
    }

    @Test
    fun failedOrThrownLoadsDiscardPartialWork() {
        for (failure in listOf<() -> Step>({ Step.FAILED }, { error("read") }, { throw LinkageError() })) {
            releases = 0
            duringLoad = failure
            val session = start(1, 3)
            assertFalse(session.frame(true))
            assertReleased(session)
        }
    }

    @Test
    fun unknownNegativeOrOversizedBaselinesFailClosedBeforeUploading() {
        for (bytes in listOf(null, -1L, cap + 1)) {
            releases = 0
            measured = bytes != null
            viewer = bytes ?: base
            val session = start(1)
            assertFalse(session.frame(true))
            assertTrue(calls.isEmpty())
            assertReleased(session)
        }
    }

    @Test
    fun aBrokenQuoteWithinTheGlobalCapStillRetiresTheLoader() {
        duringLoad = {
            viewer++
            Step.LOADING
        }
        val session = start(1)
        assertFalse(session.frame(true))
        assertReleased(session)
    }

    private val caps = TextureCaps(astc = false, etc2 = true, maxAnisotropy = 8)
    private val rgb = TextureSpec(5, 3, 3, alpha = false)
    private val provider = rgb.copy(providerFormat = caps.providerFormat(srgb = true))

    @Test
    fun allocationFailurePlanningTheNextAssetRetiresAlreadyStagedWork() {
        val loader = StatePreload.PlannedFacade<Int>(
            caps, false, { viewer },
            { id ->
                if (id == 2) throw OutOfMemoryError()
                Textures(listOf(rgb), 0)
            },
            { id, batch, _ ->
                calls.add(id)
                viewer += batch.plan.bytes
                Step.READY
            },
            facade::releasePreloads,
        )
        val session = StatePreload(loader, listOf(1, 2))
        session.firstFrameDrawn()
        assertTrue(session.frame(true))
        assertEquals(Route.STAGED, session.request(1))
        assertFalse(session.frame(true))
        assertEquals(listOf(1), calls)
        assertEquals(Route.STILLS, session.request(1))
        assertEquals(1, releases)
        assertReleased(session)
    }

    @Test
    fun allocationFailureDuringWipeDropsThePartialUploadBeforeReturningStills() {
        val session = start(1)
        assertEquals(Route.BEHIND_WIPE, session.request(1))
        duringLoad = { throw OutOfMemoryError() }
        assertEquals(Route.STILLS, session.wipeFrame(1, true))
        assertEquals(0, objects)
        assertEquals(2, releases)
        assertReleased(session, 2)
    }

    @Test
    fun allocationFailureDuringEvictionPreventsDemandAndRepeatRelease() {
        val session = start(1, 2)
        assertTrue(session.frame(true))
        afterRelease = { throw OutOfMemoryError() }
        assertEquals(Route.STILLS, session.request(2))
        assertEquals(Route.STILLS, session.wipeFrame(2, true))
        assertEquals(listOf(1), calls)
        assertReleased(session)
    }

    @Test
    fun wipeRequotesActualMipBytesAndKeepsPinnedUsageInTheBudget() {
        val described = mutableListOf<Int>()
        afterRelease = { if (releases == 1) viewer += 4 }
        val loader = StatePreload.PlannedFacade<Int>(
            caps, false, { viewer },
            { id ->
                described.add(id)
                Textures(if (id == 1) listOf(rgb) else listOf(rgb, provider), 0)
            },
            { id, batch, limit ->
                calls.add(id)
                viewer += batch.plan.bytes
                assertEquals(limit, viewer)
                Step.READY
            },
            facade::releasePreloads,
        )
        val session = StatePreload(loader, listOf(1, 2))
        session.firstFrameDrawn()
        repeat(2) { session.frame(true) }
        assertEquals(listOf(1), calls)
        assertEquals(Route.BEHIND_WIPE, session.request(2))
        assertEquals(Route.STAGED, session.wipeFrame(2, true))
        assertEquals(listOf(1, 2, 2), described)
        assertEquals(listOf(1, 2), calls)
        assertEquals(cap, viewer)
        assertReleased(session, 2)
    }

    @Test
    fun bookOneBlocksMipTailsAndOverlapFitExactlyAndTheSamePlanSurvivesTouch() {
        val specs = mutableListOf(rgb, provider)
        val batches = mutableListOf<StatePreload.Upload>()
        val loader = StatePreload.PlannedFacade<Int>(
            caps, true, { viewer }, { Textures(specs, 4) },
            { id, batch, limit ->
                assertEquals(1, id)
                assertEquals(cap, limit)
                assertEquals(96L, batch.plan.bytes)
                assertEquals(100L, batch.peakBytes)
                assertEquals(listOf(TextureFormat.ETC2_RGB, TextureFormat.ETC2_RGBA), batch.plan.formats)
                assertEquals(4, batch.plan.anisotropy)
                assertEquals(listOf(rgb, provider), batch.specs)
                batches.add(batch)
                if (batches.size == 1) {
                    viewer += batch.peakBytes
                    Step.LOADING
                } else {
                    viewer = base + batch.plan.bytes
                    Step.READY
                }
            },
            facade::releasePreloads,
        )
        val session = StatePreload(loader, listOf(1))
        session.firstFrameDrawn()
        assertTrue(session.frame(true))
        specs.clear()
        assertFalse(session.frame(false))
        assertEquals(1, batches.size)
        assertFalse(session.frame(true))
        assertSame(batches[0], batches[1])
        assertEquals(Route.STAGED, session.request(1))
        assertReleased(session)
        assertEquals(Step.FAILED, loader.pump(1, cap))
    }

    @Test
    fun aByteOverInvalidPlansAndUnknownAssetsLeaveRoomForALaterState() {
        val layout = mapOf(
            1 to Textures(listOf(rgb, provider), 5),
            2 to Textures(listOf(rgb.copy(levels = 4)), 0),
            3 to Textures(listOf(provider), Long.MAX_VALUE),
            4 to Textures(listOf(provider), -1),
            6 to Textures(listOf(rgb), 0),
        )
        val loader = StatePreload.PlannedFacade<Int>(
            caps, false, { viewer }, layout::get,
            { id, batch, limit ->
                calls.add(id)
                assertEquals(1, batch.plan.anisotropy)
                assertEquals(base + 32, limit)
                viewer += batch.plan.bytes
                Step.READY
            },
            facade::releasePreloads,
        )
        val session = StatePreload(loader, (1..6).toList())
        session.firstFrameDrawn()
        repeat(6) { session.frame(true) }
        assertEquals(listOf(6), calls)
        assertEquals(Route.STAGED, session.request(6))
        assertEquals(Route.BEHIND_WIPE, session.request(1))
        assertReleased(session)
    }

    @Test
    fun driftBetweenPlanningAndUploadCannotSpendTheReservationTwice() {
        val loader = StatePreload.PlannedFacade<Int>(
            caps, true, { viewer },
            {
                viewer++
                Textures(listOf(rgb, provider), 4)
            },
            { _, _, _ -> throw AssertionError("stale plan reached the uploader") },
            facade::releasePreloads,
        )
        val session = StatePreload(loader, listOf(1))
        session.firstFrameDrawn()
        assertFalse(session.frame(true))
        assertReleased(session)
    }

    @Test
    fun aReadyAssetCannotBeBorrowedOverTheInFlightLimit() {
        val session = start(1, 4)
        repeat(3) { session.frame(true) }
        viewer++
        assertTrue(viewer < cap)
        assertEquals(Route.STILLS, session.request(1))
        assertReleased(session)
    }

    @Test
    fun lostMeasurementDeniesBothStagedUseAndDemandHandoff() {
        val ready = start(1)
        repeat(2) { ready.frame(true) }
        measured = false
        assertEquals(Route.STILLS, ready.request(1))
        assertReleased(ready)
        releases = 0
        measured = true
        afterRelease = { measured = false }
        val miss = start(1)
        miss.frame(true)
        assertEquals(Route.STILLS, miss.request(1))
        assertReleased(miss)
    }
}
