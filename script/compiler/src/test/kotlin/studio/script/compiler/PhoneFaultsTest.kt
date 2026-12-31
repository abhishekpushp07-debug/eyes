package studio.script.compiler

import org.junit.Rule
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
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
                "# PHONE: Ash, from 09:00\n@ Kit\n17:30 Kit: Look.\n# PHONE: Kit, $note\n@ Ash\n! Later",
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
                    "# PHONE: Ash, from 09:00\n@ Kit\n17:30 Kit: Look.\n# PHONE: Kit, $note\n@ Ash\n09:06 Ash: Yes.\n! Later",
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
            "# PHONE: Ash, from 07:30\n# AWAY: $block\n@ Kit\n$line\n# AWAY END\n@ Kit\n07:31 Kit: Now.\n! Later",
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
    fun aBlockInsideABlockIsRefused() {
        val nested =
            rig.errors(
                "# PHONE: Ash, from 07:30\n# AWAY: 06:00 to 07:30\n@ Kit\n06:10 Kit: Look.\n# AWAY: 06:20 to 07:00\n" +
                    "06:30 Kit: Still.\n# AWAY END\n# AWAY END\n@ Kit\n07:31 Kit: Now.\n! Later",
            )
        assertContains(nested.joinToString { it.message }, "Close this stretch")
    }

    @Test
    fun itIsAlwaysCertainWhosePhoneItIs() {
        val unsaid =
            rig
                .errors(
                    "@ Kit\n09:00 Kit: Look.\n# PHONE: Ash, from 09:10\n@ Kit\n! Later",
                ).single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE, unsaid.code)
        assertEquals(2, unsaid.ref?.line)
        val alone = rig.errors("# PHONE: Kit, from 09:00\n@ Kit\n09:01 Kit: Look.\n! Later").single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE, alone.code)
        assertEquals(3, alone.ref?.line)
        val stranger = rig.errors(PhoneRig.HOUR, "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n").first()
        assertEquals(ProblemCode.BIND_PHONE_INVALID, stranger.code)
        assertContains(stranger.message, "'Kit' has no phone")
    }

    /** A mistake in the file is told at its line, and never as an exception. */
    @Test
    fun aFaultInTheFileIsToldAtItsLine() {
        val ash = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n"
        val invalid = ProblemCode.BIND_INVALID
        for ((phones, fault) in listOf(
            "[[phone]]\nid = \"a-b\"\nowner = \"ash\"\n" to (invalid to 2),
            "[[phone]]\nid = \"ash\"\nowner = \"nobody\"\n" to (invalid to 3),
            "${ash}skin = \"WOOD\"\n" to (invalid to 4),
            "${ash}guests = [\"nobody\"]\n" to (invalid to 4),
            "[[phone]]\nid = \"ash\"\n" to (invalid to 1),
            "$ash$ash" to (ProblemCode.BIND_DUPLICATE_KEY to 4),
            "[[phone]\n" to (ProblemCode.PARSE_TOML to 1),
        )) {
            assertContains(faults(phones), fault, phones)
        }
    }

    /** A folder that nobody has made, at the word that names it. One folder on two phones is refused with the file. */
    @Test
    fun aPhoneHasOnlyFoldersOfTheTitle() {
        fun told(
            folders: String,
            files: String? = null,
        ) = rig
            .errors(
                PhoneRig.HOUR,
                PHONES.replace("owner = \"kit\"", "owner = \"kit\"\nfolders = $folders"),
                papers = files,
            ).map { Triple(it.code, it.ref?.line, it.message) }
        val (code, line, message) = told("[\"bag\", \"desk\"]", FOLDER).single()
        assertEquals(ProblemCode.BIND_PHONE_INVALID to 7, code to line)
        assertContains(message, "'desk' is no folder of files.toml: bag")
        assertContains(told("[\"bag\"]").single().third, "it has none")
        assertEquals(emptyList(), told("[\"bag\"]", FOLDER))
        val twice = PHONES.replace("owner =", "folders = [\"bag\"]\nowner =")
        assertEquals(
            setOf(ProblemCode.BIND_INVALID),
            rig.errors(PhoneRig.HOUR, twice, papers = FOLDER).map { it.code }.toSet(),
        )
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
                .filter { it.ref?.file == "book/phones.toml" && !it.isAlike }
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

    /** What title.toml may not say of its phone, phones.toml may not say of one. */
    @Test
    fun theLookOfAPhoneIsCheckedLikeThatOfTheTitle() {
        val kit = "[[phone]]\nid = \"kit\"\nowner = \"kit\"\n"
        val ash = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n[phone.profile]\nbattery = 64\n"
        for (value in listOf("battery = 1000", "onlineLingerMs = -5", "ghostKeyboardLabel = \"\"")) {
            val faults = faults("$ash$kit[phone.profile]\ncarrier = \"Net\"\n$value\n")
            assertEquals(listOf(ProblemCode.BIND_PHONE_INVALID to 11), faults, value)
        }
        // The colours of a phone lie over those of the title, so whether they can be read is measured there.
        val pale = "tokens = { surface0 = \"#FFFFFF\", onSurfaceHigh = \"#FFFFFF\" }\n"
        assertEquals(listOf(ProblemCode.PARSE_VALUE_INVALID to 6), faults("$ash$pale$kit"))
        assertEquals(
            listOf(ProblemCode.BIND_PHONE_INVALID to 6),
            faults("${ash}tokens = { surfaec = \"#FFFFFF\" }\n$kit"),
        )
    }

    /** The lock screen is the first he sees of another phone. Two that are the same say nothing of whose it is. */
    @Test
    fun twoPhonesWithTheSameLockScreenAreToldTheWriterWithWhatToDo() {
        fun alike(
            ash: String,
            kit: String,
        ) = rig
            .problems(PhoneRig.HOUR, phone("ash", ash) + phone("kit", kit))
            .filter { it.isAlike }
        val plain = alike("", "carrier = 'Net'").single()
        assertEquals(ProblemCode.BIND_PHONE_INVALID to Severity.WARNING, plain.code to plain.severity)
        assertEquals("book/phones.toml" to 6, plain.ref?.file to plain.ref?.line)
        assertContains(plain.message, "'kit' has the same lock screen as 'ash'")
        assertContains(plain.message, "'wallpaper' of its own under [phone.profile]")
        assertEquals(1, alike("wallpaper = 'sea'", "wallpaper = 'sea'").size)
        assertEquals(1, alike("wallpaper = 'sea'", "wallpaper = 'hill'\nlockWallpaper = 'sea'").size)
        assertEquals(1, alike("", "tokens = { accent = '#8FD3FF' }").size, "The accent is not seen on the lock")
        // What the message asks for, and a light phone beside a dark one.
        assertEquals(emptyList(), alike("wallpaper = 'sea'", "wallpaper = 'hill'"))
        assertEquals(emptyList(), alike("", "wallpaper = 'hill'"))
        assertEquals(emptyList(), alike("", "dark = false"))
    }

    private fun phone(
        id: String,
        look: String,
    ) = "[[phone]]\nid = '$id'\nowner = '$id'\n[phone.profile]\n$look\n"

    private val Problem.isAlike get() = "same lock screen" in message

    /** But for phones that look alike, which have a test of their own. */
    private fun faults(phones: String): List<Pair<ProblemCode, Int?>> =
        rig
            .problems(PhoneRig.HOUR, phones)
            .filter { it.ref?.file == "book/phones.toml" && !it.isAlike }
            .map { it.code to it.ref?.line }

    private fun assertClock(
        words: String,
        problems: List<Problem>,
    ) {
        val problem = problems.first()
        assertEquals(ProblemCode.STORY_PHONE_CLOCK, problem.code, problems.toString())
        assertContains(problem.message, words)
    }

    private companion object {
        const val FOLDER = "[[folder]]\nid = \"bag\"\nname = \"Bag\"\n"
        val PHONES = listOf("ash", "kit", "nana").joinToString("\n") { "[[phone]]\nid = \"$it\"\nowner = \"$it\"" }
    }
}
