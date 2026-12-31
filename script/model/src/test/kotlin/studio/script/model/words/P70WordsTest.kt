package studio.script.model.words

import studio.testkit.Fixtures
import kotlin.io.path.extension
import kotlin.io.path.readText
import kotlin.io.path.walk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** WordsTest looks at every line: three languages, the same places in each. Here is what only the hearing can get wrong. */
internal class P70WordsTest {
    private val lines = P70Words.words.lines.toMap()

    /** A word that is asked for under a wrong key is read out as that key. One that nobody asks for is never seen. */
    @Test
    fun theRoomAndTheClerkAskForTheseWordsAndNoOthers() {
        val asked =
            ROOMS
                .flatMap {
                    Fixtures
                        .repoRoot()
                        .resolve(it)
                        .walk()
                        .filter { file -> file.extension == "kt" }
                }.flatMap { KEY.findAll(it.readText()).map { found -> found.groupValues.last() } }
                .toSet()
        assertTrue(asked.isNotEmpty())
        val without = asked.filter { it + UNNAMED in lines }.map { it + UNNAMED }
        assertEquals(lines.keys.filter { it.startsWith("hearing.") }.toSet(), asked + without)
    }

    /** Two buttons that stand side by side never say the same. */
    @Test
    fun whatHeCanChooseBetweenIsNotOneWord() {
        for ((one, other) in PAIRS) {
            val (first, second) = listOf(one, other).map { lines.getValue(it) }
            val same = first.forms().zip(second.forms()).filter { (left, right) -> left == right }
            assertEquals(emptyList(), same, "$one and $other")
        }
    }

    private fun Line.forms() = listOf(hinglish, hindi, english)

    private companion object {
        val KEY = Regex(""""(hearing\.[a-z.]*[a-z])"""")
        const val UNNAMED = ".unnamed"
        val ROOMS =
            listOf("surfaces/src/main/kotlin/studio/surfaces/hearing", "engine/src/main/kotlin/studio/engine/sitting")
        val PAIRS =
            listOf(
                "hearing.breath.object" to "hearing.breath.pass",
                "hearing.paper.lay" to "hearing.paper.back",
                "hearing.paper.mark" to "hearing.paper.unmark",
                "hearing.record.take" to "hearing.record.release",
                "hearing.mark.objection" to "hearing.mark.passed",
                "hearing.mark.passed" to "hearing.mark.silence",
            )
    }
}
