package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.filament.StatePreload
import studio.render.scene3d.filament.StatePreload.Route
import studio.render.scene3d.filament.StatePreload.Step
import studio.render.scene3d.filament.TextureChoice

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
            return releaseOk
        }
    }

    private fun start(vararg ids: Int) = StatePreload(facade, ids.toList()).also { it.firstFrameDrawn() }

    private fun assertReleased(session: StatePreload<Int>) {
        session.close()
        session.firstFrameDrawn()
        assertFalse(session.frame(atRest = true))
        assertEquals(Route.STILLS, session.request(1))
        assertEquals(1, releases)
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
}
