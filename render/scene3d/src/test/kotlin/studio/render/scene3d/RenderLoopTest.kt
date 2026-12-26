package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.render.scene3d.filament.LoadState
import studio.render.scene3d.filament.ModelDriver
import studio.render.scene3d.filament.ModelLoader
import studio.render.scene3d.host.FrameClock
import studio.render.scene3d.host.RenderLoop
import java.util.concurrent.Executor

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
    fun publicationDrawsOnceAndLeavesNoIdleFrame() {
        val driver =
            object : ModelDriver<Unit, Unit> {
                override fun read(id: Unit) = byteArrayOf(ASSET_BYTE)

                override fun create(bytes: ByteArray) = Unit

                override fun startResources(asset: Unit) = Unit

                override fun updateResources(asset: Unit) = 1f

                override fun publishAndFrame(asset: Unit) = Unit

                override fun destroy(asset: Unit) = Unit
            }
        val direct = Executor { it.run() }
        val draws = mutableListOf<Long>()
        var publishedAt: Long? = null
        lateinit var source: ModelLoader<Unit, Unit>
        val loop =
            RenderLoop(clock) { time ->
                if (source.pump()) draws += time
                false
            }
        source =
            ModelLoader(direct, direct, driver, loop::invalidate) {
                if (it is LoadState.Ready) publishedAt = nanos
            }
        loop.visible(true)
        source.load(Unit)
        repeat(THREE_SECONDS) { tick() }
        assertEquals(listOf(requireNotNull(publishedAt)), draws)
        assertNull(callback)
        source.close()
        loop.close()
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
        const val ASSET_BYTE: Byte = 1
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
