package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** He reads an old conversation in the file that holds it. So its lines are an answer once that file is open, and no earlier. */
@Suppress("MagicNumber")
internal class FairPlayOldChatTest {
    @Test
    fun aFileThatIsOpenBeforeTheQuestionPutsItsLinesInHisHands() {
        for (answer in ANSWERS) {
            assertEquals(emptyList(), find(ASK, file("\"always\""), answer), answer)
            assertEquals(emptyList(), find("$SENT\n$ASK", file(AT_THE_LINE), answer), answer)
            assertEquals(emptyList(), find("$SLIP\n$ASK", file("\"P01\""), answer), answer)
        }
    }

    /** The writer reads which file it is and which line opens it, whatever he has asked for. */
    @Test
    fun aFileThatOpensAfterTheQuestionIsToldWithItsLine() {
        val late = "6: On every road $COMES the old chat in the file year of line 9 comes later or not at all. $MEANT"
        for (answer in ANSWERS) {
            assertEquals(listOf(late), find("$ASK\n$SENT", file(AT_THE_LINE), answer), answer)
            assertEquals(listOf(late), find("$ASK\n$SLIP", file("\"P01\""), answer), answer)
        }
        assertEquals(emptyList(), find("# MEANT: he finds out later\n$ASK\n$SENT", file(AT_THE_LINE)))
    }

    /** A question that waits is still there when its file opens, and he answers it then. */
    @Test
    fun aFileThatOpensWhileTheQuestionWaitsIsInTime() {
        for (answer in ANSWERS) {
            assertEquals(emptyList(), find("$ASK\n$SENT", file(AT_THE_LINE), answer, WAITS), answer)
            assertEquals(emptyList(), find("$ASK\n$SLIP", file("\"P01\""), answer, WAITS), answer)
        }
        assertEquals(1, find("$ASK\n$SENT", "", LINE, WAITS).size, "It waits for good")
    }

    /** Neither the phone nor the robot has a way to such a line. */
    @Test
    fun aConversationInNoFileIsRefused() {
        val never =
            "6: On every road $COMES the old chat comes in no file, so nobody can open it: " +
                "files.toml wants a [[file]] with thread = \"old\". $MEANT"
        for (answer in ANSWERS) assertEquals(listOf(never), find(ASK, "", answer), answer)
    }

    /** Another old conversation lies open. The line does not stand in it, and it is not in the way of the one that holds it. */
    @Test
    fun aFileWithAnotherOldConversationIsNone() {
        val other = file("\"always\"", "copy").replace("thread = \"old\"", "thread = \"attic\"")
        val story = "@ ARCHIVE · Attic\n26 Feb 2031 Tove: Mind the step.\n$OLD\n@ Tove\n06:05 Tove: Good morning\n$ASK"
        val none =
            "the old chat comes in no file, so nobody can open it: " +
                "files.toml wants a [[file]] with thread = \"old\""
        assertEquals(listOf("8: On every road $COMES $none. $MEANT"), season(listOf(story), other, asked = 1))
        assertEquals(emptyList(), season(listOf(story), other + file("\"always\""), asked = 1))
    }

    @Test
    fun aFileThatOpensOnOneRoadIsMissedOnTheOther() {
        for ((opens, line) in listOf(AT_THE_LINE to SENT, "\"P01\"" to SLIP)) {
            val found = find("$WAY\n% IF LEFT | Left\n$line\n% END\n$ASK", file(opens))
            val told = "On IF -LEFT $COMES the old chat in the file year of line 10 comes later or not at all."
            assertEquals(listOf("12: $told $MEANT"), found, opens)
            assertEquals(emptyList(), find("$WAY\n% IF LEFT | Left\n$line\n$ASK\n% END", file(opens)), opens)
        }
    }

    /** One of them is enough, wherever the other one is. */
    @Test
    fun oneOpenFileOfTwoIsEnough() {
        val late = file("\"P01\"", "copy")
        assertEquals(emptyList(), find("$ASK\n$SLIP", file("\"always\"") + late))
        assertEquals(emptyList(), find("$SENT\n$ASK\n$SLIP", file(AT_THE_LINE) + late))
        val each = "$WAY\n% IF LEFT | Left\n$SENT\n% END\n% IF -LEFT | Right\n$SLIP\n% END\n$ASK"
        assertEquals(emptyList(), find(each, file(AT_THE_LINE) + late))
        val told =
            listOf("year of line 9", "copy of line 10")
                .joinToString(", and ") { "the old chat in the file $it comes later or not at all" }
        assertEquals(
            listOf("6: On every road $COMES $told. $MEANT"),
            find(
                "$ASK\n$SENT\n$SLIP",
                file(AT_THE_LINE) + late,
            ),
        )
    }

    /** The phone cannot tell whose line it is when two open files hold it, and takes it from neither. */
    @Test
    fun twoOpenFilesAreWorseThanOne() {
        val both = file("\"always\"") + file("\"always\"", "copy")
        val twice = "the old chat comes in two files that are always open, and then nobody can hand in a line of it"
        assertEquals(listOf("6: On every road $COMES $twice. $MEANT"), find(ASK, both))
        assertEquals(emptyList(), find(ASK, both, "thread(old)"), "All of it is all of it in either file")
        val second = file("\"always\"") + file("\"P01\"", "copy")
        val beside = "the file copy of line 10 comes as well, $NOBODY"
        val branch = "$WAY\n% IF LEFT | Left\n$SLIP\n% END\n$ASK"
        assertEquals(listOf("12: On IF LEFT $COMES $beside. $MEANT"), find(branch, second))
        // Both came by a line of their own. What he has is not told as missing.
        val first = "the file year of line 6 comes as well, $NOBODY"
        val told = beside.replace("line 10", "line 7") + ", and " + first
        val each = file(AT_THE_LINE) + file("\"P01\"", "copy")
        assertEquals(listOf("8: On every road $COMES $told. $MEANT"), find("$SENT\n$SLIP\n$ASK", each))
    }

    /** While the question waits he can still open the first file. A second one that comes meanwhile found him ready before. */
    @Test
    fun whatComesWhileTheQuestionWaitsIsInTime() {
        val pinned = file("\"P01\"", "copy")
        assertEquals(1, find("$ASK\n$SLIP", pinned).size)
        assertEquals(emptyList(), find("$ASK\n$SLIP", pinned, resolve = OPTIONAL))
        assertEquals(emptyList(), find("$ASK\n$SLIP", file("\"always\"") + pinned, resolve = OPTIONAL))
        assertEquals(1, find("$SLIP\n$ASK", file("\"always\"") + pinned, resolve = OPTIONAL).size)
    }

    /** He needs both, and only what is not there yet is told. */
    @Test
    fun anOldLineAndALiveOneAreAskedForTogether() {
        val both = "set($LINE, message(tove,\"The list\"))"
        assertEquals(emptyList(), find("$SENT\n$ASK", file("\"always\""), both))
        val live = "the message of line 9 comes later or not at all"
        assertEquals(listOf("6: On every road $COMES $live. $MEANT"), find("$ASK\n$SENT", file("\"always\""), both))
        val old = "the old chat in the file year of line 10 comes later or not at all"
        assertEquals(listOf("7: On every road $COMES $old. $MEANT"), find("$SENT\n$ASK\n$SLIP", file("\"P01\""), both))
    }

    /** What an earlier evening has opened stays open. What a later one opens is told with its chapter. */
    @Test
    fun theFileMayOpenOnAnotherEvening() {
        val file = file(AT_THE_LINE)
        val old = "$OLD\n@ Tove\n06:05 Tove: Good morning"
        assertEquals(
            emptyList(),
            season(listOf("@ Tove\n06:05 Tove: Good morning\n$SENT", "$old\n$ASK"), file, asked = 2),
        )
        val next = file.replace("episode = 1", "episode = 2")
        val late = season(listOf("$old\n$ASK", "@ Tove\n06:05 Tove: Good morning\n$SENT"), next, asked = 1)
        val told = "the old chat in the file year of e2 line 4 comes later or not at all"
        assertEquals(listOf("6: On every road $COMES $told. $MEANT"), late)
    }

    /** The evenings count before the lines: the last line of yesterday is earlier than the first one of today. */
    @Test
    fun aSecondFileOfAnotherEveningIsInTheWayFromThenOn() {
        val both = file("\"always\"") + file(AT_THE_LINE, "copy")
        val long = "@ Tove\n" + (0..8).joinToString("\n") { "06:0$it Tove: Word $it of nine." }
        val asked = "$OLD\n@ Tove\n06:05 Tove: Good morning\n$ASK"
        val told = "the file copy of e1 line 12 comes as well, $NOBODY"
        assertEquals(
            listOf("6: On every road $COMES $told. $MEANT"),
            season(listOf("$long\n$SENT", asked), both, asked = 2),
        )
        val next = both.replace("episode = 1", "episode = 2")
        val late = "$OLD\n${long.replace("Word 5 of nine.", "Good morning")}\n$ASK"
        assertEquals(emptyList(), season(listOf(late, "@ Tove\n$SENT"), next, asked = 1))
    }

    /** Eight lines of one conversation are one thing to have, not eight. */
    @Test
    fun manyLinesOfOneConversationComeTogether() {
        val lines = (1..8).joinToString("\n") { "2$it Feb 2031 Tove: Word $it of eight." }
        val all = (1..8).joinToString { "message(old,\"Word $it\")" }
        val files = file("\"always\"") + file("\"P01\"", "copy")

        fun asked(story: String) = season(listOf("@ ARCHIVE · Old\n$lines\n@ Tove\n$story"), files, 1, "set($all)")
        assertEquals(emptyList(), asked("06:05 Tove: Good morning\n$ASK\n$SLIP"))
        assertEquals(1, asked("06:05 Tove: Good morning\n$SLIP\n$ASK").size)
    }

    private fun find(
        story: String,
        files: String,
        answer: String = LINE,
        resolve: String = "",
    ): List<String> = season(listOf("$OLD\n@ Tove\n06:05 Tove: Good morning\n$story"), files, 1, answer, resolve)

    /** Line and words of every finding. A draft and a release say the same, one as a warning and one as an error. */
    private fun season(
        episodes: List<String>,
        files: String,
        asked: Int,
        answer: String = LINE,
        resolve: String = "",
    ): List<String> {
        val root =
            SmallTitle(*episodes.toTypedArray())
                .bind(asked, BIND.replace("ANSWER", answer).replace("RESOLVE", resolve))
                .source.titleDir
        val cast = root.resolve("cast.toml")
        if ("Attic" in episodes.first()) Files.writeString(cast, Files.readString(cast) + ATTIC)
        if (files.isNotEmpty()) {
            Files.writeString(root.resolve("files.toml"), "[[folder]]\nid = \"papers\"\nname = \"Papers\"\n$files")
        }
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val checked = checkSeason(source, source.manifest.seasons.single()).problems
        assertEquals(emptyList(), checked.filter { it.severity == Severity.ERROR })
        val draft = checked.filter { it.code == CODE }
        val release = Emitter.prepare(source, CompileOptions(release = true)).compilation.problems
        assertEquals(draft.map { it.copy(severity = Severity.ERROR) }, release.filter { it.code == CODE })
        return draft.map { "${it.ref?.line}: ${it.message}" }
    }

    private companion object {
        val CODE = ProblemCode.STORY_ANSWER_ABSENT
        const val COMES = "this question can come before its answer:"
        const val MEANT = "If it is meant, write '# MEANT: why' above it."
        const val NOBODY = "and nobody can hand in a line of an old chat in two open files"
        const val OLD = "@ ARCHIVE · Old\n27 Feb 2031 Tove: The key hangs behind the clock."
        const val ATTIC =
            "[[threads]]\nid = \"attic\"\nwritten = \"ARCHIVE · Attic\"\ntitle = \"Attic\"\nkind = \"ARCHIVE\"\n" +
                "host = \"chat\"\nmembers = [\"ona\", \"tove\"]\n"
        const val LINE = "message(old,\"The key\")"
        val ANSWERS = listOf(LINE, "phrase($LINE,\"the clock\")", "against(said,$LINE)", "thread(old)")
        const val SENT = "06:09 Tove: The list is in your files."
        const val SLIP = "+ P01 | Slip | A slip."
        const val WAY = "? Which way?\n- [ok] Left => Fine. {LEFT}\n- [ok] Right => Fine."
        const val ASK = "? What came?\n- [ok] The key => Yes.\n- [x] A bus => No."
        const val OPTIONAL = "resolve = \"optional\""
        const val AT_THE_LINE = "{ episode = 1, anchor = 'message(tove, 06:09, \"The list\")' }"
        const val TOOL = "tool = \"search\"\n"
        const val WAITS = "resolve = \"optional\"\n"
        const val BIND = """[[choice]]
at = "What came"
present = "tool"
tool = "search"
RESOLVE
[[choice.claim]]
id = "said"
from = 'message(tove, "Good morning")'
[[choice.option]]
at = "The key"
targets = ['ANSWER']
[[choice.option]]
at = "A bus"
targets = ['text("bus")']
"""

        fun file(
            opens: String,
            id: String = "year",
        ) = "[[file]]\nid = \"$id\"\nfolder = \"papers\"\nname = \"$id\"\nkind = \"old-chat\"\n" +
            "date = \"1 Mar 2031\"\nthread = \"old\"\nvisibleFrom = $opens\n"
    }
}
