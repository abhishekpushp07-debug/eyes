package studio.ui.phone

import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.kernel.PlaceId
import studio.script.model.Grade
import studio.script.model.PlaceDef
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceCanvas
import studio.ui.phone.scene.PlaceSceneLayer

internal class PlaceBackdropTest {
    private val art = AssetId("art")
    private val depth = AssetId("depth")
    private val hall = PlaceDef(PlaceId("hall"), "Hall", art, depth)

    @Test fun blackWhiteAndOneBrightPixelStayReadableInEveryGrade() {
        for (grade in Grade.entries) {
            val place = PlaceDef(hall.id, hall.name, art, depth, grade = grade)
            val dark = PlaceBackdrop(place, art, intArrayOf(BLACK))
            val white = PlaceBackdrop(place, art, intArrayOf(WHITE))
            val mixed = IntArray(4096) { BLACK }.apply { this[lastIndex] = WHITE }
            val bright = PlaceBackdrop(place, art, mixed)
            mixed.fill(BLACK)
            assertEquals(white.imageScrim, bright.imageScrim)
            assertTrue(dark.imageScrim < white.imageScrim)
            for ((backdrop, luminance) in listOf(dark to 0.0, white to 1.0, bright to 1.0)) {
                val wash = backdrop.palette.wash
                val tint = (wash ushr 24) / 255.0
                val background = luminance * (1 - tint) + brightness(wash) * tint
                assertContrast(background, backdrop.imageScrim)
                assertContrast(brightness(backdrop.palette.top), backdrop.flatScrim)
                assertContrast(brightness(backdrop.palette.bottom), backdrop.flatScrim)
            }
        }
    }

    @Test fun sheddingOnlyRemovesDepthAndAnUnavailableMapStaysFlat() {
        val layer = PlaceSceneLayer(PlaceBackdrop(hall, art, intArrayOf(WHITE)))
        val canvas = RecordingCanvas()
        layer.draw(canvas, depth, true)
        assertEquals(listOf("art/depth", "wash", "vignette", "scrim"), canvas.steps)
        val before = canvas.effects.toList()
        for ((map, allowed) in listOf(depth to false, null to true, art to true)) {
            val flat = RecordingCanvas()
            layer.draw(flat, map, allowed)
            assertEquals(listOf("art/null", "wash", "vignette", "scrim"), flat.steps)
            assertEquals(before, flat.effects)
        }
        assertNull(PlaceBackdrop(PlaceDef(hall.id, hall.name, art), art, intArrayOf(WHITE)).depthMap(depth, true))
    }

    @Test fun depthRefusalRetriesTheSamePictureFlatBeforeUsingAPlaceholder() {
        val layer = PlaceSceneLayer(PlaceBackdrop(hall, art, intArrayOf(WHITE)))
        val flat = RecordingCanvas()
        layer.draw(flat, depth, false)
        assertEquals(listOf<Pair<AssetId, AssetId?>>(art to null), flat.attempts)
        val refused = RecordingCanvas(acceptDepth = false)
        layer.draw(refused, depth, true)
        assertEquals(listOf(art to depth, art to null), refused.attempts)
        assertEquals(flat.steps, refused.steps)
        assertEquals(flat.effects, refused.effects)
        val lost = RecordingCanvas(accept = false)
        layer.draw(lost, depth, true)
        assertEquals(refused.attempts, lost.attempts)
        assertEquals(listOf("Hall", "vignette", "scrim"), lost.steps)
        assertEquals(layer.backdrop.flatScrim, lost.effects.last())
    }

    @Test fun lostOrMismatchedArtAlwaysDrawsTheNamedPlaceholder() {
        val grades = mutableSetOf<Pair<Int, Int>>()
        for (grade in Grade.entries) {
            val place = PlaceDef(hall.id, hall.name, art, depth, grade = grade)
            for (backdrop in listOf(
                PlaceBackdrop(place),
                PlaceBackdrop(place, art, intArrayOf()),
                PlaceBackdrop(place, depth, intArrayOf(WHITE)),
                PlaceBackdrop(place, art, intArrayOf(WHITE)),
            )) {
                val canvas = RecordingCanvas(accept = false)
                PlaceSceneLayer(backdrop).draw(canvas, depth, true)
                assertEquals(listOf("Hall", "vignette", "scrim"), canvas.steps)
                assertEquals(backdrop.flatScrim, canvas.effects.last())
                grades += canvas.effects[0] to canvas.effects[1]
            }
        }
        assertEquals(4, grades.size)
    }

    private fun assertContrast(background: Double, alpha: Int) {
        assertTrue(alpha in 0..255)
        assertTrue(1.05 / (0.05 + background * (1 - alpha / 255.0)) >= 4.5)
    }

    private fun brightness(rgb: Int): Double {
        fun channel(bits: Int): Double {
            val value = (rgb ushr bits and 255) / 255.0
            return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private class RecordingCanvas(
        private val accept: Boolean = true,
        private val acceptDepth: Boolean = true,
    ) : PlaceCanvas {
        val attempts = mutableListOf<Pair<AssetId, AssetId?>>()
        val steps = mutableListOf<String>()
        val effects = mutableListOf<Int>()
        override fun fillCrop(image: AssetId, depth: AssetId?): Boolean {
            attempts += image to depth
            if (!accept || (depth != null && !acceptDepth)) return false
            steps += "$image/$depth"
            return true
        }

        override fun wash(argb: Int) {
            steps += "wash"
            effects += argb
        }

        override fun gradient(top: Int, bottom: Int, name: String) {
            steps += name
            effects += top
            effects += bottom
        }

        override fun vignette(clearFraction: Float, edgeAlpha: Float) {
            assertEquals(0.7f, clearFraction)
            assertTrue(edgeAlpha in 0.01f..0.38f)
            steps += "vignette"
        }

        override fun narrationScrim(topFraction: Float, blackAlpha: Int) {
            assertEquals(1f / 3f, topFraction)
            steps += "scrim"
            effects += blackAlpha
        }
    }

    private companion object {
        const val WHITE = -1
        const val BLACK = -16777216
    }
}
