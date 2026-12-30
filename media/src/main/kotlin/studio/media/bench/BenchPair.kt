package studio.media.bench

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.media.audio.SILENT

/** Brings a [PairTape] to the ear. Called on the thread of the player, and calls back on it. */
internal interface PairTransport : AutoCloseable {
    /** Orders may come before. [onHeard] tells which of the rooms the ear has now, null for none. */
    fun start(
        onHeard: (Int?) -> Unit,
        onFail: () -> Unit,
    )

    fun order(next: PairOrder)

    /** At once, and [SILENT] until it is first called. */
    fun volume(gain: Float)
}

/**
 * Hear one room, then the other: 2 s of this recording from its place, 2 s of the other from its place, and again until it is
 * stopped. Only their rooms, equally loud. The first sound takes the speech slot, one for both, and [close] gives it back. When
 * no sound may leave it runs all the same, so that the picture shows the turns. Call it on one thread, the main one.
 */
public class BenchPair internal constructor(
    private val lease: SpeechLease,
    private val create: (here: BenchSound, other: BenchSound) -> PairTransport,
) : AutoCloseable {
    private val changes = MutableStateFlow<Int?>(null)

    /** 0 while the ear has this recording, 1 for the other one, null while nothing plays or nothing can. */
    public val heard: StateFlow<Int?> = changes.asStateFlow()
    private val fails = MutableStateFlow(false)

    /** This phone cannot play one of the two files. It stays so until others are opened. */
    public val broken: StateFlow<Boolean> = fails.asStateFlow()
    private val silent = MutableStateFlow(false)

    /** The last [play] found no sound to be allowed, as [BenchState.mute]. */
    public val mute: StateFlow<Boolean> = silent.asStateFlow()
    private var transport: PairTransport? = null
    private var speech: AutoCloseable? = null
    private var want = PairOrder()

    /** A recording without a room cannot be compared: then nothing plays. */
    public fun open(
        here: BenchSound,
        hereMs: Long,
        other: BenchSound,
        otherMs: Long,
    ) {
        close()
        fails.value = false
        if (listOf(here, other).any { it.sides.getOrNull(ROOM) == null }) return
        val mine = create(here, other)
        transport = mine
        order(PairOrder(hereMs = hereMs, otherMs = otherMs))
        mine.start(
            onHeard = { if (transport === mine && want.run) changes.value = it },
            onFail = {
                if (transport === mine) {
                    close()
                    fails.value = true
                }
            },
        )
    }

    public fun play() {
        val mine = transport ?: return
        if (want.run) return
        speech = speech ?: lease(::silenced, mine::volume)
        silent.value = speech == null
        order(want.copy(run = true, turn = want.turn.inc()))
    }

    /** The two places stay. */
    public fun stop() {
        order(want.copy(run = false))
        changes.value = null
    }

    /** A voice would be heard again, as [BenchPlayer.regained]. */
    public fun regained() {
        if (!silent.value) return
        silent.value = false
        stop()
    }

    /** For a page that is no longer seen, as [BenchPlayer.rest]. */
    public fun rest(): Unit = stop()

    /** A finger has moved one of them. If the ear has that one it goes along at once, and the turn does not get longer. */
    public fun move(
        hereMs: Long,
        otherMs: Long,
    ): Unit = order(want.copy(hereMs = hereMs, otherMs = otherMs))

    override fun close() {
        stop()
        transport?.close()
        transport = null
        speech?.close()
        speech = null
        silent.value = false
    }

    /** A call, a lock, a pulled plug, or another voice. */
    private fun silenced() {
        speech = null
        transport?.volume(SILENT)
        stop()
    }

    private fun order(next: PairOrder) {
        want = next
        transport?.order(next)
    }

    internal companion object {
        /** The channel that every layered file keeps for its room. */
        const val ROOM = 2
    }
}
