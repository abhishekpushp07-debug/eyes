package studio.media.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class Bed(
    val id: String,
    val loopStartMs: Long,
    val loopEndMs: Long,
    val overlapMs: Long = DEFAULT_OVERLAP_MS,
) {
    val valid: Boolean
        get() =
            loopStartMs >= ZERO && loopEndMs > loopStartMs && overlapMs > ZERO &&
                overlapMs <= (loopEndMs - loopStartMs) / TWO

    private companion object {
        const val DEFAULT_OVERLAP_MS = 2000L
        const val ZERO = 0L
        const val TWO = 2
    }
}

internal interface BedTrack {
    val positionMs: Long
    var volume: Float

    fun start(
        bed: Bed,
        atMs: Long,
    )

    fun stop()

    fun release()
}

/** Advance on the player's monotonic playback clock, excluding paused time. */
internal class BedPlayer(
    private val create: () -> BedTrack,
) {
    private data class Change(
        val bed: Bed?,
        val duration: Long,
    )

    private data class Fade(
        val request: Change,
        val start: Long,
    )

    private var current: Bed? = null
    private var live: BedTrack? = null
    private var other: BedTrack? = null
    private var fade: Fade? = null
    private var waiting: Change? = null
    private var quietSince: Long? = null

    fun change(
        bed: Bed?,
        fadeMs: Long,
        nowMs: Long,
    ) {
        if (bed != null && !bed.valid) return
        if (bed == null && fadeMs <= ZERO) {
            silence(nowMs)
            return
        }
        tick(nowMs)
        val next = Change(bed, fadeMs.coerceAtLeast(ZERO))
        if (fade != null) {
            waiting = next
        } else if (bed != current) {
            begin(next, nowMs, ZERO)
        }
    }

    private fun begin(
        next: Change,
        nowMs: Long,
        offsetMs: Long,
    ) {
        val bed = next.bed
        if (bed != null) {
            quietSince = null
            val track = other ?: create().also { other = it }
            track.volume = SILENT
            track.start(bed, offsetMs)
        }
        fade = Fade(next, nowMs)
        cross(nowMs)
    }

    fun tick(nowMs: Long) {
        val idle = quietSince
        if (idle != null && nowMs - idle >= RELEASE_MS) release()
        if (fade != null) {
            cross(nowMs)
            return
        }
        val bed = current ?: return
        val elapsed = (live?.positionMs ?: return) - (bed.loopEndMs - bed.overlapMs)
        if (elapsed >= ZERO) {
            val late = elapsed.coerceAtMost(bed.overlapMs)
            begin(Change(bed, bed.overlapMs), nowMs - late, bed.loopStartMs + late)
            cross(nowMs)
        }
    }

    private fun cross(nowMs: Long) {
        val transition = fade ?: return
        val duration = transition.request.duration
        val elapsed = (nowMs - transition.start).coerceAtLeast(ZERO)
        if (elapsed < duration) {
            val angle = elapsed.toDouble() / duration * HALF_PI
            if (current != null) live?.volume = cos(angle).toFloat()
            if (transition.request.bed != null) other?.volume = sin(angle).toFloat()
            return
        }
        val next = transition.request.bed
        val queued = waiting
        waiting = null
        fade = null
        if (next == null) {
            silence(nowMs)
        } else {
            val outgoing = live
            outgoing?.volume = SILENT
            outgoing?.stop()
            live = other
            live?.volume = UNITY
            other = outgoing
            current = next
        }
        if (queued != null && queued.bed != current) begin(queued, nowMs, ZERO)
    }

    private fun silence(nowMs: Long) {
        for (track in listOfNotNull(live, other)) {
            track.volume = SILENT
            track.stop()
        }
        current = null
        fade = null
        waiting = null
        if (quietSince == null) quietSince = nowMs
    }

    fun release() {
        live?.release()
        other?.release()
        live = null
        other = null
        fade = null
        waiting = null
        current = null
        quietSince = null
    }

    private companion object {
        const val RELEASE_MS = 30_000L
        const val ZERO = 0L
        const val HALF_PI = PI / 2.0
    }
}
