package studio.panel

import kotlinx.serialization.Serializable
import studio.engine.director.DirectorMode
import studio.engine.query.InteractionView
import studio.engine.query.recordedToolMisses
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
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

    public fun see(state: SessionState) {
        val old = last
        last = state
        if (old?.playback != state.playback || old.episode != state.episode) asked = null
        if (old?.committedInputs != state.committedInputs) {
            unsure = null
            refused = null
        }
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

    /** The two sounds of a proof, `proof.reject` and `proof.confirm`. Every other cue is ignored. */
    public fun hear(cue: String) {
        if (cue != REJECT && cue != CONFIRM) return
        refused = cue == REJECT
        unsure?.let(::proven)
    }

    /** The app goes away. Gives what has to be kept until he is back, and nothing when no story was interrupted. */
    public fun leave(): PanelPause? {
        val state = last?.takeUnless { it.over } ?: return null
        val at = place.of(state)?.takeUnless(::finished) ?: return null
        asked?.takeIf { it.passed(state, at) }?.let {
            closed(it, state)
            asked = null
        }
        val left = now()
        note(PanelRecord.Left(at, left.day))
        return PanelPause(at, left.day, left.epochMs)
    }

    public fun back(from: PanelPause) {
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
        val listed = if (before.view.options.isEmpty()) emptyList() else shown.tried - before.tried.toSet()
        for (option in listed) miss(before, MissKind.OPTION, option)
        val others = shown.tools - before.tools + before.patience - shown.patience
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
        val before = known.count { it is PanelRecord.Miss && it.at == question.at }
        note(PanelRecord.Miss(question.at, now().day, kind, before.inc(), option))
    }

    /** It is open no more. Where the state alone cannot say that he answered it, nothing is claimed. */
    private fun closed(
        question: Asked,
        state: SessionState,
    ) {
        val view = question.view
        when {
            view.present == Presentation.PROOF && (view.dismissible || view.patienceLeft == ONE) -> proven(question)
            !view.dismissible || state.repliedTo(question, own = true) -> solved(question)
        }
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
        const val ONE = 1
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

    /** A line of his own waits to be sent, so the next input is not an answer. */
    val sending: Boolean = state.director.ready != null

    val tried: List<Int> get() = view.options.filter { it.tried }.map { it.index }

    val kind: MissKind
        get() =
            when {
                view.present == Presentation.PROOF -> MissKind.PROOF
                view.tool == "search" -> MissKind.TYPED
                view.tool != null || view.present == Presentation.ACTION -> MissKind.TOOL
                else -> MissKind.OPTION
            }

    /** The answer is in and the story has gone on past the question, even if the next one is not there yet. */
    fun passed(
        state: SessionState,
        at: PanelLine,
    ): Boolean = state.interaction == null && !sending && state.committedInputs > commits && at.line > this.at.line
}

private const val NONE = 0

private val SessionState.over: Boolean get() = view.ended || status == SessionStatus.EPISODE_ENDED

/** Nothing more comes by itself: he has to do something. */
private val SessionState.settled: Boolean
    get() = over || director.ready != null || director.mode == DirectorMode.IDLE

/** Something new stands under the question. The first of it is his [own] doing when he gave an answer. */
private fun SessionState.repliedTo(
    question: Asked,
    own: Boolean = false,
): Boolean =
    listOfNotNull(question.view.context, question.view.anchor?.let { OpContext.InThread(it.thread) }).any { chat ->
        val first = view.items(chat).firstOrNull { it.seq > question.row }
        if (own) first is Item.PlayerAction else first != null && first !is Item.PinDrop
    }

/** A question that was solved once is not asked again by the panel, whatever happens to it in a second reading. */
private fun PanelRecord.covers(next: PanelRecord): Boolean =
    if (this is PanelRecord.Solved && (next is PanelRecord.Solved || next is PanelRecord.Miss)) {
        at == next.at
    } else {
        this == next
    }
