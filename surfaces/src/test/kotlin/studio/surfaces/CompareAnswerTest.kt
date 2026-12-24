package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.surfaces.compare.CompareAnswer
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform
import studio.surfaces.compare.places
import studio.testkit.Fixtures

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class CompareAnswerTest {
    @Test
    fun everyMiniRegionWaitsForExplicitConfirmationAndTheOutsideMissNeverSubmits() {
        val bytes = Fixtures.bytes("build/titles/mini/s1/e01.pack")
        val pack = checkNotNull(PackCodec.V1.decode(bytes).getOrNull())
        val compare = pack.interactions.single { it.tool == "compare" }
        val targets = compare.options.flatMap { it.targets }.filterIsInstance<Target.Hotspot>()
        val places = pack.direction.values.flatMap { it.places() }
        check(targets.isNotEmpty() && targets.size == places.size)
        val asset = targets.map { it.asset }.distinct().single()
        val answer =
            CompareAnswer(asset) { image, point ->
                places.singleOrNull { it.contains(point) }?.let { Target.Hotspot(image, it.id) }
            }
        val sent = mutableListOf<Target.Hotspot>()
        val origin = ImagePoint(ZERO, ZERO)
        val pose = SharedTransform(ONE, origin)
        for (target in targets) {
            val center = places.single { it.id == target.region }.center
            val before = sent.size
            answer.place(center, pose)
            val previous = checkNotNull(answer.selection.value)
            answer.place(center, pose)
            assertFalse(answer.confirm(previous, sent::add) { error("Stale tap recorded a miss") })
            assertEquals(before, sent.size)
            assertTrue(
                answer.confirm(checkNotNull(answer.selection.value), sent::add) { error("Inside region missed") },
            )
            assertNull(answer.selection.value)
        }
        assertEquals(targets, sent)
        var missed = false
        answer.place(origin, pose)
        assertTrue(answer.confirm(checkNotNull(answer.ring), sent::add) { missed = true })
        assertTrue(missed)
        assertEquals(targets, sent)
    }

    @Test
    fun repeatedTapsCannotConfirmAndMissSendsNoInput() {
        val origin = ImagePoint(ZERO, ZERO)
        val transform = SharedTransform(ONE, origin)
        val points = List(REGIONS) { ImagePoint(it.inc().toFloat() / REGIONS, ONE) }
        val answer =
            CompareAnswer("later") { asset, point ->
                points.indexOf(point).takeIf { it in points.indices }?.let { asset to it }
            }
        val submitted = mutableListOf<Pair<String, Int>>()
        val misses = mutableListOf<Unit>()
        val miss: () -> Unit = { misses.add(Unit) }
        points.forEachIndexed { i, point ->
            answer.select(point)
            val previous = checkNotNull(answer.ring)
            answer.select(point)
            assertFalse(answer.confirm(previous, submitted::add, miss))
            assertEquals(i, submitted.size)
            assertTrue(answer.confirm(checkNotNull(answer.ring), submitted::add, miss))
        }
        answer.place(origin, transform)
        assertTrue(answer.confirm(checkNotNull(answer.ring), submitted::add, miss))
        assertEquals(points.indices.map { "later" to it }, submitted)
        assertEquals(listOf(Unit), misses)
    }

    private companion object {
        const val REGIONS = 4
        const val ZERO = 0f
        const val ONE = 1f
    }
}
