package studio.app.walk

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.argumentView
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target

/**
 * A wrong answer that no writer has named. The engine never hears of it, so nothing but the glass can say that it was wrong.
 * Null: this question takes no such answer, or no hand can give one yet.
 */
internal fun Asked.stray(): Input.Submit? {
    val asked = frame.interaction ?: return null
    val named = pack.interactions[asked.index].options.flatMap { it.targets }
    val codes = named.filterIsInstance<Target.Text>().map { it.folded }
    val other =
        when (way) {
            "search" -> {
                Target.Text(NONSENSE).takeIf { codes.isNotEmpty() }
            }

            // On somebody else's phone each try costs minutes, and the road has not counted this one.
            "unlock" -> {
                codes.takeIf { minutes() == null }?.let(::otherCode)
            }

            "cross" -> {
                unnamed(named)
            }

            else -> {
                null
            }
        }
    return other?.let { Input.Submit(asked.index, it) }
}

/** The same keys in another order: as long as the right code, and a pattern stays a pattern. */
private fun otherCode(codes: List<String>): Target? {
    val code = codes.firstOrNull() ?: return null
    val turned = code.indices.map { code.drop(it) + code.take(it) } + code.reversed()
    return turned.firstOrNull { it !in codes }?.let(Target::Text)
}

/** One proof against one claim. */
private fun Asked.unnamed(named: List<Target>): Target? {
    val view = frame.argumentView(question) ?: return null
    if (ONE !in view.lengths) return null
    val claims =
        (view.fields["claim"] as? JsonArray).orEmpty().mapNotNull {
            ((it as? JsonObject)?.get("id") as? JsonPrimitive)?.content
        }
    val pins = view.evidence.map { it.first }.filterIsInstance<Target.Pin>()
    return claims.flatMap { claim -> pins.map { Target.Against(ClaimId(claim), it) } }.firstOrNull { it !in named }
}

/** What the phone says to an answer that nobody has named. */
internal val Asked.missLine: String
    get() = frame.toolMissLine ?: words.text(LexKeys.TOOL_MISS_DEFAULT)

private const val NONSENSE = "qwzx"
private const val ONE = 1
