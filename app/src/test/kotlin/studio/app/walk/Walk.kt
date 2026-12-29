package studio.app.walk

import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.sim.walk.Beat
import studio.sim.walk.Stand
import studio.sim.walk.WalkPlan

/**
 * Plays a road through the real screens and compares after every answer. It stops at the first difference and names the
 * beat, so that a red walk is read in ten seconds.
 */
internal class Walk(
    private val glass: Glass,
    private val words: Lexicon,
    private val hands: Hands = Hands.standard,
    private val session: () -> TitleSession,
) {
    /** Tools of this walk that have no hand of their own yet, and were answered from the list of options. */
    val withoutHand = sortedSetOf<String>()
    private val state: SessionState get() = session().state.value

    /** From the first frame of the episode to its end. */
    fun play(plan: WalkPlan) {
        val way = Way(glass, plan.title, words) { state }
        step(plan, null) { way.toQuestion() }
        compare(plan, null, plan.opening)
        plan.beats.forEachIndexed { index, beat ->
            step(plan, index) { answer(plan, beat, index) }
            compare(plan, index, beat.after)
            step(plan, index) { way.toQuestion() }
        }
        step(plan, plan.beats.lastIndex) {
            if (state.status != SessionStatus.EPISODE_ENDED) throw Lost("The road is at its end and the episode is not")
        }
    }

    private fun answer(
        plan: WalkPlan,
        beat: Beat,
        index: Int,
    ) {
        val asked = Asked(beat.input, state, plan.title, words)
        if (beat.input != Input.Send && asked.way !in hands.known) withoutHand += asked.way
        glass.picture("e${plan.pack.header.episode}-${index.inc()}-${asked.way}")
        hands.of(asked.way).play(glass, asked)
        var waited = 0L
        while (state.committedInputs <= index) {
            state.lastRejection?.let { throw Lost("Refused: ${it.message}") }
            if (waited >= PATIENCE) throw Lost("The glass was touched, and the story has heard nothing")
            glass.wait(FRAME)
            waited += FRAME
        }
    }

    /** What went wrong, with the beat at which it did. */
    private fun step(
        plan: WalkPlan,
        beat: Int?,
        run: () -> Unit,
    ) {
        try {
            run()
        } catch (lost: Lost) {
            glass.picture("lost")
            throw Parting(plan, beat, lost.message.orEmpty(), lost)
        }
    }

    private fun compare(
        plan: WalkPlan,
        beat: Int?,
        engine: Stand,
    ) {
        val hash = session().debugHash() ?: return
        if (hash == engine.hash) return
        glass.picture("parting")
        throw Parting(plan, beat, "the screen's world is not the engine's. ${plan.difference(state, beat)}")
    }
}

/** The first beat at which the walk could not go on or was no longer where the engine is. */
internal class Parting(
    plan: WalkPlan,
    beat: Int?,
    what: String,
    cause: Throwable? = null,
) : AssertionError(
        "Episode ${plan.pack.header.episode}, ${plan.road}, " +
            (beat?.let { "answer ${it.inc()} of ${plan.beats.size} (${plan.beats[it].input})" } ?: "opening") +
            ": $what",
        cause,
    )

/** What a person needs to begin looking: the answer that arrived, or the row at which the two stories part. */
private fun WalkPlan.difference(
    screen: SessionState,
    beat: Int?,
): String {
    val told = (beat?.let { beats[it].after } ?: opening).told
    val row = screen.view.raw.seq
    val question = beat?.let { beats[it].input as? Input.Choose } ?: return "Row $row there, row $told here"
    val given =
        screen.view.raw.pending
            .attempt(question.interaction)
            .tried
    return if (question.option in
        given
    ) {
        "Row $row there, row $told here"
    } else {
        "Option ${given.lastOrNull()} arrived instead of ${question.option}"
    }
}
