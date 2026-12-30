package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Two moments of a season, and whether one player can live through both. */
internal class OnePlayTest {
    private val right = Spot(FIRST, FIRST, FIRST)
    private val wrong = Spot(FIRST, FIRST, NEXT)

    @Test
    fun theKindOfAQuestionSaysWhichAnswersOnePlayCanGive() {
        val both = mapOf(Resolution.COMMIT to false, Resolution.OPTIONAL to false, Resolution.RETRY to true)
        for ((kind, together) in both) {
            val play =
                OnePlay(listOf(pack(listOf(Op.Ask(FIRST), Op.Page(FIRST), END), question(kind, "MILL", "HUT"))), ASH)
            assertEquals(
                listOf(true, true, together),
                listOf(setOf(right), setOf(wrong), setOf(right, wrong)).map(play::meets),
                "$kind",
            )
        }
    }

    /** A wrong thing that is shown to somebody costs patience and sets nothing. */
    @Test
    fun aMissLeavesItsFlagsOnlyWhereTheGameSetsThem() {
        val branch = listOf(Op.Ask(FIRST), only("-HUT", LAST + NEXT), Op.Hold(NEXT), END)
        for ((kind, together) in listOf(Resolution.RETRY to false, Resolution.PATIENCE to true)) {
            val play = OnePlay(listOf(pack(branch, question(kind, "MILL", "HUT"))), ASH)
            assertEquals(together, play.meets(setOf(wrong, Spot(FIRST, LAST))), "$kind")
            assertTrue(play.meets(setOf(right, Spot(FIRST, LAST))))
        }
    }

    /** Only one thing may be shown, so the wrong one settles it as well, and leaves its flags. */
    @Test
    fun aProofThatIsAskedOnceCanBeLost() {
        val asked = question(Resolution.COMMIT, "MILL", "HUT")
        val proof = InteractionDef(Presentation.PROOF, null, asked.resolve, asked.prompt, null, asked.options)
        val play =
            OnePlay(listOf(pack(listOf(Op.Ask(FIRST), only("-HUT", LAST + NEXT), Op.Hold(NEXT), END), proof)), ASH)
        assertTrue(play.meets(setOf(wrong)))
        assertFalse(play.meets(setOf(wrong, Spot(FIRST, LAST))))
        assertFalse(play.meets(setOf(right, wrong)))
    }

    @Test
    fun aBranchIsPlayedExactlyWhenItsFlagIsSet() {
        val branch = listOf(Op.Ask(FIRST), only("MILL", LAST + NEXT), Op.Hold(NEXT), END)
        val chapters = listOf(pack(branch, question(Resolution.COMMIT, "MILL", "HUT")), later(Op.Hold(NEXT), END))
        val play = OnePlay(chapters, ASH)
        val inside = Spot(FIRST, LAST)
        assertTrue(play.meets(setOf(right, inside, Spot(NEXT, FIRST))))
        assertFalse(play.meets(setOf(wrong, inside)))
        assertTrue(play.meets(setOf(wrong, Spot(NEXT, FIRST))))
    }

    /** The late branch asks for BOAT, BOAT is only offered to those who took the mill, and nobody asked about that. */
    @Test
    fun aFlagThatDecidesAboutAnotherFlagIsFollowed() {
        val first = listOf(Op.Ask(FIRST), only("MILL", LAST + NEXT), Op.Ask(NEXT), END)
        val offer = question(Resolution.COMMIT, "BOAT", "FOOT")
        val chapters =
            listOf(
                pack(first, question(Resolution.COMMIT, "MILL", "HUT"), offer),
                later(only("BOAT", LAST), Op.Hold(NEXT), END),
            )
        val play = OnePlay(chapters, ASH)
        assertTrue(play.meets(setOf(right, Spot(NEXT, NEXT))))
        assertFalse(play.meets(setOf(wrong, Spot(NEXT, NEXT))))
    }

    @Test
    fun moreRoadsThanCanBeCountedAreTakenAsPossible() {
        val flags = List(MANY) { "F$it" }.joinToString("+")
        val ops = listOf(only(flags, LAST), Op.Hold(NEXT), END)
        assertTrue(OnePlay(listOf(pack(ops)), ASH).meets(setOf(Spot(FIRST, NEXT))))
        val few = OnePlay(listOf(pack(listOf(only("F1", LAST), Op.Hold(NEXT), END))), ASH)
        assertFalse(few.meets(setOf(Spot(FIRST, NEXT))))
    }

    private fun only(
        flag: String,
        to: Int,
    ) = Op.JumpUnless(assertNotNull(FlagExpr.parse(flag).getOrNull()), to)

    private fun question(
        kind: Resolution,
        vararg flags: String,
    ): InteractionDef {
        val results = listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG)
        val options = flags.mapIndexed { i, flag -> OptionDef(flag, result = results[i], flags = listOf(FlagId(flag))) }
        val shown = if (kind == Resolution.PATIENCE) Presentation.PROOF else Presentation.CARD
        return InteractionDef(shown, null, kind, "?", null, options)
    }

    private fun later(vararg ops: Op) = pack(ops.toList(), episode = LAST)

    private fun pack(
        ops: List<Op>,
        vararg questions: InteractionDef,
        episode: Int = NEXT,
    ): EpisodePack {
        val date = assertNotNull(StoryDate.parse("28 Feb 2028").getOrNull())
        return EpisodePack(PackHeader(TitleId("sample"), SeasonId("s"), episode, "", date, ""), ops, questions.toList())
    }

    private companion object {
        const val FIRST = 0
        const val NEXT = 1
        const val LAST = 2
        const val MANY = 60
        val ASH = ContactId("ash")
        val END = Op.Lock("End", endsEpisode = true)
    }
}
