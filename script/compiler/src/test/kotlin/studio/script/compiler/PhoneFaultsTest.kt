package studio.script.compiler

import org.junit.Rule
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.emit.Emitter
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the writer may not say about phones and clocks, each with the line and what to do. */
@Suppress("MagicNumber")
internal class PhoneFaultsTest {
    @get:Rule
    val rig = PhoneRig()

    @Test
    fun theClockGoesBackOnlyWhereTheNoteSaysSo() {
        fun clock(note: String) =
            rig.errors(
                "# PHONE: Ash, from 09:00\n@ Kit\n17:30 Kit: Look.\n# PHONE: Kit, $note\n@ Ash\n! 23:59 · Later",
            )
        assertEquals(emptyList(), clock("from 09:05, the same day again"))
        assertEquals(emptyList(), clock("from 09:05, the next day"))
        assertEquals(emptyList(), clock("from 17:31"))
        assertEquals(emptyList(), clock("from 07:00"))
        assertClock("Ten hours are the most", clock("from 07:29, the same day again"))
        assertClock("Ten hours are the most", clock("from 17:31, the same evening again"))
        assertClock("the same day again", clock("from 09:05"))
    }

    @Test
    fun theNextMorningIsTheNextDayAndTheSameMorningIsNot() {
        fun day(note: String): String {
            val (_, pack) =
                rig.played(
                    "# PHONE: Ash, from 09:00\n@ Kit\n17:30 Kit: Look.\n# PHONE: Kit, $note\n@ Ash\n09:06 Ash: Yes.\n! 23:59 · Later",
                )
            return pack.ops
                .filterIsInstance<Op.Say>()
                .last()
                .at
                ?.date
                .toString()
        }
        assertEquals("1 Jan 2030", day("from 09:05, the same day again"))
        assertEquals("2 Jan 2030", day("from 09:05, the next day"))
        assertEquals("2 Jan 2030", day("from 07:00"))
    }

    @Test
    fun whatCameMeanwhileLiesBeforeThePhoneWasTakenUp() {
        fun away(
            block: String,
            line: String,
        ) = rig.errors(
            "# PHONE: Ash, from 07:30\n# AWAY: $block\n@ Kit\n$line\n# AWAY END\n@ Kit\n07:31 Kit: Now.\n! 23:59 · Later",
        )
        assertEquals(emptyList(), away("06:00 to 07:30", "06:10 Kit: Look."))
        assertEquals(emptyList(), away("23:00 to 07:30", "23:10 Kit: Look.\n01:10 Kit: Still."))
        assertClock("outside this AWAY block", away("06:00 to 07:00", "07:10 Kit: Look."))
        assertClock("after the phone was taken up", away("06:00 to 07:45", "06:10 Kit: Look."))
        val question =
            away(
                "06:00 to 07:30",
                "06:10 Kit: Look.\n? Reply\n- [ok] Yes => Kit: \"Good.\"\n- [ok] No => Kit: \"Pity.\"",
            )
        assertContains(question.single().message, "while the phone lies away")
        for (line in listOf(
            "* You wake up and look for the phone.",
            "* Calling · Kit · ringing",
            "! 06:20 · Kit: Up?",
        )) {
            val lived = away("06:00 to 07:30", "06:10 Kit: Look.\n$line")
            assertContains(lived.firstOrNull()?.message.orEmpty(), "while the phone lies away", message = line)
        }
    }

    @Test
    fun itIsAlwaysCertainWhosePhoneItIs() {
        val unsaid =
            rig
                .errors(
                    "@ Kit\n09:00 Kit: Look.\n# PHONE: Ash, from 09:10\n@ Kit\n! 23:59 · Later",
                ).single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE, unsaid.code)
        assertEquals(2, unsaid.ref?.line)
        val alone = rig.errors("# PHONE: Kit, from 09:00\n@ Kit\n09:01 Kit: Look.\n! 23:59 · Later").single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE, alone.code)
        assertEquals(3, alone.ref?.line)
        val stranger = rig.errors(PhoneRig.HOUR, "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n").first()
        assertEquals(ProblemCode.BIND_PHONE_INVALID, stranger.code)
        assertContains(stranger.message, "'Kit' has no phone")
    }

    /** A mistake in the file is told at its line, and never as an exception. */
    @Test
    fun aFaultInTheFileIsToldAtItsLine() {
        for ((phones, line) in listOf(
            "[[phone]]\nid = \"a-b\"\nowner = \"ash\"\n" to 1,
            "[[phone]]\nid = \"ash\"\nowner = \"nobody\"\n" to 3,
            "[[phone]]\nid = \"ash\"\nowner = \"ash\"\nskin = \"WOOD\"\n" to 4,
            "[[phone]]\nid = \"ash\"\n" to 1,
            "[[phone]\n" to 1,
        )) {
            val faults = rig.errors(PhoneRig.HOUR, phones).filter { it.ref?.file == "book/phones.toml" }
            assertTrue(faults.any { it.ref?.line == line }, "$phones: $faults")
        }
    }

    /** Every phone has its own colours, so each is looked at, and the fault stands in its own row. */
    @Test
    fun theColoursOfEveryPhoneMustBeReadable() {
        fun told(look: String): List<Pair<Int?, String>> {
            val first = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n"
            val phones = "$first[[phone]]\nid = \"kit\"\nowner = \"kit\"\n[phone.profile]\n$look\n"
            return Emitter
                .prepare(rig.source(PhoneRig.HOUR, phones), CompileOptions())
                .compilation.problems
                .filter { it.ref?.file == "book/phones.toml" }
                .map { it.ref?.line to it.message }
        }
        assertEquals(emptyList(), told("case = \"#B8683C\"\ntokens = { accent = \"#8FD3FF\" }"))
        val (line, dim) = told("dark = true\ntokens = { accent = \"#23302F\" }").single()
        assertEquals(9, line)
        assertContains(dim, "less than 4.5:1")
        val (row, blue) = told("carrier = \"Hill\"\ncase = \"blue\"").single()
        assertEquals(9, row)
        assertContains(blue, "is no colour")
        assertContains(told("case = \"#101010\"").single().second, "hardly seen")
    }

    private fun assertClock(
        words: String,
        problems: List<Problem>,
    ) {
        val problem = problems.first()
        assertEquals(ProblemCode.STORY_PHONE_CLOCK, problem.code, problems.toString())
        assertContains(problem.message, words)
    }
}
