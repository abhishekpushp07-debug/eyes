package studio.sim

import org.junit.Test
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.EpisodeStandard
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Seconds and limits of a small, fixed episode.
internal class StandardTest {
    private val mini = LocalSimulation.mini
    private val pack = mini.episodes.first()
    private val standard = EpisodeStandard(first = 45, quiet = 90, minutes = listOf(0, 10), megabytes = 1)

    @Test
    fun theFixtureIsInsideAndAnEpisodeIsTheSumOfItsWays() {
        for (episode in 1..mini.episodes.size) {
            val numbers = assertNotNull(mini.numbers(episode, emptyList()))
            assertEquals(emptyList(), standard.findings(numbers), "$episode: $numbers")
            assertEquals(numbers, mini.numbers(episode, emptyList()))
            assertTrue(numbers.ways.first != null && numbers.ways.asked.all { it.ms <= numbers.ways.quiet.ms })
        }
    }

    @Test
    fun threeQuietMinutesAreNamedWithBothNumbersAndTheirLine() {
        val at = pack.ops.indexOfLast { it is Op.Narrate }
        val quiet = Op.Narrate(List(90) { "The rain goes on and nobody at the desk looks up." })
        val slow = pack.with(pack.ops.mapIndexed { pc, op -> if (pc == at) quiet else op })
        val ways = assertNotNull(SessionClock(mini.title, slow).use { EpisodeWalk(it).ways() })
        val outside = standard.copy(first = null).findings(EpisodeNumbers(ways)).single()
        assertTrue(ways.quiet.ms in 180_000..240_000, "${ways.quiet.ms}")
        assertEquals("${ways.quiet.ms.seconds()} s without a question, the standard is at most 90 s", outside.text)
        assertEquals(at, assertNotNull(outside.way).dearest.first().op)
    }

    @Test
    fun eachNumberHasItsOwnBand() {
        val way = Way(listOf(Wait("a line", 1, 0, 0, 60_000)))
        val hour = EpisodeNumbers(EpisodeWays(List(59) { way }, way), sounds = 20, pictures = 8, bytes = 12_500_000)

        fun outside(standard: EpisodeStandard) = standard.findings(hour).joinToString { it.text }
        assertEquals("60.0 s to the first question, the standard is at most 59 s", outside(EpisodeStandard(first = 59)))
        assertEquals("60.0 minutes, the standard is 20 to 40", outside(EpisodeStandard(minutes = listOf(20, 40))))
        assertEquals("20.0 sounds an hour, the standard is 21 to 90", outside(EpisodeStandard(sounds = listOf(21, 90))))
        assertEquals("8.0 pictures an hour, the standard is 2 to 7", outside(EpisodeStandard(pictures = listOf(2, 7))))
        assertEquals("12.5 MB, the standard is 0 to 12", outside(EpisodeStandard(megabytes = 12)))
        val just = EpisodeStandard(60, 60, listOf(60, 60), listOf(20, 20), listOf(8, 8), 13)
        assertEquals("", outside(just))
        assertEquals("", outside(EpisodeStandard()))
        val silent = EpisodeNumbers(EpisodeWays(emptyList(), way))
        assertEquals(
            "nobody asks him anything, the standard is 45 s",
            EpisodeStandard(first = 45).findings(silent).single().text,
        )
    }

    @Test
    fun anEpisodeThatNeverEndsIsAFaultInAnyTitle() {
        val report =
            StandardReport(
                EpisodeStandard(),
                listOf(null, mini.numbers(2, emptyList())),
                listOf(emptyList(), emptyList()),
            )
        assertTrue(report.late)
        assertFalse(
            StandardReport(EpisodeStandard(first = 45), emptyList(), emptyList()).late,
            "a title without episodes",
        )
        assertTrue("does not reach its end" in report.lines.first() && "Episode 2: 16.0 s" in report.lines.last())
    }

    /** Five minutes without a line or an answer. Two long lines are not yet that. */
    @Test
    fun whatStandsStillOrBreaksHasNoNumbers() {
        fun ways(vararg ops: Op) =
            SessionClock(mini.title, pack.with(pack.ops.take(2) + ops)).use { EpisodeWalk(it).ways() }

        fun rain(beats: Int) = Op.Narrate(List(beats) { "The rain goes on and nobody at the desk looks up." })
        val end = Op.Lock("Done", true)
        assertTrue(assertNotNull(ways(rain(90), rain(90), end)).ms > 300_000)
        assertNull(ways(rain(200), end))
        assertNull(ways(rain(1)))
    }

    /** Hands are not named, no more than five lines are, and what comes after the last question may be the longest. */
    @Test
    fun theDearestLinesAreNamedAndNoHand() {
        val lines = List(7) { Wait("line $it", it, it, 0, it * 1_000L) }
        val way = Way(lines + Wait("a tap", stood = 60_000))
        assertEquals(listOf(6, 5, 4, 3, 2), way.dearest.map { it.seq })
        assertEquals(way, EpisodeWays(listOf(Way(lines)), way).quiet)
    }

    /** A title is weighed by the files its episode names: another episode's do not count, nor a sound of the same name. */
    @Test
    fun onlyWhatAnEpisodeShowsIsCounted() {
        val refs = listOf("image", "clip", "voice", "cue", "bench").map { AssetRef("slip", it, false) }
        val shown = pack.withAssets(false, refs)
        val files =
            listOf("image" to "slip", "clip" to "slip", "clip" to "slip.large", "view" to "slip", "image" to "gate")
                .mapIndexed { at, (kind, id) -> AssetFile("assets/$kind/$id.bin", kind, 1L shl at, "", AssetFacts()) }
        val numbers = shown.numbers(EpisodeWays(emptyList(), Way(emptyList())), files)
        assertEquals(Triple(3, 2, 3L), Triple(numbers.sounds, numbers.pictures, numbers.bytes))
    }

    @Test
    fun aBandThatCannotBeIsNotRead() {
        assertFailsWith<IllegalArgumentException> { EpisodeStandard(sounds = listOf(30, 10)) }
        assertFailsWith<IllegalArgumentException> { EpisodeStandard(sounds = listOf(30)) }
        assertFailsWith<IllegalArgumentException> { EpisodeStandard(first = 0) }
        assertNull(EpisodeStandard.TABLE.of(mini.title))
    }

    private fun EpisodePack.with(ops: List<Op>) =
        EpisodePack(header, ops, interactions, pages, pins, places, assets, direction)
}
