package studio.media.video

import android.view.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import studio.apps.evidence.clip.ClipForm
import studio.apps.evidence.clip.ClipQuestion
import studio.engine.vm.accepts
import studio.media.video.api.PlaybackState
import studio.media.video.host.ClipFault
import studio.media.video.host.ClipPicture
import studio.media.video.host.ClipSize
import studio.script.compiler.bind.TimeBinding
import studio.script.compiler.bind.TimeForm
import studio.script.compiler.bind.TimeOption
import studio.script.compiler.bind.bindStripTimes

class ClipFaultsTest {
    private data class World(val open: Boolean = true, val score: Int = 0)

    private fun run(fault: ClipFault?, small: Boolean = false): World {
        val f = ClipFixture()
        val ref = f.clip
        val options = bindStripTimes(ref.assetId, 120, 24, listOf(TimeForm.At("1.3", "0.5"))) { _, _ -> false }
        val option = (options as TimeBinding.Bound).options.single() as TimeOption.At
        val answer = ClipQuestion(ref, ClipForm.MOMENT).enter {}
        var world = World()
        val p = f.open(lighter = small)
        p.attach(Surface())
        var report = p.captureFaults()
        f.free = fault != ClipFault.NO_DECODER
        p.play()
        f.now = 1300
        if (fault == ClipFault.SURFACE_LOST) {
            report(fault)
            report(fault)
            assertEquals(ClipSize.LARGE, p.size)
            p.attach(Surface())
            report = p.captureFaults()
            p.play()
        }
        if (fault != null && fault != ClipFault.NO_DECODER) report(fault)
        p.pause()
        assertEquals(when {
            fault != null -> ClipSize.STILLS
            small -> ClipSize.SMALL
            else -> ClipSize.LARGE
        }, p.size)
        val picture = assertNotNull(p.picture())
        assertEquals(ClipPicture(31, if (fault == null) 31 else 24, "key.31"), picture)
        assertTrue(world.open)
        answer.present(picture.frame, p.state.value)
        assertTrue(answer.confirmed(assertNotNull(answer.preview)) { target ->
            if (!world.open || !option.target.accepts(target, option.within, ref.frameCount)) false else {
                world = World(false, world.score + 1)
                true
            }
        })
        if (fault != null) {
            val attempts = f.attempts.size
            p.attach(Surface())
            repeat(3) {
                report(fault)
                p.play()
                p.pause()
            }
            assertEquals(attempts, f.attempts.size)
            assertEquals(listOf(fault), f.diagnostics)
        }
        p.close()
        assertEquals(0L, f.lease.bytes())
        return world
    }

    @Test fun allFiveFaultsLeaveTheSameQuestionAnswerable() {
        val expected = run(null)
        assertEquals(World(false, 1), expected)
        assertEquals(expected, run(null, small = true))
        for (fault in ClipFault.entries) assertEquals(expected, run(fault))
    }

    @Test fun lateLossCannotConsumeTheReplacementEvenWithTheSameSurface() {
        val f = ClipFixture()
        val p = f.open()
        val surface = Surface()
        p.attach(surface)
        val retired = p.captureFaults()
        p.detach()
        p.attach(surface)
        val first = p.captureFaults()
        p.play()
        retired(ClipFault.SURFACE_LOST)
        assertEquals(PlaybackState.Playing, p.state.value)
        first(ClipFault.SURFACE_LOST)
        p.attach(surface)
        p.play()
        first(ClipFault.SURFACE_LOST)
        first(ClipFault.DECODER_ERROR)
        assertEquals(ClipSize.LARGE, p.size)
        assertTrue(f.screen && f.voice && f.diagnostics.isEmpty())
        first(ClipFault.MODEL_DISABLED)
        assertEquals(listOf(ClipFault.MODEL_DISABLED), f.diagnostics)
        p.close()
    }

    @Test fun secondLossCanContinueOnTheVisibleStripWithoutAnotherSurface() {
        val f = ClipFixture()
        val p = f.open()
        repeat(2) {
            p.attach(Surface())
            val report = p.captureFaults()
            p.play()
            f.now += 500
            report(ClipFault.SURFACE_LOST)
            p.play()
            assertEquals(PlaybackState.Paused(12 * (it + 1)), p.state.value)
            assertTrue(!f.screen && !f.voice)
        }
        assertEquals(ClipSize.STILLS, p.size)
        p.attachStrip()
        p.play()
        f.now += 500
        assertEquals(ClipPicture(36, 24, "key.36"), p.picture())
        assertTrue(f.screen && !f.voice)
        f.lease.background()
        p.play()
        f.now += 500
        assertEquals(36, p.frame())
        f.lease.foreground()
        p.play()
        f.now += 500
        p.detach()
        p.play()
        assertEquals(PlaybackState.Paused(48), p.state.value)
        assertTrue(!f.screen && !f.voice)
        assertEquals(2, f.attempts.size)
        assertEquals(listOf(ClipFault.SURFACE_LOST), f.diagnostics)
        p.close()
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun stillsUseEarlierTiesAndNeverCrossTheEnd() {
        val f = ClipFixture()
        val p = f.open(disabled = true)
        p.attach(Surface())
        p.seekTo(36)
        assertEquals(24, p.picture()?.picture)
        p.step(1)
        assertEquals(48, p.picture()?.picture)
        p.speed(0.5f)
        p.play()
        f.now = 7000
        assertEquals(ClipPicture(119, 96, "key.119"), p.picture())
        assertEquals(PlaybackState.Ended, p.state.value)
        p.play()
        assertEquals(0, p.frame())
        assertEquals(0, f.attempts.size)
        assertEquals(listOf(ClipFault.MODEL_DISABLED), f.diagnostics)
        p.close()
    }
}
