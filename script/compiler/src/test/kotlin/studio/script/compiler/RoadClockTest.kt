package studio.script.compiler

import org.junit.Test
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.resolve.TimeResolver
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Decision 86: the clock never runs back in silence, whichever way the player came. */
@Suppress("MagicNumber")
class RoadClockTest {
    private fun told(vararg lines: String) =
        TimeResolver
            .resolve(
                assertNotNull(
                    AstFixture
                        .parse(
                            ("= EP 1 | One | 1 Jan 2028 | Test\n@ Now\n22:41 ME: Start\n" + lines.joinToString("\n")),
                        ).getOrNull(),
                ),
            ).problemsOrEmpty()

    private val visit = arrayOf("% IF CAME | He came.", "22:55 ME: Late", "% END")

    @Test
    fun aLineWithoutAMinuteAfterABranchIsNamedWithTheRoad() {
        val problem = told(*visit, "* The light goes out.", "* The rain stops.").single()
        assertEquals(ProblemCode.STORY_ROAD_CLOCK to Severity.WARNING, problem.code to problem.severity)
        assertEquals(7, problem.ref?.line)
        for (word in listOf("CAME", "22:55", "22:41")) assertContains(problem.message, word)
    }

    @Test
    fun aWrittenMinuteOrABranchWithoutTimeIsNoFault() {
        assertEquals(emptyList(), told(*visit, "* 22:56 · The light goes out.", "* The rain stops."))
        assertEquals(emptyList(), told("% IF CAME | He came.", "* A knock.", "% END", "* The light goes out."))
        assertEquals(emptyList(), told(*visit, "3 Feb 2020 ME: Old"))
    }

    @Test
    fun theOtherBranchIsAnotherRoadAndAThirdOneIsNot() {
        assertEquals(emptyList(), told(*visit, "% IF -CAME | He did not.", "* A knock.", "% END", "22:57 ME: Well"))
        val both = told(*visit, "% IF LAMP | The lamp is on.", "* A knock.", "22:56 ME: Yes", "* A step.", "% END")
        assertEquals(listOf(8), both.map { it.ref?.line })
    }

    @Test
    fun theLatestOfSeveralRoadsIsToldOnce() {
        val more = arrayOf("% IF LAMP | The lamp is on.", "23:10 ME: Later", "% END")
        assertContains(told(*visit, *more, "* The light goes out.", "! The end.").single().message, "LAMP")
    }
}
