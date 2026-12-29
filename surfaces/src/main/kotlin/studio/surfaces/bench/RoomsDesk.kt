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
import studio.script.model.story.SoundBench

/** Two rooms in turn, as the bench needs their sound. Main thread only. */
public interface RoomTurns : AutoCloseable {
    /** 0 while the ear has the first one, 1 for the second, null while nothing plays. */
    public val heard: Flow<Int?>

    /** This phone cannot play them. Pictures and words go on under the finger. */
    public val broken: Flow<Boolean>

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
 * A recording that is laid against others. The places are those of the benches themselves, so whoever has found a quiet second
 * in a recording before has it here again. The choice and what was wrong stay as long as they do.
 */
@Stable
internal class RoomsDesk(
    val here: BenchDesk,
) {
    private var chosen: AssetId? by mutableStateOf(null)
    private var wrong: Set<AssetId> by mutableStateOf(emptySet())
    var heard: Heard? by mutableStateOf(null)
        private set
    var broken: Boolean by mutableStateOf(false)
        private set
    private var turns: RoomTurns? = null
    private var goesOn = false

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
        val mine = sounds.open(here.bench, here.reel.placeMs, other.bench, other.reel.placeMs)
        turns = mine
        try {
            coroutineScope {
                launch {
                    snapshotFlow { here.reel.placeMs to other.reel.placeMs }.collect { (a, b) ->
                        mine.move(a, b)
                    }
                }
                launch { mine.broken.collect { broken = it } }
                if (goesOn) mine.play()
                goesOn = false
                mine.heard.collect { heard = it?.let(Heard.entries::getOrNull) }
            }
        } finally {
            turns = null
            heard = null
            broken = false
            mine.close()
        }
    }

    fun missed(answer: Target) {
        if (answer is Target.File) wrong = wrong + answer.id
    }

    /** It was an answer once and was wrong. It may still be heard, and nothing forbids to say it again. */
    fun wrong(other: BenchDesk): Boolean = other.bench.note in wrong
}
