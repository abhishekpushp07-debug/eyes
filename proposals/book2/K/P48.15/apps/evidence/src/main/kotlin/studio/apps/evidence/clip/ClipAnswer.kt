package studio.apps.evidence.clip

import studio.apps.evidence.clip.ClipViewer.Companion.POSTER
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target

internal enum class ClipForm { MOMENT, STRETCH, REGION }

internal data class Ring(val x: Float, val y: Float, val region: RegionId)

// One fresh identity per edit. The shared bar alone owns confirmation and dispatch.
internal class ClipPreview(val target: Target)

// Retain for one question, form, clip and content revision. Only the current viewer may drive it.
internal class ClipAnswer(
    private val clip: ClipRef,
    val form: ClipForm,
    private val cancelConfirmation: () -> Unit,
) {
    private var frame = POSTER
    private val strip = FilmStrip(clip)
    private var saved = StretchHandles()
    private var dragging: Handle? = null

    var ring: Ring? = null
        private set
    var preview: ClipPreview? = null
        private set
    val handles: StretchHandles
        get() = dragging?.let { saved.set(it, strip.drawLine(frame)) } ?: saved

    // Use the presented timeline frame, never a seek request, still index or time label.
    fun present(displayed: Int, state: PlaybackState) {
        val stopped = when (state) {
            PlaybackState.Ready -> displayed == 0
            is PlaybackState.Paused -> displayed == state.frame
            PlaybackState.Ended -> displayed == clip.frameCount - 1
            PlaybackState.Playing, PlaybackState.Opening, is PlaybackState.Failed -> false
        }
        val next = if (stopped && displayed in 0 until clip.frameCount) displayed else POSTER
        if (frame == next) return
        frame = next
        ring = null
        cancel()
    }

    fun leave() = present(POSTER, PlaybackState.Opening)

    // Pass normalized picture coordinates and a hit test independent of the answer options.
    fun touch(x: Float, y: Float, hit: (Int, Float, Float) -> RegionId?) {
        if (frame == POSTER || form != ClipForm.REGION) return
        ring = if (x in 0f..1f && y in 0f..1f) {
            hit(frame, x, y)?.takeIf { it.value.isNotBlank() }?.let { Ring(x, y, it) }
        } else null
        refresh()
    }

    fun mark(handle: Handle) {
        if (frame == POSTER || form != ClipForm.STRETCH) return
        saved = saved.set(handle, frame)
        cancel()
    }

    fun drag(handle: Handle, x: Float, width: Float) {
        if (frame == POSTER || form != ClipForm.STRETCH) return
        if (!x.isFinite() || !width.isFinite() || width <= 0f) return cancel()
        if (dragging != handle) {
            dragging = handle
            preview = null
            cancelConfirmation()
        }
        strip.drag(x, width)
    }

    fun lift() {
        val handle = dragging ?: return
        strip.lift { saved = saved.set(handle, it) }
        cancel()
    }

    // Give the playback owner only the inclusive range. Wait for a new presentation afterward.
    fun playSelection(play: (IntRange) -> Unit) {
        if (preview?.target !is Stretch) return
        val range = saved.range() ?: return
        leave()
        play(range)
    }

    fun cancel() {
        strip.cancel()
        dragging = null
        refresh()
    }

    // Only the shared bar calls this after its gesture and question checks succeed.
    fun confirmed(shown: ClipPreview, send: (Target) -> Boolean): Boolean =
        preview === shown && send(shown.target)

    private fun refresh() {
        preview = null
        cancelConfirmation()
        if (frame == POSTER) return
        val target = when (form) {
            ClipForm.MOMENT -> Moment(clip.assetId, frame)
            ClipForm.STRETCH -> saved.range()?.let { Stretch(clip.assetId, it.first, it.last) }
            ClipForm.REGION -> ring?.let { RegionAt(clip.assetId, frame, it.region) }
        }
        preview = target?.let(::ClipPreview)
    }
}
