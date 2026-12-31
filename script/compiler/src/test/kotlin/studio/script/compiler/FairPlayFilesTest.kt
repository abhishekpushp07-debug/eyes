package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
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

    /** The same words in the chat of somebody else are not the message that is meant. */
    @Test
    fun theWordsOfAnotherChatAreNotTheMessage() {
        val rask = "@ Rask\n06:06 Rask: The van is gone.\n@ Tove\n06:08 Tove: Well?"
        val tove = "06:09 Tove: The van is gone."
        val target = "message(tove,\"The van\")"
        assertEquals(emptyList(), find("$rask\n$tove\n$ASK", target))
        assertContains(find("$rask\n$ASK\n$tove", target).single().message, "the message of line 11 comes later")
    }

    @Test
    fun aPhotoIsAnAnswerWithItsWordsAndWithout() {
        for (said in listOf("[photo] The van", "[photo]", "[2 photos]")) assertAnswers(said)
    }

    /** FairPlay writes its own words for a message, and for a voice note they are not the ones that the binding writes. */
    @Test
    fun aVoiceNoteIsAnAnswer() = assertAnswers("[voice note, 0.08]\n06:06 Tove: \"The van is behind the mill.\"")

    /** With the photo or the note it is fair, and before it is not. */
    private fun assertAnswers(said: String) {
        val target = "message(tove,06:06,\"[\")"
        assertEquals(emptyList(), find("06:06 Tove: $said\n$ASK", target).map { it.message }, said)
        assertEquals(1, find("$ASK\n06:06 Tove: $said", target).size, said)
    }

    /** Whoever leaves the paper lying has no paper. */
    @Test
    fun theWrongAnswerToAnOfferBringsNoPaper() {
        val ways = "- [ok] Take it. => Good. {TAKEN}\n- [x] Leave it. => As you like. {LEFT}"
        val offer = "? Take the slip?\n$ways\n+ P01 | Slip | A slip.\n06:06 Ona: Well then."
        assertEquals(emptyList(), find("$offer\n% IF TAKEN | asks\n$ASK\n% END", "pin(P01)", more = OFFER))
        val left = find("$offer\n% IF LEFT | asks\n$ASK\n% END", "pin(P01)", more = OFFER).single().message
        assertContains(left, "pin P01 comes only with the right answer to line 4")
    }

    /** The picture on a paper comes with the paper, also if another place shows it much later. */
    @Test
    fun aPictureOnAPaperComesWithThePaper() {
        val slip = "+ P01 | Slip | A slip."
        val again = "+ P02 | Copy | The slip once more."
        val target = "hotspot(slip-card, corner)"
        assertEquals(emptyList(), find("$slip\n$ASK\n$again", target, more = CARD))
        assertEquals(1, find("$ASK\n$slip\n$again", target, more = CARD).size)
    }

    /** The only findings of the last season. [before] is the first season, if there is one. */
    private fun find(
        story: String,
        answer: String,
        gate: String = ALWAYS,
        before: String? = null,
        more: String = "",
    ): List<Problem> {
        val title =
            SmallTitle("@ Tove\n06:05 Tove: Good morning\n$story").bind(
                1,
                PAPERS + BIND.replace("ANSWER", answer) + more,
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
        const val OFFER = """[[choice]]
at = "Take the slip"
present = "action"
resolve = "optional"
[[choice.option]]
at = "Take it"
targets = ['thread(tove)']
[[choice.option]]
at = "Leave it"
targets = ['text("Leave it.")']
[[pin]]
id = "P01"
grant = "manual"
source = 'message(tove,06:05,"Good morning")'
"""
        const val CARD = """[[pin]]
id = "P01"
card = "slip-card"
[[art]]
at = "pin(P02)"
assets = ["slip-card"]
aspect = "4:3"
[[art.regions]]
id = "corner"
coords = [0.1, 0.1, 0.2, 0.2]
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
