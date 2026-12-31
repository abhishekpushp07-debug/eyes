package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import studio.kernel.AssetId
import studio.script.model.CanonicalJson
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tan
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
        place: PaperBox = box,
    ) = PaperFeature(id, "The $id", "A plain description", value, listOf(place))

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

    /** A sheet without them keeps the bytes it had before anybody could write them down. */
    @Test
    fun theWordsOfAPictureTravelWithItsSheet() {
        fun record(json: String) = Json.parseToJsonElement(json).jsonObject
        val told = record("""{"first":{"words":"Please ask at the counter."},"second":{"words":" "}}""")
        val sheets = PaperTable.read(told)
        assertEquals(setOf(first), sheets.keys)
        assertEquals(told["first"], Json.encodeToJsonElement(PaperSheet.serializer(), sheets.getValue(first)))
        assertEquals(record("{}"), Json.encodeToJsonElement(PaperSheet.serializer(), PaperSheet()))
    }

    @Test
    fun aLetterThatOnlyOneMachineSpoilsTellsThemApart() {
        val sinks = PaperSheet(machine = TypeHabits(sinks = "e", numbers = "1."))
        val plain = PaperSheet(machine = TypeHabits())
        val same = mapOf(TypeHabits.MARGIN to true, TypeHabits.LEADING to true, TypeHabits.AFTER_STOP to true)
        assertEquals(same + (TypeHabits.SINKS to false), sinks.shared(plain))
        assertEquals(sinks.shared(plain), plain.shared(sinks))
        assertEquals(emptyMap(), sinks.shared(PaperSheet(features = listOf(trait("tail", "loop")))))
    }

    @Test
    fun aRecordThatContradictsItselfIsLeftOutAndNamesItsPart() {
        val twice = PaperSheet(features = listOf(trait("tail", "loop"), trait("tail", "open")))
        assertEquals(PaperSheet.Part.FEATURES, twice.fault())
        assertEquals(PaperSheet.Part.FEATURES, PaperSheet(features = listOf(trait("margin", "wide"))).fault())
        assertEquals(PaperSheet.Part.FEATURES, PaperSheet(features = listOf(trait("tail", " "))).fault())
        assertEquals(PaperSheet.Part.MACHINE, PaperSheet(machine = TypeHabits(sinks = "th")).fault())
        assertEquals(PaperSheet.Part.FOLDS, PaperSheet(folds = PaperFolds(listOf(0.6, 0.3))).fault())
        assertEquals(PaperSheet.Part.TORN, PaperSheet(torn = TornEdge(TornEdge.Side.TOP, listOf(0.1, 0.2))).fault())
        val table =
            Json.parseToJsonElement(
                """{"first":{"envelope":true},"second":{"envelop":true},"third":7,"fourth":{"machine":{"sinks":"th"}}}""",
            )
        assertEquals(setOf(first), PaperTable.read(table.jsonObject).keys)
        assertEquals(emptyMap(), PaperTable.read(null))
    }

    @Test
    fun everyLimitKeepsItsSheetOutOfTheTable() {
        fun lit(
            from: Int,
            clear: Int,
        ) = PaperSheet(
            layers =
                PaperLayers(
                    listOf(PaperLayer("ink", PaperLayer.Kind.SECOND_INK, first, "Paid", box, from, clear)),
                ),
        )
        val stills = PaperLight.entries.associateWith { AssetId("lit") }
        val unlit = PaperRelief(AssetId("dents"), stills, listOf(PaperDent("sum", "Forty", box, emptyList())))
        val machines =
            listOf(
                TypeHabits(margin = 1),
                TypeHabits(margin = 31),
                TypeHabits(leading = 99),
                TypeHabits(leading = 251),
                TypeHabits(afterStop = 0),
                TypeHabits(afterStop = 4),
                TypeHabits(numbers = "1-"),
                TypeHabits(worn = "."),
            )
        val outside = listOf(PaperBox(-0.1, 0.0, 0.5, 0.5), PaperBox(0.6, 0.0, 0.5, 0.5), PaperBox(0.0, 0.0, 0.0, 0.5))
        val broken =
            listOf(lit(60, 60), lit(70, 60), lit(0, 101), lit(-1, 60)).map { PaperSheet.Part.LAYERS to it } +
                machines.map { PaperSheet.Part.MACHINE to PaperSheet(machine = it) } +
                outside.map { PaperSheet.Part.FEATURES to PaperSheet(features = listOf(trait("tail", "loop", it))) } +
                listOf(PaperSize(19, 100), PaperSize(100, 1_201)).map { PaperSheet.Part.SIZE to PaperSheet(it) } +
                (PaperSheet.Part.RELIEF to PaperSheet(relief = unlit))
        for ((part, sheet) in broken) {
            assertEquals(part, sheet.fault(), "$sheet")
            // It can be read, and still nothing of it reaches a game.
            val record = Json.encodeToJsonElement(PaperSheet.serializer(), sheet)
            assertEquals(sheet, PaperTable.sheet(record.jsonObject))
            assertEquals(emptyMap(), PaperTable.read(JsonObject(mapOf("first" to record))))
        }
        for (sheet in listOf(
            lit(0, 100),
            PaperSheet(PaperSize(20, 1_200)),
            PaperSheet(machine = TypeHabits(2, 250, 3)),
        )) {
            assertNull(sheet.fault(), "$sheet")
        }
    }

    @Test
    fun aLowLampShowsTheSameDentsInEveryTier() {
        val stills = PaperLight.entries.associateWith { AssetId("lit") }
        val everywhere = PaperDent("a", "One", box)
        val fromTop = PaperDent("b", "Two", box, listOf(PaperLight.TOP))
        val relief = PaperRelief(AssetId("dents"), stills, listOf(everywhere, fromTop))
        assertEquals(emptyList(), relief.shown(LampSpot.OVERHEAD))
        assertEquals(emptyList(), relief.shown(LampSpot(0.2, -0.35)))
        assertEquals(listOf(everywhere, fromTop), relief.shown(LampSpot(0.2, -0.4)))
        assertEquals(listOf(everywhere), relief.shown(LampSpot(0.2, 0.95)))
        val corners = listOf(LampSpot(-1.0, -0.1), LampSpot(-0.7, -0.7), LampSpot(1.0, -0.9), LampSpot(-0.1, 1.0))
        val sides = listOf(PaperLight.LEFT, PaperLight.TOP, PaperLight.RIGHT, PaperLight.LEFT)
        assertEquals(sides, corners.map(LampSpot::side))
        for (side in PaperLight.entries) {
            assertEquals(side, LampSpot.of(side).side)
            assertTrue(LampSpot.of(side).low)
        }
    }

    @Test
    fun aDentCanBeTouchedFromWhereItIsSeen() {
        val ways = (0..100).map { it / 100f }
        val shows = ways.map(LampSpot::shows)
        assertEquals(shows.sorted(), shows)
        assertEquals(listOf(0f, 0f, 1f, 1f), listOf(0f, 0.4f, 0.75f, 1f).map(LampSpot::shows))
        val first = ways.first { LampSpot(0.0, -it.toDouble()).low }
        // Less than a finger notices lies between the first trace and the touch: 8 dp of the 144 from overhead to the rim.
        assertEquals(0f, LampSpot.shows(first - 8f / 144))
        assertTrue(LampSpot.shows(first) in 0.25f..0.3f, "$first")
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
    fun aToothKeepsTheOtherPieceAwayAndANotchDoesNot() {
        val flat = TornEdge(TornEdge.Side.TOP, line { 0.0 })
        val tooth = TornEdge(TornEdge.Side.BOTTOM, line { if (it == 5) 0.2 else 0.0 })
        val notch = TornEdge(TornEdge.Side.BOTTOM, line { if (it == 5) -0.2 else 0.0 })
        for ((mine, rest) in listOf(tooth to 0.2, notch to 0.0)) {
            assertEquals(rest, assertNotNull(mine.touch(flat)).rest, 1e-9)
            assertEquals(rest, assertNotNull(flat.touch(mine)).rest, 1e-9)
        }
    }

    @Test
    fun thePieceIsMovedToTheEndAndTurnedToTheRight() {
        val tooth = TornEdge(TornEdge.Side.BOTTOM, line { if (it == 5) 0.2 else 0.0 })
        val later = TornEdge(TornEdge.Side.TOP, line { if (it == 9) 0.2 else 0.0 })
        assertEquals(0.0, tooth.light(later, slip = -0.25), 1e-9)
        assertTrue(tooth.light(later, slip = 0.25) > TornEdge.CLOSED)

        val flat = TornEdge(TornEdge.Side.BOTTOM, line { 0.0 })
        val rising = TornEdge(TornEdge.Side.TOP, line { -tan(PI / 60) * (it / 16.0 - 0.5) })
        assertEquals(0.0, flat.light(rising, lean = 3.0), 1e-9)
        assertTrue(flat.light(rising, lean = -3.0) > TornEdge.CLOSED)
    }

    @Test
    fun creasesSayWhichEnvelopeTheSheetLeftIn() {
        val thirds = PaperFolds(listOf(1.0 / 3, 2.0 / 3)).folded(PaperSize())
        val quarters = PaperFolds(listOf(0.5), listOf(0.5)).folded(PaperSize())
        assertEquals(PaperSize(210, 99), thirds)
        assertEquals(PaperSize(105, 149), quarters)
        assertEquals(listOf(false, true), listOf(211, 212).map { PaperSize(it, 110).holds(thirds) })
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

    private fun line(height: (Int) -> Double): List<Double> = List(17, height)

    private fun tear(seed: Int): List<Double> =
        List(33) { 0.03 * sin(it / (3.0 + seed)) + 0.02 * sin(it * (1.7 + seed)) }
}
