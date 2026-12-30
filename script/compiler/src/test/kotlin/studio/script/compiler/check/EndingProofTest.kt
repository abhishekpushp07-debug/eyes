package studio.script.compiler.check

import org.junit.Test
import studio.kernel.Severity
import studio.script.compiler.bind.WrittenTitle
import studio.script.compiler.bind.endings
import studio.script.compiler.lower.player
import studio.script.compiler.report.EndingReport
import studio.script.model.story.EndingTable
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

internal class EndingProofTest {
    @Test
    fun everyRoadOfTheSmallSeasonHasItsOneEnd() {
        val proof = proof(sound())
        assertEquals(emptyList(), proof.faults)
        assertEquals(listOf("names 2", "seat 1", "museum 2", "stop 3"), proof.roads.map { (id, roads) -> "$id $roads" })
        assertEquals(EIGHT, proof.seen)
    }

    @Test
    fun aFaultShowsOneRoadInTheWordsOfTheScript() {
        val found = bad.mapValues { (_, title) -> title().faults().joinToString("\n") }
        assertEquals(expected, found)
    }

    /** They come from one question, so no road has both. */
    @Test
    fun whatNeverStandsTogetherIsNoOverlap() {
        val rows =
            arrayOf("KEPT+WROTE" to "KEPT", "KEPT-WROTE, $LAST_BUS" to "BACK+WROTE", "WROTE-KEPT" to "BACK-WROTE", REST)
        assertEquals(emptyList(), proof(put(*rows)).faults)
    }

    /** Weeks later he may say what he did not say then. How it ended stands by that time. */
    @Test
    fun whatTheEpilogueBringsDecidesNothingAnyMore() {
        val late =
            "@ Brae\n? Reply\n- [ok] Say: \"Now.\" => Brae: \"Good.\" {BACK}\n" +
                "- [ok] Say: \"No.\" => Brae: \"Oh.\"\n"
        val title = put("WROTE-KEPT" to "BACK+WROTE").change("seasons/s1/e5.story", "! 09:40" to "$late! 09:40")
        assertEquals(emptyList(), proof(title).faults)
    }

    @Test
    fun theLastEndingOfTheFileNeedsARoadToo() {
        val faults = proof(put("[\"otherwise\"]" to "[\"KEPT+BACK\"]")).faults
        assertEquals(listOf("stop"), faults.filter { it.what == EndingFault.What.NO_ROAD }.map { it.id })
    }

    /** A warning would let the build go on. */
    @Test
    fun aSeasonThatIsNotProvenIsNoBuild() {
        for ((what, title) in bad) {
            val found =
                title().season().problems.filter {
                    it.ref
                        ?.file
                        .orEmpty()
                        .endsWith("endings.toml")
                }
            assertEquals(setOf(Severity.ERROR), found.map { it.severity }.toSet(), what)
        }
    }

    @Test
    fun tooManyRoadsAreAFaultAndNotASilence() {
        val input = input(sound())
        val found = EndingProof.of(input, table(input), limit = ONE).faults.single()
        assertEquals(EndingFault.What.TOO_MANY to "endings", found.what to found.id)
    }

    /** The same verdict as going every road by hand: on a sound table, one with holes and one with overlaps. */
    @Test
    fun theProofCountsWhatAWalkByHandCounts() {
        for (title in listOf(sound(), bad.getValue("a hole")(), bad.getValue("an overlap")())) {
            val input = input(title)
            val table = table(input)
            val season = input.episodes.map { it.pack }.filter { it.header.episode <= table.after }
            val ends =
                HandWalk(season, input.source.player)
                    .run()
                    .ends
                    .map { it.flags.intersect(table.flags) to it.settled.intersect(table.chose) }
                    .distinct()
                    .map { (flags, settled) -> table.matching(flags, settled).map { it.id } }
            val proof = EndingProof.of(input, table)
            assertEquals(ends.size, proof.seen)
            assertEquals(ends.flatten().groupingBy { it }.eachCount(), proof.roads.filterValues { it > NONE })
            val what = proof.faults.map { it.what }.toSet()
            assertEquals(ends.any { it.isEmpty() }, EndingFault.What.HOLE in what)
            assertEquals(ends.any { it.size > ONE }, EndingFault.What.OVERLAP in what)
        }
    }

    @Test
    fun theGateGetsNamesAndNumbersAndNoWordOfTheStory() {
        val found =
            listOf(
                sound(),
                bad.getValue("a hole")(),
                bad.getValue("an overlap")(),
                bad.getValue("nobody comes here")(),
            ).map { EndingReport(it.source, listOf(it.season())).json(INDEX, "e1") }
        assertEquals(listOf(WHOLE, WITH_A_HOLE, WITH_AN_OVERLAP, WITH_A_NAME_ONLY).map { "$it\n" }, found)
        assertFalse(found.any { ' ' in it })
    }

    @Test
    fun aTitleWithoutTheFileHasSeenNothing() {
        val title = sound().remove(ENDINGS)
        val report = EndingReport(title.source, listOf(title.season()))
        val nothing = """{"title":"p73","hash":"$HASH","engine":"e1","seen":0,"faults":[],"numbers":{}}"""
        assertEquals("$nothing\n", report.json(INDEX, "e1"))
        assertEquals("# How it ends · The Last Bus\n", report.page())
    }

    private fun input(title: WrittenTitle): SeasonInput =
        title.season().let { SeasonInput(title.source, it.tree, it.episodes, it.books) }

    private fun table(input: SeasonInput): EndingTable = assertNotNull(input.endings()?.getOrNull())

    private fun proof(title: WrittenTitle): EndingProof = input(title).let { EndingProof.of(it, table(it)) }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val EIGHT = 8
        const val ENDINGS = "book/endings.toml"
        const val LAST_BUS = "chose e3 How do you want to go home · Take the last bus"
        const val LAST = "\n[[ending]]\nid = \"stop\"\nname = \"Two minutes at stop four\"\nwhen = [\"otherwise\"]\n"
        const val HASH = "44136fa355b3678a1146ad16f7e8649e94fb4fc21fe77e8310c060f61caaff8a"
        const val SEEN = """{"title":"p73","hash":"$HASH","engine":"e1","seen":8"""
        const val WHOLE =
            """$SEEN,"faults":[],"numbers":{"roads_names":2,"roads_seat":1,"roads_museum":2,"roads_stop":3}}"""
        const val WITH_A_HOLE =
            """$SEEN,"faults":[{"kind":"ending","id":"endings","episode":4,"what":"hole"}],""" +
                """"numbers":{"roads_names":2,"roads_seat":1,"roads_museum":2}}"""

        /** The gate takes a name only from these signs, so the two of an overlap cannot stand with a plus between them. */
        const val WITH_AN_OVERLAP =
            """$SEEN,"faults":[{"kind":"ending","id":"names/museum","episode":4,"what":"overlap"}],""" +
                """"numbers":{"roads_names":2,"roads_seat":1,"roads_museum":4,"roads_stop":3}}"""
        const val WITH_A_NAME_ONLY =
            """$SEEN,"faults":[{"kind":"ending","id":"museum","episode":4,"what":"no_road"}],""" +
                """"numbers":{"roads_names":2,"roads_seat":1,"roads_museum":0,"roads_stop":5}}"""
        const val I_KEEP_IT = "For example: e1 line 9 > Say: \"I will keep it.\", then e2 line 9 > Say:"
        val INDEX = "{}".encodeToByteArray()
        val REST = LAST to ""

        fun sound() = WrittenTitle("p73")

        /** The other answer of the first question has a flag of its own here. */
        fun put(vararg changes: Pair<String, String>) =
            sound()
                .change(
                    "seasons/s1/e1.story",
                    "\"As if nobody had read it. Good.\"" to "\"As if nobody had read it. Good.\" {BACK}",
                ).change(ENDINGS, *changes)

        val bad: Map<String, () -> WrittenTitle> =
            mapOf(
                "a hole" to { sound().change(ENDINGS, REST) },
                "an overlap" to { sound().change(ENDINGS, "WROTE-KEPT" to "WROTE") },
                "nobody comes here" to { put("WROTE-KEPT" to "KEPT+BACK") },
            )
        val expected =
            mapOf(
                "a hole" to
                    "endings.toml:4 3 kinds of road end nowhere. " +
                    "$I_KEEP_IT \"I have to think.\", then e3 line 6 > Take the car",
                "an overlap" to
                    "endings.toml:17 \"Six names\" and \"In a museum\" both take a road. " +
                    "$I_KEEP_IT \"I will write to them.\", then e3 line 6 > Take the last bus",
                "nobody comes here" to "endings.toml:17 No road leads to \"In a museum\"",
            )
    }
}
