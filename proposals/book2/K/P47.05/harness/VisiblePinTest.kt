import org.junit.Assert.*
import org.junit.Test
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PressureLevel
import studio.render.scene3d.filament.ObjectStates
import studio.render.scene3d.filament.StatePreload
import studio.render.scene3d.filament.TextureChoice

/** Serialized renderer callbacks. Base and pickable stills remain in the pinned baseline. */
internal class VisiblePinTest : Pool, ObjectStates.Facade<Int>, StatePreload.Facade<Int> {
    private val budget = MemoryBudget(DeviceTier.Mid)
    private val baseline = budget.hardBytes - 32
    private val preload = StatePreload(this, listOf(1, 2))
    private val states = ObjectStates(this, preload, 0, emptySet())
    private val worker: MemoryBudget.Reservation
    private var staged: MemoryBudget.Reservation? = null
    private var visible: MemoryBudget.Reservation? = null
    private var shown = 0
    private var loaded = 0
    private var fallback = 0

    override val name = "engine-resources"
    override fun bytes() = baseline
    override fun trim(toBytes: Long) = Unit
    override fun viewerBytes() = TextureChoice.CAP_BYTES - 24 +
        (if (shown != 0) 12L else 0L) + (if (loaded != 0 && loaded != shown) 12L else 0L)
    override fun peakGrowth(id: Int) = 12L

    override fun pump(id: Int, viewerCeiling: Long): StatePreload.Step {
        assertEquals(12L, viewerCeiling - viewerBytes())
        staged = budget.tryReserve(this, 12) ?: return StatePreload.Step.FAILED
        check(checkNotNull(staged).retain(12))
        loaded = id
        return StatePreload.Step.READY
    }

    override fun releasePreloads(): Boolean {
        staged?.release()
        staged = null
        loaded = 0
        return true
    }

    override val applicableVariants = emptySet<String>()
    override fun swap(asset: Int, nodes: Set<String>?, variant: String?): Boolean {
        check(asset == loaded)
        val next = staged?.share() ?: return false
        val old = visible
        visible = next
        shown = asset
        old?.release()
        return true
    }

    override fun dirty() = Unit
    override fun stills() { fallback++ }

    init {
        budget.register(this)
        worker = checkNotNull(budget.tryReserve(this, 8))
        preload.firstFrameDrawn()
        assertTrue(preload.frame(true))
        states.firstFrame(checkNotNull(states.select(ObjectStates.Moment(1))), true)
        assertEquals(1, shown)
        assertEquals(baseline + 20, budget.check().remainingBytes)
    }

    @Test fun missAndCriticalTrimKeepTheVisiblePinUntilReplacement() {
        val first = checkNotNull(visible)
        val request = checkNotNull(states.select(ObjectStates.Moment(2)))
        assertNull(staged)
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(baseline + 20, budget.check().remainingBytes)
        assertFalse(worker.tryGrow(13))
        states.wipeFrame(request, true)
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(budget.hardBytes, budget.check().remainingBytes)
        assertEquals(1, shown)
        states.firstFrame(request, true)
        assertEquals(2, shown)
        assertEquals(0, fallback)
        repeat(2) { states.close() }
        first.release()
        assertTrue(worker.tryGrow(12))
        assertFalse(worker.tryGrow(1))
        visible?.release()
        worker.release()
        assertEquals(baseline, budget.check().remainingBytes)
        assertEquals(budget.hardBytes, budget.peakBytes)
    }

    @Test fun oneByteShortKeepsTheOldFrameThroughFallbackUntilViewerDisposal() {
        assertTrue(worker.tryGrow(1))
        val request = checkNotNull(states.select(ObjectStates.Moment(2)))
        states.wipeFrame(request, true)
        states.firstFrame(request, true)
        assertEquals(1, fallback)
        assertEquals(1, shown)
        assertNull(staged)
        budget.onPressure(PressureLevel.CRITICAL)
        assertEquals(baseline + 21, budget.check().remainingBytes)
        visible?.release()
        assertTrue(worker.tryGrow(23))
        assertFalse(worker.tryGrow(1))
        worker.release()
        assertEquals(baseline, budget.check().remainingBytes)
    }
}
