package studio.app.walk

import studio.engine.query.argumentFiles
import studio.engine.query.gallery
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.sim.walk.Beat
import studio.sim.walk.Road
import studio.sim.walk.Stand
import studio.sim.walk.WalkPlan

/** Something that happens where the story waits for its next answer, counted from zero. The story must stand there unmoved afterwards. */
internal fun interface AtStop {
    fun stop(
        plan: WalkPlan,
        answer: Int,
    )

    /** The episode is over, and the player is back in the library. */
    fun end(plan: WalkPlan) = Unit
}

/**
 * Plays a road through the real screens and compares after each thing he says. It stops at the first difference and names
 * the beat, so that a red walk is read in ten seconds.
 */
internal class Walk(
    private val glass: Glass,
    private val words: Lexicon,
    private val hands: Hands = Hands.standard,
    private val atStop: List<AtStop> = emptyList(),
    private val session: () -> TitleSession,
) {
    private val state: SessionState get() = session().state.value

    /** The questions that have already heard an answer of nobody's. */
    private val astray = mutableSetOf<Int>()

    /** From the first frame of the episode to its end. */
    fun play(plan: WalkPlan) {
        val way = Way(glass, plan.title, words) { state }
        step(plan, null) { way.toQuestion() }
        compare(plan, null, plan.opening)
        plan.beats.forEachIndexed { index, beat ->
            for (other in atStop) {
                step(plan, index) {
                    other.stop(plan, index)
                    way.toQuestion()
                }
                compare(plan, index, plan.beats.getOrNull(index.dec())?.after ?: plan.opening)
            }
            if (plan.road == Road.WrongFirst) {
                step(plan, index) { astray(plan, beat, way) }
                compare(plan, index, plan.beats.getOrNull(index.dec())?.after ?: plan.opening)
            }
            step(plan, index) { answer(plan, beat, index, way) }
            compare(plan, index, beat.after)
            step(plan, index) { way.toQuestion() }
        }
        step(plan, plan.beats.lastIndex) {
            if (state.status != SessionStatus.EPISODE_ENDED) throw Lost("The road is at its end and the episode is not")
        }
    }

    private fun asked(
        plan: WalkPlan,
        beat: Beat,
        way: Way,
    ) = Asked(beat.input, state, plan.title, plan.pack, words, way::toThread, way::toAppOf, session)

    /** Who errs also tries what no writer has thought of. The phone says that it was wrong, and the story has not moved. */
    private fun astray(
        plan: WalkPlan,
        beat: Beat,
        way: Way,
    ) {
        val asked = asked(plan, beat, way)
        val other = asked.stray() ?: return
        if (!astray.add(other.interaction)) return
        hands.play(glass, asked.with(other))
        val said = asked.missLine
        glass.await("a word about the wrong answer", SOON) { shown.firstOrNull { it.tells(said) } }
        glass.back()
        way.toQuestion()
    }

    private fun answer(
        plan: WalkPlan,
        beat: Beat,
        index: Int,
        way: Way,
    ) {
        val asked = asked(plan, beat, way)
        glass.picture("e${plan.pack.header.episode}-${index.inc()}-${asked.way}")
        hands.play(glass, asked)
        var left = PATIENCE
        while (state.committedInputs <= index) {
            state.lastRejection?.let { throw Lost("Refused: ${it.message}") }
            if (left <= NONE) throw Lost("The glass was touched, and the story has heard nothing. ${state.standing()}")
            glass.pause(FRAME)
            left -= FRAME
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
        val hash = checkNotNull(session().debugHash()) { "This build does not say where the story stands" }
        if (hash == engine.hash) return
        glass.picture("parting")
        throw Parting(
            plan,
            beat,
            "the screen is at row ${state.view.revealed}, the engine at row ${engine.told}, and they do not tell the same",
        )
    }
}

private const val NONE = 0L
private const val SOON = 1_000L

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

/** Where the story stands, for somebody who has only this line. No word of the story is in it. */
private fun SessionState.standing(): String {
    val at = "${director.mode}, in front of ${director.focus}, ${view.revealed} of ${director.revealed} told"
    val asked =
        interaction?.let {
            "asks ${it.index} (${it.present}) in ${it.context}, open to him: ${decisionContext != null}"
        }
    val barred = listOfNotNull("locked".takeIf { director.locked }, director.gate?.let { "behind $it" })
    return (listOfNotNull(at, asked) + barred).joinToString("; ")
}
