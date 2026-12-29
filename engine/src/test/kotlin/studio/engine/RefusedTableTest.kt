package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import studio.engine.save.SavedJournal
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.UNMATCHED
import studio.engine.vm.rowIn
import studio.kernel.AssetId
import studio.script.model.CanonicalJson
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Details
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals

/** What nobody took comes back to him as he left it, or as a miss that says no word of it. */
@Suppress("MagicNumber")
internal class RefusedTableTest : UpdateRig() {
    private val claim = ClaimId("claim")

    private fun kept(input: Input): Input {
        val pack = first(ask("cross", listOf(Target.Against(claim, alpha)), listOf(beta)))
        return saved(play(pack, input).second).inputs.single()
    }

    private fun saved(journal: Journal): Journal =
        Json.decodeFromString(SavedJournal, CanonicalJson.encode(SavedJournal, journal).decodeToString())

    /** He finds the table again, with a mark reduced to the message that it stands in. Loose words are a miss and no more. */
    @Test
    fun aRefusedTableComesBackAsHeLeftIt() {
        val paper = Target.File(AssetId("paper"))
        val laid = setOf(Phrase(row("alpha one", 1), "one"), Details(row("beta two", 2)), paper)
        val left = setOf(rowIn(thread.id, 1), rowIn(thread.id, 2), paper, UNMATCHED)
        val refused = { target: Target -> Input.Submit(0, target, option = Input.UNANSWERED) }
        val table = kept(Input.Submit(0, Target.Against(claim, SetOf(laid))))
        assertEquals(refused(Target.Against(claim, SetOf(left))), table)
        for (words in listOf(Target.Text("nonsense"), SetOf(setOf(said("nonsense"))))) {
            assertEquals(refused(UNMATCHED), kept(Input.Submit(0, Target.Against(claim, words))))
        }
    }

    /** The first two formats weigh an argument again when they are read, so they need it whole. */
    @Test
    fun anArgumentOfAnOldSaveKeepsItsWords() {
        val argument = Target.Against(claim, alpha)
        val old = Journal(persistentListOf(Input.Submit(0, argument), Input.Act(argument)))
        assertEquals(old, saved(old))
    }
}
