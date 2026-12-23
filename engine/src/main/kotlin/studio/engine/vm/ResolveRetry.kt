package studio.engine.vm

import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Resolution

internal fun InteractionDef.retries(result: ChoiceResult): Boolean =
    resolve == Resolution.RETRY && result == ChoiceResult.WRONG
