package studio.script.compiler.report

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Severity
import studio.script.compiler.book.SmallTitle
import kotlin.test.assertEquals

/** The page of everybody's day, letter for letter. */
internal class DaysReportTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun theWriterSeesWhereEverybodyIsAndForHowLongNobodyKnows() {
        val title = SmallTitle(temp.newFolder().toPath(), listOf(EVENING, SAME_EVENING), book = BOOK)
        assertEquals(emptyList(), title.season.problems.filter { it.severity == Severity.ERROR })
        val pages = DaysReport(title.source, title.season).pages
        assertEquals(listOf(FIRST, SECOND), pages.values.map(String::trim))
    }

    private companion object {
        const val EVENING = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 19:30 · You are at West Library · the lamps go out
            * 19:40 · Kit: "The lamps are out."
            * 19:50 · You are at Old Mill · Kit: "Mind the step."
            + P01 | Tram ticket | Stamped at 21.27.
            ? Where do you look first?
            - [ok] The mill => You take the lane. {MILL}
            - [ok] The hut => You take the path. {HUT}
            @ Nell
            21:38 Nell: Are you coming?
            % IF HUT | the path
            21:39 Nell: I saw your lamp at the hut.
            % END
            21:41 Nell: Good night.
            ! 23:20 · Catalogue · Nothing is due.
        """
        const val SAME_EVENING = """
            = EP 2 | The same evening | 28 Feb 2028 | Somebody counts the returns again and finds one missing.
            * 19:40 · You are at Old Mill · Kit: "Nobody is here."
            ! 23:59 · Catalogue · Nothing is due.
        """
        val BOOK =
            """
            [[lane]]
            id = "red-phone"
            name = "The red phone"
            [[fact]]
            source = "pin(P01)"
            who = "nell"
            place = "Old Mill"
            at = "27 Feb 2028 · 21:27"
            about = 5
            [[fact]]
            source = 'message(nell, 21:38, "Are you")'
            place = "West Library"
            [[fact]]
            source = 'message(nell, 21:41, "Good night")'
            who = "red-phone"
            """.trimIndent()
        val FIRST =
            """
            # Everybody's day · episode 1 · A quiet evening
            28 Feb 2028 · for the writer alone

            ## Ash
            - 19:30 to 19:40 · West Library · You are at West Library · e1.story line 2 · and 1 more
            - 19:50 · Old Mill · You are at Old Mill · e1.story line 4

            ## Nell
            - about 27 Feb 2028, 21:27 · Old Mill · Tram ticket · timeline.toml line 4
            - **27 Feb 2028, 21:27 to 21:38 · nobody speaks for these 24 h 11 min**
            - 21:38 · West Library · Are you coming? · timeline.toml line 10
            - 21:39 · writes · I saw your lamp at the hut. · e1.story line 12 · only with HUT
            - 21:41 · writes · Good night. · e1.story line 14

            ## Kit
            - 19:40 · West Library · Kit: "The lamps are out." · e1.story line 3
            - 19:50 · Old Mill · Kit: "Mind the step." · e1.story line 4

            ## The red phone
            - 21:41 · writes · Good night. · timeline.toml line 13
            """.trimIndent()
        val SECOND =
            """
            # Everybody's day · episode 2 · The same evening
            28 Feb 2028 · for the writer alone

            ## Ash
            - 19:40 · Old Mill · You are at Old Mill · e2.story line 2
            - **19:40 to 23:59 · nobody speaks for these 4 h 19 min**
            - 23:59 · Old Mill · Old Mill · e2.story line 3

            ## Kit
            - 19:40 · Old Mill · Kit: "Nobody is here." · e2.story line 2

            ## What cannot both be true
            - Ash and Kit cannot be at West Library and at Old Mill at 19:40.
              seasons/s1/e1.story, line 3 · 19:40 · West Library · Kit: "The lamps are out."
              seasons/s1/e2.story, line 2 · 19:40 · Old Mill · You are at Old Mill
            """.trimIndent()
    }
}
