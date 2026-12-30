package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.cli.story.Move
import studio.script.cli.story.MoveIn
import studio.script.cli.story.Moved
import studio.script.compiler.read.ManifestReader
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.relativeTo
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

@Suppress("MagicNumber")
class MoveInTest {
    @get:Rule val temporary = TemporaryFolder()
    private val repository = Path.of(System.getProperty("user.dir")).resolve("../../titles").normalize()
    private val root: Path by lazy { temporary.newFolder("root").toPath() }
    private val drafts: Path by lazy { root.resolve("drafts").createDirectories() }
    private val titles: Path by lazy { root.resolve("titles").createDirectories() }
    private val place: Path by lazy { titles.resolve("lamp") }

    private fun chapter(
        number: Int,
        body: String,
    ): Path =
        drafts.resolve("e$number.txt").also {
            it.writeText("= EP $number | Name | 3 Mar 2031 | What happens\n\n$body\n\n! The end\n")
        }

    private fun move(dry: Boolean = false) = MoveIn(Move(drafts, place, dry = dry)).run()

    /** The words a title has for its tools, where the owner of loose chapters writes them down. */
    private fun toolsOf(title: Path) {
        val tools = assertNotNull(ManifestReader.read(title).getOrNull()).manifest.vocab.tools
        val words = tools.entries.joinToString { (word, tool) -> "$word $tool" }
        drafts.resolve("RULES.md").writeText("Tools: $words\n")
    }

    /** Codes and places only: the chapters may be anybody's. */
    private fun Moved.shown() =
        faults.map { "${it.code} ${it.ref}" } +
            questions.filter { it.ask.stops }.map { "${it.doubt.code} ${it.doubt.ref}" }

    private fun tree(): Map<String, String> =
        Files.walk(titles).use { paths ->
            paths.toList().filter { it != titles }.associate { path ->
                "${path.relativeTo(titles)}" to
                    if (path.isRegularFile()) path.readBytes().contentToString() else "a folder"
            }
        }

    private fun run(vararg words: String): Pair<Int, String> {
        titles.createDirectories()
        val out = ByteArrayOutputStream()
        val code = runCli(arrayOf("story", "intake", *words), root, PrintStream(out))
        return code to out.toString(Charsets.UTF_8)
    }

    @Test
    fun thePracticeChaptersMoveIntoAnEmptyTitleAndEveryByteIsKept() {
        val from = wholeTitle.resolve("seasons/s1")
        for (number in 1..6) from.resolve("e$number.txt").copyTo(drafts.resolve("e$number.txt"))
        toolsOf(wholeTitle)
        val moved = move()
        assertEquals(emptyList(), moved.shown())
        assertEquals(
            6,
            moved.fits
                ?.intake
                ?.chapters
                ?.size,
        )
        for (number in 1..6) {
            assertTrue(
                from
                    .resolve(
                        "e$number.txt",
                    ).readBytes()
                    .contentEquals(place.resolve("seasons/s1/e$number.txt").readBytes()),
                "e$number",
            )
        }
        // A second time there is nothing left to do, and nothing moves.
        val before = tree()
        assertEquals(emptyList(), move().shown())
        assertEquals(before, tree())
    }

    @Test
    fun whateverStepFailsTheTitleStaysAsItWas() {
        chapter(1, "@ Rue\n\n10:00 Rue: Hello.\n10:01 ME: Hi.")

        fun failing(at: MoveIn.Step) =
            assertFailsWith<IOException>("$at") {
                MoveIn(Move(drafts, place)) { if (it == at) throw IOException("the disk is full") }.run()
            }
        MoveIn.Step.entries.forEach(::failing)
        assertEquals(emptyMap(), tree())
        assertEquals(emptyList(), move().shown())
        val before = tree()
        chapter(2, "@ Rue\n\n10:00 Rue: Me again.\n10:01 Wendel: And me.")
        MoveIn.Step.entries.forEach(::failing)
        assertEquals(before, tree())
        assertEquals(emptyList(), move().shown())
        assertTrue(place.resolve("seasons/s1/e2.txt").exists())
        assertEquals(before.getValue("lamp/seasons/s1/e1.bind.toml"), tree()["lamp/seasons/s1/e1.bind.toml"])
    }

    /** It takes long, so she types it again in another window. The second one says no, and the first one loses nothing. */
    @Test
    fun aSecondOneAtTheSameTimeIsTurnedAway() {
        chapter(1, "@ Rue\n\n10:00 Rue: Hello.\n10:01 ME: Hi.")
        MoveIn(Move(drafts, place)) { if (it == MoveIn.Step.TAKE) assertFails { move() } }.run()
        assertTrue(place.resolve("seasons/s1/e1.txt").exists())
        assertEquals(listOf("lamp"), titles.listDirectoryEntries().map { it.name })
    }

    @Test
    fun aTryWritesNothingAndSaysTheSame() {
        chapter(1, "@ Rue\n\n10:00 Rue: Hello.\n10:01 ME: Hi.")
        val tried = move(dry = true)
        assertEquals(emptyMap(), tree())
        assertEquals(tried.questions.map { it.id }, move().questions.map { it.id })
    }

    @Test
    fun aSealedChapterChangesOnlyWhenItsNumberIsNamed() {
        val file = chapter(1, "@ Rue\n\n10:00 Rue: Hello.\n10:01 ME: Hi.")
        move()
        val before = tree()
        file.writeText(file.readText().replace("Hello.", "Good evening."))
        val (code, said) = run("drafts", "--into", "lamp")
        assertEquals(CONTENT_ERROR, code)
        assertTrue(
            said.startsWith(
                "It cannot be played tonight. Nothing has moved in and nothing has changed. 1 question for the writer",
            ),
            said,
        )
        assertEquals(before, tree())
        assertEquals(SUCCESS, run("drafts", "--into", "lamp", "--replace", "e1").first)
        assertTrue("Good evening." in place.resolve("seasons/s1/e1.txt").readText())
    }

    @Test
    fun thePageSaysWhoHasToDoWhatAndNoWordOfTheStory() {
        chapter(
            1,
            "@ Rue\n\n10:00 Rue: The plover sleeps under the stairs.\n10:01 ME: Hi.\n\n* A photo arrives. The plover sleeps.",
        )
        val (code, said) = run("drafts", "--into", "lamp")
        assertEquals(SUCCESS, code, said)
        assertTrue(said.startsWith("It can be played tonight."), said)
        val reports = root.resolve("build/reports/titles/lamp")
        val written =
            Files.walk(reports).use { all -> all.toList().filter { it.isRegularFile() } }.associate {
                it.name to
                    it.readText()
            }
        assertTrue("index.json" in written.keys, "what the robot found is looked at too")
        assertTrue(written.keys.containsAll(listOf("intake.md", "intake.json", "branches-s1.html")), "${written.keys}")
        for ((name, text) in written + ("the screen" to said)) assertFalse("plover" in text, name)
    }

    @Test
    fun aPaperThatNoLineGivesIsAQuestionForTheWriter() {
        chapter(
            1,
            "@ Rue\n\n10:00 Rue: Show me.\n+ P07 | A key | Brass.\n\n? Which one\n- [pin P07] It => Yes.\n- [pin P08 x] No => No.",
        )
        val moved = move()
        assertEquals(listOf("SEMANTIC_PIN_UNDEFINED"), moved.questions.map { it.doubt.code })
        assertEquals(
            10,
            moved.questions
                .single()
                .doubt.ref.line,
        )
        assertEquals(emptyList(), moved.faults)
        assertEquals(emptyMap(), tree())
    }

    @Test
    fun wordsThatMakeNoSenseAreNoCommand() {
        chapter(1, "@ Rue\n\n10:00 Rue: Hello.")
        val wrong =
            listOf(
                "--into",
                "--into Lamp!",
                "--into lamp --into lamp",
                "--into lamp --replace",
                "--into lamp --replace two",
                "--into lamp now",
            )
        for (words in wrong) assertEquals(USAGE, run("drafts", *words.split(' ').toTypedArray()).first, words)
        assertEquals(emptyMap(), tree())
    }

    @Test
    fun aLongSeasonMovesInWhileTheKettleBoils() {
        val big = repository.resolve("_fixtures/big")
        big.resolve("seasons/s1/e1.story").copyTo(drafts.resolve("e1.story"))
        toolsOf(big)
        val (moved, time) = measureTimedValue { move() }
        assertEquals(emptyList(), moved.shown())
        System.out.println("big moved in within $time")
        assertTrue(time < 60.seconds, "$time")
        assertNotNull(moved.fits)
    }
}
