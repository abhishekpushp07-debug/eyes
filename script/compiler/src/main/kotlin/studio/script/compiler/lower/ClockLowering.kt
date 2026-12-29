package studio.script.compiler.lower

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.Overrides
import studio.script.compiler.bind.invalid
import studio.script.model.PacingProfile
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.RealtimeSpan
import studio.script.model.ir.Resolution

/**
 * Lays the clocks of an episode on its final timeline, where every minute and every way of answering is known.
 * The phone only ever reads seconds. An episode without clocks comes out as it went in.
 */
internal fun PackTimeline.withClocks(
    data: Overrides,
    refs: List<SourceRef>,
    pacing: PacingProfile,
    problems: MutableList<Problem>,
): PackTimeline? {
    val clocks = ClockLowering(this, data, refs, pacing)
    val timed = copy(direction = direction + clocks.deadlines())
    clocks.checkStretches()
    problems.addAll(clocks.problems)
    return timed.takeIf { clocks.problems.isEmpty() }
}

private class ClockLowering(
    private val timeline: PackTimeline,
    private val data: Overrides,
    private val refs: List<SourceRef>,
    private val pacing: PacingProfile,
) {
    val problems = mutableListOf<Problem>()
    private val ops = timeline.ops
    private val minutes = ops.minutes()
    private val scenes = ops.scenes()

    private fun refuse(
        block: BindingBlock,
        code: ProblemCode,
        message: String,
    ) {
        problems.add(invalid(block.ref, message, code))
    }

    fun deadlines(): Map<String, JsonObject> =
        buildMap {
            for ((pc, op) in ops.withIndex()) {
                val choice = data.choices[refs[pc]]
                if (op !is Op.Ask || choice == null) continue
                val block = choice.block
                val until = StoryClock.parse(block["deadline"].orEmpty()).getOrNull()
                if (until == null && block["seconds"] != null) {
                    refuse(block, ProblemCode.BIND_INVALID, "seconds belongs to a deadline at a story time")
                }
                if (block["deadline"] != null) checkTimeout(choice, timeline.interactions[op.interaction])
                val key = "choice.$pc"
                until?.let { put(key, seconds(block, timeline.direction.getValue(key), it, minutes[pc])) }
            }
        }

    private fun checkTimeout(
        choice: InteractionBinding,
        asked: InteractionDef,
    ) {
        // In a field silence can be an order. Whether it is one, FieldCheck says.
        val open = asked.resolve == Resolution.COMMIT && asked.tool != FIELD && choice.onTimeout == null
        if (asked.resolve == Resolution.RETRY) {
            val message = "A question that waits for the right answer cannot run out"
            refuse(choice.block, ProblemCode.BIND_CALL_INVALID, message)
        } else if (asked.resolve == Resolution.OPTIONAL || open) {
            val message = "Mark the option that comes when the time is over, on a question the story waits for"
            refuse(choice.block, ProblemCode.BIND_CALL_INVALID, message)
        }
    }

    /** Half a day ahead at most, over midnight too. What lies further has just passed. */
    private fun seconds(
        block: BindingBlock,
        fields: JsonObject,
        until: StoryClock,
        now: StoryInstant?,
    ): JsonObject {
        val left = now?.let { (until.minuteOfDay - it.clock.minuteOfDay).mod(DAY_MINUTES) } ?: PASSED
        if (now == null || left !in NEXT_MINUTE..HALF_DAY) {
            refuse(block, ProblemCode.BIND_CALL_INVALID, "${until.format()} has passed when the question comes")
            return fields
        }
        val closesAt = now + left.toLong()
        val seconds = block["seconds"]?.toIntOrNull() ?: pacing.deadlineSeconds(closesAt - now)
        val clock = mapOf("deadline" to JsonPrimitive(seconds), "closesAt" to JsonPrimitive(closesAt.epochMinute))
        return JsonObject(fields - "seconds" + clock)
    }

    fun checkStretches() {
        val spans =
            ops.indices
                .filter { ops[it] !is Op.Enter }
                .mapNotNull { pc -> table(pc)?.let { RealtimeSpan.read(it, pc) } }
                .distinctBy { refs[it.fromIndex] }
        for ((index, span) in spans.withIndex()) {
            val block = data.stage.getValue(refs[span.fromIndex]).block
            val from = ops[span.fromIndex].at
            val until = from?.let(span::endAfter)
            if (from == null) {
                refuse(block, ProblemCode.BIND_INVALID, "A stretch opens at a message or an event")
            } else if (until == null) {
                refuse(block, ProblemCode.BIND_CALL_INVALID, "A stretch cannot end in the minute it begins")
            } else if (span.capMs != null) {
                checkTimed(span, until, spans.getOrNull(index.inc())?.fromIndex ?: ops.size)
            }
        }
        for (span in spans.filter { it.capMs != null }.drop(pacing.timedStretches)) {
            val message = "Leave the cap out, this episode already keeps real time ${pacing.timedStretches} times"
            refuse(data.stage.getValue(refs[span.fromIndex]).block, ProblemCode.BIND_CALL_INVALID, message)
        }
    }

    private fun table(pc: Int): JsonObject? = timeline.direction["stage.$pc"]?.get(RealtimeSpan.FIELD) as? JsonObject

    /** What is late in real time comes at once. So nothing in it may take the player away or hold him back. */
    private fun checkTimed(
        span: RealtimeSpan,
        until: StoryInstant,
        next: Int,
    ) {
        val block = data.stage.getValue(refs[span.fromIndex]).block
        val seconds = pacing.minStretchSeconds * SECOND_MS..pacing.maxStretchSeconds * SECOND_MS
        if (span.capMs !in seconds) {
            val range = "${pacing.minStretchSeconds} to ${pacing.maxStretchSeconds} seconds"
            refuse(block, ProblemCode.BIND_CALL_INVALID, "A timed stretch lasts $range")
        }
        val inside = (span.fromIndex until next).takeWhile { pc -> ops[pc].at?.let { it < until } != false }
        inside.firstOrNull(scenes::contains)?.let {
            val message = "The scene at line ${refs[it].line} of the script takes him away from the phone"
            refuse(block, ProblemCode.BIND_CALL_INVALID, message)
        }
        inside.firstOrNull(::holds)?.let {
            val message = "The question at line ${refs[it].line} of the script waits for the right answer"
            refuse(block, ProblemCode.BIND_CALL_INVALID, message)
        }
    }

    private fun holds(pc: Int): Boolean {
        val op = ops[pc]
        return op is Op.Page || (op is Op.Ask && timeline.interactions[op.interaction].resolve == Resolution.RETRY)
    }

    private companion object {
        const val FIELD = "field"
        const val PASSED = 0
        const val NEXT_MINUTE = 1
        const val HALF_DAY = 720
        const val DAY_MINUTES = 1_440
        const val SECOND_MS = 1_000L
    }
}

/** What the phone's clock shows once each instruction is reached. After a branch it is the later of both roads. */
private fun List<Op>.minutes(): List<StoryInstant?> {
    val roads = mutableMapOf<Int, StoryInstant?>()
    var now: StoryInstant? = null
    return mapIndexed { pc, op ->
        now = listOfNotNull(now, roads.remove(pc)).maxOrNull()
        if (op is Op.JumpUnless) roads[op.to] = now
        now = op.at ?: now
        now
    }
}

private fun List<Op>.scenes(): Set<Int> {
    var scene = false
    return indices.filterTo(mutableSetOf()) { pc ->
        val op = this[pc]
        if (op is Op.Enter) scene = op.context == OpContext.InScene
        op is Op.Scene || (scene && op.at != null && op !is Op.Lock)
    }
}

private val Op.at: StoryInstant?
    get() =
        when (this) {
            is Op.Say -> at
            is Op.Sys -> at
            is Op.Narrate -> at
            is Op.Scene -> at
            is Op.Lock -> at
            else -> null
        }
