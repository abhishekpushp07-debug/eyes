package studio.surfaces.paper

import org.junit.Test
import studio.script.model.story.TornEdge
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic tears and poses.
internal class TornPoseTest {
    private val held = TornEdge(TornEdge.Side.BOTTOM, tear(1))
    private val half = TornFit(held, TornEdge(TornEdge.Side.TOP, tear(1)))
    private val strangers = (2..9).map { TornFit(held, TornEdge(TornEdge.Side.TOP, tear(it))) }
    private val starts =
        listOf(-0.02f, 0f, 0.015f).flatMap { slip ->
            listOf(-20f, 0f, 2.5f).flatMap { lean -> listOf(0f, 0.01f).map { TornPose(slip, it, lean) } }
        }

    @Test
    fun theTrueHalfClosesFromEveryStartWithinReach() {
        for (start in starts) {
            val pose = half.released(half.moved(start), REACH)
            assertTrue(half.closed(pose), "$start")
            assertEquals(TornLight.NONE, half.light(pose))
        }
        assertFalse(half.closed(half.released(half.moved(TornPose(0.2f, 0f, 0f)), REACH)))
        assertFalse(half.closed(half.released(half.moved(TornPose(0f, 0f, 40f)), REACH)))
    }

    @Test
    fun aStrangerLiesAgainstTheTearAndLetsLightThrough() {
        for (fit in strangers) {
            for (start in starts + TornPose.CLOSED) {
                val pose = fit.released(fit.moved(start), REACH)
                assertFalse(fit.closed(pose))
                assertTrue(fit.lies(pose))
                assertTrue(fit.light(pose) != TornLight.NONE)
            }
        }
    }

    @Test
    fun paperNeverPassesThroughPaper() {
        var pose = TornPose.DROPPED
        repeat(40) {
            pose = half.moved(pose, slip = 0.01f * sin(it.toFloat()), away = -0.03f, lean = 2f * sin(it * 0.7f))
            val touch = held.touch(TornEdge(TornEdge.Side.TOP, tear(1)), pose.slip.toDouble(), pose.lean.toDouble())
            assertTrue(pose.away >= (touch?.rest ?: 0.0).toFloat() - 1e-6f)
        }
        assertTrue(half.lies(pose))
    }

    @Test
    fun oneActionLaysAnyPieceWithoutADrag() {
        assertFalse(half.lies(half.moved(TornPose.DROPPED)))
        assertTrue(half.closed(half.laid()))
        assertTrue(strangers.none { it.closed(it.laid()) } && strangers.all { it.lies(it.laid()) })
    }

    @Test
    fun theLightIsNamedWhereItIsWidest() {
        val wide = TornEdge(TornEdge.Side.TOP, List(33) { if (it > 22) 0.05 else 0.0 })
        val flat = TornEdge(TornEdge.Side.BOTTOM, List(33) { 0.0 })
        val fit = TornFit(flat, wide)
        assertEquals(TornLight.END, fit.light(fit.laid()))
    }

    private fun tear(seed: Int): List<Double> =
        List(33) { 0.03 * sin(it / (3.0 + seed)) + 0.02 * sin(it * (1.7 + seed)) }

    private companion object {
        const val REACH = 0.025f
    }
}
