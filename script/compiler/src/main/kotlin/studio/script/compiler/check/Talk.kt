package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.WatchRule

/** An op, counted through the whole season. The words of an answer stand at the op of its question, [part] by part. */
internal data class Moment(
    val op: Int,
    val option: Int? = null,
    val part: Int = 0,
) : Comparable<Moment> {
    override fun compareTo(other: Moment): Int = compareValuesBy(this, other, { it.op }, { it.option }, { it.part })
}

/** Words at one place. [at] is null for an old conversation that stood there before the season began. */
@Suppress("LongParameterList") // One flat row of the index.
internal class Speech(
    val ref: SourceRef,
    val at: Moment?,
    val from: ContactId?,
    /** Null when it is spoken face to face. */
    val thread: ThreadId?,
    /** Who stands near when it is spoken. Null when the script names nobody there. */
    val near: Set<ContactId>?,
    val words: List<String>,
    /** It has come to the phones of the others, and nobody has opened it yet. The writer says so with `TICKS`. */
    val delivered: Boolean = false,
    /** Whoever holds the phone it stands on. In a title of several phones he is the player here, and nowhere else. */
    val holder: ContactId? = null,
)

/** What lets somebody read: a seat in a conversation, or a window onto the account of somebody else. */
internal sealed interface Door {
    data class Seat(
        val thread: ThreadId,
        val person: ContactId,
    ) : Door

    data class Window(
        val rule: String,
    ) : Door
}

/** From here on a door stands open, or shut. [carried] says that an episode repeats how the one before it ended. */
internal class DoorTurn(
    val at: Moment,
    val door: Door,
    val opens: Boolean,
    val carried: Boolean = false,
)

/** One episode: its ops, counted through the season, and its windows. */
internal class Chapter(
    val number: Int,
    val ops: IntRange,
    val rules: Map<String, WatchRule>,
)

/** One op with the start of the branch it stands in. */
internal class Step(
    val op: Op,
    val block: Int?,
    val question: InteractionDef?,
    /** Its time can run out with no option taken. */
    val lapses: Boolean,
)

/** The season as one line of ops: who says what and where, which door turns when, and which question sets which flag. */
@Suppress("LongParameterList") // The parts of one index.
internal class Talk(
    val player: ContactId?,
    val chapters: List<Chapter>,
    val speeches: List<Speech>,
    /** Everybody who ever sits in a conversation. */
    val seats: Set<Door.Seat>,
    val turns: Map<Door, List<DoorTurn>>,
    /** When somebody is seen in a conversation: he comes online there, types or writes. In the order of the script. */
    val wakes: Map<Door.Seat, List<Moment>>,
    private val steps: List<Step>,
    private val lines: Map<SourceRef, Moment>,
    private val answers: Map<SourceRef, List<Speech>>,
) {
    private val said = speeches.groupBy { it.ref }

    /** Who sits there from the beginning. Whoever comes in later does not, even if the cast already lists him. */
    val seated: Set<Door.Seat> = seats.filterTo(mutableSetOf()) { turns[it]?.first()?.opens != true }

    /** The questions that can set a flag. */
    val setters: Map<FlagId, List<Int>> =
        buildMap<FlagId, MutableList<Int>> {
            steps.forEachIndexed { op, step ->
                val flags = step.question?.let { ask -> ask.options.indices.flatMap(ask::sets) }.orEmpty()
                for (flag in flags.toSet()) getOrPut(flag) { mutableListOf() }.add(op)
            }
        }

    fun step(op: Int): Step = steps[op]

    fun chapter(op: Int): Chapter = chapters.last { it.ops.first <= op }

    fun said(line: SourceRef): List<Speech> = said[line].orEmpty()

    /** Every answer that settles the question at this line, without words: who is there when it is given, and who reads along. */
    fun settled(question: SourceRef): List<Speech> = answers[question].orEmpty()

    /** The same for one answer: empty when it settles nothing. */
    fun settled(answer: Moment): List<Speech> =
        answers.values.flatten().filter { it.at?.op == answer.op && it.at.option == answer.option }

    /** Where a line begins. Null when it is never played, such as a line of an old conversation. */
    fun moment(line: SourceRef): Moment? = lines[line]

    /** What holds whenever this moment is played. */
    fun given(at: Moment): Set<FlagExpr.Term> {
        val branch = step(at.op).block?.let { (step(it).op as Op.JumpUnless).expr.terms }.orEmpty()
        val flags = at.option?.let { step(at.op).question?.sets(it) }.orEmpty()
        return branch.toSet() + flags.map { FlagExpr.Term(it, negated = false) }
    }
}

/** Only the right answer settles it. Any other is heard, changes nothing that lasts, and costs patience. */
internal val InteractionDef.patient: Boolean
    get() = resolve == Resolution.PATIENCE || (present == Presentation.PROOF && resolve != Resolution.COMMIT)

/** The player can leave it and come back later. */
internal val InteractionDef.waits: Boolean
    get() = resolve == Resolution.OPTIONAL || (present == Presentation.PROOF && patient)

internal fun InteractionDef.settles(option: Int): Boolean {
    val result = options[option].result
    return if (patient) result == ChoiceResult.RIGHT else resolve != Resolution.RETRY || result != ChoiceResult.WRONG
}

/** The flags that stand as soon as this answer is given, before its first word. */
internal fun InteractionDef.sets(option: Int): List<FlagId> =
    options[option].flags.takeIf { !patient || settles(option) }.orEmpty()
