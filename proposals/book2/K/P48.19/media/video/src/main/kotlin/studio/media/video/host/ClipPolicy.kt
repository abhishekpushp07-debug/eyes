package studio.media.video.host

import studio.media.video.api.ClipRef
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool

internal enum class ClipSize { LARGE, SMALL, STILLS }
internal enum class ClipFault { NO_DECODER, DECODER_ERROR, DAMAGED_FILE, SURFACE_LOST, MODEL_DISABLED }

internal enum class Admission { GRANTED, MISSING, REFUSED }

internal interface LocalClipHost : ClipHost {
    // MISSING means the local open found no file and acquired no decoder.
    fun acquireLocal(clip: ClipRef, frame: Int): Admission
    override fun acquire(clip: ClipRef, frame: Int) = acquireLocal(clip, frame) == Admission.GRANTED
}

// Pressure, background and completion can return the decoder without detaching the Surface.
internal class DecoderSessions(
    host: LocalClipHost,
    budget: MemoryBudget,
    decoderBytes: Long,
    pictureBytes: Long,
    images: Pool? = null,
) {
    var current: Any? = null
        private set

    private var admission = Admission.REFUSED

    private val tracked = object : ClipHost by host {
        override fun acquire(clip: ClipRef, frame: Int): Boolean {
            current = Any()
            admission = host.acquireLocal(clip, frame)
            if (admission != Admission.GRANTED) current = null
            return current != null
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

    fun acquire(clip: ClipRef, frame: Int, picture: Int, refused: (Admission) -> Unit) {
        // Memory can refuse before the local host is called.
        admission = Admission.REFUSED
        lease.acquire(clip, frame, picture) { refused(admission) }
    }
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
            StillsPlayback(selected, size, clip.hasSmall, decoders, clock, wordsAt, diagnose, it)
        }
        if (size == ClipSize.STILLS && decoders.lease.active === session) {
            diagnose(if (disabled) ClipFault.MODEL_DISABLED else ClipFault.DAMAGED_FILE)
        }
        return session
    }
}
