package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.Binder
import studio.script.compiler.check.ClueLedger
import studio.script.compiler.check.authorScripts
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.Clue
import studio.script.compiler.report.Clues
import studio.script.compiler.resolve.SeasonAssembler
import studio.testkit.Fixtures
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ClueLedgerTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun thePrivateReferenceLedgerMatchesAllEntriesInOrder() {
        val source = storySource()
        val path = Path.of("build/private-rules/clues.toml")
        val results = ClueLedger.check(authorScripts(source, storyTree(source)), path)
        assertEquals(ENTRIES, results.size)
        assertEquals(ENTRIES, ClueLedger.labels(path).size)
        assertTrue(results.all { it.passed })
        assertEquals(results.indices.map { "clue.${it.inc()}" }, results.map { it.id })
    }

    @Test
    fun failuresRevealNeitherTheLabelNorTheExpectedFragment() {
        val path = temp.newFile("clues.toml").toPath()
        val rows =
            List(TARGET) { index ->
                val fragment = if (index.inc() == TARGET) "omitted" else "present"
                """[[clues]]
episode = 4
label = "private label"
fragment = "$fragment"
"""
            }
        Files.writeString(path, rows.joinToString("\n"))
        val issue = ClueLedger.check(mapOf(EPISODE to "present"), path).single { !it.passed }
        assertEquals("clue 17: not found in episode 4", issue.detail)
        assertFalse(issue.toString().contains("private label"))
        assertFalse(issue.toString().contains("omitted"))
    }

    @Test
    fun missingOrIncompleteTablesFailClosed() {
        val path = temp.root.toPath().resolve("clues.toml")
        assertEquals("clue.input", ClueLedger.check(emptyMap(), path).single().id)
        Files.writeString(path, "[[clues]]\nepisode = 4")
        assertFalse(ClueLedger.check(emptyMap(), path).single().passed)
    }

    /** The ledger was made by hand: pin and line where it is found, then the lines of the questions it answers. */
    @Test
    fun everyPinOfThePracticeChaptersIsFoundWhereTheHandMadeLedgerHasIt() {
        val source = storySource()
        val clues = Clues.of(source, listOf(storyTree(source)))
        assertEquals(HAND_MADE.trimIndent(), clues.joinToString("\n") { it.short() })
        assertTrue(clues.none { it.open })
        val page = Clues.markdown(clues)
        assertTrue("Pins: 35. Questions for the writer: 0." in page)
        assertTrue(clues.none { it.claims in page || it.claims.substringBefore(':') in page }, "No word of the story")
    }

    @Test
    fun aPinNobodyGivesAndOneThatComesTooLateAreQuestions() {
        val answer = "- [pin P03] The old exchange"
        val planted = mini("e1.story", answer to "- [pin P77] A key => No.\n- [pin P04] Clicks => No.\n$answer")
        val clues = Clues.of(planted, listOf(assembled(planted))).associateBy { it.pin.value }
        assertEquals(listOf("P04", "P77"), clues.values.filter { it.open }.map { it.pin.value })
        val page = Clues.markdown(clues.values.toList())
        assertTrue("Pins: 5. Questions for the writer: 2." in page, page)
        assertTrue(
            "- No line gives P77. The answer at e1.story, line 59 asks for it. Which line gives it?" in page,
            page,
        )
        val late = "- P04 is given at e2.story, line 6. The answer at e1.story, line 60 asks for it."
        assertTrue(late in page, page)
    }

    /** `against(recorder, pin(P04))` stands in the binding file and in no line of the chapter. */
    @Test
    fun aPinThatOnlyABindingAsksForIsNeededToo() {
        val source = mini("e2.story")
        val clue = Clues.of(source, listOf(assembled(source))).single { it.pin.value == "P04" }
        assertEquals("P04 e2:6 e2:21", clue.short())
    }

    @Test
    fun theTruthStandsOnThePageOfTheWriterAndInNoPack() {
        val source = mini("e1.story")
        val clues = source.titleDir.resolve("clues.toml")
        val row = "[[clues]]\nepisode = 1\nfragment = \"P01\"\nlabel = \"receipt\"\n"
        Files.writeString(clues, row + "pin = \"P01\"\ntruth = \"$TRUTH\"\n\n${row}pin = \"P88\"\n")
        val known = Clues.of(source, listOf(assembled(source)))
        assertEquals(listOf("P88"), known.filter { it.open }.map { it.pin.value }, "A truth about no pin is a question")
        assertTrue(TRUTH in Clues.markdown(known, words = true) && TRUTH !in Clues.markdown(known))

        val made = Emitter.prepare(source, CompileOptions())
        assertEquals(emptyList(), made.compilation.problems.filter { it.severity == Severity.ERROR })
        assertTrue(made.files.isNotEmpty())
        val leak = "23:49 Nell: Please"
        val told = mini("e1.story", leak to "23:49 Nell: $TRUTH\n$leak")
        Files.copy(clues, told.titleDir.resolve("clues.toml"))
        val problem =
            Emitter.prepare(told, CompileOptions()).compilation.problems.single {
                it.severity ==
                    Severity.ERROR
            }
        assertEquals(ProblemCode.PACK_PRIVATE_TEXT to SourceRef("clues.toml", TRUTH_LINE), problem.code to problem.ref)
        assertFalse(TRUTH in problem.message)
    }

    /** What is true may hold the mark that parts two cells, and a list that cannot be read is never taken for no list. */
    @Test
    fun thePageLiesWhereItWasAskedForWithEveryCellInItsPlace() {
        val source = mini("e1.story")
        val list = source.titleDir.resolve("clues.toml")
        val row = "[[clues]]\nepisode = 1\nfragment = \"P01\"\nlabel = \"receipt\"\npin = \"P01\"\n"
        Files.writeString(list, "${row}truth = \"Printed | twice\"\n")
        val directory = temp.root.toPath().resolve("out/report")
        val clues = Clues.write(source, listOf(assembled(source)), directory, words = true)
        val page = Files.readString(directory.resolve("clues.md"))
        assertEquals(Clues.markdown(clues, words = true), page)
        assertTrue(page.lines().any { it.startsWith("| P01 | ") && it.endsWith(" | Printed \\| twice |") }, page)
        Files.writeString(list, "${row}truth = \"\"\"\nPrinted\n  once |\r\ntwice\n\"\"\"\n")
        val rows = Clues.markdown(Clues.of(source, listOf(assembled(source))), words = true).lines()
        assertTrue(rows.any { it.startsWith("| P01 | ") && it.endsWith(" | Printed once \\| twice |") }, "$rows")
        assertEquals(rows.indexOfFirst { it.startsWith("| P01 ") }.inc(), rows.indexOfFirst { it.startsWith("| P02 ") })
        Files.writeString(list, "[[clues]]\nepisode =")
        assertFailsWith<IOException> { Clues.of(source, listOf(assembled(source))) }
    }

    /** No pack is searched for a few letters. The writer hears it, without the words, and a longer truth is watched. */
    @Test
    fun aTruthThatIsTooShortToBeWatchedIsNamed() {
        val source = mini("e1.story")

        fun page(vararg truths: Pair<String, String>): String {
            val rows =
                truths.joinToString("\n") { (pin, truth) ->
                    "[[clues]]\nepisode = 1\nfragment = \"x\"\nlabel = \"y\"\npin = \"$pin\"\ntruth = \"$truth\""
                }
            Files.writeString(source.titleDir.resolve("clues.toml"), rows)
            return Clues.markdown(Clues.of(source, listOf(assembled(source))))
        }
        val told = "Too short to be watched, so keep it out of the chapters yourself: the truth about "
        val page = page("P01" to "Nell did it", "P02" to TRUTH, "P03" to "", "P04" to "a".repeat(SHORT))
        assertTrue("${told}P01, P04." in page, page)
        assertFalse("Nell did it" in page)
        assertFalse(told in page("P01" to TRUTH, "P04" to "a".repeat(SHORT.inc())))
        // The space at its ends and between its words is not what makes it long.
        assertTrue("${told}P01." in page("P01" to "  Nell      did        it  "))
    }

    @Test
    fun aQuestionThatTwoRightAnswersOpenWithOnePinIsNamedOnce() {
        val answer = "- [pin P03] The old exchange"
        val source = mini("e1.story", answer to "- [pin P03] The number => Yes.\n$answer")
        val lines =
            Clues
                .of(source, listOf(assembled(source)))
                .single { it.pin.value == "P03" }
                .needed
                .map { it.line }
        assertEquals(lines.distinct(), lines)
        assertTrue(ASKS_FOR_P03 in lines, "$lines")
    }

    private fun Clue.short() =
        (
            listOf(pin.value) +
                (listOfNotNull(found) + needed).map {
                    it.file.substring(it.file.lastIndexOf('/').inc()).substringBefore('.') +
                        ":" +
                        it.line
                }
        ).joinToString(" ")

    private fun mini(
        chapter: String,
        vararg edits: Pair<String, String>,
    ): TitleSource {
        val root = temp.newFolder().toPath()
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        val script = root.resolve("seasons/s1").resolve(chapter)
        val text = edits.fold(Files.readString(script)) { all, (old, new) -> all.replaceFirst(old, new) }
        Files.writeString(script, text)
        return assertNotNull(ManifestReader.read(root).getOrNull())
    }

    private fun assembled(source: TitleSource) =
        Binder.bind(source, SeasonAssembler.assemble(source, source.manifest.seasons.single()))

    private companion object {
        const val ENTRIES = 41
        const val TARGET = 17
        const val EPISODE = 4
        const val TRUTH_LINE = 6
        const val SHORT = 23
        const val ASKS_FOR_P03 = 58
        const val TRUTH = "The receipt was printed twice by a hand nobody saw."
        const val HAND_MADE = """
            P01 e1:78
            P02 e1:83 e1:98
            P03 e1:109 e1:137
            P04 e1:185 e1:239
            P05 e1:209 e1:239
            P06 e1:289
            P07 e2:86
            P08 e2:94 e5:92
            P09 e2:109 e6:81
            P10 e2:114
            P11 e2:122 e3:95
            P12 e2:141 e5:92
            P13 e2:192
            P14 e2:204
            P15 e3:18 e3:67
            P16 e3:30
            P17 e3:38
            P18 e3:53 e3:154 e4:147
            P19 e3:102 e5:103
            P20 e3:118
            P21 e3:128 e5:222
            P22 e3:194
            P23 e4:9
            P24 e4:18 e4:77 e4:89
            P25 e4:40
            P26 e4:66 e5:144
            P27 e4:121
            P28 e4:142
            P29 e5:39
            P30 e5:81
            P31 e5:260
            P32 e6:38
            P33 e6:76 e6:81
            P34 e6:100
            P35 e6:113
        """
    }
}
