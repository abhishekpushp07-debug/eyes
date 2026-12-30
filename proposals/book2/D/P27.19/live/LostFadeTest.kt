package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Track

/** Private negative controls for a synchronous output failure on the real P27.19 cursor. */
class LostFadeTest {
    private val track = Track(listOf(Caption(200, "A"), Caption(5000, "B")), 8000)
    private val bus = RecordingPlayback.Selection().apply { focus(true) }
    private val events = mutableListOf<String>()
    private val lost = IllegalStateException("fade reply lost")
    private val checkLost = IllegalStateException("silence reply lost")
    private var committed = false
    private var withdrawInside = false
    private var throwOnCheck = false
    private val old = Clip("old")
    private val next = Clip("next")
    private val player = RecordingPlayback(track, bus.select(track, old)) { fail("old reveal") }
    private lateinit var stale: () -> Unit
    private lateinit var away: () -> Unit

    private inner class Clip(val name: String) : RecordingPlayback.VoiceClip {
        override val positionMs = 400L
        var sounding = false
        override fun play(fromMs: Long, untilMs: Long) {
            events += "$name play $fromMs..<$untilMs"
            sounding = true
        }
        override fun pause() {
            events += "$name pause"
            sounding = false
        }
        override fun seek(toMs: Long) = fail("unexpected seek")
        override fun fadeOut(durationMs: Long) {
            events += "$name fade $durationMs"
            if (this === next) {
                sounding = false
                return
            }
            bus.focus(false)
            away = player.hurryAction()
            assertFailsWith<IllegalStateException> { bus.select(track, next) }
            if (withdrawInside) bus.withdraw()
            stale()
            away()
            sounding = !committed
            throw lost
        }
        override fun confirmSilence(): Boolean {
            events += "$name confirm"
            if (this === old && throwOnCheck) throw checkLost
            return !sounding
        }
        override fun release() {
            assertFalse(sounding)
            events += "$name release"
        }
    }

    private fun loseReply(): IllegalStateException {
        player.beginLine(0)
        stale = player.hurryAction()
        val error = assertFailsWith<IllegalStateException> { stale() }
        assertFalse(player.playing)
        assertEquals(400L, player.positionMs)
        assertEquals(!committed, old.sounding)
        repeat(2) {
            stale()
            away()
            player.play()
            player.finishLine(0)
        }
        return error
    }

    private val cut = listOf("old play 200..<5000", "old fade 40")

    @Test fun committedFadeAndWithdrawalReleaseBeforeOneFreshReveal() {
        committed = true
        withdrawInside = true
        assertSame(lost, loseReply())
        assertTrue(player.isClosed)
        val fresh = RecordingPlayback(track, bus.select(track, next)) { events += "reveal ${it.text}" }
        fresh.beginLine(0)
        bus.focus(true)
        assertFalse(fresh.playing)
        fresh.play()
        stale()
        away()
        assertTrue(next.sounding)
        val press = fresh.hurryAction()
        press()
        press()
        fresh.finishLine(0)
        bus.withdraw()
        assertEquals(cut + listOf("old confirm", "old release", "next play 200..<5000",
            "next fade 40", "reveal A", "next confirm", "next release"), events)
    }

    @Test fun separateReplacementAfterUnconfirmedFadeCannotPlay() {
        assertSame(lost, loseReply())
        assertFailsWith<IllegalStateException> { bus.select(track, next) }
        assertTrue(player.isClosed)
        assertTrue(old.sounding)
        assertFalse(next.sounding)
        assertEquals(cut + listOf("old confirm", "next confirm", "next release"), events)
        assertFailsWith<IllegalStateException> { bus.select(track, Clip("third")) }
    }

    @Test fun aLostFadeCannotRestartTheSameMarkBeforeSilenceIsKnown() {
        assertSame(lost, loseReply())
        assertTrue(old.sounding)
        bus.focus(true)
        player.play()
        assertFalse(player.playing)
        assertEquals(cut, events)
        player.beginLine(0)
        assertEquals(cut, events, "replayed an unconfirmed handle")
    }

    @Test fun unconfirmedStopMustPreserveTheFadeFailure() = doubleFailure(false)
    @Test fun throwingStopMustPreserveTheFadeFailure() = doubleFailure(true)

    private fun doubleFailure(throwing: Boolean) {
        withdrawInside = true
        throwOnCheck = throwing
        val failure = loseReply()
        assertTrue(player.isClosed)
        repeat(2) {
            assertFailsWith<IllegalStateException> { bus.select(track, next) }
            stale()
            away()
            player.close()
            bus.withdraw()
        }
        assertFalse(next.sounding)
        assertEquals(cut + "old confirm", events)
        assertSame(lost, failure, "secondary stop masked the fade failure")
        if (throwing) assertSame(checkLost, failure.suppressed.single())
        else assertEquals("Voice stop unconfirmed", failure.suppressed.single().message)
    }
}
