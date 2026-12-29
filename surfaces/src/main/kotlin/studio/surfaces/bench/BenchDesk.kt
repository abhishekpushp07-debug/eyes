package studio.surfaces.bench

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
 * answer, another app or a locked phone change none of them. The sound comes and goes with the screen.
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

    /** The screen says so: not a sound reaches this player, and the words stand for all of it. */
    var byWords = false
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
                reel.stand()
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

    /** Picture and sound follow the thumb in the same frame. */
    fun set(next: Hands) {
        hands = next
        audio?.hear(next.mix())
    }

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
        rest()
        mark = mark.set(reel.placeMs, bench.lengthMs)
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

    private fun rest() {
        val began = meant()
        audio?.pause()
        if (began != null) seek(began)
    }

    /** Whoever goes by words can only read them once their sound has begun, and a press on time comes late. It means that beginning. */
    private fun meant(): Long? = if (byWords && audio?.now == BenchRun.RUNS) caught.began(reel.placeMs) else null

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
