package studio.app

import java.security.MessageDigest
import kotlin.test.*
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.*
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.*
import studio.script.model.*

@RunWith(Parameterized::class)
internal class RecordingInterruptionTest(private val trial: InterruptionTrial) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun trials() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.RECORDING &&
                it.interruption in listOf(Interruption.FOLD, Interruption.INCOMING_CALL)
        }.also { check(it.map { t -> t.point.episode } == listOf(3, 3, 4, 4, 5, 5)) }
    }

    private data class Snapshot(val state: RecorderState, val rows: List<RecordingRow>, val cursor: Long)

    private val thread = ThreadId("r${trial.point.episode}")
    private val peer = ContactId("p")
    private val cut = checkNotNull(trial.point.episode) * 100L
    private val marker = RecordingRow.notification(0)
    private val reply = RecordingRow(0, peer, "A", false)

    private fun digest(events: List<String>) =
        MessageDigest.getInstance("SHA-256").digest(events.joinToString("|").toByteArray()).toHexString()

    private class Voice : VoiceClip {
        lateinit var live: RecordingPlayback
        val events = mutableListOf<String>()
        override var positionMs = 0L
        var playing = false
        override fun play(fromMs: Long, untilMs: Long) {
            assertEquals(positionMs, fromMs)
            assertEquals(1_000L, untilMs)
            playing = true
            events += "play"
        }
        override fun seek(toMs: Long) = fail("live seek")
        override fun pause() {
            playing = false
            events += "pause"
        }
        override fun fadeOut(durationMs: Long) {
            playing = false
            events += "fade:$durationMs"
        }
        override fun confirmSilence(): Boolean {
            assertTrue(live.isClosed)
            live.finishLine(0)
            events += "quiet"
            return !playing
        }
        override fun release() {
            assertTrue(live.isClosed)
            events += "release"
        }
    }

    @Test fun resumeRequiresFreshPressAndReleasesOneSilentOccurrence() {
        val before = listOf("notice")
        val after = before + listOf("hurry", "row:A", "stop")
        val open = Snapshot(RecorderState.Live(thread, "Hall", 0, peer), listOf(marker), cut)
        checkInterruption(trial, RouteReference(open, before, after, digest(after))) { point, interruption ->
            assertEquals(trial.point, point)
            val manifest = TitleManifest(TitleId("test"), "Sample", 1, 1, emptyList(), Vocab(),
                listOf(AppDef(AppId("mic"), "recorder", "Mic")))
            val name = ThreadNames.classify("@ Mic · Hall", manifest).value
            assertEquals(ThreadKind.RECORDING, name.kind)
            val effects = mutableListOf<String>()
            lateinit var owner: RecorderSelector
            owner = RecorderSelector { state, changed ->
                if (changed != null) {
                    val row = owner.recordingRows(changed).last()
                    effects += if (row.isNotification) "notice" else "row:${row.text}"
                }
                if (state == RecorderState.Idle) effects += "stop"
            }
            val take = assertNotNull(owner.start(thread, name.title))
            assertTrue(owner.speaking(take, peer))
            val other = ThreadId("other")
            assertTrue(owner.notice(take, 1, other, 0))
            val selection = Selection()
            val track = Track(listOf(Caption(0, "A")), 1_000)
            val voice = Voice()
            selection.focus(true)
            val grant = selection.select(track, voice)
            val live = RecordingPlayback(track, grant) { line ->
                assertTrue(owner.reveal(take, 2, RecordingRow(line.markMs, peer, line.text, false)))
            }
            voice.live = live
            fun snapshot() = Observation(Snapshot(owner.recorder, owner.recordingRows(thread), live.positionMs),
                effects.toList())
            // The same line survives the cut, so the host retires the window separately.
            var window: Any? = Any()
            fun press(): () -> Unit {
                val bound = window
                val hurry = live.hurryAction()
                return {
                    if (bound != null && window === bound) {
                        window = null
                        effects += "hurry"
                        hurry()
                    }
                }
            }
            live.beginLine(0)
            voice.positionMs = cut
            live.frame()
            val atCut = snapshot()
            val stale = press()
            if (interruption != null) {
                window = null
                if (interruption == Interruption.FOLD) live.visible(false) else selection.focus(false)
                stale()
                live.play()
                if (voice.playing) voice.positionMs += 90_000
                live.advanceBy(90_000)
                assertFalse(live.playing)
                assertFalse(voice.playing)
            }
            val away = snapshot()
            if (interruption != null) {
                if (interruption == Interruption.FOLD) live.visible(true) else selection.focus(true)
                assertFalse(live.playing)
                assertFailsWith<IllegalStateException> { RecordingPlayback(track, grant) }
                window = Any()
                live.play()
                stale()
                assertFalse(owner.notice(take, 1, other, 0))
            }
            assertTrue(live.playing)
            val resumed = snapshot()
            val fresh = press()
            repeat(2) { fresh() }
            selection.withdraw()
            selection.withdraw()
            stale()
            assertTrue(owner.stop(take))
            assertFalse(owner.stop(take))
            assertFalse(owner.reveal(take, 3, reply))
            assertFailsWith<IllegalStateException> { selection.select(track, voice) }
            val prefix = if (interruption == null) listOf("play") else listOf("play", "pause", "play")
            assertEquals(prefix + listOf("fade:40", "quiet", "release"), voice.events)
            val end = snapshot()
            assertEquals(Snapshot(RecorderState.Idle, listOf(marker, reply), cut), end.state)
            RouteTrace(atCut, away, resumed, end, digest(end.effects))
        }
    }
}
