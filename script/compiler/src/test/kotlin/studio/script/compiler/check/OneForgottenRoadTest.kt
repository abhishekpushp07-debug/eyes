package studio.script.compiler.check

import org.junit.Test
import studio.kernel.Severity
import studio.script.compiler.bind.WrittenTitle
import studio.script.compiler.bind.endings
import studio.script.compiler.check.EndingFault.What
import studio.script.compiler.report.EndingReport
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What a writer forgets most easily: a single road, the last evening itself, the clock. */
internal class OneForgottenRoadTest {
    @Test
    fun oneRoadWithoutAnEndIsEnough() {
        val fault = proof(rest("KEPT-WROTE-BUS", "-KEPT-WROTE+BUS")).faults.single()
        assertEquals(What.HOLE, fault.what)
        val road =
            "e1 line 9 > Say: \"Put it back on the board.\", then e2 line 9 > Say: \"I have to think.\", " +
                "then e3 line 6 > Take the car"
        assertEquals("One kind of road ends nowhere. For example: $road", fault.message)
    }

    @Test
    fun oneRoadWithTwoEndsIsEnough() {
        val fault = proof(rest("-KEPT-WROTE", "KEPT-WROTE-BUS", "KEPT+WROTE-BUS")).faults.single()
        assertEquals(What.OVERLAP to "names/stop", fault.what to fault.id)
    }

    /** He can still decide on the last evening, and the table may read that too. */
    @Test
    fun whatHeSaysOnTheLastEveningDecidesToo() {
        val last =
            "@ Brae\n? Reply\n- [ok] Say: \"I stay.\" => Brae: \"Good.\" {STAY}\n" +
                "- [ok] Say: \"I go.\" => Brae: \"Oh.\"\n"
        for (read in listOf("WROTE+STAY", "WROTE, chose e4 Reply · I stay.")) {
            val title = rest("-KEPT-WROTE", "KEPT-WROTE-BUS", read).change(LAST_EVENING, "! 23:59" to "$last! 23:59")
            assertEquals(listOf("names/stop", "museum/stop"), proof(title).faults.map { it.id }, read)
        }
    }

    /** When the time is up the engine settles the question with that answer, so the table counts it as his. */
    @Test
    fun whatTheClockTakesIsHisAnswer() {
        val clock =
            "[[choice]]\nat = \"How do you want to go home tomorrow?\"\nresolve = \"commit\"\ndeadline = 8\n" +
                "[[choice.option]]\nat = \"Take the car\"\nonTimeout = true\n"
        val proof = proof(WrittenTitle("p73").write("seasons/s1/e3.bind.toml", clock))
        assertEquals(emptyList(), proof.faults)
        assertEquals(EIGHT, proof.seen)
    }

    /** A question that he left open waits at his next own line. */
    @Test
    fun whatHeLeftOpenHeSaysAtHisNextLine() {
        val second =
            "? Reply\n- [ok] Say: \"How is your mother?\" => Lodd: \"She asks for you.\"\n" +
                "- [ok] Say: \"Good night.\" => Lodd: \"It is noon.\"\n"
        val aside = "[[choice]]\nthread = \"lodd\"\nat = \"Reply\"\nresolve = \"optional\"\n"
        val title =
            WrittenTitle("p73")
                .change("seasons/s1/e2.story", second to "12:12 ME: How is your mother?\n")
                .write("seasons/s1/e2.bind.toml", aside)
        val proof = proof(title)
        assertEquals(emptyList(), proof.faults)
        assertEquals(EIGHT, proof.seen)
    }

    /** Nobody can walk 131,072 kinds of road. The build says so and stops, and so does the report for the season. */
    @Test
    fun aTableThatNobodyCanWalkIsNoBuild() {
        val flags = List(SEVENTEEN) { "F$it" }
        val asked =
            flags.joinToString("") {
                "? Reply\n- [ok] Say: \"Yes to $it.\" => Lodd: \"Good.\" {$it}\n" +
                    "- [ok] Say: \"No to $it.\" => Lodd: \"Oh.\"\n"
            }
        val none = flags.joinToString { "\"-$it\"" }
        val table =
            "after = 4\nepilogue = true\n" +
                "[[ending]]\nid = \"all\"\nname = \"All\"\nwhen = [\"${flags.joinToString("+")}\"]\n" +
                "[[ending]]\nid = \"some\"\nname = \"Some\"\nwhen = [$none]\n"
        val title =
            WrittenTitle("p73").change("seasons/s1/e2.story", "! 12:30" to "$asked! 12:30").write(ENDINGS, table)
        val season = title.season()
        val said = season.problems.filter { "Not proven, too many roads" in it.message }
        assertEquals(listOf(Severity.ERROR), said.map { it.severity }, "${season.problems}")
        val report = EndingReport(title.source, listOf(season)).json("{}".encodeToByteArray(), "e1")
        val fault = """{"kind":"ending","id":"endings","episode":4,"what":"too_many"}"""
        assertContains(report, """"seen":0,"faults":[$fault],"numbers":{}""")
    }

    /** The last ending takes these roads and no others. */
    private fun rest(vararg rows: String) =
        WrittenTitle("p73").change(ENDINGS, "[\"otherwise\"]" to rows.joinToString { "\"$it\"" }.let { "[$it]" })

    private fun proof(title: WrittenTitle): EndingProof {
        val season = title.season()
        val input = SeasonInput(title.source, season.tree, season.episodes, season.books)
        val read = assertNotNull(input.endings(), "${season.problems}")
        return EndingProof.of(input, assertNotNull(read.getOrNull(), "${read.problemsOrEmpty()}"))
    }

    private companion object {
        const val EIGHT = 8
        const val SEVENTEEN = 17
        const val ENDINGS = "book/endings.toml"
        const val LAST_EVENING = "seasons/s1/e4.story"
    }
}
