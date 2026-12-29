package studio.render.scene3d

import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.render.scene3d.api.Availability
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.fake.FakePlace
import studio.render.scene3d.fake.FakeScene3d
import studio.render.scene3d.fake.FakeViewer3d
import studio.render.scene3d.filament.Accounting
import studio.render.scene3d.filament.FaultSink
import studio.render.scene3d.filament.Faults
import studio.render.scene3d.filament.Refusal
import studio.render.scene3d.filament.Resources
import studio.render.scene3d.filament.SceneFault
import studio.render.scene3d.filament.refuse
import studio.render.scene3d.filament.refused

internal class FaultMatrixTest {
    private class Sink : FaultSink {
        val calls = mutableListOf<String>()
        val accounting = Accounting()
        val asset = AssetId("matrix")
        val observed = FakeScene3d().open(ModelRef(asset))
        var breakDetach = false
        var duringRelease: () -> Unit = {}
        private val viewer =
            accounting.run {
                cacheRig("desk", Resources(textures = RIG_TEXTURES)) {}
                track("desk", Resources(assets = MODEL_ASSETS, entities = MODEL_ENTITIES)) {}
            }

        override fun detachSurface() {
            calls += "detach"
            if (breakDetach) throw UnsatisfiedLinkError()
        }

        override fun releaseViewer() {
            calls += "release"
            viewer.close()
            accounting.trimLow()
            duringRelease()
        }

        override fun disableEngine() {
            calls += "disable"
        }

        override fun failed(reason: SceneFault) {
            observed.fail(reason.name)
            calls += "failed $reason"
        }

        override fun showStills() {
            calls += "stills"
        }

        override fun log(reason: SceneFault) {
            calls += "log $reason"
        }
    }

    @Test
    fun openingFailureLogsOnceEvenWhenRetirementAlsoSetsUnavailable() {
        val status = MutableStateFlow<Availability>(Availability.Ready)
        val model = ModelRef(AssetId("box"))
        val log = mutableListOf<String>()
        val reason = Refusal.ENGINE
        val unavailable = Availability.Unavailable(reason.name)
        var retired = false
        val retire = {
            retired = true
            status.value = unavailable
        }
        status.refuse(reason, retire, log::add)
        val failed = FakeViewer3d(model).refused(status.value)
        assertTrue(retired)
        assertEquals(unavailable, status.value)
        status.refuse(reason, log = log::add)
        val retry = FakePlace(room.copy(asset = model.asset)).refused(status.value)
        assertEquals(ViewerState.Failed(model.asset, reason.name), failed.state.value)
        assertEquals(failed.state.value, retry.state.value)
        assertEquals(listOf(reason.name), log)
    }

    @Test
    fun eachFaultTakesOneTerminalPath() {
        for (reason in SceneFault.entries) {
            val sink = Sink()
            val faults = Faults(OPEN, sink)
            when (reason) {
                SceneFault.NATIVE_LOAD -> {
                    faults.guard(SceneFault.ENGINE) { throw UnsatisfiedLinkError() }
                }

                SceneFault.ENGINE, SceneFault.RESOURCE -> {
                    faults.guard(reason) { error("driver") }
                }

                SceneFault.SURFACE_TIMEOUT -> {
                    faults.surfaceLost(LOSS)
                    faults.surfaceLost(REPEAT_LOSS)
                    faults.checkDeadline(RESTORE_BY.dec())
                    assertNull(faults.failure)
                    faults.checkDeadline(RESTORE_BY)
                }

                SceneFault.FIRST_FRAME_TIMEOUT -> {
                    faults.checkDeadline(FRAME_BY.dec())
                    assertNull(faults.failure)
                    faults.checkDeadline(FRAME_BY)
                }

                else -> {
                    faults.fail(reason)
                }
            }
            faults.fail(SceneFault.RESOURCE)
            faults.checkDeadline(LATE)
            assertEquals(reason, faults.failure)
            assertEquals(ViewerState.Failed(sink.asset, reason.name), sink.observed.state.value)
            assertNull(faults.deadline)
            val disabled = if (reason.processWide) "disable " else ""
            val expected = "detach release ${disabled}failed $reason stills log $reason"
            assertEquals(expected, sink.calls.joinToString(" "))
            assertEquals(Resources(), sink.accounting.live)
        }
    }

    @Test
    fun failedTeardownDisablesOnceAndKeepsTheOriginalTerminalReason() {
        for (cause in listOf(null, SceneFault.MODEL, SceneFault.NATIVE_LOAD)) {
            val sink = Sink()
            val faults = Faults(OPEN, sink)
            sink.duringRelease = faults::teardownFailed
            if (cause == null) faults.teardownFailed() else faults.fail(cause)
            val reason = cause ?: SceneFault.ENGINE
            assertEquals(reason, faults.failure)
            assertEquals("detach release disable failed $reason stills log $reason", sink.calls.joinToString(" "))
        }
    }

    @Test
    fun restorationAndFirstFrameCancelIndependentDeadlines() {
        val sink = Sink()
        val faults = Faults(OPEN, sink)
        faults.surfaceLost(LOSS)
        assertEquals(RESTORE_BY, faults.deadline)
        faults.surfaceRestored(RESTORE_BY.dec())
        assertEquals(FRAME_BY, faults.deadline)
        faults.presented(FRAME_BY.dec())
        faults.checkDeadline(LATE)
        assertNull(faults.deadline)
        assertTrue(sink.calls.isEmpty())
    }

    @Test
    fun cleanupErrorCannotSuppressStills() {
        val sink = Sink()
        sink.breakDetach = true
        Faults(OPEN, sink).fail(SceneFault.NATIVE_LOAD)
        assertTrue("stills" in sink.calls)
        assertEquals(Resources(), sink.accounting.live)
    }

    private companion object {
        const val MODEL_ASSETS = 1
        const val MODEL_ENTITIES = 2
        const val RIG_TEXTURES = 1
        const val OPEN = 0L
        const val LOSS = 100L
        const val REPEAT_LOSS = 150L
        const val RESTORE_BY = 2_100L
        const val FRAME_BY = 4_000L
        const val LATE = 9_000L
    }
}
