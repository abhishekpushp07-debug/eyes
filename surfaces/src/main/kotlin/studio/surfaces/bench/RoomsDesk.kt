package studio.surfaces.bench

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import kotlin.math.abs

/** Two rooms in turn, as the bench needs their sound. Main thread only. */
public interface RoomTurns : AutoCloseable {
    /** 0 while the ear has the first one, 1 for the second, null while nothing plays. */
    public val heard: Flow<Int?>

    /** This phone cannot play them. Pictures and words go on under the finger. */
    public val broken: Flow<Boolean>

    /** They run and nobody can hear them, as [BenchAudio.mute]. */
    public val mute: Flow<Boolean>

    public fun play()

    public fun stop()

    /** Where a finger has moved the two places. */
    public fun move(
        hereMs: Long,
        otherMs: Long,
    )
}

/** Opens the rooms of two recordings, each at its place. The one who opened them closes them. */
public fun interface RoomSounds {
    public fun open(
        here: SoundBench,
        hereMs: Long,
        other: SoundBench,
        otherMs: Long,
    ): RoomTurns
}

/**
 * A recording that is laid against others. The places are not those of the benches: there a recording opens where its player left
 * it, and here two rooms must meet at the line with picture on both sides. Places and choice stay as long as the episode is played.
 */
@Stable
internal class RoomsDesk(
    val here: BenchDesk,
) {
    private var chosen: AssetId? by mutableStateOf(null)
    var heard: Heard? by mutableStateOf(null)
        private set
    var broken: Boolean by mutableStateOf(false)
        private set
    var mute: Boolean by mutableStateOf(false)
        private set
    private val reels = mutableMapOf<AssetId, Reel>()
    private var turns: RoomTurns? = null
    private var goesOn = false

    /** The place of one of them on this page, the same whichever it lies beside. */
    fun reel(of: BenchDesk): Reel =
        reels.getOrPut(of.bench.note) { Reel(of.bench.meetsAt(), within = of.bench.meets()) }

    /** Where there is only one other recording there is nothing to choose. */
    fun other(others: List<BenchDesk>): BenchDesk? =
        others.firstOrNull { it.bench.note == chosen } ?: others.singleOrNull()

    /** Whoever listens to the turns goes on listening, now to the new one. */
    fun choose(other: BenchDesk) {
        if (other.bench.note == chosen) return
        goesOn = heard != null
        chosen = other.bench.note
    }

    fun press() {
        if (heard == null) turns?.play() else turns?.stop()
    }

    /** Runs as long as these two lie beside each other. */
    suspend fun run(
        sounds: RoomSounds,
        other: BenchDesk,
    ) {
        val (left, right) = reel(here) to reel(other)
        val mine = sounds.open(here.bench, left.placeMs, other.bench, right.placeMs)
        turns = mine
        try {
            coroutineScope {
                launch {
                    snapshotFlow { left.placeMs to right.placeMs }.collect { (a, b) ->
                        mine.move(a, b)
                    }
                }
                launch { mine.broken.collect { broken = it } }
                launch { mine.mute.collect { mute = it } }
                if (goesOn) mine.play()
                goesOn = false
                mine.heard.collect { heard = it?.let(Heard.entries::getOrNull) }
            }
        } finally {
            turns = null
            heard = null
            broken = false
            mute = false
            mine.close()
        }
    }

    /** It was an answer once and was wrong. It may still be heard, and nothing forbids to say it again. */
    fun wrong(other: BenchDesk): Boolean = here.wrong(Target.File(other.bench.note))
}

/** Where a room may lie at the line: so far from both ends that its half is full and a whole turn of it can be heard. */
internal fun SoundBench.meets(): LongRange = minOf(HALF_MS, lengthMs / ENDS).let { it..lengthMs - it }

/** Where the room has words and no voice is near for the longest time. Among equals the one in the middle, free to both sides. */
internal fun SoundBench.meetsAt(): Long {
    val rooms = marks.filter { layer(it)?.kind == LayerKind.ROOM }
    val voices = marks.filter { layer(it)?.kind == LayerKind.VOICE }

    fun quiet(at: Long) = voices.minOfOrNull { maxOf(it.fromMs - at, at - it.toMs, START) } ?: START
    val places = (meets() step GRAIN_MS).toList()
    return places
        .filter { at -> rooms.any { it.during(at) } }
        .ifEmpty { places }
        .maxWith(compareBy(::quiet, { -abs(it - lengthMs / MIDDLE) }))
}

/** As much as stands in half the width of a phone, and twice as long as a turn. */
private const val HALF_MS = 4_000L
private const val ENDS = 3
private const val MIDDLE = 2
private const val GRAIN_MS = 100L
