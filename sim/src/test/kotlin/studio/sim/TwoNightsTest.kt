package studio.sim

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What the writer reads when he asks about a register of several nights. Written for these tests and compiled. */
internal class TwoNightsTest {
    private val twoNights = listOf("22:00", "23:00", "22:00", "23:00", "04:00")

    @Test
    fun everyPlaceOfHoursThatStandThereAgainIsNamed() {
        val rows = twoNights + listOf("22:00", "23:00")
        val (place, message) = faults(rows, wrong = "23:00,04:00", right = "22:00,23:00").single()
        assertEquals("e2.bind.toml 1", place)
        assertContains(message, "time(22:00,23:00) stands on log(label) more than once")
        assertContains(message, "rows 1 to 2 and rows 3 to 4 and rows 6 to 7.")
    }

    /** From the last line of a night to the first of the next one is a stretch as well. */
    @Test
    fun theDayBetweenTwoNightsMayStandThereAgainToo() {
        val rows = listOf("22:00", "06:00", "22:00", "06:00", "22:00", "04:00")
        val (_, message) = faults(rows, wrong = "22:00,04:00", right = "06:00,22:00").single()
        assertContains(message, "rows 2 to 3 and rows 4 to 5.")
    }

    /** Between the same two hours of the next night somebody walked. Only one empty stretch can be pointed at. */
    @Test
    fun hoursWithALineBetweenThemDoNotCount() {
        val rows = listOf("22:00", "23:00", "22:00", "22:30", "23:00")
        assertEquals(emptyList(), faults(rows, wrong = "22:30,23:00", right = "22:00,23:00"))
    }

    /** Somebody walked at ten and at eleven on both nights. Whichever he points at is wrong, and he hears the same of both. */
    @Test
    fun aWrongAnswerMayStandOnBothNights() {
        assertEquals(emptyList(), faults(twoNights, wrong = "22:00,23:00", right = "23:00,04:00"))
    }

    /** The register lies with the first evening, and the second one asks about it. */
    private fun faults(
        rows: List<String>,
        wrong: String,
        right: String,
    ): List<Pair<String, String>> {
        val lines = rows.joinToString("\n") { "  { time = \"$it\", text = \"Quiet\" }," }
        val asks =
            PaperTitle.FILES
                .getValue("seasons/s1/e2.bind.toml")
                .replace("time(07:00,08:00)", "time($wrong)")
                .replace("time(08:00,11:00)", "time($right)")
        val book = "[[log]]\nid = \"label\"\nrows = [\n$lines\n]"
        val written = mapOf("seasons/s1/e1.bind.toml" to book, "seasons/s1/e2.bind.toml" to asks)
        return PaperTitle.compile(PaperTitle.FILES - "book/ledger.toml" + written).second
    }
}
