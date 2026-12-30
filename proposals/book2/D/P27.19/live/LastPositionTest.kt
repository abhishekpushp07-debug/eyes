package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Track

class LastPositionTest {
    @Test fun freshSpeakerWaitsForLastReadAndOneCut() = replace(null)
    @Test fun failedPauseCannotMaskLastReadOrStartTheNextSpeaker() = replace("pause")
    @Test fun failedConfirmationCannotMaskLastReadOrStartTheNextSpeaker() = replace("confirm")
    @Test fun failedReleaseCannotMaskLastReadOrStartTheNextSpeaker() = replace("release")

    private fun replace(failAt: String?) {
        val track = Track(listOf(Caption(200, "A"), Caption(5000, "B")), 8000)
        val bus = RecordingPlayback.Selection().apply { focus(true) }
        val read = IllegalStateException("last position")
        val stop = IllegalStateException("old stop")
        val events = mutableListOf<String>()
        lateinit var change: () -> Unit
        lateinit var grant: RecordingPlayback.Selection.Occurrence
        class Clip(val name: String) : RecordingPlayback.VoiceClip {
            private fun record(event: String) {
                events += "$name $event"
                if (name == "old" && failAt == event) throw stop
            }
            override val positionMs: Long
                get() {
                    if (name == "new") return 400
                    record("read")
                    change()
                    record("throw")
                    throw read
                }
            override fun play(fromMs: Long, untilMs: Long) = record("play")
            override fun pause() = record("pause")
            override fun confirmSilence(): Boolean {
                record("confirm")
                return true
            }
            override fun release() = record("release")
            override fun fadeOut(durationMs: Long) = record("fade")
            override fun seek(toMs: Long) = fail("unexpected seek")
        }
        val old = RecordingPlayback(track, bus.select(track, Clip("old"))) { fail("stale reveal") }
        old.beginLine(0)
        val stale = old.hurryAction()
        val next = Clip("new")
        change = {
            grant = bus.select(track, next)
            assertFalse(grant.availableFor(track))
            stale()
            old.beginLine(0)
        }
        val failure = assertFailsWith<IllegalStateException> { stale() }
        assertSame(read, failure)
        assertTrue(old.isClosed)
        assertFalse(old.playing)
        val cuts = listOf("old pause", "old confirm", "old release")
        val retired = listOf("old play", "old read", "old throw") +
            cuts.take(if (failAt == null) 3 else cuts.indexOf("old $failAt") + 1)
        assertEquals(retired, events)
        if (failAt == null) {
            assertTrue(failure.suppressed.isEmpty())
            val fresh = RecordingPlayback(track, grant) { events += "new reveal" }
            fresh.beginLine(0)
            stale()
            old.play()
            old.finishLine(0)
            assertTrue(fresh.playing)
            fresh.hurry()
        } else {
            assertSame(stop, failure.suppressed.single())
            assertFailsWith<IllegalStateException> { RecordingPlayback(track, grant) }
            assertFailsWith<IllegalStateException> { bus.select(track, Clip("third")) }
        }
        repeat(2) {
            stale()
            old.close()
            bus.withdraw()
        }
        val current = if (failAt == null) listOf("new play", "new fade", "new reveal") else emptyList()
        assertEquals(retired + current + listOf("new confirm", "new release"), events)
    }
}
