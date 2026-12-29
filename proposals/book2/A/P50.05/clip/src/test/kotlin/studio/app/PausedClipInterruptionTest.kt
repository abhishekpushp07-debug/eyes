package studio.app

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.apps.evidence.PausedViewer
import studio.media.video.ClipLeaseProbe
import studio.media.video.api.PlaybackState

class PausedClipInterruptionTest {
    @Test fun foldRestoresThePresentedFrame() = compare(Interruption.FOLD)
    @Test fun incomingCallReturnsWithoutAutoplay() = compare(Interruption.INCOMING_CALL)

    private fun compare(kind: Interruption) {
        val trial = interruptionTrials().single {
            it.point == InterruptionPoint(null, CheckpointKind.PAUSED_CLIP) && it.interruption == kind
        }
        val control = play(null, false)
        assertEquals(listOf(27, 39, 119), control)
        assertEquals(control, play(trial.interruption, false))
        assertEquals(control, play(trial.interruption, true))
    }

    private fun play(event: Interruption?, stills: Boolean): List<Int> {
        val host = ClipLeaseProbe()
        val first = PausedViewer(host, host.clip)
        assertEquals(0, first.draw(0))
        first.toggle()
        host.playing(1, false)
        host.advance(1_125)
        assertEquals(27, first.draw())
        first.toggle()
        val paused = PlaybackState.Paused(27)
        assertEquals(paused, first.state)
        host.quiet(4_608)
        val delayedError = host.delayedError()

        when (event) {
            Interruption.FOLD -> {
                first.close()
                host.closed()
            }
            Interruption.INCOMING_CALL -> {
                host.call()
                host.quiet(512)
            }
            null -> Unit
            else -> error("Unexpected clip trial")
        }
        host.advance(60_000)
        assertEquals(27, first.bookmark)
        if (event != null) first.toggle()
        assertEquals(paused, first.state)
        val viewer = when (event) {
            Interruption.FOLD -> PausedViewer(host, host.clip, first).also {
                assertEquals(-1, it.draw(0))
                it.toggle()
                host.quiet(0)
                assertEquals(27, it.draw(27))
                first.toggle()
                first.close()
            }
            Interruption.INCOMING_CALL -> first.also { host.foreground() }
            else -> first
        }
        host.advance(1_000)
        val resumed = viewer.draw()
        assertEquals(27, resumed)
        assertEquals(paused, viewer.state)
        host.quiet(when (event) {
            Interruption.FOLD -> 0L
            Interruption.INCOMING_CALL -> 512L
            else -> 4_608L
        })
        host.picture(27, 27)
        if (stills) host.refuseDecoder()
        viewer.toggle()
        if (event != null) delayedError()
        host.playing(if (event == null) 1 else 2, stills)
        host.picture(27, if (stills) 24 else 27)
        host.advance(500)
        val next = viewer.draw()
        host.picture(39, if (stills) 48 else 39)
        host.advance(5_000)
        val last = viewer.draw()
        assertEquals(PlaybackState.Ended, viewer.state)
        host.picture(119, if (stills) 96 else 119)
        viewer.close()
        host.closed()
        return listOf(resumed, next, last)
    }
}
