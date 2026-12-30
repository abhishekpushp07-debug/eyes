package studio.media.audio

import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import studio.kernel.AssetId
import studio.media.call.VoiceOwner
import studio.media.call.VoicePath
import studio.script.model.ir.SpokenMarks

public enum class SpokenResult { Shown, Played, Cut }

/** Sample on draw in the player thread. */
public interface FloatState {
    public val floatValue: Float
}

/** Proposed clip bus operations. Opening selects a file silently and returns its duration in ms. */
internal interface LineClips {
    val positionMs: Long
    fun open(asset: AssetId): Int?

    // Seek before output, stop at the exclusive end and fade inside the span. Return false only before queueing.
    // Arm drained before any output. Report true for natural completion, false for interruption, only after silence.
    fun play(fromMs: Int, untilMs: Int, fadeMs: Int, drained: (finished: Boolean) -> Unit): Boolean

    // After a lost stop reply, reconfirm even an inline drain on the same play after cut unwinds.
    // Throw CutRejected only when the stop was definitely refused before changing output.
    class CutRejected : Exception()
    fun cut(fadeMs: Int)
}

/** One instance shared by all directors. Serialize operations and callbacks on the player thread. */
public class SpokenLinePlayer internal constructor(
    private val clips: LineClips,
    private val path: VoicePath,
) {
    private class Line(val owner: VoiceOwner, val from: Int) {
        var until = from
        var sampleRevision = 0L
        var started = false
        var cutting = false
        var inCut = false
        var afterCut: (() -> Unit)? = null
        var drained = false
    }

    private var active: Line? = null
    private var opened: AssetId? = null
    private var duration = 0
    private var last = 0f

    public val fraction: FloatState = object : FloatState {
        override val floatValue: Float
            get() {
                val line = active ?: return last
                if (!line.started || line.cutting || line.drained) return last
                // The clip can synchronously cut this line or deliver a newer frame during this read.
                val revision = line.sampleRevision
                val position = try {
                    clips.positionMs.coerceIn(line.from.toLong(), line.until.toLong())
                } catch (_: Exception) {
                    return last
                }
                if (line === active && !line.cutting && !line.drained && revision == line.sampleRevision) {
                    last = (position - line.from).toFloat() / (line.until - line.from)
                    line.sampleRevision++
                }
                return last
            }
    }

    public suspend fun speak(marks: SpokenMarks, index: Int, owner: VoiceOwner): SpokenResult =
        play(marks, index, owner, null)

    /** Borrow only this focus interval. A paused or replaced listener can still hold the same grant. */
    public suspend fun speakCall(
        marks: SpokenMarks,
        index: Int,
        owner: VoiceOwner,
        listening: () -> Boolean,
    ): SpokenResult = play(marks, index, owner, listening)

    private suspend fun play(
        marks: SpokenMarks,
        index: Int,
        owner: VoiceOwner,
        listening: (() -> Boolean)?,
    ): SpokenResult {
        val from = marks.startsMs.getOrNull(index) ?: return SpokenResult.Shown
        if (active != null || from < 0) return SpokenResult.Shown
        val next = marks.startsMs.getOrNull(index + 1)
        // A connected call owns the grant across its lines. Leave its release to the call director.
        val borrowed = path.current.value === owner
        if (listening != null && (!borrowed || owner.kind != VoiceOwner.Kind.CALL)) return SpokenResult.Shown
        val line = Line(owner, from)
        active = line
        val acquired = !borrowed && path.acquire(owner)
        fun authorized(): Boolean = try {
            // A retired writer may already be gone. A live lookup can itself replace the grant.
            path.current.value === owner && listening?.invoke() != false && path.current.value === owner
        } catch (_: Exception) {
            false
        }
        fun current() = authorized() && !line.cutting
        try {
            if (!borrowed && !acquired || !current()) return SpokenResult.Shown
            if (opened != marks.asset) {
                opened = null
                duration = try {
                    clips.open(marks.asset)?.takeIf { it > 0 } ?: return SpokenResult.Shown
                } catch (_: Exception) {
                    return SpokenResult.Shown
                }
                opened = marks.asset
            }
            line.until = next ?: duration
            if (line.until <= from || line.until > duration) return SpokenResult.Shown
            // Even a cache hit can outlive the director snapshot read during admission.
            if (!current()) return SpokenResult.Shown
            last = 0f
            line.started = true
            return suspendCoroutine { continuation ->
                fun finish(result: SpokenResult) {
                    if (line.drained) return
                    if (line.inCut) {
                        if (line.afterCut == null) line.afterCut = { finish(result) }
                        return
                    }
                    line.drained = true
                    // A deferred natural drain may now belong to a retired listener on the same grant.
                    val outcome = if (result == SpokenResult.Played && !authorized()) {
                        SpokenResult.Cut
                    } else result
                    last = if (outcome == SpokenResult.Played) 1f else 0f
                    continuation.resume(outcome)
                }
                try {
                    val accepted = clips.play(from, line.until, minOf(FADE_MS, line.until - from)) { finished ->
                        finish(if (finished) SpokenResult.Played else SpokenResult.Cut)
                    }
                    // Queueing can synchronously retire the grant or renew a listener on the same grant.
                    if (!accepted) finish(SpokenResult.Shown)
                    else if (!line.drained && !line.cutting && !authorized()) cut(owner)
                } catch (_: Exception) {
                    // The bus may have queued samples. Only its original callback can confirm silence.
                    if (!line.drained) cut(owner)
                }
            }
        } finally {
            active = null
            if (acquired) path.release(owner)
        }
    }

    public fun cut() {
        active?.let { cut(it.owner) }
    }

    public fun cut(owner: VoiceOwner) {
        val line = active ?: return
        if (line.owner !== owner || line.drained || line.cutting) return
        line.cutting = true
        if (!line.started) return
        line.inCut = true
        val confirmed = try {
            clips.cut(FADE_MS)
            line.afterCut
        } catch (_: LineClips.CutRejected) {
            line.cutting = false
            line.afterCut
        } catch (_: Exception) {
            // An inline drain cannot confirm silence after a lost stop reply.
            null
        } finally {
            line.inCut = false
            line.afterCut = null
        }
        confirmed?.invoke()
    }

    private companion object {
        const val FADE_MS = 30
    }
}
