package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.DocBindingV2
import studio.script.compiler.bind.ScanBinding
import studio.script.compiler.bind.ScanBinding.Bound
import studio.script.compiler.bind.ScanBinding.Brief
import studio.script.compiler.bind.ScanBinding.Photo
import studio.script.compiler.bind.ScanBinding.Line
import studio.script.compiler.bind.ScanBinding.Rect
import studio.script.compiler.check.Transcription.Episode
import studio.script.compiler.check.Transcription.Pin
import studio.script.compiler.check.Transcription.Level

class ScanBindingTest {
    private val photo = Photo(2048, 1, 450_000, true)
    private val lines = (0..3).map { Line("w$it", Rect(0.0, it / 4.0, 1.0, (it + 1) / 4.0)) }
    private val description = "“w0 w1 w2 w3”"

    private fun bind(
        input: List<Line> = lines,
        asset: Photo? = photo,
        release: Boolean = true,
        fallback: String = "typed",
    ) = ScanBinding.bind(
        "f", "img", asset?.let { mapOf("img" to it) }.orEmpty(), fallback,
        mapOf("typed" to DocBindingV2.Template()), input,
        Episode("e", listOf(Pin("p", description, "f")), emptyList()), "p", release, "ink",
    )

    @Test fun fourRegionsAndBrief() {
        val scan = bind() as Bound
        assertEquals(lines.map { it.words }, scan.fallback.indexedLines().map { it.text })
        assertEquals(lines.map { it.region }, scan.regions)
        assertEquals(Brief("img", description, "ink"), scan.brief)
        assertTrue(scan.warnings.isEmpty())
    }

    @Test fun invalidBoundsAndNonFinite() {
        for (left in listOf(-0.1, 1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            val bad = lines.toMutableList()
            bad[2] = Line("w2", Rect(left, 0.5, 1.0, 0.75))
            assertEquals(ScanBinding.Error("BIND_REGION_BOUNDS", 3), bind(bad))
        }
    }

    @Test fun owedRegionsOnlyInDevelopment() {
        val textOnly = lines.map { it.copy(region = null) }
        val dev = bind(textOnly, release = false) as Bound
        assertEquals(listOf("regions owed"), dev.warnings)
        assertEquals((bind() as Bound).fallback, dev.fallback)
        assertEquals(ScanBinding.Error("BIND_SCAN_INCOMPLETE"), bind(textOnly))
        assertEquals(ScanBinding.Error("BIND_REGION_PARTIAL"), bind(textOnly.take(1) + lines.drop(1), release = false))
    }

    @Test fun rejectInvertedOrderAndExcessOverlap() {
        assertEquals(ScanBinding.Error("BIND_REGION_ORDER", 2), bind(lines.reversed()))
        fun adjusted(start: Double) = lines.take(1) + Line("w1", Rect(0.0, start, 1.0, 0.5)) + lines.drop(2)
        assertTrue(bind(adjusted(0.2)) is Bound)
        assertEquals(ScanBinding.Error("BIND_REGION_OVERLAP", 2), bind(adjusted(0.19999)))
    }

    @Test fun equalRowCentersUseHorizontalOrder() {
        val pair = listOf(Line("w0", Rect(0.0, 0.2, 0.4, 0.4)), Line("w1", Rect(0.5, 0.1, 1.0, 0.5)))
        assertTrue(bind(pair + lines.drop(2)) is Bound)
        assertEquals(ScanBinding.Error("BIND_REGION_ORDER", 2), bind(pair.reversed() + lines.drop(2)))
    }

    @Test fun limitsAndMissingImage() {
        for (bad in listOf(photo.copy(bytes = 450_001), photo.copy(height = 2049), photo.copy(webP = false))) {
            assertEquals(ScanBinding.Error("BIND_SCAN_PHOTO"), bind(asset = bad, release = false))
        }
        assertEquals(listOf("picture owed"), (bind(asset = null, release = false) as Bound).warnings)
        assertEquals(ScanBinding.Error("BIND_SCAN_INCOMPLETE"), bind(asset = null))
    }

    @Test fun transcriptionAndFallbackCannotBeBypassed() {
        fun changed(text: String) = listOf(lines.first().copy(words = text)) + lines.drop(1)
        assertEquals(ScanBinding.Error("BIND_SCAN_WORDS", 1), bind(changed("  ")))
        assertEquals("BIND_DOC_TEMPLATE", (bind(fallback = "unknown") as ScanBinding.Error).code)
        assertEquals(Level.WARNING, (bind(changed("extra"), release = false) as Bound).report.level)
        assertEquals(Level.ERROR, (bind(changed("extra")) as ScanBinding.Error).row?.level)
    }
}
