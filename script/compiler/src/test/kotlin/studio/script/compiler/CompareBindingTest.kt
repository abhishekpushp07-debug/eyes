package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.ProblemCode
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.CompareIssue
import studio.script.compiler.bind.OverlayChoice
import studio.script.compiler.bind.OverlayImage
import studio.script.compiler.bind.validateOverlay
import studio.script.compiler.bind.validatePick
import studio.script.model.ir.Target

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

    @Test
    fun stageRegionsBindToTheLaterImageThroughTheChoiceParser() {
        val tree = firstAnchors.tree

        fun bind(text: String) = Binder.apply(tree, mapOf(firstAnchors.episode.number to bindingFile(text)))
        val valid = bind(scene)
        assertEquals(tree.problems, valid.problems)
        val targets =
            valid.episodes
                .first()
                .bindings.overrides.targets.values
                .flatten()
        val image = AssetId("stage-after")
        assertEquals(listOf("side", "place", "string", "tray").map { Target.Hotspot(image, it) }, targets)
        val wrong = bind(scene.replace("hotspot(stage-after, side)", "hotspot(stage-before, side)"))
        assertEquals(ProblemCode.BIND_COMPARE_WRONG_IMAGE, wrong.problems.last().code)
        assertEquals(ProblemCode.BIND_COMPARE_ASPECT, bind(scene.replace("8:6", "8:7")).problems.last().code)
    }

    private companion object {
        val scene =
            """
            [[art]]
            at = "pin(P04)"
            assets = ["stage-before"]
            aspect = "4:3"
            [[art]]
            at = "pin(P05)"
            assets = ["stage-after"]
            aspect = "8:6"
            [[art.regions]]
            id = "side"
            coords = [0.1, 0.1, 0.1, 0.1]
            [[art.regions]]
            id = "place"
            coords = [0.3, 0.1, 0.1, 0.1]
            [[art.regions]]
            id = "string"
            coords = [0.5, 0.1, 0.1, 0.1]
            [[art.regions]]
            id = "tray"
            coords = [0.7, 0.1, 0.1, 0.1]
            [[choice]]
            at = "COMPARE"
            tool = "compare"
            form = "overlay"
            earlier = "stage-before"
            later = "stage-after"
            tapOn = "stage-after"
            [[choice.option]]
            at = "The side"
            targets = ["hotspot(stage-after, side)"]
            [[choice.option]]
            at = "The place"
            targets = ["hotspot(stage-after, place)"]
            [[choice.option]]
            at = "The marigold"
            targets = ["hotspot(stage-after, string)"]
            [[choice.option]]
            at = "The boy"
            targets = ["hotspot(stage-after, tray)"]
            """.trimIndent()

        const val WIDTH = 100_000
        const val HEIGHT = 60_000
        const val SCALE = 2
    }
}
