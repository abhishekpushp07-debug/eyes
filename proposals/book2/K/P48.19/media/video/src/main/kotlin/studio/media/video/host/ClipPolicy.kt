package studio.media.video.host

import studio.media.video.api.ClipRef
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool

internal enum class ClipSize { LARGE, SMALL, STILLS }
internal enum class ClipFault { NO_DECODER, DECODER_ERROR, DAMAGED_FILE, SURFACE_LOST, MODEL_DISABLED }

// Pressure, background and completion can return the decoder without detaching the Surface.
internal class DecoderSessions(
    host: ClipHost,
    budget: MemoryBudget,
    decoderBytes: Long,
    pictureBytes: Long,
    images: Pool? = null,
) {
    var current: Any? = null
        private set

    private val tracked = object : ClipHost by host {
        override fun acquire(clip: ClipRef, frame: Int): Boolean {
            current = Any()
            return host.acquire(clip, frame).also { if (!it) current = null }
        }

        override fun releaseReplay(decoderFrame: Int, picture: Int) {
            current = null
            host.releaseReplay(decoderFrame, picture)
        }

        override fun release(frame: Int) {
            current = null
            host.release(frame)
        }
    }

    val lease = DecoderLease(tracked, budget, decoderBytes, pictureBytes, images)
}

// One snapshot per viewer. The host supplies the effective lighter setting, including any session override.
internal class ClipPolicy(
    private val tier: DeviceTier,
    private val lighter: Boolean,
    private val disabled: Boolean,
    private val decoders: DecoderSessions,
    private val clock: FakeVideoEngine,
    private val wordsAt: (Int) -> String?,
    private val diagnose: (ClipFault) -> Unit,
) : VideoEngine {
    override fun open(clip: ClipRef): StillsPlayback {
        val size = when {
            disabled -> ClipSize.STILLS
            tier != DeviceTier.Lite && !lighter && clip.hasLarge -> ClipSize.LARGE
            clip.hasSmall -> ClipSize.SMALL
            else -> ClipSize.STILLS
        }
        val selected = clip.copy(hasLarge = size == ClipSize.LARGE, hasSmall = size == ClipSize.SMALL)
        val session = decoders.lease.replace(selected, clock) {
            StillsPlayback(selected, size, decoders, clock, wordsAt, diagnose, it)
        }
        if (size == ClipSize.STILLS && decoders.lease.active === session) {
            diagnose(if (disabled) ClipFault.MODEL_DISABLED else ClipFault.DAMAGED_FILE)
        }
        return session
    }
}
