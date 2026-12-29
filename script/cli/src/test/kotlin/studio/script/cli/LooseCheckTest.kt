package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.Compiler
import studio.script.compiler.checkSeason
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.EmojiAudit
import studio.script.model.ThreadKind
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val primary = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
private val practice = Fixtures.repoRoot().resolve("titles").resolve(primary)
private const val EPISODES = 6
private const val OPENING_CAST_WARNINGS = 3
private const val FIRST = 1
private const val TWO = 2
private const val THREE = 3
private const val NOTES = 11
private const val MESSAGES = 14
private const val LINES = 42
private const val QUOTED_FIRST = 8
private const val THREAD_AFTER_SCENE = 6
private const val CALL_LINES = 44
private const val CALL_NOTES = 11
private const val CALL_MESSAGES = 9
private const val CALL_ANSWERS = 4
private const val ZERO = 0

internal fun writePracticeChapters(folder: Path) {
    for (n in FIRST..EPISODES) {
        val id = "e0$n"
        val file = Files.createDirectories(folder.resolve(id)).resolve("$id.txt")
        Files.copy(practice.resolve("seasons/s1/e$n.txt"), file)
    }
}

class LooseCheckTest {
    @get:Rule val temporary = TemporaryFolder()

    private val example = checkNotNull(javaClass.getResource("/loose-example.txt")).readText()

    @Test
    fun sixEpisodesMatchTheRealTitleCheckExceptForCastDiagnostics() {
        val folder = temporary.newFolder().toPath()
        writePracticeChapters(folder)
        val source = checkNotNull(ManifestReader.read(practice).getOrNull())
        val castOnly =
            setOf(
                ProblemCode.SEMANTIC_SPEAKER_UNDECLARED,
                ProblemCode.SEMANTIC_SPEAKER_NOT_IN_THREAD,
                ProblemCode.SEMANTIC_THREAD_UNDECLARED,
            )
        val scripts = source.manifest.seasons.flatMap { checkSeason(source, it).problems }
        val packaging = AssetManifest.collect(source).problems
        val openingCastMessages =
            source.cast.threads
                .filter { it.kind == ThreadKind.GROUP }
                .flatMap { thread ->
                    thread.members.map {
                        "Group '${thread.written}' lists '$it' as an initial member before their first join."
                    }
                }.toSet()
        val (openingCast, remaining) = Compiler.compile(source).problems.partition { it.message in openingCastMessages }
        assertEquals(OPENING_CAST_WARNINGS, openingCast.size)
        for (warning in openingCast) {
            assertEquals(ProblemCode.BIND_INVALID, warning.code)
            assertEquals(Severity.WARNING, warning.severity)
            val ref = assertNotNull(warning.ref)
            assertEquals("cast.toml", ref.file)
            assertTrue(ref.line >= FIRST)
        }
        assertEquals((scripts + packaging).toSet(), remaining.toSet())
        val audit = EmojiAudit.write(practice, temporary.newFolder().toPath())
        // What answers a question is said in the bindings, and a loose chapter has none.
        val readable = scripts - scripts.single { it.code == ProblemCode.STORY_ANSWER_ABSENT }
        val expected = (readable + audit.problemsOrEmpty()).filterNot { it.code in castOnly }.map { it.code.name }
        val chapters = checkLoose(folder)
        assertEquals((FIRST..EPISODES).toList(), chapters.map { it.number })
        val loose =
            List(QUOTED_FIRST) { "LOOSE_SPEAKER_MISSING" } +
                List(THREAD_AFTER_SCENE) { "LOOSE_THREAD_NEEDED" }
        assertEquals((expected + loose).sorted(), chapters.flatMap { it.problems }.map { it.code }.sorted())
    }

    @Test
    fun writerExampleKeepsThePhoneClocksSeparateAndSharesFlags() {
        val chapter = check(example)
        assertEquals(emptyList(), chapter.problems)
        val counts = LooseCounts(LINES, MESSAGES, FIRST, TWO, FIRST, FIRST, THREE, FIRST, FIRST, FIRST, NOTES)
        assertEquals(counts, chapter.counts)
    }

    @Test
    fun callsKeepSpokenLinesAndCountDraftNotes() {
        val call = checkNotNull(javaClass.getResource("/loose-call.txt")).readText()
        val folder = temporary.newFolder().toPath()
        Files.createDirectory(folder.resolve("e01"))
        Files.writeString(Files.createDirectory(folder.resolve("e02")).resolve("e02.txt"), call)
        val chapter = checkLoose(folder).single()
        assertEquals(emptyList(), chapter.problems)
        val counts =
            LooseCounts(
                CALL_LINES,
                CALL_MESSAGES,
                TWO,
                CALL_ANSWERS,
                FIRST,
                FIRST,
                FIRST,
                FIRST,
                FIRST,
                ZERO,
                CALL_NOTES,
            )
        assertEquals(counts, chapter.counts)
    }

    @Test
    fun searchUsesOnlyEarlierMessageBodiesAcrossPiecesOfTheSamePhone() {
        val input =
            """
            = EP 1 | Demo | 1 Jan 2030 | Demo
            # PHONE: A, from 09:00
            @ B
            2 Dec 2029 B: Canary gate, canary gate.
            09:01 ME: Canary key.
            # PHONE: B, from 09:02
            @ A
            09:03 A: Canary gate.
            # PHONE: A, from 10:00
            @ C
            * Canary gate.
            # HOW: search "canary gate"
            # HINT 1: Canary gate.
            ? Pick
            - [ok] Go => C: "Yes."
            - [ok] Stay => C: "No."
            10:01 C: Canary gate. Later.
            ! Done
            """.trimIndent()
        assertEquals(emptyList(), check(input).problems)
        val line = input.lines().indexOfFirst { it.startsWith("# HOW:") }.inc()
        for ((query, count) in listOf("Later" to ZERO, "Canary" to TWO)) {
            val chapter = check(input.replace("\"canary gate\"", "\"$query\""))
            assertEquals(listOf(LooseProblem("LOOSE_SEARCH_COUNT", line, count)), chapter.problems)
            val report = chapterReport(listOf(chapter))
            assertTrue("Found $count." in report && "CHECK_UNKNOWN" !in report)
            assertTrue("Canary" !in report && "Later" !in report)
        }
    }

    @Test
    fun looseGuidanceNamesTheLineAndDoesNotRevealItsContents() {
        val input =
            """
            = EP 1 | Demo | 1 Jan 2030 | Demo
            @ CALL · B
            09:00 B: Hi
            * Voice call ended · B · 0 min 52 sec
            09:01 ME: Secret
            # FUSE: Secret
            ? Test
            # HOW: Secret
            - [ok] Go => "Secret"
            # Secret
            - [ok] Stay => B: "Secret"
            ! Done
            """.trimIndent()
        val issues =
            listOf(
                "09:01" to "LOOSE_THREAD_NEEDED",
                "# FUSE" to "LOOSE_FUSE_UNPAIRED",
                "# HOW" to "LOOSE_NOTE_BETWEEN",
                "- [ok] Go" to "LOOSE_SPEAKER_MISSING",
                "# Secret" to "LOOSE_NOTE_BETWEEN",
            ).map { (prefix, code) -> LooseProblem(code, input.lines().indexOfFirst { it.startsWith(prefix) }.inc()) }
        val ended = "Voice call ended · B · 0 min 52 sec"
        for (boundary in listOf(ended, "09:01 · $ended", "Scene · B", "Page · B", "Diary · your day page")) {
            val chapter = check(input.replace("* $ended", "* $boundary"))
            assertEquals(issues, chapter.problems)
            val report = chapterReport(listOf(chapter))
            assertTrue("Secret" !in report && "CHECK_UNKNOWN" !in report)
        }
    }

    @Test
    fun oneMistakeAtATimeReportsTheExactCodeAndChapterLine() {
        expect("09:06 ME:", "09:04 ME:", "SEMANTIC_CLOCK_BACK")
        expect("# AWAY END", "", "LOOSE_AWAY_UNCLOSED", "# AWAY:")
        val received = example.lines().single { it.startsWith("09:15 ") && !it.contains(" ME:") }
        expect(received, received.replace("09:15", "09:16"), "LOOSE_SAME_MISMATCH")
        expect(received, "$received!", "LOOSE_SAME_MISMATCH")
        val transcript = example.lines().single { it.startsWith("09:02 ") && it.endsWith('"') }
        expect(transcript, "", "SEMANTIC_VOICE_NO_TRANSCRIPT", "[voice note,")
        val button = example.lines().single { it.startsWith("- [ok]") }.substringBefore(" =>")
        expect(button, "- [ok]", "PARSE_OPTION_LABEL_EMPTY")
    }

    @Test
    fun aFilmDoesNotNeedACaptionAndNotesDoNotTriggerEmojiWarnings() {
        val film = example.lines().single { "[video, 0.20]" in it }
        val withoutCaption = film.substringBefore("[video, 0.20]") + "[video, 0.20]"
        val chapter = check(example.replace(film, withoutCaption).replace("# MEDIA: P0101", "# MEDIA: 🫡"))
        assertEquals(emptyList(), chapter.problems)
        assertEquals(FIRST, chapter.counts.films)
        expect("09:06 ME:", "09:06 ME: 🫡", "SEMANTIC_EMOJI_VERSION")
    }

    @Test
    fun proofOptionCountPointsAtTheQuestionAndKeepsTheOriginalFileLine() {
        val input =
            """
            = EP 1 | Demo | 1 Jan 2030 | A short example
            # PHONE: A
            @ B
            09:00 B: Here.
            + P01 | Clue | Caption
            ? Pick a clue
            - [pin P01] This
            ! Done
            """.trimIndent()
        val line = input.lines().indexOfFirst { it.startsWith("? ") }.inc()
        assertEquals(listOf(LooseProblem("STORY_RULE_FAILED", line)), check(input).problems)
    }

    @Test
    fun onlyKnownAnnotationsAndTheAgreedFilmFormatAreExempt() {
        val annotated = example.replace("# MEDIA: P0101", "# TICKS: 🫡\tclock\n# MEDIA: P0101")
        val chapter = check(annotated)
        assertTrue(chapter.problems.isEmpty())
        assertEquals(NOTES.inc(), chapter.counts.notes)
        expect("[video, 0.20]", "[video, 0.20] [video, bad]", "SEMANTIC_MEDIA_TAG_UNKNOWN")
        expect("# AWAY: 09:00 to 09:20", "", "LOOSE_AWAY_UNEXPECTED", "# AWAY END")
        expect("# SAME: M0101\n09:15 ME:", "# SAME: \n09:15 ME:", "LOOSE_SAME_MISSING", "# SAME:")
    }

    @Test
    fun checksOnlyNumberedChapterScriptsAndNeverFollowsLinks() {
        val root = temporary.newFolder().toPath()
        val chapter = Files.createDirectories(root.resolve("e01"))
        val script = Files.writeString(chapter.resolve("e01.txt"), example)
        Files.writeString(chapter.resolve("e01.en.txt"), "extra")
        Files.writeString(root.resolve("MACHINE.md"), "previous report")
        assertTrue(checkLoose(root).single().problems.isEmpty())
        val next = Files.createDirectories(root.resolve("e02"))
        Files.createSymbolicLink(next.resolve("e02.txt"), script)
        assertFailsWith<IllegalArgumentException> { checkLoose(root) }
    }

    private fun expect(
        before: String,
        after: String,
        code: String,
        position: String = before,
    ) {
        assertTrue(before in example)
        val line = example.lines().indexOfFirst { position in it }.inc()
        val changed = example.replace(before, after)
        assertEquals(listOf(LooseProblem(code, line)), check(changed).problems)
    }

    private fun check(input: String): LooseChapter {
        val folder = temporary.newFolder().toPath()
        val file = Files.createDirectories(folder.resolve("e01")).resolve("e01.txt")
        Files.writeString(file, input)
        val chapter = checkLoose(folder).single()
        assertEquals(input, Files.readString(file))
        return chapter
    }
}
