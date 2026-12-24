package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.kernel.AssetId
import studio.script.compiler.bind.CompareIssue
import studio.script.compiler.bind.OverlayChoice
import studio.script.compiler.bind.OverlayImage
import studio.script.compiler.bind.validateOverlay
import studio.script.compiler.bind.validatePick

class CompareBindingTest {
    private val a = AssetId("a")
    private val b = AssetId("b")
    private val regions = setOf("north", "south", "east", "west")
    private val first = OverlayImage(a, WIDTH, HEIGHT, emptySet())
    private val last = OverlayImage(b, WIDTH * SCALE, HEIGHT * SCALE, regions)
    private val images = mapOf(a to first, b to last)
    private val choice = OverlayChoice(a, b, b, regions.map { setOf(b to it) })

    @Test
    fun validationChecksRegionOwnershipDimensionsAndExistence() {
        assertNull(validateOverlay(choice, images))
        assertEquals(CompareIssue.MISSING_IMAGE, validateOverlay(choice, images - a))
        assertEquals(CompareIssue.BIND_COMPARE_WRONG_IMAGE, validateOverlay(choice.copy(tapOn = a), images))
        val stretched = last.copy(width = last.width.inc())
        assertEquals(CompareIssue.BIND_COMPARE_ASPECT, validateOverlay(choice, images + (b to stretched)))
        val missing = choice.copy(options = listOf(setOf(b to "missing")))
        assertEquals(CompareIssue.MISSING_REGION, validateOverlay(missing, images))
        val tooFew = choice.copy(options = choice.options + listOf(choice.options.first()))
        assertEquals(CompareIssue.INSUFFICIENT_REGIONS, validateOverlay(tooFew, images))
    }

    @Test
    fun pickRequiresKnownAndAllowedKinds() {
        val kinds = setOf("file", "pin")
        assertNull(validatePick(kinds.toList(), kinds) { it })
        assertEquals(CompareIssue.DISALLOWED_KIND, validatePick(listOf("other"), kinds) { it })
        assertEquals(CompareIssue.DISALLOWED_KIND, validatePick(listOf("file"), kinds) { null })
    }

    private companion object {
        const val WIDTH = 100_000
        const val HEIGHT = 60_000
        const val SCALE = 2
    }
}
