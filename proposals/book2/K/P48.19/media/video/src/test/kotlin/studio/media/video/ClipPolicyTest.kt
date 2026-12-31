package studio.media.video

import android.view.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.Admission
import studio.media.video.host.ClipFault
import studio.media.video.host.ClipPicture
import studio.media.video.host.ClipPolicy
import studio.media.video.host.ClipSize
import studio.media.video.host.DecoderSessions
import studio.media.video.host.LocalClipHost
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool

internal class ClipFixture(images: Pool? = null) : LocalClipHost {
    val clip = ClipRef(AssetId("sample"), true, true, 120, 24)
    var now = 0L
    var tickPerRead = 0L
    var smallPresent = true
    var largePresent = true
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
    override fun acquireLocal(clip: ClipRef, frame: Int): Admission {
        attempts += clip
        if (clip.hasLarge && !largePresent || clip.hasSmall && !smallPresent) return Admission.MISSING
        if (!free) return Admission.REFUSED
        acquiredAt = frame
        return Admission.GRANTED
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
    @Test fun lossBeforeFirstPlayFallsBackToTheRequiredSize() = companionLoss(false)

    @Test fun lossAfterPressureKeepsTheFrameAndNeverUpgradesOnReturn() = companionLoss(true)

    private fun companionLoss(started: Boolean) {
        val f = ClipFixture()
        val p = f.open()
        p.attach(Surface())
        val previous = if (started) {
            p.play()
            f.now = 1125
            p.captureFaults().also { f.lease.pressure() }
        } else null
        f.largePresent = false
        p.play()
        previous?.invoke(ClipFault.DECODER_ERROR)
        val at = if (started) 27 else 0
        assertEquals(ClipSize.SMALL, p.size)
        assertEquals(at, f.acquiredAt)
        assertEquals(ClipPicture(at, at, "key.$at"), p.picture())
        assertEquals(true, f.voice && f.screen)
        assertEquals(4608L, f.lease.bytes())
        f.now += 500
        f.lease.pressure()
        f.largePresent = true
        p.play()
        assertEquals(at + 12, f.acquiredAt)
        val large = f.clip.copy(hasSmall = false)
        val small = f.clip.copy(hasLarge = false)
        assertEquals(List(if (started) 2 else 1) { large } + listOf(small, small), f.attempts)
        assertEquals(emptyList(), f.diagnostics)
        p.close()
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun onlyAnAbsentCompanionCanTryTheSmallFile() {
        for ((large, small) in listOf(true to true, false to true, false to false)) {
            val f = ClipFixture()
            val p = f.open()
            p.attach(Surface())
            f.largePresent = large
            f.smallPresent = small
            f.free = false
            p.play()
            assertEquals(ClipSize.STILLS, p.size)
            f.now = 1300
            assertEquals(ClipPicture(31, 24, "key.31"), p.picture())
            f.free = true
            f.smallPresent = true
            p.pause()
            p.play()
            assertEquals(if (large) 1 else 2, f.attempts.size)
            assertEquals(listOf(if (small) ClipFault.NO_DECODER else ClipFault.DAMAGED_FILE), f.diagnostics)
            assertEquals(false, f.voice)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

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
