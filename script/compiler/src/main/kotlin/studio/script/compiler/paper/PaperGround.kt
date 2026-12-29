package studio.script.compiler.paper

import studio.kernel.AssetId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PaperSheet
import studio.script.model.story.TypeHabits

/** The places that prove a claim, and which of them two strange machines would share by chance. */
internal class PaperGround private constructor(
    private val places: Set<String>,
    private val ordinary: Set<String>,
) {
    /** Without enough places there is no proof, so the answer names the paper alone. No question takes that. */
    fun answer(
        claim: ClaimId,
        paper: AssetId,
        owed: Int,
    ): Target.Against {
        val proof = if (owed in ONE..places.size) SetOf(on(paper), owed) else Target.File(paper)
        return Target.Against(claim, proof)
    }

    /** Why the later [paper] does not prove it. */
    fun fault(
        proof: Target,
        paper: AssetId,
    ): String? =
        when {
            proof !is SetOf -> "The sheets give only ${places.size} such places: $places"
            proof.items != on(paper) -> "The answer speaks of other papers than its question"
            proof.enough < FEWEST -> "Fewer than $FEWEST places prove nothing"
            proof.enough <= ordinary.size -> "Any machine would do: $ordinary are ordinary habits"
            else -> null
        }

    private fun on(paper: AssetId): Set<Target> = places.map { Target.Hotspot(paper, it) }.toSet()

    companion object {
        val SAME: ClaimId = ClaimId("same")
        val APART: ClaimId = ClaimId("apart")
        private const val ONE = 1
        private const val FEWEST = 2
        private val USUAL = TypeHabits().traits()

        fun of(
            claim: ClaimId,
            earlier: PaperSheet,
            later: PaperSheet,
        ): PaperGround {
            val places = earlier.shared(later).filterValues { it == (claim == SAME) }.keys
            val habits = later.machine?.traits().orEmpty()
            return PaperGround(
                places,
                places.filter { claim == SAME && habits[it] != null && habits[it] == USUAL[it] }.toSet(),
            )
        }
    }
}
