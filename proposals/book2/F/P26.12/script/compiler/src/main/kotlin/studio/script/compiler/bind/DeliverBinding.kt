package studio.script.compiler.bind

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.Split
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item

/** One route per authored beat. The ordinary lowerer retains the original context throughout. */
internal object DeliverBinding {
    data class Request(val beat: Int, val thread: ThreadId, val ref: SourceRef)

    sealed interface Step {
        val beat: Int
        data class Here(override val beat: Int, val source: String) : Step
        data class Incoming(
            override val beat: Int,
            val thread: ThreadId,
            val speaker: ContactId,
            val text: String,
        ) : Step
    }

    /** Resolve validated tables by the same unique label prefix as InteractionBinding.options. */
    fun bind(
        choice: Item.Choice,
        block: BindingBlock,
        player: ContactId,
        resolve: (String) -> ContactId?,
        members: Map<ThreadId, Set<ContactId>>,
    ): Outcome<Map<Int, List<Step>>> {
        val deliveries = mutableMapOf<Int, List<Request>>()
        for (option in block.children("option")) {
            val prefix = option["at"].orEmpty()
            val index = choice.options.indices.singleOrNull { choice.options[it].label.startsWith(prefix) }
            if (prefix.isBlank() || index == null) {
                val problem = invalid(option.ref, "BIND_DELIVER_OPTION", ProblemCode.BIND_OPTION_NOT_FOUND)
                return Outcome.Err(listOf(problem))
            }
            if (index in deliveries) return Outcome.Err(listOf(invalid(option.ref, "BIND_DELIVER_DUPLICATE_OPTION")))
            deliveries[index] = option.children("deliver").map { row ->
                val beat = row["beat"]?.toIntOrNull()?.takeIf { it > 0 }
                    ?: return Outcome.Err(listOf(invalid(row.ref, "BIND_DELIVER_BEAT")))
                val thread = row["thread"]?.let { ThreadId.of(it).getOrNull() }
                    ?: return Outcome.Err(listOf(invalid(row.ref, "BIND_DELIVER_THREAD")))
                Request(beat, thread, row.ref)
            }
        }
        return plan(choice, deliveries, player, resolve, members)
    }

    /** Compile all bound options together. An absent index stays with ordinary lowering. */
    fun plan(
        choice: Item.Choice,
        deliveries: Map<Int, List<Request>>,
        player: ContactId,
        resolve: (String) -> ContactId?,
        members: Map<ThreadId, Set<ContactId>>,
    ): Outcome<Map<Int, List<Step>>> {
        val plans = buildMap {
            for ((index, requests) in deliveries) {
                val option = choice.options.getOrNull(index) ?: return Outcome.Err(
                    listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_DELIVER_OPTION", choice.ref)),
                )
                if (requests.isEmpty()) continue
                when (val result = lower(option.outcome, requests, player, resolve, members)) {
                    is Outcome.Err -> return result
                    is Outcome.Ok -> put(index, result.value)
                }
            }
        }
        return Outcome.Ok(plans)
    }

    /** members contains only eligible conversations and their effective members at this choice. */
    fun lower(
        outcome: String,
        requests: List<Request>,
        player: ContactId,
        resolve: (String) -> ContactId?,
        members: Map<ThreadId, Set<ContactId>>,
    ): Outcome<List<Step>> {
        val split = Split.outsideQuotes(outcome)
        val beats = split.value
        val routed = mutableMapOf<Int, List<Step>>()
        for (request in requests) {
            val (beat, thread, ref) = request
            fun reject(reason: String) = Outcome.Err(
                listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_DELIVER_$reason at beat $beat", ref)),
            )
            if (beat !in 1..beats.size || (beat == beats.size && split.warnings.isNotEmpty())) return reject("BEAT")
            if (beat in routed) return reject("DUPLICATE")
            val allowed = members[thread] ?: return reject("THREAD")
            val raw = beats[beat - 1]
            val start = raw.indexOf(": \"")
            if (start <= 0) return reject("SPEAKER")
            val speaker = resolve(raw.substring(0, start)) ?: return reject("SPEAKER")
            if (speaker == player) return reject("SPEAKER")
            if (speaker !in allowed) return reject("NOT_MEMBER")
            val end = raw.indexOf('"', start + 3)
            if (end < 0) return reject("BEAT")
            // Match the direct speech grammar in Beats. Never reroute a prefix of a different form.
            val suffix = raw.substring(end + 1)
            if (suffix.isNotEmpty() && (!suffix.startsWith(' ') || '"' in suffix)) return reject("BEAT")
            routed[beat] = buildList {
                add(Step.Incoming(beat, thread, speaker, raw.substring(start + 3, end)))
                val tail = suffix.trimStart()
                if (tail.isNotEmpty()) add(Step.Here(beat, tail))
            }
        }
        return Outcome.Ok(buildList {
            for ((index, raw) in beats.withIndex()) {
                val beat = index + 1
                addAll(routed[beat] ?: listOf(Step.Here(beat, raw)))
            }
        })
    }
}
