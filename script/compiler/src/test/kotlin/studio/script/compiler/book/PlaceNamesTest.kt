package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.book.BookPapersTest.Companion.fact
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The id of a place keeps Latin letters and digits. Two Hindi names with one number would be one place in the game. */
internal class PlaceNamesTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** Once for each name, however often he goes there, and in the later episode too: a save holds them all. */
    @Test
    fun twoScenesMayNotShareAnId() {
        val told = problems(listOf("$STORE 3", "$POST 3", "$POST 3"), listOf("$STORE 3", "$YARD 3", POST, "$STORE 4"))
        assertEquals(listOf("e1.story" to THIRD, "e2.story" to THIRD), told.map { it.at() })
        for ((problem, name) in told.zip(listOf(POST, YARD))) {
            assertContains(problem.message, "\"$name 3\" and \"$STORE 3\"")
            assertContains(problem.message, "e1.story, line 2")
            assertEquals(ProblemCode.BIND_PLACE_INVALID to Severity.ERROR, problem.code to problem.severity)
        }
    }

    /** One vowel sign makes another word. An accent, a dash or a capital does not. */
    @Test
    fun aNameIsComparedByItsLetters() {
        val one = listOf("Café 3 · a", "Cafe  3", "CAFẾ-3", "St. Mary's Yard", "St Marys Yard", "$STORE 3", "$STORE-3")
        assertEquals(emptyList(), problems(one))
        assertEquals(listOf(THIRD), problems(listOf("कल 3", "कला 3")).map { it.at().second })
        val long = "The long hall of the old library behind the second yard of the harbour, "
        assertEquals(listOf(THIRD), problems(listOf(long + "left", long + "right")).map { it.at().second })
    }

    @Test
    fun theBookMayNotTakeTheIdOfAnotherPlace() {
        val title = title(listOf("$STORE 3", "West Library"))
        val (seen, at) = title.refused(there("$POST 3"))
        assertEquals("place = \"$POST 3\"", at)
        assertContains(seen, "\"$POST 3\" and \"$STORE 3\"")
        assertContains(seen, "e1.story, line 2")
        val (end, line) = title.refused(road("$STORE 3", "$POST 3"))
        assertEquals("to = \"$POST 3\"", line)
        assertContains(end, "e1.story, line 2")
        val (own, there) = title.refused(road("West Library", "$YARD 4") + there("$POST 4"))
        assertEquals("place = \"$POST 4\"", there)
        assertContains(own, "\"$YARD 4\" (book/timeline.toml, line 3)")
        val good = title.book(road("$STORE 3", "West Library") + there("$STORE 3"))
        assertEquals(
            "$STORE 3",
            good.places[
                good.facts
                    .single()
                    .fact.place,
            ],
        )
    }

    private fun there(place: String) = fact("message(nell, 23:00, \"Good night\")", "place = \"$place\"")

    private fun road(
        from: String,
        to: String,
    ) = "[[road]]\nfrom = \"$from\"\nto = \"$to\"\nminutes = 5\n"

    private fun problems(vararg episodes: List<String>): List<Problem> =
        title(*episodes).season.problems.filter { it.code == ProblemCode.BIND_PLACE_INVALID }

    private fun title(vararg episodes: List<String>): SmallTitle {
        val scripts =
            episodes.mapIndexed { index, scenes ->
                val head = "= EP ${index.inc()} | A quiet evening | 28 Feb 2028 | Nobody counts the returns here."
                val lines = scenes.mapIndexed { at, name -> "* 20:0$at · You are at $name · it is dark" }
                "$head\n${lines.joinToString(
                    "\n",
                )}\n@ Nell\n23:00 Nell: Good night.\n! 23:20 · Catalogue · Nothing is due."
            }
        return SmallTitle(temp.newFolder().toPath(), scripts)
    }

    private fun Problem.at() = ref?.file.orEmpty().substringAfterLast('/') to ref?.line

    private companion object {
        const val THIRD = 3
        const val STORE = "गोदाम"
        const val POST = "थाना"
        const val YARD = "आँगन"
    }
}
