package studio.surfaces.paper

import org.junit.Test
import studio.script.model.story.TornEdge
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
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
    fun aPieceShovedToTheEndOrTurnedFarStillStopsAtTheOther() {
        val deep = TornEdge(TornEdge.Side.TOP, List(33) { if (it % 8 < 4) 0.24 else -0.24 })
        for ((loose, fit) in listOf(deep, TornEdge(TornEdge.Side.TOP, tear(4))).map { it to TornFit(held, it) }) {
            for (slip in listOf(-0.9f, -0.52f, 0.52f, 0.9f)) {
                for (lean in listOf(-60f, 0f, 60f)) {
                    val pose = fit.moved(TornPose(slip, 0.2f, lean), away = -1f)
                    val touch = assertNotNull(held.touch(loose, pose.slip.toDouble(), pose.lean.toDouble()), "$pose")
                    assertEquals(touch.rest.toFloat(), pose.away, 1e-6f)
                    assertTrue(fit.lies(pose) && fit.light(pose) != TornLight.NONE)
                }
            }
        }
        val sameSide = TornFit(held, held)
        assertFalse(sameSide.lies(sameSide.moved(TornPose.DROPPED, away = -1f)))
    }

    @Test
    fun aStrangerThatIsLetGoStillLiesBesideTheOther() {
        for (loose in (2..9).map { TornEdge(TornEdge.Side.TOP, tear(it)) }) {
            val fit = TornFit(held, loose)
            for (start in starts) {
                val pose = fit.released(fit.moved(start), REACH)
                val touch = assertNotNull(held.touch(loose, pose.slip.toDouble(), pose.lean.toDouble()))
                assertTrue(pose.away >= touch.rest.toFloat() - 1e-6f, "$pose")
            }
        }
    }

    @Test
    fun aPieceThatIsLetGoTurnsUntilItSits() {
        val loose = TornEdge(TornEdge.Side.TOP, tear(1).mapIndexed { at, it -> it - at * 0.002 })
        val fit = TornFit(held, loose)
        val pose = fit.released(fit.moved(TornPose(0f, 0f, -10f)), REACH)
        val (before, after) =
            listOf(TornPose(0f, 0f, -10f), pose).map {
                assertNotNull(held.touch(loose, it.slip.toDouble(), it.lean.toDouble())).gap
            }
        assertTrue(after < before / 2, "$before $after")
    }

    @Test
    fun aClosedSheetStaysClosedUntilItIsMoved() {
        val nearly = TornFit(held, TornEdge(TornEdge.Side.TOP, tear(1).mapIndexed { at, it -> it - at % 2 * 0.004 }))
        assertTrue(nearly.closed(nearly.moved(nearly.laid())))
        assertFalse(nearly.closed(nearly.moved(nearly.laid(), away = 0.05f)))
    }

    @Test
    fun oneActionLaysAnyPieceWithoutADrag() {
        assertFalse(half.lies(half.moved(TornPose.DROPPED)))
        assertTrue(half.closed(half.laid()))
        assertTrue(strangers.none { it.closed(it.laid()) } && strangers.all { it.lies(it.laid()) })
    }

    /** In the hand it may be over the other one. There it is not against the tear, and nobody can hand it in. */
    @Test
    fun aPieceOverTheOtherDoesNotLieAgainstIt() {
        for (fit in strangers + half) {
            assertTrue(fit.lies(fit.laid()))
            assertFalse(fit.lies(fit.laid().copy(away = -0.3f)))
        }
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
