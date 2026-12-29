package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.caller
import studio.script.compiler.sem.EventKinds
import studio.script.model.CallRole
import studio.script.model.ir.Op

private const val ROLE = "call"
private const val RING = "ring"
private const val HAND = "hand"
private const val CALLS_APP = "calls"

/** One ring and the silence after it. */
private const val CYCLE_SECONDS = 3

/** A choice on a ringing phone. What rings is the deadline, and the pack holds one role for each option. */
internal fun InteractionBinding.onThePhone(problems: MutableList<Problem>): InteractionBinding {
    val marks = block.children("option").filter { ROLE in it.data }
    val rings = block[RING]?.toInt()
    if (marks.isEmpty() && rings == null) return this
    val roles =
        item.options.map { option ->
            val mark = marks.firstOrNull { option.label.startsWith(it["at"].orEmpty()) }
            CallRole.entries.firstOrNull { it.written == mark?.get(ROLE) }
        }
    val issue = issue(roles, rings)
    if (issue != null) {
        problems.add(issue)
        // One message for one mistake: a clock that is refused here is not looked at again.
        return copy(block = BindingBlock(JsonObject(block.data - "deadline"), block.ref))
    }
    val fields = block.data + (ROLE to JsonArray(roles.filterNotNull().map { JsonPrimitive(it.written) }))
    return copy(block = BindingBlock(JsonObject(if (rings == null) fields else fields + ringing(rings)), block.ref))
}

/** The question closes when the phone falls silent. An option that rings out is what happens then. */
private fun InteractionBinding.ringing(rings: Int): Map<String, JsonElement> {
    val last = CallRole.RingOut.written
    val options =
        block.children("option").map { option ->
            JsonObject(if (option[ROLE] == last) option.data + ("onTimeout" to JsonPrimitive(true)) else option.data)
        }
    return mapOf("deadline" to JsonPrimitive(rings.toLong() * CYCLE_SECONDS), "option" to JsonArray(options))
}

private val CallRole.written: String get() = name.lowercase()

private fun InteractionBinding.issue(
    roles: List<CallRole?>,
    rings: Int?,
): Problem? =
    when {
        null in roles -> {
            invalid(block.ref, "Give each option of a call one role: answer, decline, message or ringout")
        }

        roles.distinct().size < roles.size -> {
            invalid(block.ref, "Two options of a call have the same role", ProblemCode.BIND_DUPLICATE_KEY)
        }

        rings == null && CallRole.RingOut in roles -> {
            invalid(block.ref, "Only a phone with a number of rings can ring out")
        }

        rings != null && ("deadline" in block.data || onTimeout != null) -> {
            invalid(block.ref, "The rings are the deadline of this choice")
        }

        else -> {
            null
        }
    }

/** What only the finished pack can tell: whether a label is sent as text, and what became of the marked line. */
internal fun LoweredEpisode.callProblems(
    source: TitleSource,
    data: Overrides,
): List<Problem> =
    data.choices.values.mapNotNull { messageProblem(it) } +
        data.stage.values.mapNotNull { stage -> stage.block[HAND]?.let { handProblem(source, stage, it) } }

private fun LoweredEpisode.messageProblem(choice: InteractionBinding): Problem? {
    val index = choice.block.strings(ROLE).indexOf(CallRole.Message.written)
    val ask = opsOf(choice.item.ref).firstNotNullOfOrNull { it as? Op.Ask } ?: return null
    val option = pack.interactions[ask.interaction].options.getOrNull(index)
    if (option == null || option.say != null) return null
    return invalid(choice.block.ref, "A message on a ringing phone is sent as text. Add 'say = true' to its option")
}

private fun LoweredEpisode.handProblem(
    source: TitleSource,
    stage: StagingBinding,
    hand: String,
): Problem? {
    val dials = opsOf(stage.item.ref).filterIsInstance<Op.Sys>().filter { it.event.kind == EventKinds.CALL_DIALING }
    val who =
        dials
            .singleOrNull()
            ?.event
            ?.fields
            ?.get("who")
    val issue =
        when {
            hand != ROLE -> "The hand can only 'call'"
            who == null -> "The hand calls where the script says 'Calling'"
            source.cast.caller(who) == null -> "Nobody in the cast answers to this name"
            source.manifest.apps.none { it.kind == CALLS_APP } -> "Without an app of the kind 'calls' nobody can press"
            else -> return null
        }
    return invalid(stage.block.ref, issue)
}

private fun LoweredEpisode.opsOf(ref: SourceRef): List<Op> = pack.ops.filterIndexed { pc, _ -> sources.refs[pc] == ref }
