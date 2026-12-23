package studio.script.compiler.sem

import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionResult
import studio.script.model.MeterDef

public enum class ResolveMode {
    COMMIT,
    RETRY,
    PATIENCE,
    ;

    public companion object {
        public fun infer(
            choice: Item.Choice,
            present: Present,
            meters: List<MeterDef>,
        ): ResolveMode {
            val options = choice.options
            if (present == Present.Proof) {
                val recordsMiss = options.any { it.result != OptionResult.RIGHT && it.recordsFlag(meters) }
                return if (recordsMiss) COMMIT else PATIENCE
            }
            val settles =
                options.none { it.result == OptionResult.WRONG } ||
                    options.any { it.result != OptionResult.WRONG && it.recordsFlag(meters) }
            return if (settles) COMMIT else RETRY
        }

        private fun Option.recordsFlag(meters: List<MeterDef>): Boolean =
            flags.any { flag -> meters.none { it.up == flag.value || it.down == flag.value } }
    }
}
