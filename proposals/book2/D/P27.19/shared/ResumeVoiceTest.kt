package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Selection
import studio.apps.recorder.play.RecordingPlayback.Track
import studio.media.call.*

class ResumeVoiceTest {
    @Test fun rejectedResumeRetiresBeforeAFreshPress() = resume("rejected")
    @Test fun lostResumeReplyRetiresCommittedVoice() = resume("committed")
    @Test fun pressDuringUnconfirmedResumeCannotReveal() = resume("nested")
    @Test fun lostPauseAfterFocusBouncePreservesResumeFailure() = resume("pause")
    @Test fun lostConfirmationHoldsThePathAfterResume() = resume("confirm")
    @Test fun lostReleaseIsNeverRetriedAfterResume() = resume("release")

    @Test fun successfulSynchronousEndRevealsOnceAfterTheStartReturns() {
        val events = mutableListOf<String>()
        val bus = Selection().apply { focus(true) }
        val track = Track(listOf(Caption(200, "A"), Caption(5000, "B")), 8000)
        lateinit var player: RecordingPlayback
        val clip = object : RecordingPlayback.VoiceClip {
            override val positionMs = 5000L
            override fun play(fromMs: Long, untilMs: Long) {
                events += "start"
                player.finishLine(0)
                player.finishLine(0)
                events += "returned"
            }
            override fun pause() = fail("already at mark")
            override fun confirmSilence() = true
            override fun release() { events += "release" }
            override fun fadeOut(durationMs: Long) = fail("unexpected fade")
            override fun seek(toMs: Long) = fail("unexpected seek")
        }
        player = RecordingPlayback(track, bus.select(track, clip)) { events += "reveal ${it.text}" }
        player.beginLine(0)
        assertFalse(player.playing)
        assertEquals(5000L, player.positionMs)
        bus.withdraw()
        assertEquals(listOf("start", "returned", "reveal A", "release"), events)
    }

    private fun resume(fault: String) {
        val path = VoicePath()
        val mixes = mutableListOf<CallMix>()
        val calls = CallAudio(path) { mixes += it }
        val call = CallOccurrence(false)
        assertTrue(calls.select(call))
        val track = Track(listOf(Caption(200, "A"), Caption(5000, "B")), 8000)
        val bus = Selection().apply { focus(true) }
        val events = mutableListOf<String>()
        val lost = IllegalStateException("resume reply")
        val stop = IllegalStateException("stop reply")
        lateinit var old: RecordingPlayback
        lateinit var during: () -> Unit

        class Clip(val name: String) : RecordingPlayback.VoiceClip {
            val grant = VoiceOwner(VoiceOwner.Kind.RECORDING)
            var sounding = false
            var restoring = false
            private var resumed = false
            override val positionMs = 400L
            override fun play(fromMs: Long, untilMs: Long) {
                assertSame(grant, path.current.value)
                events += "$name play $fromMs..<$untilMs"
                sounding = true
                if (!restoring) return
                resumed = true
                during = old.hurryAction()
                if (fault == "nested") {
                    during()
                    old.finishLine(0)
                }
                if (fault == "pause") {
                    bus.focus(false)
                    bus.focus(true)
                }
                sounding = fault != "rejected"
                throw lost
            }
            override fun pause() {
                events += "$name pause"
                sounding = false
                if (restoring && fault == "pause") throw stop
            }
            override fun confirmSilence(): Boolean {
                events += "$name confirm"
                if (resumed && fault == "confirm") throw stop
                return !sounding
            }
            override fun release() {
                events += "$name release"
                assertFalse(sounding)
                if (restoring && fault == "release") throw stop
                path.release(grant)
            }
            override fun fadeOut(durationMs: Long) {
                events += "$name fade $durationMs"
                sounding = false
            }
            override fun seek(toMs: Long) = fail("seek")
        }

        val first = Clip("old")
        assertTrue(path.acquire(first.grant))
        old = RecordingPlayback(track, bus.select(track, first)) { events += "old reveal" }
        old.beginLine(0)
        val early = old.hurryAction()
        bus.focus(false)
        val away = old.hurryAction()
        bus.focus(true)
        assertFalse(old.playing)
        assertEquals(400L, old.positionMs)
        first.restoring = true
        val failure = assertFailsWith<IllegalStateException> { old.play() }
        assertSame(lost, failure)
        early()
        away()
        during()
        assertFalse("old reveal" in events, "unconfirmed resume revealed a row")
        assertTrue(old.isClosed, "failed resume left a reusable cursor")
        val cuts = listOf("old pause", "old confirm", "old release")
        val retired = listOf("old play 200..<5000", "old pause", "old confirm", "old play 400..<5000") +
            cuts.take(when (fault) {
                "pause" -> 1
                "confirm" -> 2
                else -> 3
            })
        assertEquals(retired, events)
        assertFalse(first.sounding)
        val next = Clip("new")
        if (fault in listOf("pause", "confirm", "release")) {
            assertSame(stop, failure.suppressed.single())
            assertSame(first.grant, path.current.value)
            assertFalse(path.acquire(next.grant))
            assertFalse(calls.resumeConnected(call, null, "B"))
            assertEquals(listOf(CallMix()), mixes)
            assertFailsWith<IllegalStateException> { bus.select(track, next) }
            // Independent host observation on the exact outstanding handle, outside the failed selection.
            assertFalse(first.sounding)
            path.release(first.grant)
        } else assertTrue(failure.suppressed.isEmpty())
        assertNull(path.current.value)
        assertTrue(calls.resumeConnected(call, null, "B"))
        val callGrant = assertNotNull(path.current.value)
        repeat(2) {
            during()
            old.finishLine(0)
            old.play()
            old.close()
            bus.withdraw()
            path.release(first.grant)
        }
        assertTrue(calls.holdsVoice(call, callGrant))
        assertEquals(CallMix(blip = "connect", line = "B"), mixes.last())
        assertTrue(calls.end(call))
        assertTrue(path.acquire(next.grant))
        val replacement = Selection()
        val current = RecordingPlayback(track, replacement.select(track, next)) { events += "new reveal ${it.text}" }
        current.beginLine(0)
        val before = current.hurryAction()
        replacement.focus(true)
        assertFalse(current.playing)
        assertEquals(retired, events)
        current.play()
        early()
        away()
        during()
        before()
        path.release(first.grant)
        assertSame(next.grant, path.current.value)
        assertTrue(next.sounding)
        val fresh = current.hurryAction()
        repeat(2) {
            fresh()
            current.finishLine(0)
            replacement.withdraw()
        }
        assertEquals(retired + listOf("new play 200..<5000", "new fade 40", "new reveal A",
            "new confirm", "new release"), events)
        assertNull(path.current.value)
    }
}
