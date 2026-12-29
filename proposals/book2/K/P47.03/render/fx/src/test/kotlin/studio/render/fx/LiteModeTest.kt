package studio.render.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.fx.governor.Allowance
import studio.render.fx.lite.LiteMode
import studio.render.fx.lite.LiteMode.DecodeSize
import studio.render.fx.lite.LiteMode.Glass
import studio.render.fx.lite.LiteMode.Layer
import studio.render.fx.lite.LiteMode.ObjectView
import studio.render.fx.lite.LiteMode.Photo
import studio.render.fx.lite.LiteMode.Transition
import studio.render.fx.lite.LiteMode.Vignette

internal class LiteModeTest {
    private val calls = mutableListOf<Layer>()
    private var level = 4
    private val mode = LiteMode({ Allowance(level) }, calls::add)
    private val surface = 0xff235571.toInt()

    private fun assertCheap(screen: LiteMode.Screen) {
        assertEquals(Glass.Solid(surface), screen.glass(surface))
        assertEquals(Photo.Flat, screen.photo())
        assertFalse(screen.grain())
        assertEquals(Vignette.PlainGradient, screen.vignette)
        assertEquals(ObjectView.Still, screen.openObject(liveAllowed = true))
        assertEquals(DecodeSize(960, 540), screen.backdrop(DecodeSize(1920, 1080), 100))
        assertEquals(Transition(275L, false), screen.transition(Transition(275L, true)))
    }

    @Test fun eachEntryCauseAndOverlapSkipAllFactoriesAcrossFourScreens() {
        for (mask in 1..7) {
            repeat(4) {
                val screen = mode.enterScreen(
                    effectiveTierIsLite = mask and 1 != 0,
                    lighterGraphics = mask and 2 != 0,
                    sessionOverride = mask and 4 != 0,
                )
                assertTrue(screen.isLite)
                assertCheap(screen)
            }
        }
        assertTrue(calls.isEmpty())
        for (layer in Layer.entries) assertEquals(0L, mode.count(layer))
    }

    @Test fun preferenceChangesAtNavigationAndRetiredScreensCannotAllocateAgain() {
        var preference = false
        fun navigate() = mode.enterScreen(false, preference, false)
        val first = navigate()
        preference = true
        assertTrue(first.grain())
        val next = navigate()
        preference = false
        assertCheap(next)
        assertCheap(first)
        val last = navigate()
        assertCheap(first)
        assertCheap(next)
        assertTrue(last.grain())
        assertEquals(listOf(Layer.Grain, Layer.Grain), calls)
        assertEquals(2L, mode.count(Layer.Grain))
    }

    @Test fun liveAllowanceFollowsEveryStepIncludingZeroOnTheSameScreen() {
        val screen = mode.enterScreen(false, false, false)
        for (step in 4 downTo 0) {
            level = step
            assertEquals(step >= 2, screen.glass(surface) == Glass.Frosted)
            assertEquals(step >= 2, screen.transition(Transition(5, true)).blur)
            assertEquals(step >= 3, screen.photo() == Photo.WithDepth)
            assertEquals(step >= 4, screen.grain())
            assertEquals(step >= 1, screen.openObject(true) == ObjectView.Model)
            assertEquals(step >= 1, screen.vignette == Vignette.Standard)
        }
        assertCheap(screen)
        assertEquals(6L, mode.count(Layer.Blur))
        assertEquals(2L, mode.count(Layer.Depth))
        assertEquals(1L, mode.count(Layer.Grain))
        assertEquals(4L, mode.count(Layer.ThreeD))
        for (layer in Layer.entries) assertEquals(calls.count { it == layer }.toLong(), mode.count(layer))
    }

    @Test fun hostVetoAndUnrequestedBlurNeverInvokeFactoryAtFullAllowance() {
        val screen = mode.enterScreen(false, false, false)
        assertEquals(ObjectView.Still, screen.openObject(liveAllowed = false))
        assertEquals(Transition(0L, false), screen.transition(Transition(0L, false)))
        assertTrue(calls.isEmpty())
    }

    @Test fun declinedAllocationsUseFallbacksAndDoNotInflateCounts() {
        val denied = LiteMode({ Allowance(4) }) {
            calls.add(it)
            false
        }
        val screen = denied.enterScreen(false, false, false)
        assertEquals(Glass.Solid(surface), screen.glass(surface))
        assertEquals(Photo.Flat, screen.photo())
        assertFalse(screen.grain())
        assertEquals(ObjectView.Still, screen.openObject(true))
        assertEquals(Transition(9L, false), screen.transition(Transition(9L, true)))
        assertEquals(listOf(Layer.Blur, Layer.Depth, Layer.Grain, Layer.ThreeD, Layer.Blur), calls)
        for (layer in Layer.entries) assertEquals(0L, denied.count(layer))
    }

    @Test fun failedCreationLeavesCounterUnchanged() {
        val failing = LiteMode({ Allowance(4) }) { error("synthetic failure") }
        assertThrows(IllegalStateException::class.java) { failing.enterScreen(false, false, false).photo() }
        assertEquals(0L, failing.count(Layer.Depth))
    }

    @Test fun backdropTakesOneMinimumWithoutOverflowOrZeroDimensions() {
        val full = mode.enterScreen(false, false, false)
        assertEquals(DecodeSize(1440, 810), full.backdrop(DecodeSize(1920, 1080), 75))
        val lite = mode.enterScreen(true, false, false)
        assertEquals(DecodeSize(960, 540), lite.backdrop(DecodeSize(1920, 1080), 50))
        assertEquals(DecodeSize(480, 270), lite.backdrop(DecodeSize(1920, 1080), 25))
        assertEquals(DecodeSize(1, 3), lite.backdrop(DecodeSize(1, 7), 100))
        assertEquals(DecodeSize(Int.MAX_VALUE / 2, 1), lite.backdrop(DecodeSize(Int.MAX_VALUE, 1), 100))
        assertThrows(IllegalArgumentException::class.java) { DecodeSize(1, 0) }
        for (bad in listOf(0, 101)) {
            assertThrows(IllegalArgumentException::class.java) { lite.backdrop(DecodeSize(1, 1), bad) }
        }
    }
}
