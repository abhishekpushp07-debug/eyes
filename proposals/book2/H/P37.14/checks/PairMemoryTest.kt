package studio.apps.evidence

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.ObjectPair.*
import studio.benchmark.ObjectsBenchmark
import studio.benchmark.ObjectsBenchmark.Frame
import studio.benchmark.ObjectsBenchmark.Heat
import studio.benchmark.ObjectsBenchmark.Memory
import studio.benchmark.ObjectsBenchmark.Switch
import studio.render.scene3d.api.ViewPose

/** Isolated synthetic replay. The evidence module has no benchmark dependency. */
class PairMemoryTest {
    @Test fun oneAndPairShareOneBaselineAndNeitherIncludesTheStagingReservation() {
        val baseline = 2_000_000L
        var shared = 109_999_926L
        var secondReady = false
        val slots = BufferViewer({ shared }, { side, _ ->
            if (side == Side.Lower && !secondReady) null else Growth(32, 9)
        }) { _, _, _, _ -> true }
        fun sample() = baseline + checkNotNull(slots.measure()?.retainedBytes)
        val pose = ViewPose(0f, 0f, 1f, null, 0f, 0f)
        val item = Item("a", 1.0, pose, listOf(Still("s", pose)), 32)
        val (one, pair) = ObjectPair(item, item.copy(asset = "b"), Tier.Reference, slots).use { viewer ->
            assertEquals(listOf(true, false), viewer.frames(400.0).map { it.live })
            val one = sample()
            secondReady = true
            assertEquals(listOf(true, true), viewer.frames(400.0).map { it.live })
            one to sample()
        }
        shared = 0
        val second = 1_000_000_000L
        val trace = ObjectsBenchmark.reduce(
            List(10) { Switch(it * second, it * second, it * second + 1) },
            5 * second, 10 * second, 600 * second,
            (1..10).asSequence().map { Frame(it * 60 * second, 1) },
            List(10) { Heat((it + 1) * 60 * second, 0) },
            baseline, Memory(one, pair, sample()),
        )
        assertEquals(Memory(109_999_958, 109_999_990, 0), trace.added)
    }
}
