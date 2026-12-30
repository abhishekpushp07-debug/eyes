package studio.surfaces.bench

import androidx.compose.animation.core.animate
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import studio.engine.bench.Bench.Mix
import studio.script.model.ir.Moment
import studio.script.model.ir.Target
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundHour
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.PI
import kotlin.math.sin

/** What the sound of a bench is doing. A [BROKEN] one is silent for good; pictures and words go on under the finger. */
public enum class BenchRun { RESTS, RUNS, BROKEN }

/** The sound of one recording in its layers, as the bench needs it. Main thread only. */
public interface BenchAudio : AutoCloseable {
    public val run: Flow<BenchRun>
    public val now: BenchRun

    /** It runs and nobody can hear it: the plug was pulled, or a call has the sound. The next [play] or finger asks again. */
    public val mute: Flow<Boolean>

    /** Read in every frame while it runs: the place that the ear is at. */
    public val placeMs: Long

    public fun play()

    public fun pause()

    /** Runs from [atMs] on and is not heard, until [play] lets it be heard where it then is. */
    public fun shadow(atMs: Long)

    public fun seek(toMs: Long)

    /** Goes round and round in [span], or on when it is null. */
    public fun round(span: LongRange?)

    /** A finger holds the strip at [atMs] and hears what is there. */
    public fun under(atMs: Long)

    /** The finger is off again. What was running runs on from here. */
    public fun off()

    public fun hear(mix: Mix)
}

/** Opens the sound of a bench. The one who opened it closes it. */
public fun interface BenchSounds {
    public fun open(
        bench: SoundBench,
        atMs: Long,
    ): BenchAudio
}

/**
 * One recording on the bench. Place, faders and pin are as hands left them, for as long as the episode is played: a wrong
 * answer, another app or a locked phone change none of them. Only a new question begins with the [whole] recording again. The
 * sound comes and goes with the screen.
 */
@Stable
internal class BenchDesk(
    val bench: SoundBench,
    startMs: Long = START,
) {
    var audio: BenchAudio? by mutableStateOf(null)
        private set

    /** As the screen shows it. What counts for a press is the sound itself. */
    var run: BenchRun by mutableStateOf(BenchRun.RESTS)
        private set
    var mute: Boolean by mutableStateOf(false)
        private set
    val reel: Reel = Reel(startMs, { audio?.now == BenchRun.RUNS }, ::under) { audio?.off() }
    var mark: Mark by mutableStateOf(Mark())
        private set
    var hands: Hands by mutableStateOf(Hands())
        private set

    /** How far the words are scrolled. A place that is high enough for them never needs it. */
    val said = ScrollState(FIRST)
    val caught = Caught(bench)

    /** The screen says it. */
    var by = By.EAR

    /** Where he stopped the strip, and where the words had begun that he may have read then. */
    private var stop: Pair<Long, Long>? = null
    private var misses: Set<Target> by mutableStateOf(emptySet())

    /** An hour the player knows, laid on a sound of this recording. */
    var clock: SoundClock? by mutableStateOf(null)
        private set

    fun open(sounds: BenchSounds) {
        audio = sounds.open(bench, reel.placeMs).also { it.hear(hands.mix()) }
    }

    /** The strip runs with the ear. A call or a lock may stop a sound that nobody here has stopped. */
    suspend fun follow(audio: BenchAudio) =
        coroutineScope {
            launch { audio.mute.collect { mute = it } }
            audio.run.collectLatest { now ->
                run = now
                if (now != BenchRun.RUNS && mark.round) endRound()
                // A page that opens over a running strip begins here too, and must not tell its place into the sound.
                if (now != BenchRun.RUNS) reel.stand()
                while (now == BenchRun.RUNS) withFrameNanos { reel.follow(audio.placeMs) }
            }
        }

    /** Whoever leaves in the middle of a round finds the pin under the line on coming back. */
    fun close() {
        audio?.close()
        audio = null
        run = BenchRun.RESTS
        mute = false
        if (mark.round) endRound()
    }

    private var sways = false

    /** Picture and sound follow the thumb in the same frame. */
    fun set(next: Hands) {
        sways = false
        stop = null
        hands = next
        audio?.hear(next.mix())
    }

    /**
     * The voice goes a little down and comes back, to show that it can. Picture and ear go with it as under a thumb, because a
     * bench shows nothing that is not so, and it stays loud enough that nothing hidden comes out. The first hand has it at once.
     * Whether he has seen all of it.
     */
    suspend fun sway(): Boolean {
        if (hands.changed) return false
        sways = true
        try {
            animate(ORIGIN, PI.toFloat(), animationSpec = MotionTokens.timed(SWAY_MS)) { at, _ -> lean(sin(at) * SWAY) }
            return sways
        } finally {
            lean(ORIGIN)
            sways = false
        }
    }

    private fun lean(by: Float) {
        if (!sways) return
        hands = hands.leaning(by)
        audio?.hear(hands.mix())
    }

    /** Place, levels, head and pin in numbers, the pin last and only where there is one. */
    fun left(): List<Long> =
        with(hands.leaning(ORIGIN).mix()) {
            listOf(reel.placeMs) + listOf(voice, room, behind, turn).map(Int::toLong) + listOfNotNull(mark.pinMs)
        }

    /** As [left] once told. What does not make sense changes nothing. */
    fun leave(left: List<Long>) {
        if (left.size !in LEFT..LEFT + NEXT) return
        val (voice, room, behind) = left.drop(NEXT).map { it.toFloat().coerceIn(Hands.NONE, Hands.FULL) }
        hands = Hands(voice, room, behind).turned(left[LEFT - NEXT].toFloat())
        reel.jump(left.first().coerceIn(START, bench.lengthMs))
        left.getOrNull(LEFT)?.let { mark = mark.set(it, bench.lengthMs) }
    }

    /** As it was sent: every layer, heard from straight ahead. Place and pin are the player's and stay. */
    fun whole() = set(Hands())

    fun lay(hour: SoundHour) {
        clock = clock.pressed(hour, meant() ?: reel.placeMs)
    }

    /** The reader's way along the strip: like a finger that knows where the next sound begins. */
    fun next(): Boolean {
        val to = bench.nextHeard(reel.placeMs, hands.mix()) ?: return false
        reel.hold()
        reel.move(to)
        reel.rest()
        return true
    }

    /** Play, or stop. Whoever stops a round wants the pin. */
    fun press() {
        when {
            mark.round -> endRound()
            audio?.now == BenchRun.RUNS -> rest()
            else -> audio?.play()
        }
    }

    /** The strip stops on the pin, so that the next press can only mean this place. */
    fun pin() {
        val began = meant()
        rest()
        mark = mark.set(began ?: reel.placeMs, bench.lengthMs)
        stand()
    }

    fun nudge(tenths: Int) {
        mark = mark.nudged(tenths, bench.lengthMs)
        if (mark.round) audio?.round(mark.span(bench.lengthMs)) else stand()
    }

    fun goRound() {
        if (mark.round) return endRound()
        if (audio?.now == BenchRun.BROKEN) return
        val span = mark.span(bench.lengthMs) ?: return
        mark = mark.copy(round = true)
        reel.jump(span.first)
        audio?.seek(span.first)
        audio?.round(span)
        audio?.play()
    }

    /** Only the answer itself remembers that it was wrong. */
    fun missed(answer: Target) {
        if (answer is Moment) mark = mark.missed()
        misses += answer
    }

    fun wrong(answer: Target): Boolean = answer in misses

    /** Who hears nothing lands where the newest words began. Who may hear stays where he stopped it: that may be what he wanted. */
    private fun rest() {
        val began = meant()
        audio?.pause()
        stop = began?.let { reel.placeMs to it }
        if (by == By.WORDS && began != null) seek(began)
    }

    /** The beginning of the words that a mark means now, or a mark right after the pause that nobody has touched since. */
    private fun meant(): Long? =
        when {
            by == By.EAR -> null
            audio?.now == BenchRun.RUNS -> caught.began(reel.placeMs)
            else -> stop?.takeIf { it.first == reel.placeMs }?.second
        }

    private fun endRound() {
        mark = mark.copy(round = false)
        audio?.pause()
        audio?.round(null)
        stand()
    }

    private fun stand() {
        seek(mark.pinMs ?: return)
    }

    private fun seek(toMs: Long) {
        reel.jump(toMs)
        audio?.seek(toMs)
    }

    /** A finger that leaves the second of the round is looking for something else. */
    private fun under(ms: Long) {
        audio?.under(ms)
        if (!mark.round || ms in (mark.span(bench.lengthMs) ?: return)) return
        mark = mark.copy(round = false)
        audio?.round(null)
    }
}

private const val SWAY_MS = 1_200

/** A place, three levels and a turn. */
private const val LEFT = 5

/** Of a hundred. The ear is free of the voice only at half. */
private const val SWAY = 25f
