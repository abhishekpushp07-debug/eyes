package studio.sim.moves

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target

class ClipMovesTest {
    private val id = AssetId("sample")
    private val dot = RegionId("dot")

    private fun exact(targets: List<Target>, count: Int = 100, seed: Int = 1) =
        ClipMoves.plan(targets, count, seed, { listOf(dot) }) { targets.indexOf(it).takeIf { i -> i >= 0 } }

    @Test fun exactCeilingAndNoSilentTruncation() {
        val all = List(22) { Moment(id, it) }
        val plan = checkNotNull(exact(all.take(21)))
        assertEquals(24, plan.size)
        assertEquals(24, plan.distinct().size)
        assertEquals(all.take(21), plan.take(21))
        assertTrue(plan.drop(21).all { it is Moment && it.frame in 21..99 })
        assertNull(exact(all))
        assertNull(exact(emptyList()))
    }

    @Test fun repeatableButSensitiveToSeed() {
        val bound = listOf(Moment(id, 8))
        val first = checkNotNull(exact(bound, seed = Int.MIN_VALUE))
        assertEquals(first, exact(bound, seed = Int.MIN_VALUE))
        assertNotEquals(first, exact(bound, seed = Int.MAX_VALUE))
    }

    @Test fun declineImpossibleOrInconsistentCoverage() {
        val at = Moment(id, 1)
        assertNull(exact(listOf(at), 3))
        assertNull(exact(listOf(at, at)))
        assertNull(exact(listOf(at, Stretch(id, 1, 2))))
        assertNull(exact(listOf(at, Moment(AssetId("other"), 2))))
        assertNull(exact(listOf(Stretch(id, 2, 1))))
        assertNull(exact(listOf(RegionAt(id, 2, RegionId("absent")))))
        assertNull(exact(listOf(Moment(id, 100))))
        assertNull(ClipMoves.plan(listOf(at), 100, 0) { 0 })
    }

    @Test fun missesRespectVisibilityEvenWithDuplicatePoints() {
        fun visible(frame: Int) = if (frame in 3..6) listOf(dot, dot) else emptyList()
        val at = RegionAt(id, 4, dot)
        val result = ClipMoves.plan(listOf(at), 100, 12, ::visible) { if (it == at) 0 else null }
        assertEquals((3..6).map { RegionAt(id, it, dot) }.toSet(), checkNotNull(result).toSet())
    }
}
