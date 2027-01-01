package studio.media.video.host

import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.fake.FakeVideoEngine
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind

// Synchronous fake-host signals. Releasing the decoder retains the last picture until close.
internal interface ClipHost {
    fun acquire(clip: ClipRef, frame: Int): Boolean
    fun release(frame: Int)
    // A rejected replay never presented its decoder frame. Legacy hosts pin only the picture.
    fun releaseReplay(decoderFrame: Int, picture: Int) = release(picture)
    fun clearPicture()
    fun takeVoice(): Boolean
    fun dropVoice()
    fun keepScreenOn(enabled: Boolean)
}

// One serialized, non-reentrant owner shared by all viewers in the app.
internal class DecoderLease(
    val host: ClipHost,
    private val budget: MemoryBudget,
    private val decoderBytes: Long,
    private val pictureBytes: Long,
    private val images: Pool? = null,
) : Pool {
    override val name = PoolKind.DECODED_PICTURES.id
    private var held = false
    private var pinned = false
    private var pendingReplay: Pair<Int, Int>? = null
    var releasePending = false
        private set
    private var foreground = true
    private var interrupted: ClipPlayback? = null
    private var trimming = false
    private var owner: ClipPlayback? = null
    private var latestOpen: Any? = null
    private var closing = false
    private var failedRefunds = 0L
    val active: ClipPlayback? get() = if (closing) null else owner
    val visible: Boolean get() = foreground && !trimming && (interrupted == null || interrupted !== active)

    init {
        require(decoderBytes > 0 && pictureBytes in 1..Long.MAX_VALUE - decoderBytes)
        require(images == null || images.name == name)
        budget.register(this)
    }

    fun <T : ClipPlayback> replace(clip: ClipRef, clock: FakeVideoEngine, wrap: (ClipPlayback) -> T): T {
        val request = Any()
        latestOpen = request
        owner?.close()
        // A collector may replace this request or leave the old owner waiting for a refund.
        if (latestOpen !== request || closing) return wrap(FakeVideoEngine { 0L }.open(clip).apply { close() })
        return wrap(clock.open(clip)).also { owner = it }
    }

    fun acquire(clip: ClipRef, frame: Int, picture: Int, onRefused: () -> Unit) {
        if (held) return
        val growth = decoderBytes + if (pinned) 0L else pictureBytes
        var refused = false
        try {
            val admitted = budget.tryGrow(this, growth) {
                held = host.acquire(clip, frame)
                refused = !held
                if (held) {
                    pinned = true
                    if (frame != picture) pendingReplay = frame to picture
                    // Until both post-growth reads succeed, only cleanup may use this decoder.
                    releasePending = true
                }
            }
            if (!admitted) refused = true
            releasePending = false
        } finally {
            // Preserve a known refusal even when accounting fails. Notify outside the budget.
            if (refused) onRefused()
        }
    }

    fun takeVoice(): Boolean {
        if (host.takeVoice()) {
            pendingReplay = null
            return true
        }
        release()
        return false
    }

    private fun sampleRefund() {
        try {
            budget.sampleBeforeRefund()
        } catch (failure: Throwable) {
            failedRefunds++
            throw failure
        }
    }

    fun release() {
        if (!held) return
        // The old decoder must stay silent and charged until this read succeeds.
        releasePending = true
        sampleRefund()
        releasePending = false
        held = false
        val replay = pendingReplay
        pendingReplay = null
        if (replay == null) host.release(checkNotNull(owner).frame())
        else host.releaseReplay(replay.first, replay.second)
    }

    fun close(viewer: ClipPlayback, retire: () -> Unit) {
        if (owner !== viewer) return
        // Retire the visit once. Keep its owner only to retry the unpaid part of close.
        if (!closing) {
            val failures = failedRefunds
            closing = true
            retire()
            // A collector can catch a failed close, replacement or pressure call during retirement.
            if (owner !== viewer || failedRefunds != failures) return
        }
        close()
    }

    fun close() {
        release()
        if (pinned) {
            sampleRefund()
            host.clearPicture()
            pinned = false
        }
        owner = null
        closing = false
    }

    fun background() {
        foreground = false
        pressure()
    }

    fun foreground() {
        foreground = true
    }

    // A pause observer can fail a nested refund. Only a later command may retry that charge.
    fun freeze(viewer: ClipPlayback, player: ClipPlayback): Boolean {
        if (active !== viewer) return false
        val retry = releasePending
        player.pause()
        return active === viewer && (retry || !releasePending)
    }

    fun pressure() {
        val previous = active
        focusLost()
        // Retirement changes active even when a failed refund leaves the old owner in place.
        if (active === previous && (previous == null || !releasePending)) release()
    }

    fun focusLost() {
        val viewer = active ?: return
        // An immediate replay cannot override an interruption. A replacement is a separate visit.
        val outer = interrupted
        interrupted = viewer
        try {
            viewer.pause()
        } finally {
            interrupted = outer
        }
    }

    fun voiceNoteStarting() = focusLost()

    private fun clipBytes() = (if (held) decoderBytes else 0L) + (if (pinned) pictureBytes else 0L)

    override fun bytes(): Long {
        val shared = images?.bytes() ?: 0L
        require(shared >= 0)
        return shared + minOf(clipBytes(), Long.MAX_VALUE - shared)
    }

    override fun trim(toBytes: Long) {
        require(toBytes >= 0L)
        images?.trim((toBytes - clipBytes()).coerceAtLeast(0L))
        if (held && bytes() > toBytes) {
            // No visit can grow this pool inside the budget's trim callback.
            trimming = true
            try {
                pressure()
            } finally {
                trimming = false
            }
        }
    }
}
