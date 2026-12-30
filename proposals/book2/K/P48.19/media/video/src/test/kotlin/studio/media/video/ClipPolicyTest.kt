package studio.media.video

import android.view.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.ClipFault
import studio.media.video.host.ClipHost
import studio.media.video.host.ClipPolicy
import studio.media.video.host.ClipSize
import studio.media.video.host.DecoderSessions
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool

internal class ClipFixture(images: Pool? = null) : ClipHost {
    val clip = ClipRef(AssetId("sample"), true, true, 120, 24)
    var now = 0L
    var tickPerRead = 0L
    var free = true
    var focusAvailable = true
    var voice = false
    var screen = false
    var acquiredAt = -1
    var releasedAt = -1
    var replayPicture: Int? = null
    val attempts = mutableListOf<ClipRef>()
    val diagnostics = mutableListOf<ClipFault>()
    private val decoders = DecoderSessions(this, MemoryBudget(DeviceTier.Lite), 4096, 512, images)
    val lease = decoders.lease
    private val clock = FakeVideoEngine { now.also { now += tickPerRead } }
    override fun acquire(clip: ClipRef, frame: Int) = free.also {
        attempts += clip
        if (it) acquiredAt = frame
    }
    override fun release(frame: Int) {
        check(!voice && !screen)
        releasedAt = frame
    }
    override fun releaseReplay(decoderFrame: Int, picture: Int) {
        release(decoderFrame)
        replayPicture = picture
    }
    override fun takeVoice() = focusAvailable.also { voice = it }
    override fun dropVoice() { voice = false }
    override fun keepScreenOn(enabled: Boolean) { screen = enabled }
    override fun clearPicture() = Unit
    fun open(
        tier: DeviceTier = DeviceTier.Mid,
        lighter: Boolean = false,
        disabled: Boolean = false,
        ref: ClipRef = clip,
        diagnose: (ClipFault) -> Unit = { diagnostics.add(it) },
    ) = ClipPolicy(tier, lighter, disabled, decoders, clock, { "key.$it" }, diagnose).open(ref)
}

class ClipPolicyTest {
    @Test fun everyTierBothSizesAndOverrides() {
        val f = ClipFixture()
        for (tier in DeviceTier.entries) for (mask in 0..7) {
            val large = mask and 1 != 0
            val lighter = mask and 2 != 0
            val disabled = mask and 4 != 0
            val expected = when {
                disabled -> ClipSize.STILLS
                lighter || tier == DeviceTier.Lite || !large -> ClipSize.SMALL
                else -> ClipSize.LARGE
            }
            val p = f.open(tier, lighter, disabled, f.clip.copy(hasLarge = large))
            assertEquals(expected, p.size)
            p.attach(Surface())
            f.attempts.clear()
            p.play()
            assertEquals(if (disabled) 0 else 1, f.attempts.size)
            if (!disabled) assertEquals(f.clip.copy(hasSmall = expected == ClipSize.SMALL,
                hasLarge = expected == ClipSize.LARGE), f.attempts.single())
            p.close()
        }
    }

    @Test fun missingPermittedSizeAndRetiredVisitCannotChangeNewChoice() {
        val f = ClipFixture()
        val old = f.open(DeviceTier.Lite, ref = f.clip.copy(hasSmall = false))
        assertEquals(ClipSize.STILLS, old.size)
        old.attach(Surface())
        val late = old.captureFaults()
        val current = f.open()
        late(ClipFault.DECODER_ERROR)
        old.close()
        assertNull(old.picture())
        assertEquals(ClipSize.LARGE, current.size)
        assertEquals(listOf(ClipFault.DAMAGED_FILE), f.diagnostics)
        val bad = f.open(ref = f.clip.copy(fps = 0))
        bad.attach(Surface())
        bad.play()
        assertNull(bad.picture())
        assertEquals(0, f.attempts.size)
        assertEquals(false, f.screen)
        bad.close()
    }
}
