package studio.apps.evidence

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.ObjectPair.*
import studio.render.scene3d.api.ViewPose

internal class ObjectPairTest {
    private val pose = ViewPose(0f, 0f, 1f, "s", 20f, 10f)
    private val upper = Item("a", 0.10, pose, listOf(Still("a0", pose)), 50L shl 20)
    private val lower = Item("b", 0.05, pose.copy(yaw = 30f, pitch = 10f, lightAzimuth = 5f), listOf(
        Still("wrong", pose.copy(state = "x")), Still("b0", pose.copy(yaw = 359f)), Still("b1", pose.copy(yaw = 30f)),
    ), 50L shl 20)

    private fun pair(tier: Tier = Tier.Reference, bytes: Long = 0L) = ObjectPair(upper, lower, tier, bytes)
    private fun ObjectPair.live() = frames(400.0).map { it.live }

    @Test fun linkedOrbitAndSharedPitchStop() {
        val p = pair()
        p.orbit(Side.Lower, 15f, 100f)
        assertEquals(listOf(15f, 45f), p.frames(400.0).map { it.pose.yaw })
        assertEquals(listOf(80f, 90f), p.frames(400.0).map { it.pose.pitch })
    }

    @Test fun independentOrbitSharedLightAndScale() {
        val p = pair()
        p.linked = false
        p.orbit(Side.Upper, 20f, -8f)
        p.light(10f, -5f)
        val frames = p.frames(400.0)
        assertEquals(listOf(20f, 30f), frames.map { it.pose.yaw })
        assertEquals(listOf(-8f, 10f), frames.map { it.pose.pitch })
        assertTrue(frames.all { it.pose.lightAzimuth == 10f && it.pose.lightElevation == -5f })
        assertEquals(listOf(400.0, 200.0), frames.map { it.spanPx })
    }

    @Test fun tierArrangementsAndTouch() {
        assertEquals(listOf(true, true), pair().live())
        assertEquals(listOf(false, false), pair(Tier.Floor).live())
        val p = pair(Tier.Mid)
        assertEquals(listOf(true, false), p.live())
        p.touch(Side.Lower)
        assertEquals(listOf(false, true), p.live())
        p.touch(Side.Upper)
        assertEquals(listOf(true, false), p.live())
    }

    @Test fun pickUsesDisplayedLowerStillThenSwaps() {
        val p = pair(Tier.Mid)
        val events = mutableListOf<String>()
        p.pick(Side.Lower, 400.0, {
            events.add("hit/${it.still}")
            "h"
        }) { asset, id ->
            events.add("$asset/$id")
        }
        assertEquals(listOf("hit/b1", "b/h"), events)
        assertEquals(listOf(false, true), p.live())
    }

    @Test fun noFallbackForDifferentStateAndNoSubmissionOnMiss() {
        val p = ObjectPair(upper, lower.copy(pose = pose.copy(state = null)), Tier.Floor, 0)
        p.pick(Side.Lower, 400.0, { error("no matching still") }) { _, _ -> fail() }
        p.pick(Side.Upper, 400.0, { null }) { _, _ -> fail() }
    }

    @Test fun linkedStillFollowsOrbitAcrossZero() {
        val p = pair(Tier.Mid)
        p.orbit(Side.Upper, -30f, -10f)
        assertEquals("b0", p.frames(400.0).last().still)
    }

    @Test fun strictBudgetCountsSharedBaselineAndPrefersTouchedSide() {
        val free = 10L shl 20
        assertEquals(listOf(true, true), pair(bytes = free - 1).live())
        val p = pair(bytes = free)
        assertEquals(listOf(true, false), p.live())
        p.touch(Side.Lower)
        assertEquals(listOf(false, true), p.live())
        assertEquals(listOf(true, false), pair(bytes = free + 1).live())
    }

    @Test fun invalidSizesNeverWrapIntoAdmission() {
        for (bad in listOf(Long.MIN_VALUE, -1L, 0L, Long.MAX_VALUE, null)) {
            val p = ObjectPair(upper.copy(liveBytes = bad), lower, Tier.Reference, 0)
            assertEquals(listOf(false, true), p.live())
        }
        assertEquals(listOf(false, false), pair(bytes = Long.MIN_VALUE).live())
    }

    @Test fun malformedPosesAndZeroWidthAreNotPickable() {
        val p = ObjectPair(upper.copy(pose = pose.copy(pitch = 100f)),
            lower.copy(pose = pose.copy(pitch = -100f)), Tier.Reference, 0)
        p.orbit(Side.Lower, 1f, 1f)
        assertEquals(listOf(false, false), p.live())
        p.pick(Side.Lower, 400.0, { error("bad pose") }) { _, _ -> fail() }
        pair().pick(Side.Upper, 0.0, { error("zero span") }) { _, _ -> fail() }
    }
}
