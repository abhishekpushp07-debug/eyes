package studio.media.bench

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.media.audio.ClipPhase
import studio.media.audio.SILENT

/**
 * What the keys of the bench show. After [ClipPhase.ERROR] the place still follows the finger, for the pictures and the words.
 * [mute]: no sound may leave, since a plug was pulled or a call goes on. It runs all the same, and whoever shows it has to say so.
 */
public data class BenchState(
    val phase: ClipPhase = ClipPhase.IDLE,
    val slow: Boolean = false,
    val round: LongRange? = null,
    val mute: Boolean = false,
)

/** Takes the one speech slot of the title, as `TitleSound.lease` does: null while nothing may speak, `silence` when it is lost. */
internal typealias SpeechLease = (silence: () -> Unit, volume: (Float) -> Unit) -> AutoCloseable?

/**
 * One recording on the bench. The first sound takes the speech slot and [close] gives it back. When no sound may leave it runs
 * all the same: who hears nothing sees the same second under the line. Call it on one thread, the main one.
 */
public class BenchPlayer internal constructor(
    private val lease: SpeechLease,
    private val create: (BenchSound) -> BenchTransport,
) : AutoCloseable {
    private val changes = MutableStateFlow(BenchState())
    public val state: StateFlow<BenchState> = changes.asStateFlow()
    private var transport: BenchTransport? = null
    private var speech: AutoCloseable? = null
    private var sound: BenchSound? = null
    private var want = BenchOrder()
    private var levels = IntArray(NOTHING)
    private var turn = NOTHING
    private var mute = false

    /** Read it while drawing. It is where the ear is, or the finger. */
    public val positionMs: Long
        get() = want.under ?: transport?.positionMs ?: want.jump.toMs

    public fun open(
        sound: BenchSound,
        atMs: Long = START,
    ) {
        close()
        this.sound = sound
        val mine = create(sound)
        transport = mine
        mix(levels, turn)
        order(jumped(atMs), ClipPhase.PAUSED)
        mine.start(
            onEnd = { if (transport === mine && it === want) order(it.copy(run = false), ClipPhase.ENDED) },
            onFail = { if (transport === mine) fail() },
        )
    }

    public fun play() {
        if (state.value.phase !in listOf(ClipPhase.PAUSED, ClipPhase.ENDED)) return
        speak()
        val done = want.round == null && positionMs >= (sound?.lengthMs ?: START)
        order((if (done) jumped(START) else want).copy(run = true), ClipPhase.PLAYING)
    }

    public fun pause() {
        if (want.run) order(want.copy(run = false), ClipPhase.PAUSED)
    }

    /**
     * Runs from [atMs] on beside another voice, and nobody hears it: it has not asked for the slot. [play] takes the slot and
     * goes on where it then is, so that the ear hears no hole between the two.
     */
    public fun shadow(atMs: Long) {
        if (sound != null && speech == null) order(jumped(atMs).copy(run = true), ClipPhase.PAUSED)
    }

    /** Lands on the 20 ms that [toMs] lies in. */
    public fun seek(toMs: Long) {
        if (sound != null) order(jumped(toMs), awake())
    }

    /** Half speed at the same pitch. */
    public fun slow(on: Boolean) {
        if (sound != null) order(want.copy(slow = on))
    }

    /** Goes round and round in [span], or no longer when it is null. A round lasts at least [SHORTEST_MS]. */
    public fun round(span: LongRange?) {
        val length = sound?.lengthMs ?: return
        val from = span?.first?.coerceIn(START, maxOf(START, length - SHORTEST_MS))
        val inside = from?.let { it until span.last.inc().coerceIn(it + SHORTEST_MS, maxOf(it + SHORTEST_MS, length)) }
        order(want.copy(round = inside), if (inside == null) state.value.phase else awake())
    }

    /** The finger holds the strip and [atMs] lies under the line: what is there sounds as long as the finger moves. */
    public fun drag(atMs: Long) {
        if (sound == null) return
        if (want.under == null) speak()
        order(want.copy(under = inside(atMs)), awake())
    }

    /** The finger lets go. What was playing plays on from here. */
    public fun drop() {
        want.under?.let { order(jumped(it)) }
    }

    /** [levels] from 0 to 100 for each channel of the file, [turn] of the head from -100, left, to 100, right. */
    public fun mix(
        levels: IntArray,
        turn: Int,
    ) {
        this.levels = levels
        this.turn = turn
        if (levels.size == sound?.sides?.size) transport?.mix(levels, turn)
    }

    override fun close() {
        release()
        sound = null
        order(BenchOrder(), ClipPhase.IDLE)
    }

    private fun fail() {
        val at = positionMs
        release()
        order(jumped(at).copy(run = false), ClipPhase.ERROR)
    }

    private fun release() {
        transport?.close()
        transport = null
        speech?.close()
        speech = null
        mute = false
    }

    /** Asked again whenever a sound begins without the slot: after a call, or when the voices are turned on. */
    private fun speak() {
        if (transport == null) return
        speech = speech ?: lease(::silenced) { transport?.volume(it) }
        mute = speech == null
    }

    /** A call, a lock, a pulled plug, or another voice. */
    private fun silenced() {
        speech = null
        transport?.volume(SILENT)
        rest()
    }

    /**
     * The plug is back, the call is over: a voice would be heard again. A strip that runs in silence stops and no longer says
     * that it is mute. So the next press is Play, and nothing bursts into a quiet room. Never under a finger.
     */
    public fun regained() {
        if (!mute || want.under != null) return
        mute = false
        order(want.copy(run = false), if (want.run) ClipPhase.PAUSED else state.value.phase)
    }

    /** For a page that is no longer seen: stops, also under a finger. The place stays. */
    public fun rest() {
        drop()
        pause()
    }

    private fun inside(ms: Long): Long = ms.coerceIn(START, sound?.lengthMs ?: START)

    private fun jumped(toMs: Long) = want.copy(under = null, jump = BenchJump(want.jump.turn.inc(), inside(toMs)))

    /** Any other place than the end is not the end. */
    private fun awake() = state.value.phase.let { if (it == ClipPhase.ENDED) ClipPhase.PAUSED else it }

    private fun order(
        next: BenchOrder,
        phase: ClipPhase = state.value.phase,
    ) {
        want = next
        transport?.order(next)
        changes.value = BenchState(phase, next.slow, next.round, mute)
    }

    private companion object {
        const val NOTHING = 0
        const val START = 0L
        const val SHORTEST_MS = 200L
    }
}
