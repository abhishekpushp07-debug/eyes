package studio.script.cli

import org.junit.Test
import studio.script.cli.story.Bound
import kotlin.test.assertEquals

/** Which line of a chapter a row means, as docs/bindings.md tells the writer to call it. */
@Suppress("MagicNumber")
class BoundRowTest {
    private val chapter =
        """
        = EP 1 | Name | 3 Mar 2031 | What happens

        @ Rue

        10:00 Rue: See you at eight.
        10:01 Rue: See you at nine.
        ? CASE · See it once more
        - [ok] See the door => See, it creaks.
        ? Your answer
        - [ok] Yes => Good.

        @ Ash

        10:05 Ash: See you at eight.
        * 10:06 · See the "light" go out.
        * See the rain.
        ? Your answer
        - [ok] Yes => Good.
        3 Mar 2031 Ash: Old words.
        """.trimIndent().lines()

    private fun binding(vararg rows: String) = Bound.of(rows.toList()).map { it.lines(chapter) }

    private fun elsewhere(vararg rows: String) = Bound.of(rows.toList(), "s2", 1).map { it.lines(chapter) }

    @Test
    fun aMessageIsCalledByItsPersonItsMinuteAndItsFirstWords() {
        assertEquals(listOf(listOf(5, 6)), binding("at = 'message(rue, \"See you\")'"))
        assertEquals(listOf(listOf(6)), binding("at = 'message(rue, 10:01, \"See you\")'"))
        assertEquals(listOf(listOf(5)), binding("at = 'message(rue, 10.00, \"See you\")'"))
        assertEquals(listOf(listOf(14)), binding("at = \"message(tess-ash, \\\"See you\\\")\""))
        assertEquals(listOf(listOf(14)), binding("at = 'message(ash, \"See you at\")'"))
        assertEquals(listOf(listOf(19)), binding("at = 'message(ash, \"Old words\")'"))
        val two = "targets = ['message(rue, \"See you at n\")', 'message(ash, \"See you\")']"
        assertEquals(listOf(listOf(6), listOf(14)), binding(two), "both of a row")
    }

    @Test
    fun anEventIsFoundWithItsMinuteAndWithoutIt() {
        for (words in listOf("See the \\\"light", "10:06 · See the \\\"light")) {
            assertEquals(listOf(listOf(15)), binding("at = \"event(\\\"$words\\\")\""), words)
        }
        assertEquals(listOf(listOf(15, 16)), binding("at = 'event(\"See\")'"))
    }

    @Test
    fun aQuestionIsNoMessageAndNoAnswer() {
        assertEquals(listOf(listOf(7)), binding("[[choice]]", "at = \"CASE · See it\"", "until = \"nobody\"").take(1))
        assertEquals(listOf(emptyList()), binding("[[choice]]", "at = \"See\""))
        assertEquals(listOf(listOf(8)), binding("[[choice.option]]", "at = \"See\""))
        assertEquals(emptyList(), binding("# at = \"Your answer\"", "# 'message(rue, \"See you\")'", "tool = \"See\""))
    }

    /** `nth` and `thread` may stand above `at`, and those of the next block are not meant. */
    @Test
    fun theSecondOfTwoIsToldByItsOwnBlockAlone() {
        val rows =
            arrayOf("[[choice]]", "nth = 2", "at = \"Your\"", "", "[[choice]]", "at = \"Your\"", "thread = \"ash\"")
        assertEquals(listOf(2, null), Bound.of(rows.toList()).map { it.nth })
        assertEquals(listOf(listOf(9, 17), listOf(17)), binding(*rows))
    }

    @Test
    fun anotherFileNamesTheChapterBesideTheLine() {
        assertEquals(listOf(listOf(6)), elsewhere("made = 'e1 message(rue, 10:01, \"See you\")'"))
        assertEquals(listOf(listOf(6)), elsewhere("made = 's2 e1 message(rue, 10:01, \"See you\")'"))
        assertEquals(listOf(listOf(9, 17)), elsewhere("at = \"e1 Your answer\""))
        assertEquals(listOf(listOf(14)), elsewhere("from = { episode = 1, anchor = 'message(ash, \"See you\")' }"))
        val others =
            listOf(
                "made = 'e2 message(rue, \"See you\")'",
                "made = 's1 e1 message(rue, \"See you\")'",
                "from = { episode = 2, anchor = 'message(ash, \"See you\")' }",
                "at = 'message(rue, \"See you\")'",
                "# made = 'e1 message(rue, \"See you\")'",
            )
        for (row in others) assertEquals(emptyList(), elsewhere(row), row)
    }
}
