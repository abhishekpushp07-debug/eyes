package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.Written
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Target
import studio.script.model.story.Leak
import studio.script.model.story.LedgerBook
import studio.script.model.story.sharedWords

/**
 * Whose copy of my words came back? The player can find out only if he wrote it in two ways, if words of one of them alone
 * come back, and if whoever uses them could have read that one.
 */
internal class FairLeak(
    private val book: Written<LedgerBook>,
    private val lines: LedgerLines,
) {
    private val talk = lines.talk

    fun check(): List<Problem> =
        book.value.leak.flatMapIndexed { index, leak ->
            if (lines.isHere(leak.at)) judge(leak, book.at("leak[$index]")) else emptyList()
        }

    private fun judge(
        leak: Leak,
        ref: SourceRef,
    ): List<Problem> {
        val at = Moment(lines.op(leak.at))
        if (talk.step(at.op).question == null) return listOf(fault(ref, "'at' is no question"))
        if (leak.came.any { !lines.isHere(it) || it.episode != leak.at.episode }) {
            return listOf(fault(ref, "The words have to come back in the episode of the question"))
        }
        val came = leak.came.flatMap { lines.words(Moment(lines.op(it))) }.filter { it.from != null }
        val shown = came.filter { seen(it, at) != Reach.No }
        if (shown.isEmpty()) return listOf(fault(ref, "None of the lines in 'came' is spoken before this question"))
        val told = lines.told.filter { it.fact == leak.fact }.map { it.speech }
        val mine = told.filter { it.from == talk.player && it.thread != null }
        return shown.mapNotNull { line -> unfair(line, mine, at)?.let { fault(line.ref, it) } }
    }

    /** Whether the player has a line before his eyes at this moment. */
    private fun seen(
        line: Speech,
        by: Moment,
    ): Reach = talk.player?.let { lines.readable.reaches(listOf(line), it, by) } ?: Reach.No

    private fun unfair(
        came: Speech,
        mine: List<Speech>,
        question: Moment,
    ): String? {
        val back = came.at ?: return null
        val states = mine.associateWith { seen(it, back) }
        // One that is sent in some worlds only can still confuse, but it is no proof.
        val sent = states.filterValues { it != Reach.No }.keys
        if (states
                .filterValues { it == Reach.Yes }
                .keys
                .distinctBy { it.key }
                .size < PAIR
        ) {
            return "Before this line the player has written it in one way only, so there is nothing to compare"
        }
        val fits = sent.filter { it.givesAway(came, sent) }.distinctBy { it.key }
        val copy = fits.singleOrNull()
        if (copy == null) {
            val found = if (fits.isEmpty()) "no words that only one message has" else "words of ${fits.size} versions"
            return "What comes back here holds $found"
        }
        val road = came.from?.let { lines.readable.reaches(listOf(copy), it, back) }
        if (road != Reach.Yes) {
            val world = (road as? Reach.Unless)?.flags?.let { " in the world $it" }.orEmpty()
            return "${came.from} has no way to have read these words$world"
        }
        return answers(copy, question)
    }

    private val Speech.text get() = words.joinToString(" ")
    private val Speech.key get() = Fold.normalize(text)

    /** Shares words with what came back that stand in no other version. */
    private fun Speech.givesAway(
        came: Speech,
        all: Collection<Speech>,
    ): Boolean {
        val others = all.map { it.key }.filter { it != key }
        return sharedWords(came.text, text)
            .map { Fold.normalize(came.text.substring(it.here)) }
            .any { run -> others.none { " $run " in " $it " } }
    }

    /** The right option names the one who got that version, or the message itself, and no wrong one does. */
    private fun answers(
        copy: Speech,
        question: Moment,
    ): String? {
        val options =
            talk
                .step(question.op)
                .question
                ?.options
                .orEmpty()
        val (right, wrong) = options.partition { it.result == ChoiceResult.RIGHT }
        val pointed = right.flatMap { it.targets }.filter { it is ContactTarget || it is Target.Message }
        val missed = pointed.isNotEmpty() && pointed.none { copy.isMeantBy(it) }
        val hidden = wrong.flatMap { it.targets }.any { copy.isMeantBy(it) }
        return if (missed || hidden) "The right option has to be the one who got these words, and no other" else null
    }

    private fun Speech.isMeantBy(target: Target): Boolean =
        when (target) {
            is ContactTarget -> lines.readable.roads(this).any { it.person == target.id && it.watch == null }
            is Target.Message -> target.thread == thread && target.fragment == key
            else -> false
        }

    private fun fault(
        ref: SourceRef,
        message: String,
    ) = invalid(ref, message, UNFAIR)

    private companion object {
        const val PAIR = 2

        /** shortcut: becomes STORY_LEAK_UNFAIR when the kernel has it. */
        val UNFAIR = ProblemCode.STORY_WATCH_UNFAIR
    }
}
