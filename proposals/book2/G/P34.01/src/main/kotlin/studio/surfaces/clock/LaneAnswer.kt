package studio.surfaces.clock

import studio.surfaces.clock.ClockLanes.Answer
import studio.surfaces.clock.ClockLanes.Hit

/** One question. Both list rows and axis glyphs use the same source and statement indices. */
internal class LaneAnswer<T : Any>(
    val model: ClockModel<T>,
    val answerOn: Int? = null,
    private val allowRow: Boolean = true,
    private val allowTime: Boolean = false,
) {
    init { require(answerOn == null || answerOn in model.lanes.indices) }

    private var clock = ClockLanes(model, allowRow, allowTime)
    private var locked = false
    val first get() = clock.first
    val second get() = clock.second
    val answer get() = clock.answer

    fun read(at: Hit) = model.lanes.getOrNull(at.lane)?.statements?.getOrNull(at.index)

    private fun allowed(at: Hit) = !locked && (answerOn == null || answerOn == at.lane)
    fun canPick(at: Hit) = allowRow && allowed(at) && read(at)?.row != null
    fun pickRow(at: Hit) = canPick(at) && clock.pickRow(at)
    fun canTapDot(at: Hit) = allowTime && allowed(at) && read(at)?.dot == true
    fun tapDot(at: Hit) = canTapDot(at) && clock.tapDot(at)

    /** A changed page may abandon an unfinished interval, never an answer or its writer. */
    fun clearStart() {
        if (!locked && first != null && answer == null) clock = ClockLanes(model, allowRow, allowTime)
    }

    /** Hide further actions on acceptance or an uncertain write. Reopen only on definite refusal. */
    fun submit(shown: Answer<T>, send: (Answer<T>) -> Boolean) = clock.submit(shown) {
        locked = true
        send(it).also { accepted -> locked = accepted }
    }
}
