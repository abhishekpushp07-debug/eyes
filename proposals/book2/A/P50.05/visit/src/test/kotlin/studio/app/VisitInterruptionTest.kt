package studio.app

import kotlin.test.*
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.apps.recorder.RecorderPlugin
import studio.apps.recorder.live.*
import studio.apps.recorder.live.StopControl.Feedback
import studio.apps.recorder.live.StopControl.Hand
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.*
import studio.engine.director.*
import studio.engine.director.SpeechReveal.*
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile

@RunWith(Parameterized::class)
internal class VisitInterruptionTest(private val trial: InterruptionTrial) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun trials() = RecordingInterruptionTest.trials()
    }

    private data class Display(
        val state: RecorderState.Live,
        val rows: List<RecordingRow>,
        val active: Long,
        val displayed: Long,
        val cursor: Long,
        val hand: Hand,
    )

    private class Voice : VoiceClip {
        override var positionMs = 0L
        var sounding = false
        var end = 0L
        val starts = mutableListOf<Long>()
        var releases = 0
        override fun play(fromMs: Long, untilMs: Long) {
            check(!sounding && releases == 0)
            starts += fromMs
            positionMs = fromMs
            end = untilMs
            sounding = true
        }
        fun tick(ms: Long) {
            if (!sounding) return
            positionMs = minOf(end, positionMs + ms)
            if (positionMs == end) sounding = false
        }
        override fun pause() { sounding = false }
        override fun seek(toMs: Long) = fail("live seek")
        override fun fadeOut(durationMs: Long) = fail("unexpected hurry")
        override fun confirmSilence() = !sounding
        override fun release() {
            assertFalse(sounding)
            releases++
        }
    }

    @Test fun pendingChoice() = compare(Hand.INERT)
    @Test fun duringSpeech() = compare(null)
    @Test fun nudgedStop() = compare(Hand.NUDGED_RECORDER_STOP)

    private fun compare(stage: Hand?) {
        assertEquals(run(null), run(stage, trial.interruption))
    }

    private fun run(stage: Hand?, interruption: Interruption? = null): List<Display> {
        val room = ThreadId("r${trial.point.episode}")
        val me = ContactId("me")
        val peer = ContactId("peer")
        val other = ThreadId("other")
        val cut = checkNotNull(trial.point.episode) * 100L
        val selector = RecorderSelector()
        val take = assertNotNull(selector.start(room, "Room"))
        val title = RecorderPlugin.Title("Mic", "icon", "Empty")
        var visit: RecorderPlugin.Visit? = null
        var page: LiveRecording.Frame? = null
        val effects = mutableListOf<String>()
        val plugin = assertNotNull(RecorderPlugin.forTitle(title, { visit }) { current, id ->
            assertSame(visit, current)
            assertEquals(room, id)
        })
        val live = LiveRecording(room, { page }) {
            assertSame(page, it)
            effects += "stop"
        }
        fun frame() = assertNotNull(live.frame())
        fun publish(start: Long, target: Long, duration: Long, hand: Hand = Hand.INERT) {
            val state = selector.recorder as RecorderState.Live
            visit = RecorderPlugin.Visit(title, state, emptyList(), "Day")
            page = live.Frame(state, selector.recordingRows(room), hand, start, target, duration)
        }
        val arrivals = ArrivalsWhileLive(live, { seq, context, offset ->
            selector.notice(take, seq, context, offset)
        }) {
            assertEquals(other, it)
            effects += "notice"
        }
        val voice = Voice()
        val selection = Selection()
        selection.focus(true)
        val track = Track(listOf(Caption(2000, "A B"), Caption(2800, "C")), 3200)
        val grant = selection.select(track, voice)
        val captions = mutableListOf<Caption>()
        val player = RecordingPlayback(track, grant) { captions += it }
        var index = 0
        val director = SpeechReveal(room, PacingMath(), Pace.NORMAL) { at, event ->
            when (event) {
                is Speaking -> {
                    assertTrue(arrivals.canStartLine(frame(), room, room))
                    assertTrue(selector.speaking(take, event.contact))
                    publish(at, track.lines[index].markMs, event.durationMs)
                    player.beginLine(index)
                }
                is Revealed -> {
                    player.finishLine(index++)
                    val row = event.row
                    assertEquals(Caption(row.offsetMs, row.text), captions.last())
                    assertTrue(selector.reveal(take, if (row.mine) 1 else 3, row))
                    effects += "row@$at"
                    publish(at, row.offsetMs, 0, if (row.mine) Hand.INERT else Hand.NUDGED_RECORDER_STOP)
                }
                is ForeignNotice -> {
                    assertTrue(arrivals.notice(frame(), 2, event.context, event.offsetMs))
                    publish(at, event.offsetMs, 0)
                }
            }
        }
        val options = listOf(SpokenChoice.Option("x", "X"), SpokenChoice.Option("y", "A B"))
        lateinit var choice: SpokenChoice
        choice = SpokenChoice(live, options, { choice }) { bound, picked ->
            assertSame(page, bound)
            effects += picked.id
            director.enqueue(Line(me, picked.words, SpeechProfile(), 2000, mine = true))
            director.enqueue(ForeignNotice(other, 2000))
            director.enqueue(Line(peer, "C", SpeechProfile(), 2800))
            director.tap()
        }
        var active = 0L
        fun tick(ms: Long) {
            voice.tick(ms)
            player.frame()
            if (page == null) return
            active += ms
            director.advanceTo(active)
        }
        fun display(): Display {
            val f = frame()
            val time = assertNotNull(live.timeMs(f, active))
            val row = assertNotNull(plugin.home()).rows.single()
            assertTrue(row.isLive)
            assertEquals("00:0${time / 1000}", row.time(time))
            return Display(f.state, f.rows, active, time, player.positionMs, f.hand)
        }
        val trace = mutableListOf<Display>()
        fun checkpoint(where: Hand?) {
            val before = display()
            trace += before
            if (where != stage || interruption == null) return
            val old = frame()
            val list = assertNotNull(plugin.home())
            val copies = List(2) { before.copy(state = before.state.copy(), rows = before.rows.toList()) }
            val prior = effects.toList()
            visit = null
            page = null
            fun focus(value: Boolean) {
                if (interruption == Interruption.FOLD) player.visible(value) else selection.focus(value)
            }
            focus(false)
            player.play()
            tick(90_000)
            assertFalse(voice.sounding)
            assertNull(plugin.home())
            assertFalse(choice.select(old, 0))
            assertEquals(Feedback.IGNORED, live.stop.press(old))
            fun restore(copy: Display, authority: RecorderSelector.Take?): Boolean {
                if (authority !== take || page != null || copy != before) return false
                publish(old.startedMs, old.targetMs, old.durationMs, old.hand)
                return true
            }
            assertFalse(restore(copies.first(), null))
            assertFalse(restore(copies.last(), RecorderSelector().start(room, "Room")))
            assertTrue(restore(copies.first(), take))
            assertFalse(restore(copies.last(), take))
            focus(true)
            assertFalse(player.playing)
            player.play()
            assertFailsWith<IllegalStateException> { RecordingPlayback(track, grant) }
            assertNull(live.timeMs(old, active + 90_000))
            assertFalse(plugin.open(list, 0))
            assertFalse(choice.select(old, 1))
            assertEquals(Feedback.IGNORED, live.stop.press(old))
            assertEquals(prior, effects)
            assertEquals(before, display())
            val fresh = assertNotNull(plugin.home())
            assertTrue(plugin.open(fresh, 0))
            assertFalse(plugin.open(fresh, 0))
            publish(old.startedMs, old.targetMs, old.durationMs, old.hand)
        }

        publish(0, 0, 0)
        tick(250)
        assertEquals(Feedback.SHAKE, live.stop.press(frame()))
        checkpoint(Hand.INERT)
        assertEquals(listOf("X", "A B"), choice.rows(frame()))
        assertTrue(choice.select(frame(), 1))
        tick(cut)
        checkpoint(null)
        assertEquals(2000 + cut, player.positionMs)
        assertEquals(cut * 5 / 2, display().displayed)
        tick(799 - cut)
        assertTrue(frame().rows.isEmpty())
        assertEquals(1997L, display().displayed)
        tick(1)
        assertEquals(2000L, display().displayed)
        assertFalse(choice.select(frame(), 1))
        assertFalse(arrivals.notice(frame(), 2, other, 2000))
        tick(499)
        assertFalse(voice.sounding)
        tick(1)
        assertTrue(voice.sounding)
        tick(400)
        assertTrue(live.stop.takePulse(frame()))
        checkpoint(Hand.NUDGED_RECORDER_STOP)
        assertEquals(1950L, active)
        assertEquals(2800L, display().displayed)
        assertEquals(3200L, player.positionMs)
        assertFalse(live.stop.takePulse(frame()))
        assertEquals(Feedback.ACT, live.stop.press(frame()))
        repeat(2) {
            publish(active, 2800, 0, Hand.NUDGED_RECORDER_STOP)
            assertEquals(Feedback.IGNORED, live.stop.press(frame()))
        }
        selection.withdraw()
        selection.withdraw()
        assertEquals(1, voice.releases)
        val resume = if (stage == null && interruption != null) listOf(2000 + cut) else emptyList()
        assertEquals(listOf(2000L) + resume + 2800L, voice.starts)
        assertEquals(listOf("y", "row@1050", "notice", "row@1950", "stop"), effects)
        assertEquals(listOf(RecordingRow(2000, null, "A B", true), RecordingRow.notification(2000),
            RecordingRow(2800, peer, "C", false)), frame().rows)
        assertTrue(selector.stop(take))
        return trace
    }
}
