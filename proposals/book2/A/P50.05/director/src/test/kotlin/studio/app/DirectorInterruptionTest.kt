package studio.app

import java.security.MessageDigest
import kotlin.test.*
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.*
import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.director.SpeechReveal
import studio.engine.director.SpeechReveal.*
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile

@RunWith(Parameterized::class)
internal class DirectorInterruptionTest(private val trial: InterruptionTrial) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun trials() = RecordingInterruptionTest.trials()
    }

    private data class State(
        val recorder: RecorderState,
        val rows: List<RecordingRow>,
        val activeMs: Long,
        val cursor: Long,
    )

    private class Voice : VoiceClip {
        override var positionMs = 0L
        var sounding = false
        var limit = 0L
        var released = false
        val starts = mutableListOf<Long>()
        override fun play(fromMs: Long, untilMs: Long) {
            check(!sounding && !released)
            starts += fromMs
            positionMs = fromMs
            limit = untilMs
            sounding = true
        }
        fun elapse(ms: Long) {
            if (!sounding) return
            positionMs = minOf(limit, positionMs + ms)
            if (positionMs == limit) sounding = false
        }
        override fun pause() { sounding = false }
        override fun seek(toMs: Long) = fail("live seek")
        override fun fadeOut(durationMs: Long) = fail("late hurry")
        override fun confirmSilence() = !sounding
        override fun release() {
            check(!sounding && !released)
            released = true
        }
    }

    private fun digest(events: List<String>) =
        MessageDigest.getInstance("SHA-256").digest(events.joinToString("|").toByteArray()).toHexString()

    @Test fun aPendingTapStartsNoAudioOnResume() = exercise(false)

    @Test fun resumeMidLineRestoresTheExactVoicePosition() = exercise(true)

    private fun exercise(started: Boolean) {
        val room = ThreadId("r${trial.point.episode}")
        val me = ContactId("me")
        val peer = ContactId("peer")
        val cut = checkNotNull(trial.point.episode) * 100L
        val spoken = listOf("tap", "0@250+800")
        val expected = spoken + listOf("700@1050", "notice@1050", "1@1550+400", "1500@1950")
        val open = State(RecorderState.Live(room, "Room", 0, if (started) me else null), emptyList(),
            if (started) 250 + cut else 250, if (started) 700 + cut else 0)
        val ref = RouteReference(open, if (started) spoken else emptyList(), expected, digest(expected))
        checkInterruption(trial, ref) { _, interruption ->
            val selector = RecorderSelector()
            val take = checkNotNull(selector.start(room, "Room"))
            val selection = Selection()
            val voice = Voice()
            val track = Track(listOf(Caption(700, "A B"), Caption(1500, "C")), 1900)
            selection.focus(true)
            val grant = selection.select(track, voice)
            val effects = mutableListOf<String>()
            var index = 0
            var seq = 0L
            var delivered: Caption? = null
            val live = RecordingPlayback(track, grant) { caption ->
                assertNull(delivered)
                delivered = caption
            }
            val director = SpeechReveal(room, PacingMath(), Pace.NORMAL) { at, event ->
                when (event) {
                    is Speaking -> {
                        assertTrue(voice.confirmSilence())
                        assertTrue(selector.speaking(take, event.contact))
                        live.beginLine(index)
                        effects += "$index@$at+${event.durationMs}"
                    }
                    is Revealed -> {
                        live.finishLine(index++)
                        val row = event.row
                        assertEquals(Caption(row.offsetMs, row.text), delivered)
                        delivered = null
                        assertTrue(selector.reveal(take, seq++, row))
                        effects += "${row.offsetMs}@$at"
                    }
                    is ForeignNotice -> {
                        assertTrue(selector.notice(take, seq++, event.context, event.offsetMs))
                        effects += "notice@$at"
                    }
                }
            }
            director.enqueue(Line(me, "A B", SpeechProfile(), 700, mine = true))
            director.enqueue(ForeignNotice(ThreadId("other"), 1400))
            director.enqueue(Line(peer, "C", SpeechProfile(), 1500))
            var active = 0L
            var window: Any? = Any()
            fun tick(ms: Long) {
                voice.elapse(ms)
                live.frame()
                if (window == null) return
                active += ms
                director.advanceTo(active)
            }
            fun snapshot() = Observation(State(selector.recorder, selector.recordingRows(room), active,
                live.positionMs), effects.toList())
            fun press(action: () -> Unit): () -> Unit {
                val owner = window
                var used = false
                return {
                    if (!used && owner != null && owner === window) {
                        used = true
                        action()
                    }
                }
            }
            fun tap() {
                val fresh = press {
                    effects += "tap"
                    director.tap()
                }
                repeat(2) { fresh() }
            }

            director.hurry()
            tick(250)
            if (started) {
                tap()
                tick(cut)
            }
            val before = snapshot()
            val stale = press(if (started) director::hurry else director::tap)
            fun available(value: Boolean) {
                if (interruption == Interruption.FOLD) live.visible(value) else selection.focus(value)
            }
            if (interruption != null) {
                window = null
                available(false)
                stale()
                live.play()
                tick(90_000)
                assertFalse(live.playing)
                assertTrue(voice.confirmSilence())
            }
            val away = snapshot()
            if (interruption != null) {
                available(true)
                window = Any()
                assertFalse(live.playing)
                assertFailsWith<IllegalStateException> { RecordingPlayback(track, grant) }
                live.play()
                stale()
            }
            assertEquals(started, voice.sounding)
            assertEquals(started, live.playing)
            val resumed = snapshot()
            if (!started) tap()
            tick(1049 - active)
            assertTrue(selector.recordingRows(room).isEmpty())
            assertEquals(1499L, live.positionMs)
            tick(1)
            tick(499)
            assertTrue(voice.confirmSilence())
            assertFalse(live.playing)
            assertEquals(2, selector.recordingRows(room).size)
            tick(1)
            assertTrue(voice.sounding)
            tick(400)
            assertTrue(voice.confirmSilence())
            selection.withdraw()
            assertTrue(voice.released)
            assertTrue(selector.stop(take))
            val starts = if (started && interruption != null) listOf(700L, 700 + cut) else listOf(700L)
            assertEquals(starts + 1500L, voice.starts)
            val end = snapshot()
            val rows = listOf(RecordingRow(700, null, "A B", true), RecordingRow.notification(1400),
                RecordingRow(1500, peer, "C", false))
            assertEquals(State(RecorderState.Idle, rows, 1950, 1900), end.state)
            RouteTrace(before, away, resumed, end, digest(end.effects))
        }
    }
}
