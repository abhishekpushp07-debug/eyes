package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.SmallTitle
import studio.script.compiler.faultsAfter
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a second reader broke: a fair story refused, an unfair one let through, a message that is not true. */
@Suppress("MagicNumber") // Episodes and lines of the scripts below.
internal class LedgerFaultsTest {
    private val window = "[[watch]]\nid = 'desk'\nreader = 'runa'\nthrough = 'tove'\nway = 'linked'\nover = ['tove']\n"
    private val tool =
        "[[choice]]\nat = 'Whose copy'\npresent = 'tool'\ntool = 'leak'\n" +
            "[[choice.option]]\nat = 'Tove'\ntargets = ['contact(tove)']\n" +
            "[[choice.option]]\nat = 'Rask'\ntargets = ['contact(rask)']\n"
    private val her = "@ Tove\n09:00 ME: Nine sharp, by the pump, under the lamp.\n"
    private val him = "@ Rask\n09:05 ME: Ten past nine, behind the well.\n"
    private val back =
        "@ Runa\n10:00 Runa: By the pump, under the lamp. Nicely put.\n? Whose copy was it?\n" +
            "- [ok] Tove => Yes. {FOUND}\n- [x] Rask => No."
    private val two = listOf("tove, \"Nine sharp\"", "rask, \"Ten past\"")

    private fun leaks(
        script: String,
        told: List<String> = two,
        more: String = "",
        watch: String = window,
        bind: String = tool,
    ): List<Problem> {
        val fact = "[[fact]]\nid = 'meet'\nis = 'When'\ntold = [${told.joinToString { "'e1 message($it)'" }}]\n"
        val leak = "[[leak]]\nat = 'e1 Whose copy'\nfact = 'meet'\ncame = ['e1 message(runa, \"By the pump\")']\n"
        val books = listOfNotNull("ledger" to fact + leak + more, ("watch" to watch).takeIf { watch.isNotEmpty() })
        return SmallTitle(script).bind(1, bind).with(*books.toTypedArray()).problems.filter {
            it.severity ==
                Severity.ERROR
        }
    }

    @Test
    fun theFairOneOfTheseTests() = assertEquals(emptyList(), leaks(her + him + back))

    @Test
    fun theGapIsFilledInOneWorld() {
        val lunch =
            "[[held]]\nthing = \"bag 31\"\nby = \"odell\"\nfrom = \"14 Nov 2029, 11:30\"\n" +
                "until = \"14 Nov 2029, 12:45\"\ngiven = \"BEA_PAID\"\n"
        assertEquals(1, faultsAfter("p61", "book/ledger.toml", "[[paper]]" to "$lunch[[paper]]").size)
    }

    @Test
    fun theSameWordsWentToBothOfThem() =
        assertEquals(
            1,
            leaks(
                "$her${him}09:06 ME: Nine sharp, by the pump, under the lamp.\n$back",
                two + "rask, 9:06, \"Nine sharp\"",
            ).size,
        )

    @Test
    fun theQuestionIsAskedWhereNothingCameBack() {
        val other = "  'e1 message(odell, 21:48, \"I shall let you both\")',\n]\n[[leak]]"
        assertEquals(1, faultsAfter("p61", "book/ledger.toml", other to "]\n[[leak]]").size)
    }

    @Test
    fun anAnswerThatPointsAtNobody() =
        assertEquals(1, leaks(her + him + back, bind = tool.substringBefore("[[choice.option]]")).size)

    @Test
    fun whatTheOtherOneGotWasTheChoiceOfThePlayer() {
        val asked = "? What does Rask get?\n- [ok] The well => Good. {WELL}\n- [ok] The church => Good. {CHURCH}\n"
        val well = "% IF WELL | One\n@ Rask\n09:05 ME: Ten past nine, behind the well.\n% END\n"
        val church = "% IF CHURCH | Two\n@ Rask\n09:05 ME: Half ten, on the church steps.\n% END\n"
        assertEquals(emptyList(), leaks(her + asked + well + church + back, two + "rask, \"Half ten\""))
    }

    @Test
    fun sheHadItAtTheWellFromTheOneWhoGotIt() {
        val told = "[[told]]\nfact = 'meet'\nat = 'e1 event(\"At the well\")'\nwho = ['runa']\n"
        assertEquals(
            emptyList(),
            leaks("$her$him* At the well · Tove tells Runa everything she has\n$back", more = told, watch = ""),
        )
    }

    @Test
    fun toldInOneOfTwoWorldsIsNotNever() {
        val script =
            "@ Rask\n09:00 Rask: When?\n? Say it?\n" +
                "- [ok] Say it: \"Nine sharp.\" => He nods.\n- [ok] Say nothing => He waits.\n09:10 Rask: The pump squeaks."
        val books =
            "[[fact]]\nid = 'meet'\nis = 'When'\nacts = ['e1 message(rask, \"The pump\")']\n" +
                "[[told]]\nfact = 'meet'\nat = 'e1 Say it?'\noption = 'Nine sharp'\n"
        val found = SmallTitle(script).with("ledger" to books).problems.single { it.severity == Severity.ERROR }
        assertEquals(false, "in every world" in found.message, found.message)
    }
}
