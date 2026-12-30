package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.SourceRef
import studio.script.cli.story.Doubt
import studio.script.cli.story.Move
import studio.script.cli.story.MoveIn
import studio.script.cli.story.MovePage
import studio.script.cli.story.Moved
import studio.script.cli.story.NewVersion
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class NewVersionTest {
    @get:Rule val temporary = TemporaryFolder()
    private val root: Path by lazy { temporary.newFolder("root").toPath() }
    private val drafts: Path by lazy { root.resolve("drafts").createDirectories() }
    private val place: Path by lazy { root.resolve("titles").createDirectories().resolve("lamp") }

    private val chapter =
        """
        = EP 1 | Name | 3 Mar 2031 | What happens

        @ Rue

        10:00 Rue: The kettle is on.
        10:01 ME: Coming.

        ? Which door do you take
        - [ok] The green one => It creaks.
        - [ok] The grey one => It is locked.

        10:05 Rue: There you are.

        ! The end
        """.trimIndent() + "\n"

    private fun move(
        text: String,
        replace: Set<Int> = setOf(1),
    ): Moved {
        drafts.resolve("e1.txt").writeText(text)
        return MoveIn(Move(drafts, place, replace)).run()
    }

    /** The title with something bound to its question. */
    private fun bound() {
        assertEquals(emptyList(), move(chapter).faults)
        place.resolve("seasons/s1/e1.bind.toml").appendText(
            "\n[[choice]]\nat = \"Which door\"\ndeadline = 10\n[[choice.option]]\nat = \"The grey\"\nonTimeout = true\n",
        )
        assertEquals(emptyList(), move(chapter).faults)
    }

    @Test
    fun aLineThatMovedKeepsWhatIsBoundToIt() {
        bound()
        val moved =
            move(
                chapter.replace(
                    "10:01 ME: Coming.\n",
                    "10:01 ME: Coming.\n10:02 Rue: Mind the step.\n10:02 Rue: And the cat.\n",
                ),
            )
        assertTrue(!moved.refused, "${moved.faults.map { it.code }}")
        val version =
            moved.found.versions.values
                .single()
        assertEquals(listOf(7, 8), version.fresh)
        assertEquals(emptyList(), version.gone)
        assertEquals(DiffKind.STRUCTURE, version.saves)
        assertContains(
            MovePage(moved).text(),
            "- e1.txt: 2 lines are new, 0 are gone. Whoever is in the middle of it starts it again",
        )
    }

    @Test
    fun aBoundLineThatWasWrittenAnewIsOneQuestionWithBothPlaces() {
        bound()
        val before = place.resolve("seasons/s1/e1.txt").readText()
        val moved =
            move(chapter.replace("10:00 Rue", "09:58 Rue: Hey.\n10:00 Rue").replace("Which door do", "What door do"))
        assertTrue(moved.refused)
        assertEquals(emptyList(), moved.faults)
        assertEquals(
            listOf(
                Doubt(NewVersion.LOST, SourceRef("e1.txt", 9), SourceRef("e1.txt", 8)),
            ),
            moved.questions.map {
                it.doubt
            },
        )
        assertEquals(before, place.resolve("seasons/s1/e1.txt").readText())
        // Mended where the binding stands, it moves in.
        val binding = place.resolve("seasons/s1/e1.bind.toml")
        binding.writeText(binding.readText().replace("Which door", "What door"))
        assertTrue(!MoveIn(Move(drafts, place, setOf(1))).run().refused)
    }

    @Test
    fun aChapterThatIsTheSameChangesNothingAndANewWordKeepsThePlayerWhereHeIs() {
        bound()
        assertEquals(
            emptyList(),
            move(chapter)
                .found.versions.values
                .toList(),
        )
        val version =
            move(chapter.replace("The kettle is on.", "The kettle sings."))
                .found.versions.values
                .single()
        assertEquals(listOf(5) to listOf(5), version.gone to version.fresh)
        assertEquals(DiffKind.TEXT, version.saves)
    }

    @Test
    fun theNearestLineIsTheOneWithTheFewestOtherLettersOrThePlaceItLeft() {
        val old = listOf("a one", "Rue: See you at the gate.", "b two", "c three")
        val binding = listOf("[[sound]]", "at = 'message(rue, \"See you at\")'", "", "[[sound]]", "at = \"c three\"")

        fun near(vararg new: String) = NewVersion("e1.txt", old, new.toList()).lost(binding, 1)
        assertEquals(
            Doubt(NewVersion.LOST, SourceRef("e1.txt", 4), SourceRef("e1.txt", 2)),
            near("a one", "b two", "other words", "Rue: See you by the gate.", "c three"),
        )
        // Taken out altogether: the line that stands there now.
        assertEquals(SourceRef("e1.txt", 2), near("a one", "b two", "c three")?.ref)
        assertNull(near("a one", "new", "Rue: See you at the gate.", "b two", "c three"))
        // The next block speaks of another line.
        assertNull(near("a one", "Rue: See you at the gate.", "b two"))
    }

    @Test
    fun theSameLinesTwiceAreCountedOnce() {
        val old = List(400) { if (it % 3 == 0) "" else "line ${it % 7}" }
        val new = old.toMutableList().apply { add(200, "inserted") }.apply { removeAt(10) }
        val version = NewVersion("e1.txt", old, new)
        assertEquals(1 to 1, version.gone.size to version.fresh.size)
    }

    /** The second chapter reads what the first one gave. Whoever has played the first would miss it. */
    @Test
    fun aFindingThatALaterChapterReadsIsMissedWhenANewVersionTakesItOut() {
        val first = chapter.replace("=> It creaks.", "=> It creaks. {GREEN}")
        val second =
            chapter
                .replace(
                    "= EP 1",
                    "= EP 2",
                ).replace("10:05 Rue: There you are.", "% IF GREEN | It creaked.\n10:05 Rue: I heard you.\n% END")
        drafts.resolve("e2.txt").writeText(second)
        assertEquals(emptyList(), move(first).faults)
        drafts.resolve("e2.txt").writeText(chapter.replace("= EP 1", "= EP 2"))
        val moved = move(chapter, setOf(1, 2))
        assertEquals(emptyList(), moved.faults)
        assertEquals(
            DiffKind.BREAKING,
            moved.found.versions
                .getValue(1)
                .saves,
        )
        assertContains(
            MovePage(moved).text(),
            "- e1.txt: 1 lines are new, 1 are gone. Whoever has played it may miss something later.",
        )
    }

    @Test
    fun aNewLineThatHasNothingInCommonIsNoNearestLine() {
        val old = listOf("a one", "Rue: See you at the gate.", "b two")
        val binding = listOf("[[sound]]", "at = 'message(rue, \"See you at\")'")
        val lost =
            NewVersion("e1.txt", old, listOf("a one", "b two", "* 12:10 · Rain, and the lamp in the yard goes out."))
        assertEquals(Doubt(NewVersion.LOST, SourceRef("e1.txt", 2), SourceRef("e1.txt", 2)), lost.lost(binding, 1))
    }
}
