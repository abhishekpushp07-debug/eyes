package studio.script.compiler.bind

/** One proof in a resolved delivery graph. Use the instruction ID, never the card text, for dispatch. */
internal object AimBinding {
    enum class Kind { EVENT, MESSAGE }
    data class Card(val pc: Int, val thread: String, val kind: Kind, val anchor: String)
    data class Aim(val kind: Kind, val anchor: String)
    sealed interface Result
    data class Invalid(val code: String) : Result
    class Bound internal constructor(private val primary: Card, private val extra: Card?) : Result {
        /** Only the current proof's host may dispatch. Return the exact swiped card for the pin animation. */
        fun destination(swiped: Card): Card? = swiped.takeIf { it == primary || it == extra }
    }

    fun bind(order: DeliveryOrder, proof: Int, defaultMessage: Card, cards: List<Card>, aim: Aim?): Result {
        if (defaultMessage.kind != Kind.MESSAGE || defaultMessage.thread.isBlank() ||
            defaultMessage.anchor.isBlank() || !order.alwaysBefore(defaultMessage.pc, proof)
        ) return Invalid("BIND_AIM_DEFAULT")
        if (cards.any { it.pc == defaultMessage.pc && it != defaultMessage }) {
            return Invalid("BIND_AIM_AMBIGUOUS")
        }
        if (aim == null) return Bound(defaultMessage, null)

        val candidates = (cards + defaultMessage).distinct()
        val matches = candidates.filter { it.kind == aim.kind && it.anchor == aim.anchor }
        if (matches.isEmpty() || aim.anchor.isBlank()) return Invalid("BIND_AIM_MISSING")
        val local = matches.filter { it.thread == defaultMessage.thread }
        if (local.isEmpty()) return Invalid("BIND_AIM_OTHER_THREAD")
        val extra = local.singleOrNull() ?: return Invalid("BIND_AIM_AMBIGUOUS")
        if (candidates.any { it != extra && it.pc == extra.pc }) return Invalid("BIND_AIM_AMBIGUOUS")
        if (!order.alwaysBefore(extra.pc, proof)) return Invalid("BIND_AIM_ORDER")
        return Bound(defaultMessage, extra)
    }
}
