package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.director.SpeechReveal
import studio.engine.director.SpeechReveal.Event
import studio.engine.director.SpeechReveal.ForeignNotice
import studio.engine.director.SpeechReveal.Line
import studio.engine.director.SpeechReveal.Revealed
import studio.engine.director.SpeechReveal.Speaking
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState.Live
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile

class SpeechRevealTest {
    private val room = ThreadId("room")
    private val speaker = ContactId("guest")
    private val me = ContactId("me")
    private val words = List(30) { "blue" }.joinToString(" ")
    private val first = Line(speaker, words, SpeechProfile(), 0)
    private val answer = Line(ContactId("peer"), "Green.", SpeechProfile(answerPauseMs = 800), 30_000)
    private val notice = ForeignNotice(ThreadId("other"), 24_000)
    private val events = mutableListOf<Pair<Long, Event>>()
    private val selector = RecorderSelector()
    private val take = checkNotNull(selector.start(room, "Room"))
    private var seq = 0L

    private fun recording(pace: Pace = Pace.NORMAL, math: PacingMath = PacingMath()) =
        SpeechReveal(room, math, pace) { at, event ->
            events.add(at to event)
            assertTrue(when (event) {
                is Speaking -> selector.speaking(take, event.contact)
                is Revealed -> selector.reveal(take, seq++, event.row)
                is ForeignNotice -> selector.notice(take, seq++, event.context, event.offsetMs)
            })
        }

    private fun row(line: Line) = RecordingRow(line.offsetMs, line.contact.takeUnless { line.mine }, line.text, line.mine)

    @Test fun firstLinePublishesNoWordsUntilItsLastMillisecond() {
        val director = recording()
        director.enqueue(first)
        director.advanceTo(11_999)
        assertEquals(listOf(0L to Speaking(speaker, 12_000)), events.toList())
        assertEquals(Live(room, "Room", 0, speaker), selector.recorder)
        assertTrue(selector.recordingRows(room).isEmpty())
        director.advanceTo(12_000)
        assertEquals(12_000L to Revealed(row(first)), events.last())
        assertEquals(Live(room, "Room", 0, null), selector.recorder)
        assertEquals(listOf(row(first)), selector.recordingRows(room))
    }

    @Test fun fastUsesSeparateSpeechAndPauseFractionsWithNoTypingCap() {
        val director = recording(Pace.FAST, PacingMath(fastTypingMultiplier = 0.6, fastMultiplier = 0.25))
        director.enqueue(first)
        director.enqueue(answer)
        director.advanceTo(7_199)
        assertEquals(listOf(0L to Speaking(speaker, 7_200)), events.toList())
        director.advanceTo(7_399)
        assertEquals(7_200L to Revealed(row(first)), events.last())
        director.advanceTo(7_400)
        assertEquals(7_400L to Speaking(answer.contact, 390), events.last())
        director.advanceTo(7_790)
        assertEquals(7_790L to Revealed(row(answer)), events.last())
        assertEquals(Live(room, "Room", 30_000, null), selector.recorder)
    }

    @Test fun noticeConsumesNoTimeAndCarriesNoPreview() {
        val director = recording()
        listOf(first, notice, answer).forEach(director::enqueue)
        director.advanceTo(13_450)
        assertEquals(
            listOf(
                0L to Speaking(speaker, 12_000),
                12_000L to Revealed(row(first)),
                12_000L to notice,
                12_800L to Speaking(answer.contact, 650),
                13_450L to Revealed(row(answer)),
            ),
            events.toList(),
        )
        assertEquals(
            listOf(row(first), RecordingRow(24_000, null, "", false), row(answer)),
            selector.recordingRows(room),
        )
    }

    @Test fun hurryNeverAnswersForThePlayerAndDuplicateTapsDoNotRestartSpeech() {
        val director = recording()
        val mine = Line(me, "Blue", SpeechProfile(), 17, mine = true)
        director.enqueue(mine)
        director.hurry()
        director.advanceTo(5_000)
        assertTrue(events.isEmpty())
        director.tap()
        director.advanceTo(5_399)
        director.tap()
        assertEquals(listOf(5_000L to Speaking(me, 400)), events.toList())
        director.advanceTo(5_400)
        assertEquals(5_400L to Revealed(row(mine)), events.last())
        assertEquals(listOf(RecordingRow(17, null, "Blue", true)), selector.recordingRows(room))
    }

    @Test fun hurryFinishesOneLineOrItsPendingPauseWithoutAStaleWakeup() {
        val director = recording()
        director.enqueue(first)
        director.enqueue(answer)
        director.advanceTo(700)
        director.hurry()
        director.advanceTo(710)
        assertEquals(700L to Revealed(row(first)), events.last())
        director.hurry()
        director.advanceTo(20_000)
        assertEquals(
            listOf(
                0L to Speaking(speaker, 12_000),
                700L to Revealed(row(first)),
                710L to Speaking(answer.contact, 0),
                710L to Revealed(row(answer)),
            ),
            events.toList(),
        )
    }

    @Test fun instantAndTiedOffsetsStillRespectTheTapAndOrder() {
        val director = recording(Pace.INSTANT)
        val mine = first.copy(contact = me, mine = true)
        director.enqueue(mine)
        director.enqueue(notice.copy(offsetMs = 0))
        director.enqueue(first)
        assertTrue(events.isEmpty())
        director.tap()
        assertEquals(listOf(row(mine), RecordingRow.notification(0), row(first)), selector.recordingRows(room))
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L), events.map { it.first })
    }

    @Test fun rejectLocalNoticesBackwardsTimeAndInvalidOffsetsBeforeMutation() {
        val director = recording()
        director.advanceTo(1)
        assertFailsWith<IllegalArgumentException> { director.advanceTo(0) }
        assertFailsWith<IllegalArgumentException> { director.enqueue(notice.copy(context = room)) }
        assertFailsWith<IllegalArgumentException> { director.enqueue(first.copy(offsetMs = -1)) }
        assertFailsWith<IllegalArgumentException> { director.enqueue(first.copy(text = " ")) }
        director.enqueue(first)
        director.enqueue(notice)
        assertFailsWith<IllegalArgumentException> { director.enqueue(first) }
        director.advanceTo(12_001)
        assertEquals(12_001L to notice, events.last())
    }

    @Test fun interruptedDeliveryCannotReenterOrRepeatAnEvent() {
        lateinit var director: SpeechReveal
        director = SpeechReveal(room, PacingMath(), Pace.NORMAL) { at, event ->
            events.add(at to event)
            assertFailsWith<IllegalStateException> { director.advanceTo(80_000) }
            assertFailsWith<IllegalStateException> { director.enqueue(notice) }
            assertFailsWith<IllegalStateException> { director.tap() }
            assertFailsWith<IllegalStateException> { director.hurry() }
            if (event is Speaking) throw UnsupportedOperationException()
        }
        assertFailsWith<UnsupportedOperationException> { director.enqueue(first) }
        director.advanceTo(600)
        director.hurry()
        director.advanceTo(20_000)
        assertEquals(listOf(0L to Speaking(speaker, 12_000), 600L to Revealed(row(first))), events.toList())
    }
}
