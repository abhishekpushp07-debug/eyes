package studio.media.video.host

import studio.media.video.api.ClipRef
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import studio.platform.device.DeviceTier

internal enum class ClipSize { LARGE, SMALL, STILLS }
internal enum class ClipFault { NO_DECODER, DECODER_ERROR, DAMAGED_FILE, SURFACE_LOST, MODEL_DISABLED }

// One snapshot per viewer. The host supplies the effective lighter setting, including any session override.
internal class ClipPolicy(
    private val tier: DeviceTier,
    private val lighter: Boolean,
    private val disabled: Boolean,
    private val lease: DecoderLease,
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
        val session = lease.replace {
            StillsPlayback(selected, size, lease, clock, wordsAt, diagnose)
        } as StillsPlayback
        if (size == ClipSize.STILLS) diagnose(if (disabled) ClipFault.MODEL_DISABLED else ClipFault.DAMAGED_FILE)
        return session
    }
}
