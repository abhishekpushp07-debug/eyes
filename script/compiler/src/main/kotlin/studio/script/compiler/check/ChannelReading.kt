package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.blocks
import studio.script.compiler.lower.player
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target

/** Reads the questions about the way of one episode. */
internal class ChannelReading(
    private val input: SeasonInput,
    private val episode: LoweredEpisode,
) {
    private val pack = episode.pack
    private val refs = episode.sources.refs
    private val blocks = pack.ops.blocks()
    private val contexts =
        pack.ops.runningFold<Op, OpContext?>(null) { was, op -> (op as? Op.Enter)?.context ?: was }.drop(NOTHING_YET)
    private val problems = mutableListOf<Problem>()

    fun read(): Outcome<List<ChannelQuestion>> {
        val found =
            pack.ops.indices.mapNotNull { pc ->
                val number = (pack.ops[pc] as? Op.Ask)?.interaction
                val question = number?.let(pack.interactions::get)?.takeIf { it.isBound }
                val sent = question?.let { sent(pc, it) }
                sent?.let { ChannelQuestion(pack.header.episode, number, pc, refs[pc], it) }
            }
        return if (problems.isEmpty()) Outcome.Ok(found) else Outcome.Err(problems.toList())
    }

    /** Without any way it stays a list of answers. */
    private val InteractionDef.isBound get() = tool == Channels.TOOL && options.indices.any { way(it) != null }

    private fun sent(
        pc: Int,
        question: InteractionDef,
    ): List<ChannelQuestion.Sent>? {
        val fault = unbound(pc, question)
        val written = question.options.indices.filter { question.way(it) is Target.Thread }
        val lines = if (fault == null) written.mapNotNull { line(pc, question, it) } else emptyList()
        val first = lines.firstOrNull()
        val other = lines.firstOrNull { it.words != first?.words }
        when {
            fault != null -> {
                fault(refs[pc], fault)
            }

            lines.size < written.size -> {
                val silent = written.first { line(pc, question, it) == null }
                val thread = (question.way(silent) as Target.Thread).id
                fault(refs[pc], "After '${question.options[silent].label}' the player writes nothing in '$thread'")
            }

            other != null -> {
                val line = "Not the words of line ${first?.ref?.line}"
                fault(other.ref, "$line. Two ways carry one message, or it is an ordinary question")
            }
        }
        return lines.takeIf { fault == null && lines.size == written.size && other == null }
    }

    private fun unbound(
        pc: Int,
        question: InteractionDef,
    ): String? {
        val ways = question.options.indices.map(question::way)
        val threads = ways.filterIsInstance<Target.Thread>().map { it.id }
        val shut = threads.firstOrNull { kind(it) !in open }
        val homeless = threads.firstOrNull { !hasApp(it) }
        val unseen = threads.firstOrNull { kind(it) in found && !stands(it, pc) }
        return when {
            shut != null -> "Nobody can write in '$shut'"
            homeless != null -> "The app of '$homeless' is not on this phone"
            unseen != null -> "The player has seen nothing in '$unseen' yet, so he cannot write there"
            null in ways -> "Every option names its way: thread(<id>) or contact(<id>)"
            ways.toSet().size < ENOUGH -> "One way is no choice. Bind a second one"
            threads.isEmpty() -> "One way has to be written, or there are no words to show"
            else -> null
        }
    }

    /** The first line the player writes there because he took this option: in the answer itself, or in its branch. */
    private fun line(
        pc: Int,
        question: InteractionDef,
        option: Int,
    ): ChannelQuestion.Sent? {
        val thread = (question.way(option) as Target.Thread).id
        val here = OpContext.InThread(thread)
        val answer = question.options[option].outcome
        if (contexts[pc] == here) {
            val part = answer.indexOfFirst { it.written != null }
            answer.getOrNull(part)?.written?.let {
                return ChannelQuestion.Sent(thread, it, Moment(pc, option, part), refs[pc])
            }
        }
        val at =
            (pc.inc()..pack.ops.indices.last).firstOrNull { at ->
                contexts[at] == here && pack.ops[at].written != null && belongs(at, question, option)
            }
        val words = at?.let { pack.ops[it].written } ?: return null
        return ChannelQuestion.Sent(thread, words, Moment(at), refs[at])
    }

    /** What he writes whichever way he takes is not the message. */
    private fun belongs(
        at: Int,
        question: InteractionDef,
        option: Int,
    ): Boolean = follows(at, question, option) && question.options.indices.any { !follows(at, question, it) }

    /** Is this op played after the option? The flags of the other options are not set then. */
    private fun follows(
        at: Int,
        question: InteractionDef,
        option: Int,
    ): Boolean {
        val set = question.options[option].flags
        val others = question.options.flatMap { it.flags } - set.toSet()
        val branch = blocks[at]?.let { (pack.ops[it] as Op.JumpUnless).expr.terms }.orEmpty()
        return branch.none { it.excludes(set, others) }
    }

    private fun FlagExpr.Term.excludes(
        set: List<FlagId>,
        others: List<FlagId>,
    ): Boolean = if (negated) flag in set else flag in others

    private val Op.written: String?
        get() = ((this as? Op.Say)?.takeIf { it.from == input.source.player }?.body as? Body.Text)?.text

    /** Has something come in this conversation on every road to the question? */
    private fun stands(
        id: ThreadId,
        pc: Int,
    ): Boolean {
        val earlier = input.episodes.filter { it.pack.header.episode < pack.header.episode }
        return earlier.any { ChannelReading(input, it).comes(id, it.pack.ops.size, null) } || comes(id, pc, blocks[pc])
    }

    private fun comes(
        id: ThreadId,
        before: Int,
        block: Int?,
    ): Boolean =
        pack.ops.indices.any { at ->
            at < before && contexts[at] == OpContext.InThread(id) && pack.ops[at].leavesARow &&
                blocks[at] in setOf(null, block)
        }

    private fun thread(id: ThreadId): ThreadDef? =
        input.source.cast.threads
            .find { it.id == id }

    private fun kind(id: ThreadId): ThreadKind? = thread(id)?.kind

    private fun hasApp(id: ThreadId): Boolean {
        val host = thread(id)?.host
        return input.source.manifest.apps
            .any { it.id == host }
    }

    private fun fault(
        ref: SourceRef,
        message: String,
    ) {
        problems.add(invalid(ref, message, WatchCodes.CHANNEL))
    }

    private companion object {
        const val NOTHING_YET = 1
        const val ENOUGH = 2

        /** Nobody writes to a group or an unsaved number that he has never seen. */
        val found = setOf(ThreadKind.GROUP, ThreadKind.UNKNOWN_NUMBER)
        val open = found + ThreadKind.CHAT + ThreadKind.SMS
    }
}

/** With the first of them a conversation has a place among the chats. */
internal val Op.leavesARow: Boolean get() = this is Op.Say || this is Op.Sys || this is Op.Narrate
