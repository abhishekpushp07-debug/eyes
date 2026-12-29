package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.SmallTitle
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Whose words count, in which world, and what no player could point at. */
@Suppress("MagicNumber") // Lines of the scripts below.
internal class LeakHolesTest {
    private val nine = "Nine sharp, by the pump, under the lamp."
    private val ten = "Ten past nine, behind the well."
    private val her = "@ Tove\n09:00 ME: $nine\n"
    private val him = "@ Rask\n09:05 ME: $ten\n"
    private val said = "@ Runa\n10:00 Runa: By the pump, under the lamp. Nicely put.\n"
    private val back = "$said? Whose copy was it?\n- [ok] Tove => Yes. {FOUND}\n- [x] Rask => No."
    private val two = listOf("tove, \"Nine sharp\"", "rask, \"Ten past\"")

    private fun window(through: String) =
        "[[watch]]\nid = 'by-$through'\nreader = 'runa'\nthrough = '$through'\nway = 'linked'\nover = ['$through']\n"

    private fun tool(
        question: String = "Whose copy",
        first: String = "targets = ['contact(tove)']",
        second: String = "targets = ['contact(rask)']",
    ) = "[[choice]]\nat = '$question'\npresent = 'tool'\ntool = 'leak'\n" +
        "[[choice.option]]\nat = 'Tove'\n$first\n[[choice.option]]\nat = 'Rask'\n$second\n"

    private fun leaks(
        script: String,
        told: List<String> = two,
        watch: String = window("tove"),
        bind: String = tool(),
        asked: List<String> = listOf("Whose copy"),
    ): List<String> {
        val fact = "[[fact]]\nid = 'meet'\nis = 'When'\ntold = [${told.joinToString { "'e1 message($it)'" }}]\n"
        val came = "came = ['e1 message(runa, \"By the pump\")']\n"
        val rows = asked.joinToString("") { "[[leak]]\nat = 'e1 $it'\nfact = 'meet'\n$came" }
        val books = listOfNotNull("ledger" to fact + rows, ("watch" to watch).takeIf { watch.isNotEmpty() })
        return SmallTitle(script)
            .bind(1, bind)
            .with(*books.toTypedArray())
            .problems
            .errors()
    }

    private fun List<Problem>.errors() = filter { it.severity == Severity.ERROR }.map { it.message }

    @Test
    fun whatSomebodyElseWroteIsNoVersionOfMine() {
        val his = "@ Rask\n09:05 Rask: $ten\n"
        assertContains(leaks(her + his + back).single(), "in one way only")
    }

    @Test
    fun aWrongOneThatIsRightAsWell() {
        val message = "targets = ['message(tove, \"Nine sharp\")']"
        assertContains(leaks(her + him + back, bind = tool(second = message)).single(), "and no other")
    }

    @Test
    fun hersIsTheOtherOneAndHasOnlyThePumpInIt() {
        val other = "@ Runa\n09:05 ME: Ten past nine, by the pump, behind the well.\n"
        val found = leaks(her + other + back, listOf(two.first(), "runa, \"Ten past\""), watch = "")
        assertContains(found.single(), "runa has no way")
    }

    @Test
    fun aWrongOneThatNobodyCanPointAt() {
        for (second in listOf("", "targets = ['thread(rask)']")) {
            assertEquals(1, leaks(her + him + back, bind = tool(second = second)).size, "'$second'")
        }
    }

    @Test
    fun eachWorldAsksForItself() {
        val first =
            "@ Tove\n08:00 Tove: Who comes first?\n? Who comes?\n" +
                "- [ok] She => Good. {SHE}\n- [ok] He => Good. {HE}\n"
        val she = "% IF SHE | One\n$her$him% END\n"
        val he = "% IF HE | Two\n@ Rask\n09:00 ME: $nine\n@ Tove\n09:05 ME: $ten\n% END\n"
        val whose = "% IF SHE | Hers\n? Whose copy was it?\n- [ok] Tove => Yes. {FOUND}\n- [x] Rask => No.\n% END\n"
        val which = "% IF HE | His\n? Which copy was it?\n- [x] Tove => No.\n- [ok] Rask => Yes. {FOUND}\n% END\n"
        val found =
            leaks(
                first + she + he + said + whose + which,
                two + "rask, \"Nine sharp\"" + "tove, \"Ten past\"",
                window("tove") + window("rask"),
                tool() + tool("Which copy"),
                listOf("Whose copy", "Which copy"),
            )
        assertEquals(emptyList(), found)
    }

    @Test
    fun aGroupHasMoreThanOneReader() {
        val group = "@ GROUP · Yard\n08:55 Rask: Hi.\n08:56 Tove: Hi.\n09:00 ME: $nine\n"
        val other = "@ Runa\n09:05 ME: $ten\n"
        val told = listOf("yard, \"Nine sharp\"", "runa, \"Ten past\"")
        val bind = tool(second = "targets = ['contact(runa)']").replace("at = 'Rask'", "at = 'Runa'")
        val over = window("tove").replace("over = ['tove']", "over = ['yard']")
        assertEquals(1, leaks(group + other + back.replace("Rask", "Runa"), told, over, bind).size)
    }

    @Test
    fun whatIsNotProvenIsSaid() {
        val asks =
            List(FLAGS) {
                "09:00 Tove: Number $it?\n? Number $it?\n- [ok] Yes $it => Good. {A$it}\n- [ok] No $it => Good. {B$it}\n"
            }
        val always = held("tove", "01") + held("rask", "01")
        val sometimes = List(FLAGS) { held("tove", "02") + "given = 'A$it'\n" }
        val title = SmallTitle("@ Tove\n" + asks.joinToString("") + "09:59 Tove: Bye")
        assertEquals(
            1,
            title
                .with("ledger" to always + sometimes.joinToString(""))
                .problems
                .errors()
                .size,
        )
    }

    private fun held(
        by: String,
        hour: String,
    ) = "[[held]]\nthing = 'bag'\nby = '$by'\nfrom = '14 Nov 2029, $hour:00'\nuntil = '14 Nov 2029, $hour:59'\n"

    private companion object {
        const val FLAGS = 18
    }
}
