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

// Keep this owner across visits to one question, form, clip and content revision on the UI thread.
internal class ClipQuestion(private val clip: ClipRef, private val form: ClipForm) {
    private var current: ClipAnswer? = null

    fun enter(cancelConfirmation: () -> Unit): ClipAnswer {
        val previous = current
        val next = ClipAnswer(clip, form, previous?.committed ?: StretchHandles(), cancelConfirmation)
        current = next
        previous?.retire()
        return next
    }
}

// Bind callbacks to one visit. A late event must never look up the new visit.
internal class ClipAnswer(
    private val clip: ClipRef,
    val form: ClipForm,
    initial: StretchHandles,
    private var cancelConfirmation: () -> Unit,
) {
    constructor(clip: ClipRef, form: ClipForm, cancelConfirmation: () -> Unit) :
        this(clip, form, StretchHandles(), cancelConfirmation)

    private var frame = POSTER
    private var revision = 0L
    private val strip = FilmStrip(clip)
    private var saved = initial
    internal val committed: StretchHandles get() = saved
    private var dragging: Handle? = null

    // A replacement can retire this visit inside the call that is building its controls.
    internal var retired = false
        private set
    var ring: Ring? = null
        private set
    var preview: ClipPreview? = null
        private set
    val handles: StretchHandles
        get() = dragging?.let { saved.set(it, strip.drawLine(frame)) } ?: saved

    // Use the presented timeline frame, never a seek request, still index or time label.
    fun present(displayed: Int, state: PlaybackState) {
        if (retired) return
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

    fun retire() {
        if (retired) return
        retired = true
        frame = POSTER
        ring = null
        preview = null
        dragging = null
        strip.cancel()
        val cancel = cancelConfirmation
        cancelConfirmation = {}
        cancel()
    }

    fun leave() {
        if (retired) return
        // A cover can withdraw a pending play while its first leave is still cancelling the bar.
        if (frame == POSTER) revision++ else present(POSTER, PlaybackState.Opening)
    }

    // Pass normalized picture coordinates and a hit test independent of the answer options.
    fun touch(x: Float, y: Float, hit: (Int, Float, Float) -> RegionId?) {
        if (frame == POSTER || form != ClipForm.REGION) return
        val request = revision
        val selected = if (x in 0f..1f && y in 0f..1f) {
            hit(frame, x, y)?.takeIf { it.value.isNotBlank() }?.let { Ring(x, y, it) }
        } else null
        // A newer touch or a leave and return can keep the same frame number.
        if (retired || revision != request) return
        ring = selected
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
        // Cancellation can redraw the handles or start another edit before it returns.
        strip.drag(x, width)
        if (dragging != handle) {
            dragging = handle
            revision++
            preview = null
            cancelConfirmation()
        }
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
        // Leave owns one refresh. A newer presentation can itself leave during cancellation.
        val departure = revision + 1
        leave()
        if (!retired && revision == departure) play(range)
    }

    fun cancel() {
        if (retired) return
        strip.cancel()
        dragging = null
        refresh()
    }

    // Only the shared bar calls this after its gesture and question checks succeed.
    fun confirmed(shown: ClipPreview, send: (Target) -> Boolean): Boolean =
        preview === shown && send(shown.target)

    private fun refresh() {
        val request = ++revision
        preview = null
        cancelConfirmation()
        // Cancellation can present the same frame again with a new confirmation.
        if (revision != request || frame == POSTER) return
        val target = when (form) {
            ClipForm.MOMENT -> Moment(clip.assetId, frame)
            ClipForm.STRETCH -> saved.range()?.let { Stretch(clip.assetId, it.first, it.last) }
            ClipForm.REGION -> ring?.let { RegionAt(clip.assetId, frame, it.region) }
        }
        preview = target?.let(::ClipPreview)
    }
}
