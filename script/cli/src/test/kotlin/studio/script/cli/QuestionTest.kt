package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.cli.story.Doubt
import studio.script.cli.story.NewVersion
import studio.script.cli.story.Questions
import studio.script.cli.story.Seal
import studio.script.cli.story.Skeleton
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
    private val questions = Questions { text }

    private fun how(line: Int) = Doubt(WAY_OPEN, SourceRef("e1.txt", line))

    /** What intake asks, and not what it calls a fault. */
    private val asked =
        listOf(PHONE_NAME, WAY_OPEN, LOCK_OPEN, SAME_ALONE, SEARCH_COUNT, NewVersion.LOST, NewVersion.SLIPPED) +
            listOf(Seal.UNLIKE, Skeleton.GONE, Skeleton.RENAMED) +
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
                    "STORY_ANSWER_UNCHECKED",
                    "STORY_NOT_CHECKED",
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

    /** The first of two lines alike is mended, so nothing is asked about it. The second one was never answered. */
    @Test
    fun theAnswerToALineThatIsMendedIsNotTheAnswerToTheNextOneLikeIt() {
        val first = questions.of(listOf(how(1), how(3))).first()
        assertEquals(listOf(how(3)), questions.of(listOf(how(3)), setOf(first.id)).map { it.doubt })
    }

    /** She writes the first of them anew, or takes it out. Then the second one stands alone, and still nobody has said a word of it. */
    @Test
    fun theOneThatIsLeftDoesNotInheritTheAnswer() {
        val first = questions.of(listOf(how(1), how(3))).first()
        text[0] = "# HOW: she sings"
        assertEquals(listOf(how(3)), questions.of(listOf(how(3)), setOf(first.id)).map { it.doubt })
        text.removeAt(0)
        assertEquals(listOf(how(2)), questions.of(listOf(how(2)), setOf(first.id)).map { it.doubt })
        // One goes and another one comes, so there are two again.
        text.addAll(listOf("Rue: Bye", "# HOW: she whistles"))
        assertEquals(listOf(how(2)), questions.of(listOf(how(2)), setOf(first.id)).map { it.doubt })
    }

    /** Even the line behind them reads the same. An answer still belongs to one of the three, and when one goes nobody inherits. */
    @Test
    fun ofThreeLinesAlikeOneIsAnswered() {
        text.clear()
        for (way in listOf("whistles", "sings")) repeat(3) { text.addAll(listOf("# HOW: she $way", "Rue: Hello")) }
        assertEquals(
            6,
            questions
                .of((1..11 step 2).map(::how))
                .map { it.id }
                .toSet()
                .size,
        )
        val three = listOf(how(1), how(3), how(5))
        val second = setOf(questions.of(three)[1].id)
        assertEquals(listOf(how(1), how(5)), questions.of(three, second).map { it.doubt })
        repeat(2) { text.removeAt(0) }
        assertEquals(listOf(how(1), how(3)), questions.of(listOf(how(1), how(3)), second).map { it.doubt })
    }

    /** What she writes around two lines alike changes neither of them: an empty line, or one more like them before other words. */
    @Test
    fun twoLinesAlikeKeepTheirAnswersWhateverComesBetween() {
        val both = questions.of(listOf(how(1), how(3))).map { it.id }
        text.add(1, "")
        assertEquals(both, questions.of(listOf(how(1), how(4))).map { it.id })
        text.addAll(0, listOf("# HOW: she whistles", "Rue: Early"))
        assertEquals(both, questions.of(listOf(how(3), how(6))).map { it.id })
    }

    /**
     * It stands once in its chapter, so it may move or be indented, and others may write behind it. The same words in another
     * chapter are a question of their own.
     */
    @Test
    fun aLineThatStandsOnceIsKnownByItsWordsAndItsChapter() {
        fun locked(
            line: Int,
            chapter: String = "e1.txt",
        ) = questions.of(listOf(Doubt(LOCK_OPEN, SourceRef(chapter, line)))).single().id
        val before = locked(4)
        assertNotEquals(before, locked(4, "e2.txt"))
        text.addAll(0, listOf("", "Rue: Early"))
        text[5] = "  ${text[5]} "
        text.add("Rue: Bye")
        assertEquals(before, locked(6))
        val twin = questions.of(listOf(how(3))).single().id
        assertNotEquals(twin, questions.of(listOf(Doubt(WAY_OPEN, SourceRef("e2.txt", 3)))).single().id)
    }

    /** It is the only doubt on its line, so the line alone says which one it is. */
    @Test
    fun whatIsWrittenAnewElsewhereAsksNothingAgain() {
        val doubt = Doubt(LOCK_OPEN, SourceRef("e1.txt", 4), also = SourceRef("e1.txt", 2))
        val before = questions.of(listOf(doubt)).single().id
        text[1] = "Rue: Good evening"
        assertEquals(before, questions.of(listOf(doubt)).single().id)
    }

    /** Two names in one line are each a letter away from another one. She has answered the first, and mends it later. */
    @Test
    fun twoDoubtsOnOneLineAreTwoQuestions() {
        val both = listOf(2, 4).map { how(1).copy(also = SourceRef("e1.txt", it)) }
        val open = questions.of(both)
        assertEquals(2, open.map { it.id }.toSet().size)
        assertEquals(open.drop(1), questions.of(both, setOf(open.first().id)))
        assertEquals(1, questions.of(both.drop(1), setOf(open.first().id)).size)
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

    /** One pair of brackets, a mark without quotes, a say that is no text: a slip is no answer, and it stops nobody. */
    @Test
    fun aSlipInTheFileOfAnswersIsNoFault() {
        val title = temporary.newFolder().toPath()
        val file = title.resolve("book").createDirectories().resolve("answers.toml")
        file.writeText("[answer]\nid = \"aa\"\nsay = \"yes\"\n")
        assertEquals(emptySet(), Questions.answered(title))
        file.writeText("[[answer]]\nid = 12345678\nsay = true\n[[answer]]\nid = \"bb\"\nsay = \"yes\"\n")
        assertEquals(setOf("12345678", "bb"), Questions.answered(title))
    }

    @Test
    fun wordsTakeNoQuestionAwayThatStopsTheEvening() {
        val doubts = listOf(how(1), Doubt(ProblemCode.STORY_PHONE_UNSURE.name, SourceRef("e1.txt", 3)))
        val marks = questions.of(doubts).map { it.id }.toSet()
        assertEquals(listOf(true), questions.of(doubts, marks).map { it.ask.stops })
    }

    @Test
    fun theDocumentShowsHowToAnswer() {
        val page = checkNotNull(javaClass.getResourceAsStream("/questions.md")).bufferedReader().readText()
        assertContains(page, "[[answer]]\nid = ")
    }
}
