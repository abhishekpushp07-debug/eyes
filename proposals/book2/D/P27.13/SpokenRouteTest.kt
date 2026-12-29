package review.d1

import kotlin.test.*
import studio.apps.recorder.live.*
import studio.engine.director.*
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile

/** A synthetic writer supplies effects, replies and retries. Only this test sees engine internals. */
class SpokenRouteTest {
    @Test fun twoRetriesThenAReplyAndSearchWithTheSameLiveClock() {
        val thread = ThreadId("room")
        val selector = RecorderSelector()
        val take = assertNotNull(selector.start(thread, "Room"))
        var frame: LiveRecording.Frame? = null
        val live = LiveRecording(thread, { frame }) { error("stop") }
        var prompt: SpokenChoice? = null
        val choices = listOf(SpokenChoice.Option("a", "blue"), SpokenChoice.Option("b", "green"))
        val journal = mutableListOf<String>()
        var search = false
        var tokens = 0
        var seq = 0L
        fun update(at: Long) {
            val state = selector.recorder as RecorderState.Live
            frame = live.Frame(state, selector.recordingRows(thread), StopControl.Hand.INERT,
                at, state.elapsedMs + 2000, 1000)
        }
        lateinit var speech: SpeechReveal
        fun offer() {
            prompt = SpokenChoice(live, choices, { prompt }) { _, picked ->
                prompt = null
                journal += picked.id
                val offset = seq * 1000
                val reply = if (picked.id == "a") "again" else "done"
                speech.enqueue(SpeechReveal.Line(ContactId("me"), picked.words, SpeechProfile(), offset + 1000, true))
                speech.enqueue(SpeechReveal.Line(ContactId("peer"), reply, SpeechProfile(), offset + 2000))
                speech.tap()
            }
        }
        speech = SpeechReveal(thread, PacingMath(), Pace.NORMAL) { at, event ->
            when (event) {
                is SpeechReveal.Speaking -> assertTrue(selector.speaking(take, event.contact))
                is SpeechReveal.Revealed -> {
                    assertTrue(selector.reveal(take, ++seq, event.row))
                    if (!event.row.mine) {
                        if (journal.last() == "a") offer() else {
                            tokens++
                            search = true
                        }
                    }
                }
                is SpeechReveal.ForeignNotice -> error("notice")
            }
            update(at)
        }
        update(0)
        offer()
        for (i in 0..2) {
            val attempt = assertNotNull(prompt)
            val page = assertNotNull(live.frame())
            assertEquals(listOf("blue", "green"), attempt.rows(page))
            assertTrue(attempt.select(page, if (i < 2) 0 else 1))
            assertEquals(ContactId("me"), assertNotNull(live.frame()).state.speaking)
            speech.advanceTo(i * 1300L + 1299)
            assertNull(prompt)
            assertFalse(search)
            assertEquals(0, tokens)
            speech.advanceTo(i * 1300L + 1300)
        }
        assertEquals(listOf("a", "a", "b"), journal)
        assertEquals(1, tokens)
        assertTrue(search)
        val header = assertNotNull(live.frame())
        assertEquals(listOf("blue", "again", "blue", "again", "green", "done"), header.rows.map { it.text })
        assertEquals(6000L, live.timeMs(header, 3900))
        assertEquals(7000L, live.timeMs(header, 4400))
        assertEquals(thread, header.state.thread)
    }
}
