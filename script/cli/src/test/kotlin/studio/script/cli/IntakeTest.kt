package studio.script.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class IntakeTest {
    @get:Rule val temporary = TemporaryFolder()
    private val root: Path get() = temporary.root.toPath().toRealPath()
    private val chapters =
        listOf("example", "call").map {
            checkNotNull(javaClass.getResource("/loose-$it.txt")).readText()
        }

    private fun write(vararg texts: String) {
        texts.forEachIndexed { index, text ->
            val name = "e0${index.inc()}"
            Files.writeString(Files.createDirectories(root.resolve("$FOLDER/$name")).resolve("$name.txt"), text)
        }
    }

    private fun run(vararg args: String): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val status =
            PrintStream(
                bytes,
                true,
                Charsets.UTF_8,
            ).use { runCli(arrayOf("story", "intake", *args), root, it) }
        return status to bytes.toString(Charsets.UTF_8)
    }

    private fun page(): String = run(FOLDER).also { assertEquals(SUCCESS, it.first) }.second

    private fun facts(): JsonObject {
        assertEquals(SUCCESS, run(FOLDER, "--report", "page.md").first)
        assertEquals(page(), Files.readString(root.resolve("page.md")))
        return Json.parseToJsonElement(Files.readString(root.resolve("page.json"))).jsonObject
    }

    private fun JsonObject.lines(key: String): List<Pair<Int, Int>> =
        getValue(key).jsonArray.map { it.jsonObject }.map { row ->
            row.getValue("chapter").jsonPrimitive.int to row.getValue("line").jsonPrimitive.int
        }

    private fun String.line(start: String) = lines().indexOfFirst { it.startsWith(start) }.inc()

    private fun words(text: String): Set<String> =
        Regex("""\p{L}{3,}""")
            .findAll(Normalizer.normalize(text, Normalizer.Form.NFC).lowercase())
            .map { it.value }
            .toSet()

    private fun planted(): String {
        val lines = chapters.first().trimEnd().lines()
        val more =
            """
            Quagga zebu okapi
            ? QUOKKA · Numbat bilby?
            - [ok] Dugong => Maa: "Kakapo."
            - [x] Gharial => Maa: "Axolotl."
            # PHONE: Tapir, from 10:00
            * Saiga · Pangolin.
            """.trimIndent()
        return (lines.dropLast(1) + more.lines() + lines.last()).joinToString("\n")
    }

    /** What the texts say and the page may not. The count alone can fail, so a failure keeps the secret too. */
    private fun leaks(
        texts: List<String>,
        said: String,
    ): Int {
        val fixed =
            listOf(
                "docs/dsl-diagnostics.md",
                "docs/questions.md",
                "script/compiler/src/main/resources/abilities.tsv",
            ).map(Fixtures::read)
        return (words(texts.joinToString(" ")) - words(fixed.joinToString(" ") + HEADINGS)).intersect(words(said)).size
    }

    @Test
    fun whatIsPlantedIsFoundAndNoWordOfTheTextIsSaid() {
        val planted = planted()
        write(planted, chapters.last())
        val facts = facts()
        assertEquals(listOf(1 to planted.line("Quagga")), facts.lines("unread"))
        assertContains(facts.lines("new"), 1 to planted.line("? QUOKKA"))
        assertEquals(listOf(1 to planted.line("# PHONE: Tapir")), facts.lines("questions"))
        val page = page()
        assertContains(page.lines()[2], "1 line I cannot read.")
        assertContains(page, "| Thing 2: a prompt of a kind nobody knows | 1 | 1: ${planted.line("? QUOKKA")} |")
        assertContains(page, "`$PHONE_NAME`")
        assertEquals(0, leaks(listOf(planted, chapters.last()), page + facts))
    }

    @Test
    fun sixPracticeChaptersLeaveNoWordOnThePage() {
        writePracticeChapters(Files.createDirectory(root.resolve(FOLDER)))
        val texts = List(6) { Files.readString(root.resolve("$FOLDER/e0${it.inc()}/e0${it.inc()}.txt")) }
        assertEquals(0, leaks(texts, page() + facts()))
    }

    @Test
    fun theWordsOfToolsAreNamedInTheRules() {
        write(planted(), chapters.last())
        val before = facts().lines("new")
        val word =
            chapters
                .first()
                .lines()
                .single { it.startsWith("? ") }
                .removePrefix("? ")
                .substringBefore(" · ")
        Files.writeString(root.resolve("$FOLDER/RULES.md"), "Places: Gate\nTools: QUOKKA search, $word clock\n")
        val after = facts()
        assertEquals(2, before.size)
        assertEquals(emptyList(), after.lines("new"))
        assertTrue(after.lines("playing").containsAll(before))
    }

    @Test
    fun theWritersExamplesHoldNothingThatCannotBeRead() {
        write(chapters.first(), chapters.last())
        val facts = facts()
        assertEquals(emptyList(), facts.lines("unread"))
        assertEquals(emptyList(), facts.lines("doubtful"))
        assertEquals(2, facts.getValue("chapters").jsonArray.size)
        assertContains(page().lines()[2], "1 thing nobody has built.")
    }

    /** A question about a film is a list until somebody binds it, so it does not stand among what plays. */
    @Test
    fun whatOnlyABindingCanSayHasATableOfItsOwn() {
        write(chapters.first())
        val page = page()
        val film = "| an answer inside a film | 1 | 1: ${chapters.first().line("# HOW: film")} |"
        assertContains(page.substringAfter("## $UNSAID\n").substringBefore("\n## "), film)
        assertFalse("an answer inside a film" in page.substringAfter("## These play\n"))
    }

    @Test
    fun aWrongFirstLineHidesNothingElse() {
        val whole = chapters.first()
        write(whole)
        val before = facts()
        write(whole.replaceFirst("= EP 1", "= Kapitel"))
        val after = facts()
        assertEquals(listOf(1 to 1), after.lines("unread"))
        for (key in listOf("new", "waiting", "playing")) assertEquals(before.lines(key), after.lines(key))
        val worse = whole.replaceFirst("= EP 1", "= Kapitel").replaceFirst("% END", "Quagga")
        write(worse)
        assertEquals(listOf(1 to 1, 1 to worse.line("% IF"), 1 to worse.line("Quagga")), facts().lines("unread"))
    }

    @Test
    fun whatOnlyTheWriterKnowsIsAskedOnce() {
        val text =
            chapters
                .last()
                .replace("LOCKED: G0201, opens in chapter 5", "LOCKED: G0201")
                .replace("HOW: phone or face", "HOW: slowly")
                .replace("# FUSE: 8", "# FUSE: eight")
        write(chapters.first(), text)
        val facts = facts()
        assertEquals(listOf(2 to text.line("# HOW: slowly"), 2 to text.line("# LOCKED")), facts.lines("questions"))
        assertContains(facts.lines("doubtful"), 2 to text.line("# FUSE"))
        assertFalse(2 to text.line("# HOW: slowly") in facts.lines("new"))
    }

    @Test
    fun theOwnersOwnRulesAreAskedAndTheirWordsStayOut() {
        write(chapters.first())
        val folder = root.resolve(FOLDER)

        fun clue(
            episode: Int,
            fragment: String,
        ) = "[[clues]]\nepisode = $episode\nfragment = \"$fragment\"\nlabel = \"Okapi\"\n"
        Files.writeString(folder.resolve("clues.toml"), clue(1, "Gate") + clue(1, "Quagga") + clue(7, "Zebu"))
        Files.writeString(folder.resolve("rules.toml"), "[[rules]]\ntype = \"require-text\"\nliteral = \"Dugong\"\n")
        val rules =
            facts()
                .getValue(
                    "brokenRules",
                ).jsonArray
                .map {
                    it.jsonObject
                        .getValue("rule")
                        .jsonPrimitive.content
                }
        assertEquals(listOf("require-text", "clue.2"), rules)
        val page = page()
        assertContains(page, "2 of your own rules do not hold.")
        for (word in listOf("Okapi", "Quagga", "Zebu", "Dugong")) assertFalse(word in page)
        // Nothing is bound yet, so a rule about how much is bound waits.
        val bound = "[[rules]]\ntype = \"min-coverage\"\nepisode = 1\nmetric = \"choices\"\nminimum = 100\n"
        Files.writeString(folder.resolve("rules.toml"), bound)
        assertContains(page(), "1 of your own rules does not hold.")
        Files.writeString(folder.resolve("rules.toml"), "[[rules]]\ntype = \"Dugong\"\n")
        assertContains(page(), "| rules.input | 1 | all |")
    }

    @Test
    fun anEmptyFolderSaysWhereAChapterBelongs() {
        Files.createDirectory(root.resolve(FOLDER))
        assertContains(page(), "The first one belongs in e01/e01.txt")
    }

    @Test
    fun aPrivateFolderIsRefusedAndWrongWordsExplainTheCommand() {
        write(chapters.first())
        Files.createDirectories(root.resolve("Builders"))
        root.resolve(FOLDER).toFile().copyRecursively(root.resolve("Builders/$FOLDER").toFile())
        for (args in listOf(
            arrayOf("Builders/$FOLDER"),
            arrayOf(FOLDER, "--report", "Builders/a.md"),
            arrayOf("Okapi"),
        )) {
            val (status, output) = run(*args)
            assertEquals(CONTENT_ERROR, status)
            assertEquals(
                "The chapters could not be taken in. Check the folder and the place of the report.",
                output.trim(),
            )
        }
        assertEquals(1, checkNotNull(root.resolve("Builders").toFile().listFiles()).size)
        for (args in listOf(
            arrayOf(),
            arrayOf("--loose", FOLDER),
            arrayOf(FOLDER, "--report"),
            arrayOf(FOLDER, "--report", "a.txt"),
        )) {
            val (status, output) = run(*args)
            assertEquals(USAGE, status)
            assertContains(output, "studioc story intake <folder>")
        }
    }

    private companion object {
        const val FOLDER = "drafts"

        /** The page's own words, so that only a word of the story can fail the test. */
        const val HEADINGS =
            "What to do cannot read Mend those first some of the next places may be right once they can be " +
                "that need look nobody has built these yet Times Chapter and lines Questions for you your own " +
                "rules hold wait play as plain text until their phase The chapters Messages Answers Phone pieces " +
                "Pictures Voice notes Films thing waits rest code headline unread doubtful new broken waiting " +
                "playing kind name knows prompt Name the speaker before the opening quote in this reply Add an @ " +
                "heading before sending a message when returning to the phone LOOSE_THREAD_NEEDED plays one " +
                "prompts tool has Then word Tools FIND"
    }
}
