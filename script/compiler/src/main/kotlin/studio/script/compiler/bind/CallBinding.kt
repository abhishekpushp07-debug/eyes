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
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation

private const val ROLE = "call"
private const val RING = "ring"
private const val HAND = "hand"
private const val FROM = "from"
private const val CALLS_APP = "calls"

/** One ring and the silence after it. */
private const val CYCLE_SECONDS = 3

/**
 * `present = "call"` and `role` are second spellings of a choice on a ringing phone and of `call`. The pack holds one.
 * A choice that only says `present = "call"` stays as it is and is refused: nobody knows what its options do.
 */
internal fun BindingBlock.inOneSpelling(): BindingBlock {
    val options = children("option")
    if (options.none { "role" in it.data }) return this
    val same =
        options.map { option ->
            val role = option.data["role"] ?: return@map option.data
            JsonObject(option.data - "role" + (ROLE to (option.data[ROLE] ?: role)))
        }
    val rest = if (get("present") == ROLE) data - "present" else data
    return BindingBlock(JsonObject(rest + ("option" to JsonArray(same))), ref)
}

/** A choice on a ringing phone. What rings is the deadline, and the pack holds one role for each option. */
internal fun InteractionBinding.onThePhone(problems: MutableList<Problem>): InteractionBinding {
    val marks = block.children("option").filter { ROLE in it.data }
    val rings = block[RING]?.toInt()
    if (marks.isEmpty() && rings == null) return this
    val roles =
        item.options.indices.map { index ->
            val mark = marks.firstOrNull { item.option(it["at"].orEmpty()) == index }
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

/** What only the finished pack can tell: what the player hears at this question, and what became of the marked line. */
internal fun LoweredEpisode.callProblems(
    source: TitleSource,
    data: Overrides,
): List<Problem> =
    data.choices.values.mapNotNull { choiceProblem(source, it) } +
        data.stage.values.mapNotNull { stage -> stage.block[HAND]?.let { handProblem(source, stage, it) } }

private fun LoweredEpisode.choiceProblem(
    source: TitleSource,
    choice: InteractionBinding,
): Problem? {
    val roles = choice.block.strings(ROLE)
    val from = choice.block[FROM]
    if (roles.isEmpty()) return from?.let { invalid(choice.block.ref, "Only a call comes 'from' somebody") }
    val pc = pack.ops.indices.firstOrNull { pack.ops[it] is Op.Ask && sources.refs[it] == choice.item.ref }
    val question = (pc?.let(pack.ops::get) as? Op.Ask)?.let { pack.interactions[it.interaction] } ?: return null
    val issue = callerIssue(source, pc, from) ?: question.issue(roles)
    return issue?.let { invalid(choice.block.ref, it) }
}

private fun LoweredEpisode.callerIssue(
    source: TitleSource,
    pc: Int,
    from: String?,
): String? {
    val callers = pack.ringsAt(pc).mapTo(mutableSetOf()) { source.cast.caller(it) }
    return when {
        callers.isEmpty() -> "No phone rings at this question. Put it right behind the 'Incoming' line"
        from == null || callers.singleOrNull() == source.cast.caller(from) -> null
        else -> "Somebody else rings here, not $from"
    }
}

private fun InteractionDef.issue(roles: List<String>): String? {
    val message = options.getOrNull(roles.indexOf(CallRole.Message.written))
    return when {
        present in things -> "A ringing phone is answered with a word. Ask for a thing on the line"
        message != null && message.say == null -> "A message is sent as text. Add 'say = true' to its option"
        else -> null
    }
}

private val things = setOf(Presentation.PROOF, Presentation.TOOL, Presentation.ACTION)

/** Who rings when the story comes to [pc]. Whatever is said or shown in between ends a ring. */
private fun EpisodePack.ringsAt(pc: Int): List<String> =
    ops.withIndex().mapNotNull { (at, op) ->
        val event = (op as? Op.Sys)?.event?.takeIf { it.kind == EventKinds.CALL_INCOMING }
        event?.fields?.get("who")?.takeIf { leads(at.inc(), pc) }
    }

/** On some road nothing stands between the two. */
private fun EpisodePack.leads(
    from: Int,
    pc: Int,
): Boolean {
    val open = ArrayDeque(listOf(from))
    val seen = mutableSetOf<Int>()
    while (open.isNotEmpty()) {
        val at = open.removeFirst()
        if (at == pc) return true
        if (!seen.add(at)) continue
        when (val op = ops.getOrNull(at)) {
            is Op.Enter, is Op.Hold -> open += at.inc()
            is Op.Jump -> open += op.to
            is Op.JumpUnless -> open += listOf(at.inc(), op.to)
            else -> Unit
        }
    }
    return false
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
