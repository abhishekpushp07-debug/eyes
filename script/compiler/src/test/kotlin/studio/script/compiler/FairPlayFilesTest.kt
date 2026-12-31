package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What a question can point at besides a message: a file that opens later, and some things of several. */
@Suppress("MagicNumber") // Lines of the sample.
internal class FairPlayFilesTest {
    /** A file opens with a paper or at a line. Before that line he looks for it in vain, and the question waits for good. */
    @Test
    fun aFileThatOpensAtALaterLineIsTooLate() {
        for (answer in listOf(
            "file(list)",
            "line(list,1)",
            "row(calls,1)",
            "details(file(list))",
            "detail(list,made)",
        )) {
            assertEquals(emptyList(), find("$SENT\n$ASK", answer, AT_THE_LINE), answer)
            assertEquals(emptyList(), find("$ASK\n$SENT", answer, ALWAYS), answer)
            val late = find("$ASK\n$SENT", answer, AT_THE_LINE).single()
            assertEquals(ASKED, late.ref?.line, answer)
            val name = if ("calls" in answer) "calls" else "list"
            assertTrue("the file $name of line 7 comes later or not at all" in late.message, late.message)
        }
    }

    /** What the first season gave is on the phone in the second one, by a line and by a paper alike. */
    @Test
    fun aFileOfAnEarlierSeasonIsThereAlready() {
        for (gate in listOf(AT_THE_LINE, "\"P01\"")) {
            assertEquals(emptyList(), find(ASK, "file(list)", gate, before = "$SENT\n+ P01 | Slip | A slip."), gate)
        }
    }

    /** Some of several things are enough, so the question waits for no more than it wants. */
    @Test
    fun aSetThatWantsSomeOfItsThingsNeedsNoMoreThanThose() {
        val early = "06:06 Tove: The van is grey.\n06:07 Tove: The bus is red."
        val late = "06:08 Tove: The tram is blue."
        val three = listOf("van", "bus", "tram").joinToString { "message(tove,\"The $it is\")" }
        val found = (1..3).map { find("$early\n$ASK\n$late", "set($it of $three)").size }
        assertEquals(listOf(0, 0, 1), found)
        val none = find("$ASK\n$early\n$late", "set(1 of $three)").single().message
        assertTrue("the message of line 7 comes later or not at all, and the message of line 8" in none, none)
    }

    /** The binding calls a voice note by its length, and so does whoever looks whether it came in time. */
    @Test
    fun aVoiceNoteIsAnAnswer() {
        val note = "06:06 Tove: [voice note, 0.08]\n06:06 Tove: \"The van is behind the mill.\""
        val target = "message(tove,06:06,\"[\")"
        assertEquals(emptyList(), find("$note\n$ASK", target).map { it.message })
        assertEquals(1, find("$ASK\n$note", target).size)
    }

    /** The only findings of the last season. [before] is the first season, if there is one. */
    private fun find(
        story: String,
        answer: String,
        gate: String = ALWAYS,
        before: String? = null,
    ): List<Problem> {
        val title =
            SmallTitle("@ Tove\n06:05 Tove: Good morning\n$story").bind(
                1,
                PAPERS + BIND.replace("ANSWER", answer),
            )
        val root = title.source.titleDir
        Files.writeString(root.resolve("files.toml"), FILES.replace("GATE", gate))
        before?.let {
            val scripts = root.resolve("seasons/s0").also(Files::createDirectories)
            val script = Files.readString(root.resolve("seasons/s1/e1.story")).replace(story, it)
            Files.writeString(scripts.resolve("e1.story"), script)
            val manifest = root.resolve("title.toml")
            val season = "[[seasons]]\nid = \"s0\"\nname = \"Before\"\n$EPISODES\n[[seasons]]"
            Files.writeString(manifest, Files.readString(manifest).replace("[[seasons]]", season))
        }
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val checked = checkSeason(source, source.manifest.seasons.last())
        assertEquals(emptyList(), checked.problems.filter { it.severity == Severity.ERROR })
        return checked.problems.filter { it.code == ProblemCode.STORY_ANSWER_ABSENT }
    }

    private companion object {
        const val ASKED = 4
        const val SENT = "06:09 Tove: The list is in your files."
        const val ASK = "? What came?\n- [ok] The van => Yes.\n- [x] A bus => No."
        const val ALWAYS = "\"always\""
        const val AT_THE_LINE = "{ episode = 1, anchor = 'message(tove, 06:09, \"The list\")' }"
        const val EPISODES = "episodes = [{ id = \"early\", number = 1, file = \"e1.story\" }]"
        const val BIND = """[[choice]]
at = "What came"
present = "tool"
tool = "search"
[[choice.option]]
at = "The van"
targets = ['ANSWER']
[[choice.option]]
at = "A bus"
targets = ['text("bus")']
"""
        const val PAPERS = """[[doc]]
id = "list"
template = "typed"
pages = ["One van"]
[[log]]
id = "calls"
rows = [{ time = "05:10", text = "Kit" }]
"""
        const val FILES = """[[folder]]
id = "papers"
name = "Papers"
[[file]]
id = "list"
folder = "papers"
name = "List"
kind = "document"
date = "1 Mar 2031"
doc = "list"
visibleFrom = GATE
[[file]]
id = "calls"
folder = "papers"
name = "Calls"
kind = "log"
date = "1 Mar 2031"
log = "calls"
visibleFrom = GATE
"""
    }
}
