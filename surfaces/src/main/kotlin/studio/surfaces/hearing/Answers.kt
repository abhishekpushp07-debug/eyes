package studio.surfaces.hearing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.engine.query.OptionView
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.shell.ToolChoices

/** What the room does with his answer to a question. */
internal class Hearers(
    /** While his paper lies on the rail nothing else is said. */
    val quiet: () -> Boolean,
    /** The question he means is over, and nothing of his was heard. */
    val passed: () -> Unit,
    /** What he may say in words when he has missed it often enough. */
    val choices: ToolChoices?,
)

/**
 * His answers to one question from within the room: a line of it, or a paper. Made once for the question and kept, because a new one
 * would take out of his hand what he is about to give. It goes to the story as that stands when he lets go, and while the story is in
 * the middle of something it waits.
 */
internal class Answers(
    private val session: TitleSession,
    private val playback: Long,
    private val ask: Int,
    private val scope: CoroutineScope,
    private val room: Hearers,
) : SurfaceHost<Target> {
    private var way: Job? = null
    private var heard = false

    /** The rows under his finger, as they were drawn. The list may be a longer one by the time his touch arrives. */
    var rows: List<OptionView> = emptyList()

    override fun submit(target: Target) =
        give { now, done -> session.playFrom(now, Input.Submit(ask, target)) { taken, _ -> done(taken) } }

    override fun choose(optionIndex: Int) {
        val touched = rows.getOrNull(optionIndex)
        if (room.quiet() || touched == null) return
        give { now, done ->
            // After his misses the rows are the phone's, and only the phone knows what each of them hands in.
            val phones = room.choices?.beyond(now)
            val row = phones?.firstOrNull { it.index == touched.index }
            when {
                phones == null -> session.playFrom(now, Input.Choose(ask, touched.index)) { taken, _ -> done(taken) }
                row == null || !room.choices.confirm(now, row, done) -> done(false)
            }
        }
    }

    /** Nobody leaves the room by a gesture. */
    override fun dismiss(): Unit = Unit

    /** A finger that taps twice gives one answer, and the second tap is not too late. */
    private fun give(hand: (SessionState, (Boolean) -> Unit) -> Unit) {
        if (way?.isActive == true) return
        way =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                val last = session.state.first { now -> !asks(now) || (now.decisionContext != null && took(now, hand)) }
                if (!heard && !asks(last)) room.passed()
            }
    }

    private fun asks(now: SessionState): Boolean =
        now.playback == playback && listOfNotNull(now.interaction, now.window).any { it.index == ask }

    /** False only when a newer frame overtook this one. What the story does not take at all is not tried again. */
    private suspend fun took(
        now: SessionState,
        hand: (SessionState, (Boolean) -> Unit) -> Unit,
    ): Boolean {
        val answer = CompletableDeferred<Boolean>()
        hand(now, answer::complete)
        heard = answer.await()
        return heard || session.state.value === now
    }
}

/** The list of the phone when it holds more than the question itself. In a room it grows with his misses. */
private fun ToolChoices.beyond(now: SessionState): List<OptionView>? =
    options(now).takeIf {
        it.size >
            now.interaction
                ?.options
                .orEmpty()
                .size
    }

/** What stands there in words for this question. */
internal fun ToolChoices?.rowsFor(now: SessionState): List<OptionView> =
    this?.beyond(now) ?: now.interaction?.options.orEmpty()
