package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    /**
     * One photo lies in a chat and hangs on a clue. The check reads the block that comes last in the file, the phone the one
     * that comes last in the story: with other places in one of them he touches the right one and misses.
     */
    @Test
    fun onePictureHasOneSetOfPlacesAndOneShape() {
        val tree = firstAnchors.tree
        val between = "\"stage-before\"]\naspect = \"4:3\"\n[[art]]\nat = \"pin(P05)\"\nassets = ["
        val sent = scene.replace(between, "\"stage-before\", ").replace("8:6", "4:3")
        val places = sent.substringAfter("aspect = \"4:3\"\n").substringBefore("[[choice]]")

        fun kept(
            aspect: String,
            places: String,
        ) = "[[art]]\nat = \"pin(P05)\"\nassets = [\"stage-after\"]\naspect = \"$aspect\"\n$places"

        fun faults(text: String) =
            (
                Binder.apply(tree, mapOf(firstAnchors.episode.number to bindingFile(text))).problems -
                    tree.problems.toSet()
            ).map { it.code to it.ref?.line }

        // A wrong comparison may be named as well, at its question. The writer needs the line where the two part.
        fun refused(
            line: Int,
            text: String,
        ) = assertTrue("$line in ${faults(text)}", ProblemCode.BIND_INVALID to line in faults(text))
        val second = sent.lines().size.inc()
        assertEquals(emptyList<Any>(), faults(sent + "\n" + kept("8:6", places)))
        refused(second, sent + "\n" + kept("4:3", ""))
        refused(second, sent + "\n" + kept("4:3", places.replace("0.7", "0.8")))
        refused(second, sent + "\n" + kept("4:5", places))
        val first = kept("4:3", "")
        refused(first.lines().size, first + sent)
    }

    /** What he touches is told by the name of its place, and who hears the page is told its label. Their order says nothing. */
    @Test
    fun aPlaceIsTheSameByItsNameAndItsLabelInAnyOrder() {
        val tree = firstAnchors.tree
        val places = scene.substringAfter("aspect = \"8:6\"\n").substringBefore("[[choice]]")
        val rows = places.trim().split("[[art.regions]]").filter(String::isNotBlank)

        fun kept(rows: List<String>) =
            "[[art]]\nat = \"pin(P06)\"\nassets = [\"stage-after\"]\naspect = \"4:3\"\n" +
                rows.joinToString("") { "[[art.regions]]\n${it.trim()}\n" }

        fun faults(text: String) =
            Binder.apply(tree, mapOf(firstAnchors.episode.number to bindingFile(text))).problems - tree.problems.toSet()
        assertEquals(emptyList<Any>(), faults("$scene\n${kept(rows.reversed())}"))
        val second = ProblemCode.BIND_INVALID to scene.lines().size.inc()
        for (other in listOf("id = \"edge\"", "id = \"side\"\naltLabel = \"The edge\"")) {
            val told =
                faults("$scene\n${kept(rows.map { it.replace("id = \"side\"", other) })}").map {
                    it.code to
                        it.ref?.line
                }
            assertTrue("$other in $told", second in told)
        }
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
