package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import studio.kernel.AssetId
import studio.script.model.CanonicalJson
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic sheets.
internal class PaperTableTest {
    private val box = PaperBox(0.1, 0.2, 0.3, 0.1)
    private val first = AssetId("first")

    private fun trait(
        id: String,
        value: String,
    ) = PaperFeature(id, "The $id", "A plain description", value, listOf(box))

    @Test
    fun aFullSheetSurvivesTheTableAndComparesOnlyWhatBothSheetsShow() {
        val stills = PaperLight.entries.associateWith { AssetId("lit-${it.name.lowercase()}") }
        val sheet =
            PaperSheet(
                features = listOf(trait("tail", "loop"), trait("bar", "high"), trait("slant", "right")),
                machine = TypeHabits(sinks = "e", numbers = "1)"),
                relief = PaperRelief(AssetId("dents"), stills, listOf(PaperDent("sum", "Forty", box))),
                layers = PaperLayers(listOf(PaperLayer("mark", PaperLayer.Kind.WATERMARK, first, "A crown", box))),
                torn = TornEdge(TornEdge.Side.TOP, tear(1)),
                folds = PaperFolds(listOf(0.33, 0.66)),
            )
        val record = Json.parseToJsonElement(CanonicalJson.encode(PaperSheet.serializer(), sheet).decodeToString())
        assertEquals(mapOf(first to sheet), PaperTable.read(JsonObject(mapOf("first" to record))))

        val other = PaperSheet(features = listOf(trait("tail", "open"), trait("bar", "high"), trait("dot", "ring")))
        assertEquals(mapOf("tail" to false, "bar" to true), sheet.shared(other))
        assertEquals(sheet.shared(other), other.shared(sheet))
        assertEquals(
            setOf(false),
            sheet
                .shared(
                    PaperSheet(machine = TypeHabits(margin = 17, leading = 150, afterStop = 2, sinks = "a")),
                ).values
                .toSet(),
        )
    }

    @Test
    fun aRecordThatContradictsItselfIsLeftOutAndNamesItsPart() {
        val twice = PaperSheet(features = listOf(trait("tail", "loop"), trait("tail", "open")))
        assertEquals(PaperSheet.Part.FEATURES, twice.fault())
        assertEquals(PaperSheet.Part.MACHINE, PaperSheet(machine = TypeHabits(sinks = "th")).fault())
        assertEquals(PaperSheet.Part.FOLDS, PaperSheet(folds = PaperFolds(listOf(0.6, 0.3))).fault())
        assertEquals(PaperSheet.Part.TORN, PaperSheet(torn = TornEdge(TornEdge.Side.TOP, listOf(0.1, 0.2))).fault())
        val table = Json.parseToJsonElement("""{"first":{"envelope":true},"second":{"envelop":true},"third":7}""")
        assertEquals(setOf(first), PaperTable.read(table.jsonObject).keys)
        assertEquals(emptyMap(), PaperTable.read(null))
    }

    @Test
    fun aLowLampShowsTheSameDentsInEveryTier() {
        val stills = PaperLight.entries.associateWith { AssetId("lit") }
        val everywhere = PaperDent("a", "One", box)
        val fromTop = PaperDent("b", "Two", box, listOf(PaperLight.TOP))
        val relief = PaperRelief(AssetId("dents"), stills, listOf(everywhere, fromTop))
        assertEquals(emptyList(), relief.shown(LampSpot.OVERHEAD))
        assertEquals(emptyList(), relief.shown(LampSpot(0.3, -0.5)))
        assertEquals(listOf(everywhere, fromTop), relief.shown(LampSpot(0.4, -0.7)))
        assertEquals(listOf(everywhere), relief.shown(LampSpot(0.2, 0.95)))
        for (side in PaperLight.entries) {
            assertEquals(side, LampSpot.of(side).side)
            assertTrue(LampSpot.of(side).low)
        }
    }

    @Test
    fun aLayerCanBePointedAtOnceItCanBeMadeOut() {
        val layer = PaperLayer("ink", PaperLayer.Kind.SECOND_INK, first, "Paid", box, from = 40, clear = 80)
        assertEquals(listOf(0f, 0f, 0.5f, 1f, 1f), listOf(0, 40, 60, 80, 100).map(layer::strength))
        assertFalse(layer.readable(59))
        assertTrue(layer.readable(60))
        assertNull(PaperSheet(layers = PaperLayers(listOf(layer))).fault())
        assertEquals(PaperSheet.Part.LAYERS, PaperSheet(layers = PaperLayers(emptyList())).fault())
    }

    @Test
    fun onlyTheOtherHalfCloses() {
        val upper = TornEdge(TornEdge.Side.BOTTOM, tear(1))
        val lower = TornEdge(TornEdge.Side.TOP, tear(1))
        val stranger = TornEdge(TornEdge.Side.TOP, tear(2))
        assertTrue(upper.fits(lower) && lower.fits(upper))
        assertNull(upper.touch(upper))
        assertFalse(upper.fits(stranger))
        assertEquals(upper.light(stranger), stranger.light(upper), 1e-9)
        assertTrue(upper.light(lower, slip = 0.05) > TornEdge.CLOSED)
        assertTrue(upper.light(lower, lean = 4.0) > TornEdge.CLOSED)
        assertTrue(upper.light(stranger) > 3 * TornEdge.CLOSED)
    }

    @Test
    fun creasesSayWhichEnvelopeTheSheetLeftIn() {
        val thirds = PaperFolds(listOf(1.0 / 3, 2.0 / 3)).folded(PaperSize())
        val quarters = PaperFolds(listOf(0.5), listOf(0.5)).folded(PaperSize())
        assertEquals(PaperSize(210, 99), thirds)
        assertEquals(PaperSize(105, 149), quarters)
        val half = PaperFolds(listOf(0.5)).folded(PaperSize())
        // A long panel beyond a short one reaches over it on both sides.
        assertEquals(PaperSize(210, 208), PaperFolds(listOf(0.4, 0.55)).folded(PaperSize()))
        val long = PaperSize(220, 110)
        val small = PaperSize(162, 114)
        assertEquals(listOf(true, false), listOf(long, small).map { it.holds(thirds) })
        assertEquals(listOf(true, true), listOf(long, small).map { it.holds(quarters) })
        assertEquals(listOf(false, false, true), listOf(long, small, PaperSize(229, 162)).map { it.holds(half) })
    }

    @Test
    fun barsAreCountedAndMeasuredFromTheTextThePlayerSees() {
        val bars = PaperBar.of(listOf("Paid to ██████ on", "nothing", "███ and ████"))
        assertEquals(
            listOf(PaperBar("bar-1", 1, 8, 6), PaperBar("bar-2", 3, 0, 3), PaperBar("bar-3", 3, 8, 4)),
            bars,
        )
        assertEquals(listOf("Baldev"), listOf("Baldev", "Ram", "Kishori").filter(bars.first()::covers))
    }

    private fun TornEdge.light(
        other: TornEdge,
        slip: Double = 0.0,
        lean: Double = 0.0,
    ) = assertNotNull(touch(other, slip, lean)).gap

    private fun tear(seed: Int): List<Double> =
        List(33) { 0.03 * sin(it / (3.0 + seed)) + 0.02 * sin(it * (1.7 + seed)) }
}
