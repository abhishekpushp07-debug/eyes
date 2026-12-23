package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.render.scene3d.host.FrameClock
import studio.render.scene3d.host.RenderLoop

internal class RenderLoopTest {
    private var callback: ((Long) -> Unit)? = null
    private var nanos = START_NS
    private val clock =
        object : FrameClock {
            override fun post(frame: (Long) -> Unit) {
                check(callback == null)
                callback = frame
            }

            override fun remove(frame: (Long) -> Unit) {
                check(callback === frame)
                callback = null
            }
        }

    private fun tick() {
        nanos += INTERVAL_NS
        val fire = callback
        callback = null
        fire?.invoke(nanos)
    }

    @Test
    fun orbitCoalescesAndIdleDoesNotPoll() {
        var inertia = AT_REST
        val loop = RenderLoop(clock) { inertia-- > AT_REST }
        loop.visible(true)
        repeat(DRAGS) {
            if (it == DRAGS.dec()) inertia = COAST_TICKS
            loop.invalidate()
            loop.invalidate()
            tick()
        }
        repeat(COAST_TICKS) { tick() }
        assertNull(callback)
        repeat(THREE_SECONDS) { tick() }
        assertEquals(DRAGS.toLong() + COAST_TICKS, loop.frames)
    }

    @Test
    fun hiddenWorkDefersAndCloseCancels() {
        val loop = RenderLoop(clock) { true }
        loop.visible(true)
        loop.invalidate()
        loop.visible(false)
        loop.invalidate()
        tick()
        assertEquals(NO_DRAW, loop.frames)
        loop.visible(true)
        tick()
        loop.close()
        loop.invalidate()
        tick()
        assertNull(callback)
        assertEquals(FIRST_DRAW, loop.frames)
    }

    @Test
    fun invalidatingDuringDrawIsPreserved() {
        lateinit var loop: RenderLoop
        loop =
            RenderLoop(clock) {
                if (loop.frames == NO_DRAW) loop.invalidate()
                false
            }
        loop.invalidate()
        loop.visible(true)
        tick()
        tick()
        assertEquals(SECOND_DRAW, loop.frames)
        assertNull(callback)
    }

    private companion object {
        const val START_NS = 0L
        const val INTERVAL_NS = 16_666_667L
        const val AT_REST = 0
        const val DRAGS = 10
        const val COAST_TICKS = 12
        const val THREE_SECONDS = 180
        const val NO_DRAW = 0L
        const val FIRST_DRAW = 1L
        const val SECOND_DRAW = 2L
    }
}
