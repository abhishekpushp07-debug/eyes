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
        f.free = fault != ClipFault.NO_DECODER
        p.play()
        f.now = 1300
        if (fault == ClipFault.SURFACE_LOST) {
            p.fault(fault)
            p.fault(fault)
            assertEquals(ClipSize.LARGE, p.size)
            p.attach(Surface())
            p.play()
        }
        if (fault != null && fault != ClipFault.NO_DECODER) p.fault(fault)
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
                p.fault(fault)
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
