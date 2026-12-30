package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.Written
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.ir.asItStands
import studio.script.model.story.Leak
import studio.script.model.story.LedgerBook
import studio.script.model.story.sharedWords
import studio.script.model.story.wordsOf

/**
 * Whose copy of my words came back? The player can find out only if he wrote it in two ways, if words of one of them alone
 * come back, if one person alone got those, and if whoever uses them could have them from there.
 */
internal class FairLeak(
    private val book: Written<LedgerBook>,
    private val lines: LedgerLines,
) {
    private val talk = lines.talk

    fun check(): List<Problem> =
        book.value.leak.flatMapIndexed { index, leak ->
            if (lines.isHere(leak.at)) weigh(leak, book.at("leak[$index]")) else emptyList()
        }

    private fun weigh(
        leak: Leak,
        ref: SourceRef,
    ): List<Problem> {
        val at = Moment(lines.op(leak.at))
        if (talk.step(at.op).question == null) return listOf(fault(ref, "'at' is no question"))
        if (leak.came.any { !lines.isHere(it) || it.episode != leak.at.episode }) {
            return listOf(fault(ref, "The words have to come back in the episode of the question"))
        }
        val came = leak.came.flatMap { lines.words(Moment(lines.op(it))) }.filter { it.from != null }
        val said = came.seen(at)
        if (said == Reach.Unknown) return listOf(notChecked(ref, READ))
        val silent = said.lack()
        if (silent != null) return listOf(fault(ref, "Nobody has said a line of 'came' when this is asked$silent"))
        val told = lines.told.filter { it.fact == leak.fact }.map { it.speech }
        return came.filter { listOf(it).seen(at) != Reach.No }.mapNotNull { line ->
            unfair(line, told, at)
        }
    }

    /** Whether the player has one of these lines before his eyes [by] this moment, in the worlds in which it is [asked]. */
    private fun List<Speech>.seen(
        by: Moment,
        asked: Moment = by,
    ): Reach = talk.player?.let { lines.readable.reaches(this, it, by, asked) } ?: Reach.No

    private fun unfair(
        came: Speech,
        told: List<Speech>,
        asked: Moment,
    ): Problem? {
        val back = came.at ?: return null
        val mine = told.filter { it.isSentBy(back, asked) }
        val (fits, others) = mine.partition { it.givesAway(came, mine) }
        val versions = fits.distinctBy { it.keys }.size
        val aside = others.seen(back, asked)
        val alone = aside.lack()
        val got = fits.map(::readers).distinct()
        val his = came.from?.let { lines.readable.reaches(fits + told.passedOn(came), it, back, asked) }
        val lack = his?.lack()
        val why =
            when {
                versions > ONE -> "What comes back here holds words of $versions versions"
                alone != null -> "The player has written it in one way only$alone, so there is nothing to compare"
                versions < ONE -> "What comes back here holds no words that only one message has"
                got.size > ONE -> "The same words went to ${got.joinToString(" and to ") { it.joinToString() }}"
                lack != null -> "${came.from} has no way to have read these words$lack"
                else -> answers(fits.first(), talk.step(asked.op).question)
            }
        if (why != null) return fault(came.ref, why)
        return notChecked(came.ref, TWO_WAYS).takeIf { Reach.Unknown in setOf(aside, his) }
    }

    private fun Speech.isSentBy(
        moment: Moment,
        asked: Moment,
    ): Boolean = from == talk.player && thread != null && listOf(this).seen(moment, asked) != Reach.No

    private val Speech.text get() = words.joinToString(" ")
    private val Speech.keys get() = wordsOf(text)

    /** Shares words with what came back that stand in no other version. */
    private fun Speech.givesAway(
        came: Speech,
        all: List<Speech>,
    ): Boolean {
        val others = all.map { it.keys }.filter { it != keys }
        return sharedWords(came.text, text)
            .map { wordsOf(came.text.substring(it.here)) }
            .any { run -> others.none { other -> run in other.windowed(run.size) } }
    }

    /** Somebody tells it on, in these words or in a scene. */
    private fun List<Speech>.passedOn(came: Speech): List<Speech> =
        filter { it.from != talk.player && (it.words.isEmpty() || sharedWords(came.text, it.text).isNotEmpty()) }

    private fun readers(copy: Speech): Set<ContactId> =
        lines.readable
            .roads(copy)
            .filter { it.watch == null && it.person != talk.player }
            .map { it.person }
            .toSet()

    /** The right options name everybody who got that version, or the message itself, and no wrong one does. */
    private fun answers(
        copy: Speech,
        question: InteractionDef?,
    ): String? {
        val options = question?.options.orEmpty()
        val (right, wrong) = options.partition { it.result == ChoiceResult.RIGHT }
        val fair = right.all { it.names(copy) } && wrong.none { it.names(copy) }
        val missed = readers(copy).filter { who -> right.none { ContactTarget(who) in it.targets } }
        return when {
            !fair -> "The right option has to be the one who got these words, and no other"
            options.all { it.isAll<Target.Message>() } -> null
            !options.all { it.isAll<ContactTarget>() } -> MIXED
            missed.isNotEmpty() -> "${missed.joinToString()} got these words too and is no right option"
            else -> null
        }
    }

    private inline fun <reified T : Target> OptionDef.isAll(): Boolean = targets.isNotEmpty() && targets.all { it is T }

    private fun OptionDef.names(copy: Speech): Boolean =
        targets.any { target ->
            when (target) {
                is ContactTarget -> {
                    target.id in readers(copy)
                }

                is Target.Message -> {
                    target.thread == copy.thread &&
                        target.fragment.asItStands() == copy.text.asItStands()
                }

                else -> {
                    false
                }
            }
        }

    private fun fault(
        ref: SourceRef,
        message: String,
    ) = invalid(ref, message, ProblemCode.STORY_LEAK_UNFAIR)

    private companion object {
        const val ONE = 1
        const val READ = "Has the player always read the lines of 'came' by then?"
        const val TWO_WAYS =
            "Has he always written it in two ways by then, and can whoever says this always know one of them?"
        const val MIXED = "Every option has to name a person, or every option one of his messages"
    }
}
