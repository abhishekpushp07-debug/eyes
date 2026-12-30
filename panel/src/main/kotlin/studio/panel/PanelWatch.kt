package studio.panel

import kotlinx.serialization.Serializable
import studio.engine.director.DirectorMode
import studio.engine.query.InteractionView
import studio.engine.query.recordedToolMisses
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

/** What the phone's clock says. Only the day is ever written down. */
public data class PanelNow(
    val day: PanelDay,
    val epochMs: Long,
)

/**
 * The open end of a pause. The app keeps it beside its other settings until he comes back, because twelve hours cannot
 * be told from a day alone. It is no part of the panel file, there is never more than one, and it is gone at the return.
 */
@Serializable
public data class PanelPause(
    val at: PanelLine,
    val day: PanelDay,
    val epochMs: Long,
    /** How much he had done in the episode by then. Less than this at the return means an older save. */
    val inputs: Int = 0,
)

/**
 * Looks over the player's shoulder and writes down where he stops and what defeats him. It only reads the public state
 * of a session: it never changes play, never waits and throws nothing away that it did not write.
 *
 * It is told of what the file already holds, so an episode that is replayed, restored or skipped through adds nothing
 * twice, and a finished episode nothing at all: only the first road through it teaches. Call it from one thread.
 */
public class PanelWatch(
    known: Collection<PanelRecord>,
    private val place: PlayedLine,
    private val now: () -> PanelNow,
    private val write: (PanelRecord) -> Unit,
) {
    private val known = known.toMutableList()
    private var last: SessionState? = null
    private var asked: Asked? = null

    /** A proof that can also be used up or set aside is closed: only the sound of the reply says how. */
    private var unsure: Asked? = null
    private var refused: Boolean? = null

    /** The misses at each question on the road that he is on now. */
    private val made = mutableMapOf<PanelLine, Int>()

    /** He has been here before: he began again, or an older save came back. What he repeats is written down already. */
    private var again = false
    private var inputsAtStart = NONE
    private var inputsAtLeave = NONE

    public fun see(state: SessionState) {
        if (state.status == SessionStatus.BOOTING) return
        val old = last
        last = state
        begin(old, state)
        val before = asked
        val shown = state.question(before)
        when {
            before == null -> {
                asked = shown
            }

            shown != null || state.settled -> {
                if (state.committedInputs > before.commits) answered(before, shown, state)
                asked = shown
            }

            // Otherwise the reply to an answer is still being told. It ends in the same question again, or in the next.
        }
        if (state.over) place.of(state)?.let { note(PanelRecord.Finished(it, now().day)) }
    }

    /** What was waited for ends with a new start, with another episode and with the next thing he does. */
    private fun begin(
        old: SessionState?,
        state: SessionState,
    ) {
        if (old == null) inputsAtStart = state.committedInputs
        if (old?.playback != state.playback || old.episode != state.episode) {
            asked = null
            made.clear()
            again = again || old != null
        }
        if (state.notice != null) again = true
        if (old?.committedInputs != state.committedInputs) {
            unsure = null
            refused = null
        }
    }

    /** The two sounds of a proof, `proof.reject` and `proof.confirm`. Every other cue is ignored. */
    public fun hear(cue: String) {
        if (cue != REJECT && cue != CONFIRM) return
        refused = cue == REJECT
        unsure?.let(::proven)
    }

    /**
     * The app goes away. Gives what has to be kept until he is back, and nothing when no story was interrupted. When
     * nothing has happened since an [earlier] pause that nobody came back from, that one goes on.
     */
    public fun leave(earlier: PanelPause? = null): PanelPause? {
        val state = last?.takeUnless { it.over } ?: return null
        val at = place.of(state)?.takeUnless(::finished) ?: return null
        if (earlier?.at == at && earlier.inputs == state.committedInputs) return earlier
        asked?.takeIf { it.isAnswered(state) }?.let {
            val gone = at.line > it.at.line
            if (closed(it, state, gone) || gone) asked = null
        }
        val left = now()
        note(PanelRecord.Left(at, left.day))
        return PanelPause(at, left.day, left.epochMs, state.committedInputs)
    }

    public fun back(from: PanelPause) {
        inputsAtLeave = from.inputs
        val back = now()
        if (back.day <= from.day || back.epochMs - from.epochMs < STOP_MS) return
        val away = if (back.day.number == from.day.number.inc()) Away.DAY else Away.LONGER
        note(PanelRecord.Stop(from.at, back.day, away))
    }

    private fun SessionState.question(before: Asked?): Asked? {
        val view = interaction ?: return null
        val at = before?.takeIf { it.view.index == view.index }?.at ?: place.of(this) ?: return null
        return Asked(view, at, this)
    }

    /** He did something, and everything that follows from it stands on the screen now. */
    private fun answered(
        before: Asked,
        shown: Asked?,
        state: SessionState,
    ) {
        when {
            shown?.view?.index != before.view.index -> if (!before.sending) closed(before, state)
            else -> missed(before, shown, state)
        }
    }

    /** The wrong answers between two looks at the same question. */
    private fun missed(
        before: Asked,
        shown: Asked,
        state: SessionState,
    ) {
        val taken = shown.tried - before.tried.toSet()
        val listed = if (before.lists) taken else emptyList()
        for (option in listed) miss(before, MissKind.OPTION, option)
        // A tool that took one of the written answers counts it too, but one wrong try is one miss.
        val counted = shown.tools - before.tools + before.patience - shown.patience
        val others = if (before.lists) counted else maxOf(counted, taken.size)
        repeat(others) { miss(before) }
        if (listed.isEmpty() && others <= NONE && missedUnsaid(before, shown, state)) miss(before)
    }

    /** A listed answer of a tool, and a proof that costs nothing, leave no trace but the reply to them. */
    private fun missedUnsaid(
        before: Asked,
        shown: Asked,
        state: SessionState,
    ): Boolean {
        val hinted = shown.view.hints > before.view.hints
        val setAside = before.view.dismissible && !shown.view.dismissible
        return !hinted && !setAside && !before.sending && state.repliedTo(before)
    }

    private fun miss(
        question: Asked,
        kind: MissKind = question.kind,
        option: Int? = null,
    ) {
        val nth = (made[question.at] ?: missesBefore(question)).inc()
        made[question.at] = nth
        note(PanelRecord.Miss(question.at, now().day, kind, nth, option))
    }

    /** On a road that he has been on before only the save can say how far he had come at this question. */
    private fun missesBefore(question: Asked): Int =
        if (again || inputsAtStart < inputsAtLeave) {
            with(question) { if (lists) tools + tried.size else maxOf(tools, tried.size) }
        } else {
            known.count { it is PanelRecord.Miss && it.at == question.at }
        }

    /** Gives false when nobody can say how he answered. Then nothing is claimed. */
    private fun closed(
        question: Asked,
        state: SessionState,
        gone: Boolean = true,
    ): Boolean {
        val view = question.view
        val given = place.answer(state, view.index, question.row, gone)
        when {
            given?.result == ChoiceResult.RIGHT -> solved(question)
            given?.option != null && question.lists -> miss(question, MissKind.OPTION, given.option)
            given != null -> miss(question)
            gone && view.present == Presentation.PROOF && view.patienceLeft != null -> proven(question)
            else -> return false
        }
        return true
    }

    private fun proven(question: Asked) {
        unsure = question.takeIf { refused == null }
        if (refused == true) miss(question)
        if (refused == false) solved(question)
        refused = null
    }

    private fun solved(question: Asked) = note(PanelRecord.Solved(question.at, now().day, question.view.hints))

    private fun note(record: PanelRecord) {
        if (finished(record.at) || known.any { it.covers(record) }) return
        known.add(record)
        write(record)
    }

    private fun finished(at: PanelLine) =
        known.any { it is PanelRecord.Finished && it.at.season == at.season && it.at.episode == at.episode }

    private companion object {
        const val STOP_MS = 12 * 60 * 60 * 1000L
        const val REJECT = "proof.reject"
        const val CONFIRM = "proof.confirm"
    }
}

/** One look at an open question. */
private class Asked(
    val view: InteractionView,
    val at: PanelLine,
    state: SessionState,
) {
    val commits: Int = state.committedInputs
    val row: Int = state.view.revealed
    val patience: Int = view.patienceLeft ?: NONE
    val tools: Int = state.recordedToolMisses()[view.index] ?: NONE

    /** A line of his own waits to be sent, so the next input answers nothing. */
    val sending: Boolean = state.director.ready != null

    /**
     * Answers that he reads and picks from. What a tool takes for one of the written ones he has never seen as a list, and
     * his page must not tell him the number of an answer that nobody showed him.
     */
    val lists: Boolean get() = view.tool == null && view.options.isNotEmpty()

    val tried: List<Int> get() = view.options.filter { it.tried }.map { it.index }

    val kind: MissKind
        get() =
            when {
                view.present == Presentation.PROOF -> MissKind.PROOF
                view.tool == "search" -> MissKind.TYPED
                view.tool != null || view.present == Presentation.ACTION -> MissKind.TOOL
                else -> MissKind.OPTION
            }

    /** The answer is in, and what follows from it has begun or is about to. */
    fun isAnswered(state: SessionState): Boolean =
        state.interaction == null && !sending && state.committedInputs > commits
}

private const val NONE = 0

private val SessionState.over: Boolean get() = view.ended || status == SessionStatus.EPISODE_ENDED

/** Nothing more comes by itself: he has to do something. */
private val SessionState.settled: Boolean
    get() = over || director.ready != null || director.mode == DirectorMode.IDLE

/** Something new stands under the question. */
private fun SessionState.repliedTo(question: Asked): Boolean =
    listOfNotNull(question.view.context, question.view.anchor?.let { OpContext.InThread(it.thread) }).any { chat ->
        val first = view.items(chat).firstOrNull { it.seq > question.row }
        first != null && first !is Item.PinDrop
    }

/** A question that was solved once is not asked again by the panel, whatever happens to it in a second reading. */
private fun PanelRecord.covers(next: PanelRecord): Boolean =
    when {
        at != next.at -> false
        this is PanelRecord.Solved -> next is PanelRecord.Solved || next is PanelRecord.Miss || this == next
        this is PanelRecord.Miss && next is PanelRecord.Miss -> nth == next.nth
        else -> this == next
    }
