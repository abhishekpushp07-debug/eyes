package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.save.CurrentEpisode
import studio.engine.session.ReplayCodes
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.given
import studio.engine.vm.messageRow
import studio.engine.vm.table
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.Details
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** What he handed in is kept by its row, never by its words, and stays the same thing when a letter is mended. */
@Suppress("MagicNumber")
internal class AcceptedPaperTest : UpdateRig() {
    private val paper = Target.File(AssetId("paper"))
    private val claim = ClaimId("claim")

    private fun table(vararg things: Target) = SetOf(things.toSet())

    private fun Target?.rows() =
        this
            ?.table()
            ?.items
            .orEmpty()
            .mapNotNull { it.messageRow()?.second }

    @Test
    fun aRefusedTableIsKeptWithoutItsWords() {
        val pack = first(ask("cross", listOf(Target.Against(claim, table(alpha, beta))), listOf(alpha)))
        val laid = table(Phrase(row("alpha one", 1), "one"), Details(row("beta two", 2)), paper)
        val inputs = arrayOf(Input.Submit(0, Target.Against(claim, laid)), Input.Submit(0, row("alpha one", 1)))
        val saved =
            readBack(pack, pack, *inputs) { world, name ->
                assertEquals(1 to 1, world.pending.attempt(0).run { misses to settled }, name)
            }
        assertFalse("alpha one" in saved || "beta two" in saved, saved)
    }

    /** What nobody took does not become right overnight, also when it holds no message at all. */
    @Test
    fun aRefusedTableStaysRefused() {
        val terms = { needs: String -> ClauseTarget(listOf(needs), ClauseTerms(needs = listOf(listOf(needs)))) }
        val tables = { right: SetOf -> first(ask("exhibit", listOf(Grounds(listOf(right))), listOf(alpha))) }
        val composed = { right: Target -> first(ask("composer", listOf(right), listOf(alpha))) }
        val wrong = ClauseTarget(listOf("left"))
        val cases =
            listOf(
                Triple(tables(table(beta)), tables(table(paper)), table(paper)),
                Triple(composed(terms("came")), composed(terms("left")), wrong),
            )
        for ((before, after, given) in cases) {
            readBack(before, after, Input.Submit(0, given), Input.Submit(0, row("alpha one", 1))) { world, name ->
                assertEquals(1 to 1, world.pending.attempt(0).run { misses to settled }, "$name $given")
            }
        }
    }

    @Test
    fun aTakenTableWithAMarkIsStillTaken() {
        val pack = first(ask("exhibit", listOf(table(Phrase(alpha, "one"), paper)), listOf(beta)))
        readBack(pack, pack, Input.Submit(0, table(Phrase(row("alpha one", 1), "one"), paper))) { world, name ->
            assertEquals(0, world.pending.attempt(0).settled, name)
        }
    }

    /** He said yes twice. The one he laid down is the one that stays there. */
    @Test
    fun ofTwoAlikeHisRowIsKept() {
        val grounds = Grounds(listOf(table(said("yes"))))
        val pack = first(ask("exhibit", listOf(grounds), listOf(alpha)), "yes", "yes")
        readBack(pack, pack, Input.Submit(0, table(row("yes", 2)))) { world, name ->
            assertEquals(
                listOf(2),
                world.pending
                    .attempt(0)
                    .answer
                    .rows(),
                name,
            )
        }
        val both = first(ask("exhibit", listOf(table(said("yes"), said("ye"))), listOf(alpha)), "yes", "yes")
        assertOption(0, table(row("yes", 1), row("yes", 2)), both, both)
    }

    /** The number of a thing holds for every spelling of its row, and is still his after a mended letter. */
    @Test
    fun aMendedLetterLeavesWhatHeGave() {
        val question = { words: String -> ask("exhibit", listOf(alpha, said(words))) }
        val before = first(question("beta two"), "alpha one", "beta two")
        val after = first(question("beta too"), "alpha one", "beta too")
        readBack(before, after, Input.Submit(0, row("beta two", 2))) { world, name ->
            val words = if (name == "before") "beta two" else "beta too"
            assertEquals(said(words), world.given(if (name == "before") before else after, 0), name)
        }
    }

    @Test
    fun oneMoreOptionLeavesWhatHeChose() {
        val choice = { size: Int ->
            val options = List(size) { OptionDef("$it") }
            InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "?", null, options)
        }
        val script = { first: Int ->
            pack(listOf("alpha one"), listOf(Op.Ask(0), Op.Ask(1)), listOf(choice(first), choice(2)))
        }
        val (world, journal) = play(script(2), Input.Choose(0, 1), Input.Choose(1, 0))
        val result = assertNotNull(world.result)
        val saved = CurrentEpisode(world.episode, "", "", journal = journal)
        val codes = ReplayCodes(title, script(2), result).record(saved)
        assertEquals(journal, ReplayCodes(title, script(3), result.copy(replay = codes)).journalOrNull())
    }

    @Test
    fun whatTheScriptAsksOfASentenceIsNotKept() {
        val terms = ClauseTerms(needs = listOf(listOf("came")))
        val pack = first(ask("composer", listOf(ClauseTarget(listOf("came"), terms))))
        val saved =
            readBack(pack, pack, Input.Submit(0, ClauseTarget(listOf("came"), terms))) { world, name ->
                assertEquals(ClauseTarget(listOf("came")), world.pending.attempt(0).answer, name)
            }
        assertFalse("needs" in saved, saved)
    }

    /** What came of it is said by a journal. From a hand it would be a way around the question. */
    @Test
    fun noHandNamesItsOwnResult() {
        val pack = first(ask("exhibit", listOf(alpha), listOf(beta)))
        val world = Vm.run(pack, World.start(title, pack)).world
        val claims =
            listOf(
                Input.Submit(0, Target.Text("nonsense"), option = 0),
                Input.Timeout(0, 0),
                Input.Present(0, PinId("ticket"), option = 0),
                Input.Present(0, PinId("ticket"), left = 0),
                Input.Fill.signed(0, listOf()),
            )
        for (input in claims) {
            val problem = assertIs<Outcome.Err>(Vm.apply(pack, world, input), "$input").problems.single()
            assertEquals("Only a journal says what came of it", problem.message)
        }
    }

    @Test
    fun thePhoneKeepsNoWordsAndNotWithoutEnd() {
        val laid = persistentListOf<Target>(Target.Against(claim, row("alpha one", 1)))
        assertFailsWith<IllegalArgumentException> { ViewState.Player(kept = laid) }
        val rows = List(4_097) { Target.Thread(ThreadId("chat$it")) }
        assertFailsWith<IllegalArgumentException> { ViewState.Player(kept = rows.toPersistentList()) }
    }
}
