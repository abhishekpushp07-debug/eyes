package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.cli.story.Doubt
import studio.script.cli.story.NewVersion
import studio.script.cli.story.Questions
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class QuestionTest {
    @get:Rule val temporary = TemporaryFolder()
    private val text = mutableListOf("# HOW: she whistles", "Rue: Hello", "# HOW: she whistles", "# LOCKED: the shed")
    private val questions = Questions { text.getOrNull(it.line - 1) }

    private fun how(line: Int) = Doubt(WAY_OPEN, SourceRef("e1.txt", line))

    /** What intake asks, and not what it calls a fault. */
    private val asked =
        listOf(PHONE_NAME, WAY_OPEN, LOCK_OPEN, SAME_ALONE, SEARCH_COUNT, NewVersion.LOST) +
            ProblemCode.entries.map { it.name }.filter { code ->
                listOf(
                    "SEMANTIC_PIN_UNDEFINED",
                    "STORY_CHAPTER_",
                    "STORY_SEAL_",
                    "STORY_NAME_ALIKE",
                    "STORY_PHONE_",
                    "STORY_TITLE_",
                    "STORY_SAME_",
                    "STORY_DATE_CLASH",
                    "STORY_NAME_CLASH",
                    "STORY_ANSWER_ABSENT",
                    "STORY_PROOF_SAME_SOURCE",
                    "STORY_ANSWER_CHANGED",
                    "STORY_ROAD_CLOCK",
                    "STORY_FILM_LONG",
                    "SEMANTIC_CLOCK_BACK",
                ).any(code::startsWith)
            }

    @Test
    fun everythingIntakeAsksHasPlainWordsAndAWayOut() {
        assertEquals(asked.toSet(), Questions.rows.keys)
        for ((code, row) in Questions.rows) {
            assertTrue(row.choices.size in 2..3 && row.choices.all { it.length in 3..90 }, code)
            assertTrue(row.words.length in 20..160 && row.otherwise.endsWith("."), code)
            // What the check of a script says of its own faults stands in docs/dsl-diagnostics.md.
            if (!code.startsWith("SEMANTIC_")) assertEquals(row.words, adviceOn(code))
            assertFalse(Regex("[A-Z]+_[A-Z]").containsMatchIn(row.words + row.choices + row.otherwise), code)
        }
    }

    @Test
    fun anAnswerSilencesOneQuestionAndTheSameWordsElsewhereStay() {
        val open = questions.of(listOf(how(1), how(3), Doubt(LOCK_OPEN, SourceRef("e1.txt", 4))))
        assertEquals(3, open.map { it.id }.toSet().size)
        val left = questions.of(open.map { it.doubt }, setOf(open.first().id))
        assertEquals(open.drop(1), left)
    }

    @Test
    fun aLineThatMovesKeepsItsAnswerAndOneThatIsWrittenAnewIsAskedAgain() {
        val before = questions.of(listOf(how(1))).single()
        text.addAll(0, listOf("", "Rue: Early"))
        assertEquals(before.id, questions.of(listOf(how(3))).single().id)
        text[2] = "# HOW: she sings"
        assertNotEquals(before.id, questions.of(listOf(how(3))).single().id)
    }

    @Test
    fun whatStopsTheEveningComesFirst() {
        val gap = Doubt(ProblemCode.STORY_CHAPTER_GAP.name, SourceRef("the folder", 1))
        assertEquals(listOf(gap, how(1), how(3)), questions.of(listOf(how(3), how(1), gap)).map { it.doubt })
    }

    @Test
    fun noWordOfTheChapterIsInAQuestion() {
        val open = questions.of(listOf(how(1), Doubt(LOCK_OPEN, SourceRef("e1.txt", 4)))).toString()
        assertFalse("whistle" in open || "shed" in open)
    }

    @Test
    fun theFileOfAnswersIsReadAndAnEmptyOneAnswersNothing() {
        val title = temporary.newFolder().toPath()
        assertEquals(emptySet(), Questions.answered(title))
        val file = title.resolve("book").createDirectories().resolve("answers.toml")
        file.writeText(
            "[[answer]]\nid = \"aa\"\nsay = \"two people\"\n[[answer]]\nid = \"bb\"\nsay = \"\"\n[[answer]]\nid = \"cc\"\n",
        )
        assertEquals(setOf("aa"), Questions.answered(title))
    }

    @Test
    fun theDocumentShowsHowToAnswer() {
        val page = checkNotNull(javaClass.getResourceAsStream("/questions.md")).bufferedReader().readText()
        assertContains(page, "[[answer]]\nid = ")
    }
}
