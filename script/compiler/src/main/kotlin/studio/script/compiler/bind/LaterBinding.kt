package studio.script.compiler.bind

import kotlinx.serialization.Serializable
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.check.Fault
import studio.script.compiler.check.faults
import studio.script.compiler.check.typed
import studio.script.compiler.lower.Written
import studio.script.model.ir.Op
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.script.model.story.Words

/** The message [at] was written before it went, at the moment [set]: a clock, or a date with a clock. */
@Serializable
internal data class Later(
    val at: StoryLine,
    @Words(false) val set: String,
)

/** Only read. What is true of a message stands in the message, so nothing of this table is packed. */
@Serializable
internal data class LaterTable(
    val later: List<Later> = emptyList(),
)

internal val Laters: StoryTable<LaterTable> = StoryTable("later", LaterTable.serializer())

/** Gives every message that [rows] name its moment. One line of the script can be several messages, and they go together. */
internal fun List<Op>.setForLater(
    rows: Written<LaterTable>?,
    refs: List<SourceRef>,
    stage: Map<SourceRef, StagingBinding>,
): Outcome<List<Op>> {
    if (rows == null) return Outcome.Ok(this)
    val moments = mutableMapOf<SourceRef, StoryInstant>()
    val problems =
        rows.faults("later", rows.value.later, ProblemCode.BIND_LATER_LINE) { row ->
            val ref = refs[row.at.pc]
            val typing = stage[ref]?.typing?.takeUnless { it == "none" }
            val wrong =
                when {
                    ref in moments -> "is set for later already. Keep one block for it"
                    typing != null -> "goes by itself, so nobody types it. Take typing out of its [[stage]] block"
                    else -> this[row.at.pc].whyNot()
                }
            if (wrong == null) row.read(this[row.at.pc], ref, moments) else Fault("at", "Line ${ref.line} $wrong")
        }
    if (problems.isNotEmpty()) return Outcome.Err(problems)
    return Outcome.Ok(mapIndexed { pc, op -> if (op is Op.Say) op.setAt(moments[refs[pc]]) else op })
}

private fun Op.whyNot(): String? =
    when {
        this !is Op.Say -> "is not a message. Only what somebody writes can be set for later"
        at == null || meta.dated -> "has no clock, so nobody can tell when it goes. Write its minute in the script"
        else -> null
    }

private fun Later.read(
    message: Op,
    ref: SourceRef,
    into: MutableMap<SourceRef, StoryInstant>,
): Fault? {
    val goes = (message as? Op.Say)?.at ?: return null
    val moment = moment(set, goes)
    val wrong =
        when {
            moment == null -> "\"$set\" is not a time. Write \"14.10\", or with its day \"${goes.date}, 14.10\""
            moment >= goes -> "Line ${ref.line} goes at ${goes.typed()} and must be set before that. $DAYS"
            else -> null
        }
    if (moment != null && wrong == null) into[ref] = moment
    return wrong?.let { Fault("set", it) }
}

/** A clock alone is on the day the message goes, or in the evening before if it goes after midnight. */
private fun moment(
    typed: String,
    goes: StoryInstant,
): StoryInstant? {
    val clock = StoryClock.parse(typed.substringAfter(',').trim()).getOrNull() ?: return null
    val day = typed.substringBefore(',', "").trim()
    if (day.isNotEmpty()) return StoryDate.parse(day).getOrNull()?.let { StoryInstant(it, clock) }
    val today = StoryInstant(goes.date, clock)
    val before = today + -DAY
    return if (goes - before <= HALF_A_DAY) before else today
}

private fun Op.Say.setAt(moment: StoryInstant?): Op.Say =
    if (moment == null) this else copy(meta = meta.copy(setAt = moment))

private const val DAY = 1_440L
private const val HALF_A_DAY = 720L
private const val DAYS = "For another day write its date too"
