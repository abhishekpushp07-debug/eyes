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
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.ChannelWords

/** One message, two ways: finds the words of a question about the way, and refuses one that asks for something else. */
internal object Channels : SeasonCheck, TableMaker {
    const val TOOL = "channel"

    override fun check(input: SeasonInput): List<Problem> =
        input.episodes.flatMap { ChannelReading(input, it).read().problemsOrEmpty() }

    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        for (episode in input.episodes) {
            val words = ChannelReading(input, episode).read().getOrNull().orEmpty()
            if (words.isNotEmpty()) into.put(episode.pack.header.episode, ChannelWords.TABLE, ChannelWords(words))
        }
    }
}

/** The way an option takes. Null for one that is only words on a card. */
internal fun InteractionDef.way(option: Int): Target? =
    options[option].targets.firstOrNull { it is Target.Thread || it is ContactTarget }

private class ChannelReading(
    private val input: SeasonInput,
    private val episode: LoweredEpisode,
) {
    private val pack = episode.pack
    private val refs = episode.sources.refs
    private val blocks = pack.ops.blocks()
    private val contexts =
        pack.ops.runningFold<Op, OpContext?>(null) { was, op -> (op as? Op.Enter)?.context ?: was }.drop(NOTHING_YET)
    private val player =
        input.source.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val problems = mutableListOf<Problem>()

    /** A line of the player's, and where it stands. */
    private class Line(
        val text: String,
        val ref: SourceRef,
    )

    fun read(): Outcome<Map<Int, String>> {
        val words = mutableMapOf<Int, String>()
        for ((pc, op) in pack.ops.withIndex()) {
            val question = (op as? Op.Ask)?.let { pack.interactions[it.interaction] } ?: continue
            // Nobody has bound it, so it stays a list of answers.
            if (question.tool != Channels.TOOL || question.options.indices.all { question.way(it) == null }) continue
            words(pc, question)?.let { words[op.interaction] = it }
        }
        return if (problems.isEmpty()) Outcome.Ok(words) else Outcome.Err(problems.toList())
    }

    private fun words(
        pc: Int,
        question: InteractionDef,
    ): String? {
        val ways = question.options.indices.map(question::way)
        val threads = ways.filterIsInstance<Target.Thread>().map { it.id }
        val shut = threads.firstOrNull { kind(it) !in open }
        if (shut != null) return fault(refs[pc], "Nobody can write in '$shut'")
        val unseen = threads.firstOrNull { kind(it) in found && !stands(it, pc) }
        if (unseen !=
            null
        ) {
            return fault(refs[pc], "The player has seen nothing in '$unseen' yet, so he cannot write there")
        }
        if (null in ways) return fault(refs[pc], "Every option names its way: thread(<id>) or contact(<id>)")
        if (ways.toSet().size < ENOUGH) return fault(refs[pc], "One way is no choice. Bind a second one")
        if (threads.isEmpty()) return fault(refs[pc], "One way has to be written, or there are no words to show")
        val lines =
            question.options.indices.filter { question.way(it) is Target.Thread }.map { option ->
                line(pc, question, option) ?: return fault(refs[pc], silent(question, option))
            }
        val other = lines.firstOrNull { it.text != lines.first().text } ?: return lines.first().text
        val first = lines.first().ref.line
        return fault(
            other.ref,
            "Not the words of line $first. Two ways carry one message, or it is an ordinary question",
        )
    }

    private fun silent(
        question: InteractionDef,
        option: Int,
    ): String {
        val way = (question.way(option) as Target.Thread).id
        return "After '${question.options[option].label}' the player writes nothing in '$way'"
    }

    /** The first line the player writes there because he took this option: in the answer itself, or in its branch. */
    private fun line(
        pc: Int,
        question: InteractionDef,
        option: Int,
    ): Line? {
        val way = OpContext.InThread((question.way(option) as Target.Thread).id)
        val own =
            question.options[option]
                .outcome
                .takeIf { contexts[pc] == way }
                .orEmpty()
        own.firstNotNullOfOrNull { it.written(refs[pc]) }?.let { return it }
        val later = pc.inc()..pack.ops.indices.last
        return later.firstNotNullOfOrNull { at ->
            pack.ops[at].takeIf { contexts[at] == way && belongs(at, question, option) }?.written(refs[at])
        }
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

    private fun Op.written(ref: SourceRef): Line? {
        val text = ((this as? Op.Say)?.takeIf { it.from == player }?.body as? Body.Text)?.text
        return text?.let { Line(it, ref) }
    }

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
            at < before && contexts[at] == OpContext.InThread(id) && pack.ops[at] is Op.Say &&
                blocks[at] in setOf(null, block)
        }

    private fun kind(id: ThreadId): ThreadKind? =
        input.source.cast.threads
            .find { it.id == id }
            ?.kind

    private fun fault(
        ref: SourceRef,
        message: String,
    ): String? {
        problems.add(invalid(ref, message, WatchCodes.CHANNEL))
        return null
    }

    private companion object {
        const val NOTHING_YET = 1
        const val ENOUGH = 2

        /** Nobody writes to a group or an unsaved number that he has never seen. */
        val found = setOf(ThreadKind.GROUP, ThreadKind.UNKNOWN_NUMBER)
        val open = found + ThreadKind.CHAT + ThreadKind.SMS
    }
}
