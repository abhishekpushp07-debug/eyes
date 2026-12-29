package studio.script.compiler.check

import studio.kernel.ProblemCode
import studio.script.compiler.CheckedSeason
import studio.script.compiler.SmallTitle
import studio.script.compiler.faultsAfter
import studio.script.model.story.LedgerTable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Small slips in the rules of the ledger that no other test would notice. Each one is caught by one test here. */
@Suppress("MagicNumber") // Episodes and lines of the scripts below.
internal class LedgerHolesTest {
    private val pump = "[[fact]]\nid = 'meet'\nis = 'When'\n"

    private fun CheckedSeason.rows(episode: Int) =
        LedgerTable.TABLE
            .of(episodes[episode - 1].pack)
            ?.told
            .orEmpty()
            .filter {
                it.to.value != "ona"
            }.map { "${it.to} by ${it.by}" }

    @Test
    fun aFlagThatTwoAnswersSetDoesNotSayWhichOneItWas() {
        val title =
            SmallTitle(
                "@ Tove\n09:00 Tove: Well?\n? Say it?\n- [ok] Say it: \"Nine sharp.\" => Good. {SAID}\n- [ok] Say: \"I forget.\" => Good. {SAID}",
                "@ Tove\n10:00 Tove: Hm.",
            )
        val checked = title.with("ledger" to "$pump[[told]]\nfact = 'meet'\nat = 'e1 Say it?'\noption = 'Nine'\n")
        assertEquals(listOf(1, 0), listOf(1, 2).map { checked.rows(it).size })
    }

    @Test
    fun anAnswerThatCanComeLateProvesNothing() {
        val title =
            SmallTitle(
                "@ Tove\n09:00 Tove: Hm.\n? Lend it?\n- [ok] Yes => Good. {LENT}\n- [ok] No => Fine.\n09:04 Tove: So.\n% IF LENT | One\n09:05 ME: Nine sharp.\n% END\n09:06 Tove: Bye.",
                "@ Tove\n10:00 Tove: Hm.",
            )
        title.bind(1, "[[choice]]\nat = 'Lend it?'\nresolve = 'optional'")
        val checked = title.with("ledger" to "${pump}told = ['e1 message(tove, \"Nine sharp\")']")
        assertEquals(listOf(1, 0), listOf(1, 2).map { checked.rows(it).size })
    }

    @Test
    fun whatComesBackOnAnAnswerTellsNothing() {
        val title =
            SmallTitle(
                "@ Tove\n09:00 Tove: Well?\n? Say it?\n- [ok] Say it: \"Nine sharp.\" => Tove: \"I will be there.\" {SAID}\n- [ok] No => Fine.",
            )
        assertEquals(
            listOf("tove by ona"),
            title.with("ledger" to "$pump[[told]]\nfact = 'meet'\nat = 'e1 Say it?'\noption = 'Nine'\n").rows(1),
        )
    }

    @Test
    fun whatSomebodyElseLearnsLaterIsNoHelp() {
        val title = SmallTitle("@ Rask\n09:00 Rask: The pump squeaks.\n@ Tove\n09:10 ME: Nine sharp, by the pump.")
        val books = "${pump}told = ['e1 message(tove, \"Nine sharp\")']\nacts = ['e1 message(rask, \"The pump\")']"
        val found = title.with("ledger" to books).problems.single { it.code == ProblemCode.STORY_FACT_BEFORE_KNOWN }
        assertContains(found.message, "Nothing later tells him either")
    }

    @Test
    fun onePersonWrittenDownTwiceIsStillOnePerson() {
        val key = "[[held]]\nthing = \"a key\"\nby = \"odell\"\nfrom = \"14 Nov 2029, 08:10\"\n"
        assertEquals(emptyList(), faultsAfter("p61", "book/ledger.toml", "[[paper]]" to "$key$key[[paper]]"))
    }

    @Test
    fun whoeverReadAlongIsNotTheOneSheWroteTo() {
        val found = faultsAfter("p61", "seasons/s1/e1.bind.toml", "contact(bea)" to "contact(odell)")
        assertEquals(2, found.count { "The right option" in it.message }, found.toString())
    }
}
