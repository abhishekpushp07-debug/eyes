package studio.script.compiler.lower

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.model.Cast
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Resolution

public object IrVerifier {
    // Check the final mode after bindings, while the question still has its source line.
    internal fun retryProblem(
        choice: InteractionDef,
        ref: SourceRef,
    ): Problem? {
        if (choice.resolve != Resolution.RETRY || choice.options.any { it.result == ChoiceResult.RIGHT }) return null
        return Problem(
            ProblemCode.SEMANTIC_CHOICE_NO_RIGHT,
            Severity.ERROR,
            "A question that repeats until correct needs a right answer.",
            ref,
        )
    }

    public fun verify(
        pack: EpisodePack,
        cast: Cast,
    ): List<Problem> =
        studio.script.model.ir.IrVerifier
            .verify(pack, cast)
}
