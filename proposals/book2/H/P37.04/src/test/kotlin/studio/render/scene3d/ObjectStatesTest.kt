package studio.render.scene3d

import org.junit.Test
import studio.render.scene3d.filament.ObjectStates
import studio.render.scene3d.filament.ObjectStates.Moment
import studio.render.scene3d.filament.StatePreload

internal class ObjectStatesTest : ObjectStates.Facade<String>, StatePreload.Facade<String> {
    override val applicableVariants = setOf("tint")
    private var frames = 0
    private var loads = 0
    private var fallback = 0
    private var fail = false
    private val swaps = mutableListOf<Triple<String, Set<String>?, String?>>()
    private val preload = StatePreload(this, listOf("other"))
    private val states = ObjectStates(this, preload, "base", setOf("fixed", "a"))
    private val base = Moment("base")
    private val other = Moment("other")

    private var measured: Long? = 100L
    override fun viewerBytes() = measured
    override fun peakGrowth(id: String) = 10L
    override fun releasePreloads() = true
    override fun pump(id: String, viewerCeiling: Long): StatePreload.Step {
        loads++
        return StatePreload.Step.READY
    }

    override fun swap(asset: String, nodes: Set<String>?, variant: String?): Boolean {
        if (fail) return false
        swaps.add(Triple(asset, nodes, variant))
        return true
    }

    override fun dirty() { frames++ }
    override fun stills() { fallback++ }

    @Test fun absoluteNodeMaskAndMaterialResetWithoutLoading() {
        val b = Moment("base", setOf("b"), setOf("a"), "tint")
        states.select(b)
        states.select(b)
        states.select(base)
        check(swaps == listOf(Triple("base", setOf("fixed", "b"), "tint"),
            Triple("base", setOf("fixed", "a"), null)))
        check(frames == 2 && loads == 0)
    }

    @Test fun stagedIsNotFirstFrame() {
        preload.firstFrameDrawn()
        preload.frame(true)
        val request = checkNotNull(states.select(other))
        check(request.ready && swaps.isEmpty() && states.select(other) === request)
        states.firstFrame(request, true)
        states.firstFrame(request, true)
        check(swaps.single() == Triple("other", null, null))
        check(frames == 1 && loads == 1)
    }

    @Test fun sameIdDoesNotReviveCancelledFrames() {
        preload.firstFrameDrawn()
        val old = checkNotNull(states.select(other))
        states.select(base)
        val current = checkNotNull(states.select(other))
        states.wipeFrame(old, true)
        states.firstFrame(current, true)
        check(loads == 0 && swaps.isEmpty())
        states.wipeFrame(current, true)
        states.select(base)
        val next = checkNotNull(states.select(other))
        states.wipeFrame(next, true)
        states.firstFrame(current, true)
        check(swaps.isEmpty())
        states.firstFrame(next, true)
        states.select(base)
        check(swaps.map { it.first } == listOf("other", "base") && frames == 2)
    }

    @Test fun failedFrameOrSwapRetiresToStillsOnce() {
        preload.firstFrameDrawn()
        val request = checkNotNull(states.select(other))
        states.wipeFrame(request, true)
        states.firstFrame(request, false)
        states.firstFrame(request, true)
        states.select(base)
        check(fallback == 1 && frames == 0 && swaps.isEmpty())
        fail = true
        ObjectStates(this, StatePreload(this, emptyList()), "base", emptySet()).select(base.copy(variant = "tint"))
        check(fallback == 2 && frames == 0)
    }

    @Test fun revalidateBorrowedAssetBeforePublishing() {
        preload.firstFrameDrawn()
        preload.frame(true)
        val request = checkNotNull(states.select(other))
        measured = null
        states.firstFrame(request, true)
        check(fallback == 1 && swaps.isEmpty() && frames == 0)
    }

    @Test fun closeDropsPendingFirstFrame() {
        preload.firstFrameDrawn()
        val request = checkNotNull(states.select(other))
        states.wipeFrame(request, true)
        states.close()
        states.firstFrame(request, true)
        check(frames == 0 && fallback == 0)
    }
}
