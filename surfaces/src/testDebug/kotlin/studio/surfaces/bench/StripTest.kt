package studio.surfaces.bench

import studio.kernel.AssetId
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class StripTest {
    @Test
    fun lineToTimeAndBackIsExactFromTheFirstInstantToTheLast() {
        for (density in DENSITIES) {
            val tape = Tape.strip(density, SoundBench.MAX_MS)
            for (step in 0..201) {
                val ms = SoundBench.MAX_MS * step / 201
                assertEquals(ms, tape.ms(tape.px(ms)), "density $density")
            }
            assertEquals(24f * density, tape.px(500L), "half a second is 24 dp")
            assertEquals(0L, tape.ms(-1f))
            assertEquals(SoundBench.MAX_MS, tape.ms(tape.px(SoundBench.MAX_MS) + 1f))
        }
    }

    @Test
    fun everyColumnInSightLiesInExactlyOnePiece() {
        val places = listOf(0L, 39_000L, 39_990L, 40_000L, 40_010L, 41_000L, 79_999L, 100_000L)
        for (density in DENSITIES) {
            val tape = Tape.strip(density, 100_000L)
            assertEquals(2, tape.lastRow)
            for (row in 0..tape.lastRow) assertEquals(tape.left(row + 1), tape.left(row) + tape.width(row))
            places.forEach { drawnOnce(tape, tape.px(it) - 180 * density, 360 * density) }
        }
    }

    /** Whoever changes the size of the letters gets such a density: a row is then no whole number of pixels. */
    @Test
    fun rowsMeetWithoutAGapWhenTheyAreNoWholeNumberOfPixels() {
        for (density in DENSITIES + 2.5687f) {
            val tape = Tape.strip(density, 600_000L)
            for (row in 0..tape.lastRow) {
                assertEquals(
                    tape.left(row + 1),
                    tape.left(row) + tape.width(row),
                    "$density: $row",
                )
            }
            assertEquals(tape.px(600_000L), (tape.left(tape.lastRow) + tape.width(tape.lastRow)).toFloat(), 0.51f)
        }
    }

    private fun drawnOnce(
        tape: Tape,
        from: Float,
        sight: Float,
    ) {
        val pieces = tape.rowAt(from)..tape.rowAt(from + sight)
        val inside = maxOf(from, 0f)..minOf(from + sight, tape.px(tape.lengthMs))
        val columns = (0 until 5_000).associateWith { (it + 0.5f) * tape.px(20L) }.filterValues { it in inside }
        assertTrue(columns.size > 100)
        for ((column, x) in columns) {
            val holds = pieces.filter { x > tape.left(it) && x < tape.left(it) + tape.width(it) }
            assertEquals(listOf(column / 2000), holds, "column $column")
        }
    }

    @Test
    fun rowsAreCountedAsTheToolFoldsThem() {
        assertEquals(0, Tape.strip(1f, 1L).lastRow)
        assertEquals(0, Tape.strip(1f, 40_000L).lastRow)
        assertEquals(1, Tape.strip(1f, 40_001L).lastRow)
        assertEquals(14, Tape.strip(1f, SoundBench.MAX_MS).lastRow)
    }

    @Test
    fun thePicturesOfThreeLayersStayUnderSixMegabytesAndCoverWhatIsSeen() {
        val row = 2_000 * 128
        for (rows in 1..15) {
            val tape = Tape.strip(1f, rows * 40_000L)
            val fold = Fold(tape.lastRow)
            val whole = rows * row / (fold.shrink * fold.shrink)
            assertTrue(whole <= row, "$rows rows")
            for (at in 0 until rows) {
                val held = 3 * (whole + fold.near(at).count() * row)
                assertTrue(held + 4 * row <= 6_000_000, "$rows rows, line on $at: $held and one more while it is read")
            }
            if (rows == 1) continue
            for (place in 0L..tape.lengthMs step 5_000L) {
                val middle = tape.px(place)
                val seen = tape.rowAt(middle - 600)..tape.rowAt(middle + 600)
                assertTrue(fold.near(tape.rowAt(middle)).toSet().containsAll(seen.toSet()), "$place of $rows rows")
            }
        }
        assertEquals(listOf(1, 2, 2, 4, 4), listOf(1, 2, 4, 5, 15).map { Fold(it - 1).shrink })
    }

    @Test
    fun theMapHoldsTheWholeRecording() {
        val map = Tape.map(984f, 63_210L)
        assertEquals(0f, map.px(0L))
        assertEquals(984f, map.px(63_210L), 0.01f)
        assertEquals(63_210L, map.ms(2_000f))
        assertEquals(31_605L, map.ms(492f))
    }

    @Test
    fun aPulledStripTurnsBackAtOnceAtBothEnds() {
        val tape = Tape.strip(2f, 10_000L)
        assertEquals(500.0, tape.pulled(1_000.0, 48f), 0.001)
        val first = tape.pulled(100.0, 960f)
        assertEquals(0.0, first)
        assertEquals(500.0, tape.pulled(first, -48f), 0.001)
        assertEquals(10_000.0, tape.pulled(9_990.0, -960f))
    }

    @Test
    fun aStripLetGoRunsOutSlowerAndSlowerAndStopsAtAnEnd() {
        val tape = Tape.strip(3f, 60_000L)
        val run = tape.glide(30_000L, -3_000f)
        val way = (0..20).map { run.at(it * 50f) }
        val steps = way.zipWithNext { a, b -> b - a }
        assertTrue(steps.all { it > 0 } && steps.zipWithNext().all { (a, b) -> b <= a + 1 }, "$steps")
        assertEquals(1_000f, (run.at(1f) - 30_000L) * 48f, 60f, "it leaves the finger as fast as the finger was")
        assertTrue(run.over(2_000f) && !run.over(500f))
        val back = tape.glide(400L, 9_000f)
        assertEquals(0L, back.at(900f))
        assertTrue(back.over(900f))
        assertTrue(tape.glide(500L, 0f).over(0f))
        assertFalse(tape.glide(0L, -9_000f).over(0f), "it may leave the end on which it stands")
        assertTrue(tape.glide(0L, 9_000f).over(0f), "it cannot run past the end on which it stands")
    }

    @Test
    fun theFogOpensOnlyWhereAnEarComesFree() {
        val voices =
            voices(0, 1_000L to 2_000L, 2_100L to 3_000L, 3_240L to 4_000L, 4_200L to 4_500L) +
                voices(1, 1_500L to 5_000L, 2_000L to 2_200L)
        val behind = SoundMark("far", 0L, 9_000L, "long and high", 2)
        val found = recording(voices + behind).stretches()
        assertEquals(
            listOf(
                Stretch(1_000L, 3_000L, SoundSide.LEFT),
                Stretch(1_500L, 5_000L, SoundSide.RIGHT),
                Stretch(3_240L, 4_500L, SoundSide.LEFT),
            ),
            found,
        )
    }

    /** The end of a word is drawn with its word: up to the middle of a pause the picture keeps the side of who spoke. */
    @Test
    fun aPauseBelongsHalfToTheOneWhoSpokeAndHalfToTheNext() {
        val slices = recording(voices(0, 1_000L to 3_000L) + voices(1, 5_000L to 6_000L)).slices()

        fun side(at: Long) = slices.single { at in it.fromMs until it.toMs }.sides(LayerKind.VOICE).single()
        val pause = (3_000L until 5_000L step 100L).groupBy(::side)
        assertEquals(listOf(SoundSide.LEFT, SoundSide.RIGHT), pause.keys.toList())
        assertEquals(4_000L, pause.getValue(SoundSide.RIGHT).first())
    }

    private fun voices(
        channel: Int,
        vararg spans: Pair<Long, Long>,
    ) = spans.map { (from, to) -> SoundMark("v$channel-$from", from, to, "someone speaks", channel) }

    private fun recording(marks: List<SoundMark>) =
        SoundBench(
            AssetId("note"),
            AssetId("layers"),
            10_000L,
            listOf(
                SoundLayer(LayerKind.VOICE, 0, 1, AssetId("front")),
                SoundLayer(LayerKind.BEHIND, 2, 2, AssetId("back")),
            ),
            marks,
        ).also { check(it.valid()) }

    private companion object {
        val DENSITIES = listOf(1f, 2.625f, 3.5f)
    }
}
