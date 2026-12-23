package studio.script.compiler.sem

import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.resolve.MeterDelta

public data class Effects(
    val flags: List<FlagId>,
    val meters: List<MeterDelta>,
    val pins: List<PinId>,
) {
    public companion object {
        /** A committed proof records the chosen answer. A retryable near miss must leave story flags alone. */
        public fun extract(
            option: Option,
            registry: FlagRegistry,
            mode: ResolveMode = ResolveMode.PATIENCE,
        ): Outcome<Effects> {
            val flags = option.flags.filterNot { it.value in registry.meters }
            if (option.result == OptionResult.PARTIAL && mode != ResolveMode.COMMIT && flags.isNotEmpty()) {
                val problem =
                    Problem(
                        ProblemCode.SEMANTIC_PARTIAL_HAS_FLAG,
                        Severity.ERROR,
                        "Remove the story flag from this near miss or declare a final decision.",
                        option.ref,
                    )
                return Outcome.Err(listOf(problem))
            }
            val meters = option.tokens.mapNotNull { registry.meters[it] }
            return Outcome.Ok(Effects(flags, meters, option.pins.toList()))
        }
    }
}
