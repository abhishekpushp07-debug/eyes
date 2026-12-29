package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
import studio.engine.director.TimePolicy
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.choiceDirection
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef
import studio.script.model.story.LockTable

/** Somebody else's phone on the player's table. Its clock walks on only while he looks, so nobody is hurried. */
@Suppress("LongParameterList") // One flat value that the strip, the lock and the custody page read whole.
public data class Examination(
    val exam: Exam,
    val since: StoryInstant,
    /** Story minutes in the purse at this player's pace. Null: the phone stays as long as the story leaves it here. */
    val given: Int?,
    val spent: Int,
    /** Every first look, in order. A look that costs more than is left was still a look. */
    val looks: PersistentList<Seen>,
    val locked: Boolean,
) {
    /**
     * One first look at a thing on somebody else's phone, and what that phone's clock said when it was opened.
     * A wrong try at a lock is a look too, see [wrongTry]. No page may print what was typed.
     */
    public data class Seen(
        val phone: PhoneId,
        val target: Target,
        val at: StoryInstant,
    )

    public val left: Int? get() = given?.let { (it - spent).coerceAtLeast(NOTHING) }

    /** What is open may be read to its end. Nothing new opens. */
    public val over: Boolean get() = left == NOTHING

    /** The clock of the phone on the table. */
    public val now: StoryInstant get() = since + spent.toLong()

    private companion object {
        const val NOTHING = 0
    }
}

/** For the strip, the custody page and the lock. [frame] is what the player sees, or the answer is null. */
public fun TitleSession.examination(
    frame: SessionState,
    title: TitlePack,
): Examination? = if (state.value === frame) frame.examination(title, frame.looks) else null

/** Null while the phone in the player's hand is his own, or nobody's business. */
internal fun SessionState.examination(
    title: TitlePack,
    looks: List<Look>,
): Examination? {
    val pack = view.pack?.takeIf { status == SessionStatus.PLAYING } ?: return null
    val hand = Phones.inHand(this) ?: return null
    val exam = ExamTable.TABLE.of(pack)?.of(hand.phone) ?: return null
    val since = hand.at ?: opening(pack)
    val minutes = LookMinutes(title, pack, exam.cost)
    val seen = looks(hand.phone, since, looks.during(episode, hand), minutes)
    return Examination(
        exam = exam,
        since = since,
        given = exam.minutes?.at(director.timePolicy),
        spent = seen.sumOf { minutes.of(it.target) },
        looks = seen,
        locked = locksOf(pack).any { it.before == LockDef.Door.Phone(hand.phone) && !opened(it) },
    )
}

/** The phone lay there when the episode began, and no row says when. */
private fun SessionState.opening(pack: EpisodePack): StoryInstant =
    view.openingMinute ?: StoryInstant(pack.header.date, StoryClock(MIDNIGHT))

private fun Int.at(pace: TimePolicy): Int? =
    when (pace) {
        TimePolicy.Standard -> this
        TimePolicy.Extended -> this * LONGER
        TimePolicy.Untimed -> null
    }

internal fun locksOf(pack: EpisodePack): List<LockDef> =
    LockTable.TABLE
        .of(pack)
        ?.locks
        .orEmpty()

/** Only a right answer opens a door. A question that ran out leaves it shut. */
internal fun SessionState.opened(lock: LockDef): Boolean {
    val pack = view.pack ?: return false
    val index = (pack.ops.getOrNull(lock.ask) as? Op.Ask)?.interaction ?: return false
    val chosen =
        view.raw.pending
            .attempt(index)
            .settled ?: return false
    return pack.interactions[index]
        .options
        .getOrNull(chosen)
        ?.result == ChoiceResult.RIGHT
}

/**
 * What the screen plays when it takes the phone out of the player's hand. It answers the waiting question, which is
 * the only thing the story ever hears of an examination, and an answered question gives null here.
 */
internal fun SessionState.examTimeout(examination: Examination?): Input.Timeout? {
    if (examination?.over != true) return null
    val index = interaction?.index?.takeIf { it == view.raw.pending.interaction } ?: return null
    val fields = view.pack?.choiceDirection(index) ?: return null
    return Input.Timeout(index).takeIf { ON_TIMEOUT in fields }
}

private const val ON_TIMEOUT = "onTimeout"
private const val LONGER = 3
private const val MIDNIGHT = 0
