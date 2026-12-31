package studio.sim

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals

/** What counts as a proof, asked of somebody who holds nothing at all. */
@Suppress("MagicNumber")
internal class EveningTest {
    private val data = LocalSimulation.mini

    private object EmptyHands : Vm.Hand {
        override fun after(step: Step): Vm.Hand = this

        override fun sequence(message: Target.Message): Int? = null

        override fun sequences(messages: List<Target.Message>): PersistentMap<Target, Int> = persistentMapOf()

        override fun holds(
            target: Target,
            offered: Set<PinId>,
        ): Boolean = false
    }

    /** The answers that he can prove, when [right] is the right one and stands behind a wrong one that asks for nothing. */
    private fun proved(
        right: OptionDef,
        present: Presentation = Presentation.TOOL,
        tool: String? = "search",
    ): Set<Int> {
        val base = LocalPacks.mini.first()
        val options = listOf(OptionDef("No", result = ChoiceResult.WRONG), right)
        val question = InteractionDef(present, tool, Resolution.RETRY, "Which?", null, options)
        val ops = listOf(Op.Ask(0), Op.Lock("Done", true))
        val pack = EpisodePack(base.pack.header, ops, listOf(question), pins = base.pack.pins)
        val evening = Evening(LoweredEpisode(pack, OpSourceMap(ops.map { base.sources.refs.first() })), EmptyHands)
        evening.observe(Vm.run(pack, World.start(data.title, pack)))
        return evening.questions.getValue(0).proved
    }

    @Test
    fun aComparisonLaysItsOwnTwoPicturesOnTheTable() {
        val seal = OptionDef("The seal", targets = listOf(Target.Hotspot(AssetId("letter"), "seal")))
        assertEquals(setOf(1), proved(seal, tool = "compare"))
        assertEquals(emptySet(), proved(seal), "every other tool wants the picture in his hands")
        val file = OptionDef("The list", targets = listOf(Target.File(AssetId("list"))))
        assertEquals(emptySet(), proved(file, tool = "compare"), "a paper is no picture of the comparison")
    }

    @Test
    fun aPinIsAProofOnlyWhereAProofIsAskedFor() {
        val pin =
            OptionDef(
                "The slip",
                pins =
                    listOf(
                        LocalPacks.mini
                            .first()
                            .pack.pins
                            .first()
                            .id,
                    ),
            )
        assertEquals(emptySet(), proved(pin, Presentation.PROOF, tool = null))
        assertEquals(setOf(1), proved(pin, Presentation.CARD, tool = null))
        assertEquals(setOf(1), proved(OptionDef("Yes"), Presentation.CARD, tool = null), "it asks for nothing")
    }
}
