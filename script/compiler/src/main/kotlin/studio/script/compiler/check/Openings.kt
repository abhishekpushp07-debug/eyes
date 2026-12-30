package studio.script.compiler.check

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** Where the game stands still until he does something. Only there can he settle what he left open. */
internal fun EpisodePack.waits(
    pc: Int,
    player: ContactId,
): Boolean =
    when (val op = ops[pc]) {
        is Op.Say -> op.from == player && !op.meta.dated
        is Op.Ask -> interactions[op.interaction].resolve != Resolution.OPTIONAL
        is Op.Page -> true
        else -> false
    }

/** The operation at which something he may leave open is gone for good. Null when he cannot leave it. */
internal fun EpisodePack.openUntil(pc: Int): Int? {
    val end =
        when (val op = ops[pc]) {
            is Op.Grant -> {
                if (op.mode == GrantMode.AUTO) return null
                direction["pin.$pc"].number("until")
            }

            is Op.Ask -> {
                val def = interactions[op.interaction]
                val aside = def.present == Presentation.PROOF && def.resolve == Resolution.PATIENCE
                if (!aside && def.resolve != Resolution.OPTIONAL) return null
                def.closesAt
            }

            else -> {
                return null
            }
        }
    return minOf(end ?: ops.size, ops.size)
}

/** The engine knows no clock without a second on it. */
internal fun JsonObject?.hasClock(): Boolean = (number("deadline") ?: NO_TIME) > NO_TIME

private const val NO_TIME = 0

internal fun JsonObject?.number(key: String): Int? = (this?.get(key) as? JsonPrimitive)?.intOrNull
