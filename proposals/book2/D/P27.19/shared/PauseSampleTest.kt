package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Track
import studio.media.call.*

class PauseSampleTest {
    @Test fun focusLossRetiresAnUnreadableFinishedClip() = interrupt(live = false, hide = false)
    @Test fun leavingRetiresAnUnreadableFinishedClip() = interrupt(live = false, hide = true)
    @Test fun focusLossRetiresAnUnreadableLiveLine() = interrupt(live = true, hide = false)
    @Test fun leavingRetiresAnUnreadableLiveLine() = interrupt(live = true, hide = true)
    @Test fun lostPauseHoldsTheGrantAndPreservesTheReadError() = interrupt(true, false, "pause")
    @Test fun pendingSilenceHoldsTheGrantEvenAfterLeaving() = interrupt(false, true, "pending")
    @Test fun lostConfirmationDuringWithdrawalCannotMaskTheReadError() = interrupt(true, true, "withdraw")
    @Test fun lostReleaseCannotBeRetriedOnTheNextFocusChange() = interrupt(false, false, "release")

    private fun interrupt(live: Boolean, hide: Boolean, fault: String? = null) {
        val path = VoicePath()
        val grant = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(grant))
        val mixes = mutableListOf<CallMix>()
        val calls = CallAudio(path) { mixes += it }
        val call = CallOccurrence(false)
        assertTrue(calls.select(call))
        val host = RecordingPlayback.Selection().apply { focus(true) }
        val track = Track(listOf(Caption(200, "A"), Caption(5000, "B")), 8000)
        val read = IllegalStateException("position reply")
        val stop = IllegalStateException("stop reply")
        val events = mutableListOf<String>()
        val last = if (live) 400L else 5200L
        var broken = false
        var sounding = false
        val clip = object : RecordingPlayback.VoiceClip {
            override fun play(fromMs: Long, untilMs: Long) {
                events += "play $fromMs..<$untilMs"
                sounding = true
            }
            override val positionMs: Long
                get() {
                    if (!broken) return last
                    events += "read"
                    if (fault == "withdraw") host.withdraw()
                    events += "throw"
                    throw read
                }
            override fun pause() {
                events += "pause"
                assertSame(grant, path.current.value)
                if (fault == "pause") throw stop
                sounding = false
            }
            override fun confirmSilence(): Boolean {
                events += "confirm"
                assertSame(grant, path.current.value)
                assertFalse(calls.resumeConnected(call, null, "B"))
                assertEquals(listOf(CallMix()), mixes)
                if (fault == "withdraw") throw stop
                return !sounding && fault != "pending"
            }
            override fun release() {
                events += "release"
                assertFalse(sounding)
                if (fault == "release") throw stop
                path.release(grant)
            }
            override fun seek(toMs: Long) = fail("unexpected seek")
            override fun fadeOut(durationMs: Long) = fail("unexpected fade")
        }
        val occurrence = host.select(track, clip)
        val player = if (live) RecordingPlayback(track, occurrence) { fail("stale row") }
            else RecordingPlayback(track, occurrence)
        if (live) player.beginLine(0) else player.play()
        player.frame()
        val stale = player.hurryAction()
        broken = true
        val failure = assertFailsWith<IllegalStateException> {
            if (hide) player.visible(false) else host.focus(false)
        }
        assertSame(read, failure)
        assertFalse(player.playing, "unreadable clip still playing after interruption")
        assertTrue(player.isClosed)
        assertEquals(last, player.positionMs)
        if (!live) assertEquals("B", player.highlighted?.text)
        val started = if (live) "play 200..<5000" else "play 0..<8000"
        val cuts = listOf("pause", "confirm", "release")
        val expected = listOf(started, "read", "throw") + cuts.take(when (fault) {
            "pause" -> 1
            "pending", "withdraw" -> 2
            else -> 3
        })
        assertEquals(expected, events)
        assertEquals(fault == "pause", sounding)
        if (fault == null) {
            assertTrue(failure.suppressed.isEmpty())
            assertNull(path.current.value)
            assertTrue(calls.resumeConnected(call, null, "B"))
            assertEquals(listOf(CallMix(), CallMix(blip = "connect", line = "B")), mixes)
        } else {
            val suppressed = failure.suppressed.single()
            if (fault == "pending") assertEquals("Voice stop unconfirmed", suppressed.message)
            else assertSame(stop, suppressed)
            assertSame(grant, path.current.value)
            assertFalse(calls.resumeConnected(call, null, "B"))
            val denied = if (fault == "pause") 1 else 2
            assertEquals(List(denied) { CallMix() }, mixes)
            val next = object : RecordingPlayback.VoiceClip by clip {}
            assertFailsWith<IllegalStateException> { host.select(track, next) }
        }
        val retained = assertNotNull(path.current.value)
        repeat(2) {
            host.focus(false)
            host.focus(true)
            player.visible(true)
            player.play()
            stale()
            player.finishLine(0)
            player.close()
            host.withdraw()
        }
        assertSame(retained, path.current.value)
        assertEquals(expected, events)
        if (fault == null) assertTrue(calls.holdsVoice(call, retained))
    }
}
