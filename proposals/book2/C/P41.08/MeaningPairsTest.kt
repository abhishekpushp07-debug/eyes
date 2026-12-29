package studio.ui.kit

import kotlin.math.abs
import studio.ui.kit.color.*

private val tokens = setOf("onSurfaceMedium", "accent", "danger", "pin", "proofRight", "proofWrong", "onSurfaceHigh")

// Independent synthetic observations. The pairs deliberately lose all colour differences.
private fun samples(rgb: Int) = listOf(
    MeaningSample(MeaningPair("delivery", "onSurfaceMedium", "accent"), rgb, rgb),
    MeaningSample(MeaningPair("clockLanes", "accent", "danger"), rgb, rgb),
    MeaningSample(MeaningPair("pinKinds", "pin", "accent"), rgb, rgb),
    MeaningSample(MeaningPair("placement", "proofRight", "proofWrong"), rgb, rgb),
    MeaningSample(MeaningPair("inbox", "onSurfaceHigh", "onSurfaceMedium"), rgb, rgb),
    MeaningSample(MeaningPair("call", "accent", "onSurfaceMedium"), rgb, rgb),
    MeaningSample(MeaningPair("captions", "accent", "onSurfaceHigh"), rgb, rgb)
)

private fun fakeGolden(sample: MeaningSample) = when (sample.pair.site) {
    "delivery" -> "Check" to "DoubleCheck"
    "clockLanes" -> "laneA" to "laneB"
    "pinKinds" -> "Pin" to "PinFilled"
    "placement" -> "Check" to "Close"
    "inbox" -> "unread" to "read"
    "call" -> "live" to "ended"
    "captions" -> "speakerA" to "speakerB"
    else -> null
}?.let { VisibleCues(sample, it) }

private fun lint() {
    val rows = samples(0)
    val first = rows.first()
    fun issues(row: MeaningSample) = MeaningPairs.audit(listOf(row) + rows.drop(1), tokens, ::fakeGolden)
    check(MeaningPairs.audit(rows.drop(1), tokens, ::fakeGolden) == listOf("delivery missing"))
    check(MeaningPairs.audit(rows + first, tokens, ::fakeGolden) == listOf("delivery duplicate"))
    check(MeaningPairs.audit(rows, tokens - "pin", ::fakeGolden) == listOf("pinKinds unknown token"))
    val observed = (tokens - "danger").toMutableSet()
    check(MeaningPairs.audit(rows, observed) {
        observed.add("danger")
        fakeGolden(it)
    } == listOf("clockLanes unknown token"))
    check(issues(first.copy(firstRgb = -1)) == listOf("delivery invalid RGB"))
    check(issues(first.copy(secondRgb = 0x1000000)) == listOf("delivery invalid RGB"))
    val swapped = first.copy(pair = MeaningPair("delivery", "accent", "onSurfaceMedium"))
    check(issues(swapped) == listOf("delivery unlisted pair", "delivery missing"))
    val future = first.copy(pair = first.pair.copy(site = "future"), secondRgb = 0xffffff)
    check(MeaningPairs.audit(rows + future, tokens, ::fakeGolden) == listOf("future unlisted pair"))
}

private fun distanceChecks() {
    // Reference values computed separately through linear RGB -> XYZ D65 -> LMS -> Oklab.
    val vectors = listOf(
        Triple(0xff0000, 0x00ff00, listOf(0.44086108, 0.22215467, 0.47301328)),
        Triple(0x234567, 0x8a70f1, listOf(0.26348263, 0.26422417, 0.24636134)),
        Triple(0x010903, 0x1f2021, listOf(0.11370793, 0.11847407, 0.11991998))
    )
    for ((first, second, expected) in vectors) {
        for (vision in Vision.entries) {
            check(abs(vision.distance(first, second) - expected[vision.ordinal]) < 1e-6)
            check(vision.distance(first, second) == vision.distance(second, first))
        }
    }
    val rows = samples(0)
    fun issues(first: Int, second: Int): List<String> {
        val attempt = rows.first().copy(firstRgb = first, secondRgb = second)
        return MeaningPairs.audit(listOf(attempt) + rows.drop(1), tokens) {
            if (it == attempt) null else fakeGolden(it)
        }
    }
    check(issues(0xff0000, 0x00ff00) == listOf("delivery Deutan"))
    check(issues(0x234567, 0x8a70f1) == listOf("delivery Tritan"))
    check(issues(0, 0x212121) == Vision.entries.map { "delivery ${it.name}" })
    check(issues(0, 0x222222).isEmpty())
}

fun main() {
    for (dark in listOf(false, true)) for (raised in listOf(false, true)) {
        val palette = readingPalette(dark, raised)
        val rows = samples(palette.text)
        check(MeaningPairs.audit(rows, tokens, ::fakeGolden).isEmpty())
        val reviewed = rows.associateWith(::fakeGolden)
        val refreshed = rows.map { it.copy() }
        check(MeaningPairs.audit(refreshed, tokens, reviewed::get).size == 21)
        check(MeaningPairs.audit(refreshed, tokens, ::fakeGolden).isEmpty())
        check(MeaningPairs.audit(rows, tokens).size == 21)
        check(MeaningPairs.audit(rows, tokens) { VisibleCues(it, "Check" to "Check") }.size == 21)
        check(MeaningPairs.audit(rows, tokens) { VisibleCues(it, "DoubleCheck" to "Check") }.size == 21)
        check(MeaningPairs.audit(rows.map { it.copy(secondRgb = palette.surface) }, tokens).isEmpty())
    }
    lint()
    distanceChecks()
    println("7 synthetic pairs x 4 palettes, 3 simulations, 28 stale reviews refused, 9 references passed")
}
