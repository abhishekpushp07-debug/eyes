package studio.surfaces.bench

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import studio.script.model.story.SoundBench
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.plugin.VoiceTarget
import kotlin.math.abs

/** A voice note in its chat, played there by the player of the chat. */
@Stable
internal class PlayingNote(
    val target: VoiceTarget,
    private val slot: AudioSlot,
    now: VoicePlayback,
) {
    var status: VoicePlayback by mutableStateOf(now)
        private set
    private var last = START

    /** A phone that is just being locked says 0. The strip must not run back for that. */
    val placeMs: Long get() =
        slot
            .positionMs(target)
            .also {
                if (it >
                    START
                ) {
                    last = it
                }
            }.let { if (it > START) it else last }

    suspend fun watch(): Unit = slot.updates(target).collect { status = it }

    fun stop() {
        if (status.playing) slot.toggle(target, status.rate)
    }

    /** What was found on the bench goes back into the chat: the place, and the sound if it [runs]. */
    fun back(
        atMs: Long,
        runs: Boolean,
    ) {
        if (status.playing) return
        val known = status.selected
        if (known) slot.seek(target, atMs)
        if (runs) slot.toggle(target, status.rate)
        if (runs && !known) slot.seek(target, atMs)
    }
}

/**
 * The sound of a bench whose [note] is already playing. The note goes on until its layers run beside it, unheard and at the same
 * place. Then they take over, so that the ear hears neither a hole nor a jump nor two voices, and nobody waits for a decoder.
 * Whoever puts a finger on the strip has the layers at once.
 */
internal class Handover(
    private val note: PlayingNote,
    private val layers: BenchAudio,
) : BenchAudio by layers {
    private val done = MutableStateFlow(false)
    override val run: Flow<BenchRun> = combine(done, layers.run, ::says).distinctUntilChanged()
    override val now: BenchRun get() = says(done.value, layers.now)
    override val placeMs: Long get() = if (done.value) layers.placeMs else note.placeMs

    private fun says(
        done: Boolean,
        layers: BenchRun,
    ) = if (done || layers == BenchRun.BROKEN) layers else BenchRun.RUNS

    /** Runs until the layers have taken over. How long they need from an order to the ear shows only when they do it. */
    suspend fun meet() {
        var ahead = AHEAD_MS
        var tries = FIRST
        while (waits()) {
            val apart = apart(ahead) ?: continue
            if (abs(apart) <= CLOSE_MS || ++tries == TRIES) return play()
            ahead -= apart
        }
        if (!done.value) pause()
    }

    /** Starts the layers [aheadMs] before the ear and says how far off they are once they run. Null when they did not come. */
    private suspend fun apart(aheadMs: Long): Long? {
        val at = (note.placeMs + aheadMs).let { it - it % SoundBench.FRAME_MS }
        layers.shadow(at)
        while (waits() && layers.placeMs <= at && note.placeMs < at + PATIENCE_MS) withFrameNanos { }
        return (layers.placeMs - note.placeMs).takeIf { waits() && layers.placeMs > at }
    }

    private fun waits() = !done.value && note.status.playing && layers.now != BenchRun.BROKEN

    /** The layers ask for the one voice of the title, and that silences the note. */
    override fun play() {
        layers.play()
        done.value = true
    }

    override fun pause() {
        if (!done.value) {
            val at = note.placeMs
            note.stop()
            layers.seek(at)
        }
        layers.pause()
        done.value = true
    }

    override fun seek(toMs: Long) {
        if (!done.value) play()
        layers.seek(toMs)
    }

    override fun under(atMs: Long) {
        if (!done.value) play()
        layers.under(atMs)
    }

    private companion object {
        /** A guess for the first try: a piece, the way to the ear and what a phone adds. */
        const val AHEAD_MS = 160L

        /** A decoder that has not come so far is asked again further on. Enough for a slow way to the ear at twice the pace. */
        const val PATIENCE_MS = 1_000L

        /** Nobody hears that a word comes so much sooner or later. */
        const val CLOSE_MS = 25L
        const val TRIES = 4
    }
}
