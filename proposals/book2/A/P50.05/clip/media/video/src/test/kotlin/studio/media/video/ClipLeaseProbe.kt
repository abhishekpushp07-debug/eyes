package studio.media.video

import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.VideoEngine
import studio.media.video.host.ClipFault
import studio.media.video.host.ClipPicture
import studio.media.video.host.StillsPlayback
import studio.platform.device.DeviceTier

// Exercise the existing policy fixture behind a test-only VideoEngine boundary.
class ClipLeaseProbe : VideoEngine {
    private val host = ClipFixture()
    private val player get() = host.lease.active as StillsPlayback
    val clip get() = host.clip

    override fun open(clip: ClipRef): ClipPlayback = host.open(DeviceTier.Lite, ref = clip)

    fun advance(ms: Long) {
        host.now += ms
    }

    fun delayedError(): () -> Unit {
        val report = player.captureFaults()
        return { report(ClipFault.DECODER_ERROR) }
    }

    fun call() {
        host.lease.focusLost()
        host.lease.background()
        check(host.releasedAt == 27)
    }

    fun foreground() = host.lease.foreground()

    fun refuseDecoder() {
        host.free = false
    }

    fun quiet(bytes: Long, attempts: Int = 1) {
        check(!host.screen && !host.voice)
        check(host.lease.bytes() == bytes)
        check(host.attempts.size == attempts && host.diagnostics.isEmpty())
    }

    fun playing(attempts: Int, stills: Boolean, start: Int = if (attempts == 2 && !stills) 27 else 0) {
        check(host.screen && host.voice == !stills)
        check(host.attempts.size == attempts)
        check(host.acquiredAt == start)
        check(host.diagnostics == if (stills) listOf(ClipFault.NO_DECODER) else emptyList())
    }

    fun picture(frame: Int, image: Int) {
        check(player.picture() == ClipPicture(frame, image, "key.$frame"))
    }

    fun closed() {
        check(host.lease.active == null && host.lease.bytes() == 0L)
        check(!host.screen && !host.voice)
    }
}
