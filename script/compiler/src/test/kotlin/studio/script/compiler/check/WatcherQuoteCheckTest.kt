package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.script.compiler.CheckedSeason
import studio.script.compiler.SmallTitle
import studio.script.compiler.checkSeason
import studio.script.compiler.storySource
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.OptionDef
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Lines of made-up seasons.
internal class WatcherQuoteCheckTest {
    private fun problems(id: String): List<Problem> {
        val source = storySource(id)
        return checkSeason(source, source.manifest.seasons.first()).quotes()
    }

    private fun CheckedSeason.quotes() = problems.filter { it.code == WatchCodes.QUOTE }

    private fun lines(problems: List<Problem>) =
        problems.associate {
            "${it.ref?.file?.substringAfterLast('/')}:${it.ref?.line}" to
                it.message.substringBefore(". ")
        }

    @Test
    fun fiveQuotationsThatCannotBeAndTheirRepair() {
        val never = "but those words have reached"
        assertEquals(
            mapOf(
                "e1.story:7" to "'rask' quotes seasons/s1/e1.story:3, in 'Tove', $never 'rask' not by then",
                "e1.story:13" to "'runa' quotes seasons/s1/e1.story:9, in 'GROUP · Yard', $never 'runa' not by then",
                "e1.story:18" to "'runa' quotes seasons/s1/e1.story:15, said face to face, $never 'runa' not by then",
                "e2.story:9" to "'rask' quotes seasons/s1/e2.story:6, in 'Tove', $never 'rask' not if CUT",
                "e2.story:15" to "'rask' quotes seasons/s1/e2.story:11, in 'Rask', $never 'rask' not if QUIET",
            ),
            lines(problems("_fixtures/bad-watch/broken")),
        )
        assertEquals(emptyMap(), lines(problems("_fixtures/bad-watch/mended")))
    }

    @Test
    fun noTitleThatIsThereQuotesByMistake() {
        val titles = Fixtures.repoRoot().resolve("titles")
        val real = Files.list(titles).use { all -> all.filter { Files.exists(it.resolve("title.toml")) }.toList() }
        val ids = real.map { it.fileName.toString() }.filterNot { it.startsWith("_") }
        assertTrue(ids.size > 1)
        for (id in ids + listOf("_fixtures/mini", "_fixtures/p53", "_fixtures/p61")) {
            assertEquals(emptyList(), problems(id).map { it.ref?.line }, "findings in $id")
        }
    }

    private fun small(vararg episodes: String): List<Int?> = SmallTitle(*episodes).with().quotes().map { it.ref?.line }

    @Test
    fun wordsCanComeByAThirdPersonOrFromAnEarlierDay() {
        val first = "@ Tove\n09:00 Tove: Purple snow falls on the harbour."
        val quote = "@ Rask\n12:00 Rask: \"purple snow falls on the harbour\", she says."
        assertEquals(listOf<Int?>(3), small(first, quote))
        assertEquals(
            emptyList(),
            small(first, "@ GROUP · Yard\n11:00 Ona: Purple snow falls on the harbour, she says.\n$quote"),
        )
        assertEquals(emptyList(), small("$first\n$quote".replace("Tove", "Rask")), "his own words")
        assertEquals(
            listOf<Int?>(3),
            small(first, "@ Rask\n11:00 ME: Purple snow, imagine.\n$quote").map { it?.dec()?.dec() },
        )
    }

    /** She cannot have it from a message that she has not opened. */
    @Test
    fun aMessageThatWasOnlyDeliveredCannotBeQuotedYet() {
        val sent = "@ Tove\n# TICKS: two\n09:00 ME: Purple snow falls on the harbour."
        val quote = "@ GROUP · Yard\n09:10 Tove: \"Purple snow falls on the harbour\", is it?"
        assertEquals(listOf<Int?>(6), small("$sent\n$quote"))
        assertEquals(emptyList(), small("$sent\n$quote".replace("# TICKS: two", "# TICKS: blue")))
        assertEquals(emptyList(), small("$sent\n* Tove · online\n$quote"))
        assertEquals(emptyList(), small("$sent\n09:09 Tove: Oh.\n$quote"))
        assertEquals(
            emptyList(),
            small("$sent\n09:10 Tove: \"Purple snow falls on the harbour\", is it?"),
            "she answers it",
        )
    }

    @Test
    fun theWriterCanBindALineOrLetItGo() {
        val title =
            SmallTitle(
                "@ Tove\n09:00 Tove: Purple snow falls on the harbour.",
                "@ Rask\n12:00 Rask: So the harbour is purple now.\n12:01 Rask: It says \"purple snow falls on the harbour\"",
            )
        val rows = "[[quote]]\nat = 'e2 message(rask, \"So the\")'\nof = 'e1 message(tove, \"Purple\")'"
        val bound = title.with("watch" to rows).quotes().map { it.ref?.line }
        assertEquals(setOf<Int?>(3, 4), bound.toSet(), "a line without marks is a quotation when he says so")
        assertTrue(title.with("watch" to rows).quotes().all { "e1.story:3, in 'Tove', but" in it.message })
        val free = title.with("watch" to "[[quote]]\nat = 'e2 message(rask, \"It says\")'")
        assertEquals(emptyList(), free.problems.map { it.message })
    }

    @Test
    fun anEverydayPhraseIsNoQuotation() {
        val said =
            listOf(
                "Good night, sleep well, see you tomorrow",
                "Kal subah 9 baje ghar pe milte hain",
                "मैं कल सुबह घर पर हूँ",
                "I will call you back in five minutes",
            )
        val tove = said.joinToString("\n") { "09:00 Tove: $it." }
        val rask = said.joinToString("\n") { "10:00 Rask: \"$it\", ha." }
        assertEquals(emptyList(), small("@ Tove\n$tove\n@ Rask\n$rask"))
    }

    @Test
    fun aQuotationIsFoundInAnyWriting() {
        val said =
            listOf(
                "Purani haveli ke peeche lal gaadi khadi hai" to "\"purani haveli ke peeche LAL gaadi khadi hai\"",
                "पुरानी हवेली के पीछे लाल गाड़ी है।" to "“पुरानी हवेली के पीछे लाल गाड़ी”",
                "Don’t open the green suitcase 🧳 yet!" to "'dont open the green suitcase'",
            )
        for ((line, quote) in said) {
            assertEquals(listOf<Int?>(5), small("@ Tove\n09:00 Tove: $line\n@ Rask\n10:00 Rask: $quote"), line)
            assertEquals(
                emptyList(),
                small("@ Tove\n09:00 Tove: $line\n@ Rask\n10:00 Rask: $quote".replace(quote, line)),
            )
        }
    }

    @Test
    fun twoLinesThatNeverStandInOneWorldAccuseNobody() {
        val script =
            "@ Tove\n? Lend it?\n- [ok] Yes => Good. {LENT}\n- [ok] No => Fine.\n" +
                "% IF LENT | One\n09:01 Tove: Purple snow falls on the harbour.\n% END\n" +
                "% IF -LENT | Two\n@ Rask\n10:00 Rask: \"purple snow falls on the harbour\", they say.\n% END"
        assertEquals(emptyList(), small(script))
    }

    @Test
    fun namesAloneAreNoQuotation() {
        assertEquals(
            emptyList(),
            small("@ Tove\n09:00 Tove: Tove and Runa at the Yard.\n@ Rask\n10:00 Rask: \"Tove and Runa at the Yard\"?"),
        )
    }

    @Test
    fun whoeverHadNearlyAllOfItCanSayTheRest() {
        assertEquals(
            emptyList(),
            small(
                "@ Tove\n09:00 Tove: Purple snow falls on the harbour again.\n" +
                    "@ GROUP · Yard\n09:30 Ona: Purple snow falls on the harbour.\n" +
                    "@ Rask\n10:00 Rask: \"purple snow falls on the harbour again\"",
            ),
        )
    }

    @Test
    fun anOldConversationCanBeQuotedOnlyByThoseWhoSatInIt() {
        val old = "@ ARCHIVE · Old\n28 Feb 2030 Tove: Purple snow falls on the harbour.\n"
        assertEquals(listOf<Int?>(5), small("$old@ Rask\n10:00 Rask: \"purple snow falls on the harbour\""))
        assertEquals(emptyList(), small("$old@ Tove\n10:00 Tove: \"purple snow falls on the harbour\""))
    }

    /** The scene names nobody, but the answer says whose face it is. */
    @Test
    fun whatIsSaidToAFaceStaysThere() {
        val script =
            "@ Tove\n? Tell her.\n- [ok] Here => {HERE}\n- [ok] At the door => Twelve minutes there. {FACE}\n" +
                "% IF FACE | Off the phone\n* You say it into her ear. \"Purple snow falls on the harbour.\"\n% END\n" +
                "@ Rask\n10:00 Rask: \"purple snow falls on the harbour\""
        val title = SmallTitle(script)
        val nobody = title.with().quotes().single()
        assertContains(nobody.message, "not if -FACE", message = "a scene that names nobody is heard by anybody")
        val told =
            title.channel { (here, door) ->
                val face = listOf(ContactTarget(ContactId("tove")))
                listOf(here, OptionDef(door.label, outcome = door.outcome, flags = door.flags, targets = face))
            }
        assertContains(WatcherQuoteCheck.check(told).single().message, "'rask' not by then")
    }
}
