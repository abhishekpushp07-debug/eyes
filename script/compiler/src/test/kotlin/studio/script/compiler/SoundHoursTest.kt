package studio.script.compiler

import studio.script.compiler.SoundTitle.Companion.BINDING
import studio.script.compiler.SoundTitle.Companion.SCRIPT
import studio.script.compiler.read.ManifestReader
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The hour of a clock question stands on a thing that he holds. Without it he has no slip to lay, and the story stands still. */
internal class SoundHoursTest : SoundFaults() {
    /** What he answered on an earlier evening decides what he gets on this one. */
    @Test
    fun theRoadBeginsWithTheFirstEvening() {
        val second = "16:22 Nell: [voice note, 0.14]\n16:22 Nell: \"I am down here.\"\n"
        val script = changed(second, on("-LATE", second), SCRIPT).replace(ROOMS, on("LATE", ROOMS))
        val lost = "The player has not surely got 'stair' at this question"
        assertEquals(listOf(lost, lost), told(script, BINDING, before = WAITS))
    }

    @Test
    fun aPinOfAnEarlierEveningIsHisOnTheRoadsThatGaveIt() {
        assertEquals(emptyList(), told(before = PIN))
        assertEquals(LOST, told(before = WAITS + on("LATE", PIN)))
        assertEquals(LOST, told(before = PIN, first = MANUAL), "He has left it lying there")
        val asked = changed(CLOCK, on("LATE", CLOCK), SCRIPT)
        assertEquals(emptyList(), told(asked, before = WAITS + on("LATE", PIN)), "Only who has it is asked")
    }

    /** As long as it lies there he can take it while the question waits. */
    @Test
    fun anOfferIsHisUntilItIsOver() {
        val offered = MANUAL + PINNED
        assertEquals(emptyList(), told(changed(CLOCK, PIN + CLOCK, SCRIPT), offered))
        assertEquals(LOST, told(changed(CLOCK, PIN + AWAY + CLOCK, SCRIPT), offered))
        assertEquals(emptyList(), told(changed(CLOCK, PIN + AWAY + CLOCK, SCRIPT)), "This one was put into his hand")
        assertEquals(LOST, told(changed(CLOCK, WAITS + on("LATE", PIN) + CLOCK, SCRIPT), offered))
        assertEquals(LOST, told(changed(CLOCK, CLOCK + PIN, SCRIPT), offered), "It comes too late")
        val again = told(changed(CLOCK, PIN + CLOCK, SCRIPT), offered, before = PIN, first = MANUAL)
        assertEquals(emptyList(), again, "He left it lying there yesterday, and it lies there again")
    }

    /** Whoever does not hold it gives the other answer, and nobody asks him again. */
    @Test
    fun anAnswerThatShowsAPinGivesNone() {
        val shows = "? What do you show her?\n- [pin P01] The card => Yes.\n- [x] Nothing => No. {GONE}\n"
        assertEquals(LOST, told(changed(CLOCK, WAITS + on("LATE", PIN) + shows + CLOCK, SCRIPT)))
        assertEquals(emptyList(), told(changed(CLOCK, PIN + shows + CLOCK, SCRIPT)))
    }

    @Test
    fun anotherGrantOnEachRoadIsEnough() {
        val either = WAITS + on("LATE", PIN) + on("-LATE", PIN)
        assertEquals(emptyList(), told(changed(CLOCK, either + CLOCK, SCRIPT)))
        assertEquals(emptyList(), told(before = either))
        assertEquals(LOST, told(changed(CLOCK, WAITS + on("LATE", PIN) + CLOCK, SCRIPT)))
        assertEquals(
            emptyList(),
            told(
                changed(CLOCK, on("-LATE", PIN) + CLOCK, SCRIPT),
                before =
                    WAITS + on("LATE", PIN),
            ),
        )
    }

    @Test
    fun aPaperIsThereWithThePinOrTheLineThatOpensIt() {
        val once = WAITS + on("LATE", PIN)
        for (opens in listOf("\"P01\"", "{ episode = 1, anchor = \"pin(P01)\" }")) {
            assertEquals(LOST, told(before = once, opens = opens), opens)
            assertEquals(emptyList(), told(before = PIN, opens = opens), opens)
            assertEquals(LOST, told(changed(CLOCK, once + CLOCK, SCRIPT), opens = opens), opens)
            assertEquals(emptyList(), told(changed(CLOCK, PIN + CLOCK, SCRIPT), opens = opens), opens)
        }
        assertEquals(emptyList(), told(opens = "\"always\""))
        val offered = MANUAL + PINNED
        assertEquals(emptyList(), told(changed(CLOCK, PIN + CLOCK, SCRIPT), offered, opens = "\"P01\""))
    }

    /** What lies in a shut folder is in no list of his. He may have left the lock as it was, or not come to it yet. */
    @Test
    fun aPaperBehindALockIsHisOnceItIsOpen() {
        val must = ASKS.replace(" {OPEN}", "").replace("- [x] Never", "- [ok] It hangs on the wall")

        fun behind(
            script: String,
            folder: String = "papers",
        ) = told(script, PINNED + LOCK.replace("papers\" }", "$folder\" }"), opens = "\"always\"")
        assertEquals(LOST, behind(changed(CLOCK, ASKS + CLOCK, SCRIPT)), "He has left it shut")
        assertEquals(LOST, behind(changed(CLOCK, CLOCK + must, SCRIPT)), "It opens too late")
        assertEquals(emptyList(), behind(changed(CLOCK, must + CLOCK, SCRIPT)))
        assertEquals(emptyList(), behind(changed(CLOCK, ASKS + on("OPEN", CLOCK), SCRIPT)))
        assertEquals(emptyList(), behind(changed(CLOCK, ASKS + CLOCK, SCRIPT), "letters"), "Another folder")
    }

    /** A line of a paper and a row of a list lie behind the same lock as the whole of it. */
    @Test
    fun aLineBehindALockIsHisOnceItIsOpen() {
        for (reads in listOf("line(register, 1)", "row(register, 1)")) {
            for (open in listOf(false, true)) {
                val asked = ASKS + if (open) on("OPEN", CLOCK) else CLOCK
                val read = PINNED.replace("pin(P01)", reads) + LOCK
                val said = told(changed(CLOCK, asked, SCRIPT), read, opens = "\"always\"")
                assertEquals(if (open) emptyList() else LOST, said, reads)
            }
        }
    }

    /** The lock of a phone or of an album shuts no folder, and yesterday's lock is gone today: the phone asks tonight's only. */
    @Test
    fun aLockShutsNothingButItsOwnFolderTonight() {
        for (door in listOf("phone = \"found\"", "album = \"trips\"")) {
            val lock = PINNED + LOCK.replace("folder = \"papers\"", door)
            assertEquals(emptyList(), told(changed(CLOCK, ASKS + CLOCK, SCRIPT), lock, opens = "\"always\""), door)
        }
        assertEquals(emptyList(), told(before = ASKS, first = LOCK, opens = "\"always\""), "The lock of yesterday")
    }

    /** What we cannot count is our limit, and no word may say that his story has a fault. */
    @Test
    fun moreRoadsThanCanBeCountedAreNotHisFault() {
        val flags = List(MANY) { "F$it" }
        val asked = flags.joinToString("") { WAITS.replace("Do you wait", "Do you wait at $it").replace("LATE", it) }
        val script = changed(CLOCK, asked + on(flags.joinToString("+"), PIN) + CLOCK, SCRIPT)
        val said = told(script).single()
        assertContains(said, "Not proven, too many roads lead to this question")
    }

    private fun on(
        flags: String,
        text: String,
    ) = "% IF $flags | A way round\n$text$END"

    /** What is said of [script], after an evening with the lines [before] and of a file that [opens] with something. */
    private fun told(
        script: String = SCRIPT,
        binding: String = PINNED,
        before: String? = null,
        first: String = "",
        opens: String? = null,
    ): List<String> {
        val typed = if (opens == null) binding else binding.replace("pin(P01)", "file(register)")
        val root = title(typed, script).titleDir
        val list = REGISTER.replace("\"document\"", "\"log\"").replace("doc =", "log =")
        val files = if ("row(register" in typed) list else REGISTER
        if (opens != null) root.resolve("files.toml").writeText("$files$opens\n")
        if (before != null) {
            val evenings = root.resolve("title.toml")
            val line = evenings.readText().lines().single { "e1.story" in it }
            val next = line.replace("e1", "e2").replace("number=1", "number=2")
            evenings.writeText(evenings.readText().replace(line, line + next))
            root.resolve("seasons/s1/e1.bind.toml").moveTo(root.resolve("seasons/s1/e2.bind.toml"))
            root.resolve("seasons/s1/e1.bind.toml").writeText(first)
            root.resolve("seasons/s1/e2.story").writeText(script.replace("EP 1", "EP 2").replace("28 Feb", "29 Feb"))
            val lines = SCRIPT.substringBefore("16:20") + before + "! 16:40" + SCRIPT.substringAfter("! 16:40")
            root.resolve("seasons/s1/e1.story").writeText(lines)
        }
        return refusals(assertNotNull(ManifestReader.read(root).getOrNull()))
    }

    private companion object {
        const val WAITS = "? Do you wait?\n- [ok] Yes => You wait. {LATE}\n- [ok] No => You go.\n"
        const val END = "% END\n"
        const val PIN = "+ P01 | The card on the wall | The gong goes at 16:12.\n"
        const val AWAY = "* 16:25 · You are at West Library\n@ Nell\n"
        const val MANUAL = "[[pin]]\nid = \"P01\"\ngrant = \"manual\"\nsource = \"scene\"\n"
        const val MANY = 60
        const val ASKS =
            "? UNLOCK · What opens the papers?\n- [ok] It was in the note => Open. {OPEN}\n- [x] Never => No.\n"
        const val LOCK =
            "[[lock]]\nid = \"case\"\npad = { kind = \"digits\", length = 4 }\nminutes = 1\n" +
                "before = { folder = \"papers\" }\nat = \"UNLOCK\"\nclues = []\n"
        const val REGISTER =
            "[[folder]]\nid = \"letters\"\nname = \"Letters\"\n" +
                "[[folder]]\nid = \"papers\"\nname = \"Papers\"\n[[file]]\nid = \"register\"\nfolder = \"papers\"\n" +
                "name = \"Register\"\nkind = \"document\"\ndate = \"2 Feb 2028\"\ndoc = \"register\"\nvisibleFrom = "
        val PINNED = BINDING.replace("'message(nell, \"The gong\")'", "\"pin(P01)\"")
        val LOST = listOf("The player has not surely seen the source of this hour in time")
        val CLOCK = "? TAPE · When did" + SCRIPT.substringAfter("? TAPE · When did").substringBefore("? TAPE · Which")
        val ROOMS = "? TAPE · Which one" + SCRIPT.substringAfter("? TAPE · Which one").substringBefore("K |")
    }
}
