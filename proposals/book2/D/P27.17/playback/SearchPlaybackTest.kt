package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.apps.recorder.live.LiveRecording
import studio.apps.recorder.live.StopControl
import studio.apps.recorder.play.RecordingView
import studio.apps.recorder.play.RecordingView.Action
import studio.apps.recorder.play.RecordingView.Request
import studio.apps.recorder.play.SearchPlayback
import studio.engine.LiveSearchFixture
import studio.engine.search.RecordingDestination
import studio.engine.syntheticSearch
import studio.kernel.ThreadId

class SearchPlaybackTest {
    private val search = syntheticSearch()
    private val hit = search("Amber")
    private val requests = mutableListOf<Request>()
    private val question = RecordingView.Question("q")
    private var selected = hit
    private val owner = SearchPlayback("one", hit, { selected }, { question }, requests::add)

    @Test fun liveStopAndRestoredResultUseTheExactCaptionAcrossAnArrivalAndALostAnswer() {
        val host = LiveSearchFixture()
        host.append(3)
        host.append(5, marker = true)
        host.append(8)
        var live: LiveRecording.Frame? = null
        lateinit var matches: List<RecordingDestination>
        val route = LiveRecording(host.thread, { live }) {
            live = null
            matches = host.stop()
        }
        val final = route.Frame(host.state, host.rows, StopControl.Hand.AWAITING_RECORDER_STOP, 0)
        live = final
        assertEquals(250L, route.timeMs(final, 0))
        assertEquals(StopControl.Feedback.ACT, route.stop.press(final))
        assertNull(route.frame())
        val result = matches.first()
        assertEquals(final.rows, result.rows.map { it.caption })
        var pending = question
        val screens = SearchPlayback("live-hit", result, { result }, { pending }) {
            requests += it
            error("reply lost")
        }
        val first = assertNotNull(screens.replace())
        val stale = assertNotNull(screens.resultMenu(first))
        val copy = assertNotNull(screens.save(first))
        val second = assertNotNull(screens.replace(copy.copy()))
        assertEquals("id-3", second.selected?.target?.messageId)
        assertEquals("id-8", second.highlighted?.target?.messageId)
        assertFalse(second.scrubber.playing)
        assertNull(second.longPress(1))
        stale.choose(Action.ANSWER)
        assertEquals(StopControl.Feedback.IGNORED, route.stop.press(final))
        val menu = assertNotNull(screens.resultMenu(second))
        assertFailsWith<IllegalStateException> { menu.choose(Action.ANSWER) }
        pending = RecordingView.Question(question.id)
        val restored = assertNotNull(screens.replace(copy.copy()))
        val replay = assertNotNull(screens.resultMenu(restored))
        assertEquals(listOf(Action.SAVE), replay.actions)
        replay.choose(Action.ANSWER)
        assertFalse(pending.answered)
        assertEquals<Request>(Request.Answer("q", RecordingView.MessageTarget(host.thread, "id-3")), requests.single())
    }

    @Test fun anotherQuestionCannotBorrowAnUnansweredOpeningEvenWithTheSameId() {
        var pending = question
        val screens = SearchPlayback("one", hit, { hit }, { pending }, requests::add)
        val view = assertNotNull(screens.replace())
        val menu = assertNotNull(screens.resultMenu(view))
        pending = RecordingView.Question(question.id)
        menu.choose(Action.ANSWER)
        val current = assertNotNull(screens.replace())
        assertEquals(listOf(Action.SAVE), assertNotNull(current.longPress(2)).actions)
        val retry = SearchPlayback("retry", hit, { hit }, { pending }, requests::add)
        val fresh = assertNotNull(retry.replace())
        assertNull(retry.resultMenu(current))
        assertNotNull(retry.resultMenu(fresh)).choose(Action.ANSWER)
        assertFalse(question.answered)
        assertEquals<Request>(Request.Answer("q", RecordingView.MessageTarget(hit.thread, "selected")), requests.single())
    }

    @Test fun anEvidenceOnlyOpeningCannotAcquireAQuestionOnRestore() {
        var pending: RecordingView.Question? = null
        val screens = SearchPlayback("saved", hit, { hit }, { pending }, requests::add)
        val copy = assertNotNull(screens.save(assertNotNull(screens.replace())))
        pending = question
        val view = assertNotNull(screens.replace(copy))
        val menu = assertNotNull(screens.resultMenu(view))
        assertEquals(listOf(Action.SAVE), menu.actions)
        menu.choose(Action.SAVE)
        assertEquals<Request>(Request.Save(RecordingView.MessageTarget(hit.thread, "selected")), requests.single())
    }

    @Test fun aDifferentTapAtTheSameOffsetOrAPlayingCursorCannotUseTheShortcut() {
        val view = assertNotNull(owner.replace())
        view.tap(3)
        assertNull(owner.resultMenu(view))
        val copy = assertNotNull(owner.save(view))
        val next = assertNotNull(owner.replace(copy))
        assertNull(owner.resultMenu(view))
        assertNull(owner.resultMenu(next))
        next.tap(hit.selectedRow)
        next.scrubber.play()
        next.scrubber.advanceBy(1)
        assertNull(owner.resultMenu(next))
        next.tap(hit.selectedRow)
        assertNotNull(owner.resultMenu(next)).choose(Action.SAVE)
        assertEquals<Request>(Request.Save(RecordingView.MessageTarget(hit.thread, "selected")), requests.single())
    }

    @Test fun liveReaderAndSearchAgreeOnTiedRowsAcrossFocusLossAndTwoCopies() {
        val host = LiveSearchFixture()
        var frame: LiveRecording.Frame? = null
        val route = LiveRecording(host.thread, { frame }) { error("no hand") }
        val heard = mutableListOf<RecorderA11y.Announcement>()
        val reader = RecorderA11y(route, { "Guest" }, "Stop", { 0L }, heard::add)
        fun present() {
            frame = route.Frame(host.state, host.rows, StopControl.Hand.INERT, 0L)
            assertNotNull(reader.present())
        }
        host.append(3)
        present()
        frame = null
        host.append(5, marker = true)
        host.append(8)
        assertNull(reader.present())
        assertEquals(listOf(3L, 8L), host.hits())
        assertEquals(1, heard.size)
        repeat(2) { present() }
        assertEquals(List<RecorderA11y.Announcement>(2) { RecorderA11y.PoliteLine("Guest", "Blue") }, heard)
        frame = null
        val matches = host.stop()
        assertEquals(listOf(0, 2), matches.map { it.selectedRow })
        assertEquals(listOf("id-3", null, "id-8"), matches.first().rows.map { it.messageId })
        for (hit in matches) {
            val screens = SearchPlayback("live-${hit.selectedRow}", hit, { hit }, { question }, requests::add)
            val view = assertNotNull(screens.replace())
            assertNull(view.longPress(1))
            assertNotNull(view.longPress(hit.selectedRow)).choose(Action.ANSWER)
        }
        assertEquals<Request>(Request.Answer("q", RecordingView.MessageTarget(host.thread, "id-3")), requests.single())
    }

    @Test fun sameTickHighlightsLastButOffersTheExactHitForEvidenceAndAnswers() {
        val view = assertNotNull(owner.replace())
        assertEquals(2, hit.selectedRow)
        assertEquals("Amber", view.rows[hit.selectedRow].text)
        assertEquals("Green", view.highlighted?.text)
        assertEquals(250L, view.scrubber.positionMs)
        assertFalse(view.scrubber.playing)
        assertEquals(listOf(100L, 250L, 250L), view.scrubber.ticksMs)
        assertNull(view.longPress(1))
        assertNotNull(view.longPress(hit.selectedRow)).choose(Action.SAVE)
        assertNotNull(view.longPress(hit.selectedRow)).choose(Action.ANSWER)
        val target = RecordingView.MessageTarget(ThreadId("studio"), "selected")
        assertEquals(listOf<Request>(Request.Save(target), Request.Answer("q", target)), requests)
    }

    @Test fun replayStartsFromZeroAndDisposalInvalidatesPendingActions() {
        val view = assertNotNull(owner.replace())
        assertEquals("no audio kept", view.audioNote)
        view.scrubber.play()
        view.scrubber.advanceBy(350)
        assertEquals(600L, view.scrubber.positionMs)
        assertFalse(view.scrubber.playing)
        view.scrubber.play()
        assertEquals(0L, view.scrubber.positionMs)
        assertNull(view.highlighted)
        view.scrubber.advanceBy(150)
        assertEquals("Blue", view.highlighted?.text)
        val old = assertNotNull(view.longPress(2))
        view.close()
        old.choose(Action.SAVE)
        assertEquals(emptyList(), requests)
    }

    @Test fun twoRolledBackScreensKeepTheExactRowAndCannotReissueALostAnswer() {
        val screens = SearchPlayback("one", hit, { search("Amber") }, { question }) {
            requests += it
            error("lost reply")
        }
        val first = assertNotNull(screens.replace())
        val old = assertNotNull(first.longPress(3))
        val saved = assertNotNull(screens.save(first))
        val copies = listOf(saved.copy(), saved.copy())
        val next = assertNotNull(screens.replace(saved))
        val menu = assertNotNull(next.longPress(hit.selectedRow))
        assertFailsWith<IllegalStateException> { menu.choose(Action.ANSWER) }
        for (copy in copies) {
            val view = assertNotNull(screens.replace(copy))
            assertFalse(view.scrubber.playing)
            assertEquals("Amber", view.selected?.text)
            assertEquals("Green", view.highlighted?.text)
            assertNull(view.longPress(1))
            old.choose(Action.SAVE)
            val restored = assertNotNull(view.longPress(hit.selectedRow))
            assertEquals(listOf(Action.SAVE), restored.actions)
            restored.choose(Action.ANSWER)
        }
        assertEquals<Request>(Request.Answer("q", RecordingView.MessageTarget(hit.thread, "selected")), requests.single())
    }

    @Test fun rolledBackCopiesCannotOverrideALaterTapAtTheSameOffset() {
        val first = assertNotNull(owner.replace())
        val saved = assertNotNull(owner.save(first))
        val copies = listOf(saved.copy(), saved.copy())
        val next = assertNotNull(owner.replace(saved))
        next.tap(3)
        val later = assertNotNull(owner.save(next))
        val current = assertNotNull(owner.replace(later))
        for (copy in copies) assertNull(owner.replace(copy))
        assertEquals("Green", current.selected?.text)
        assertNotNull(current.longPress(3)).choose(Action.SAVE)
        assertEquals<Request>(Request.Save(RecordingView.MessageTarget(hit.thread, "last")), requests.single())
    }

    @Test fun aDifferentHitOnTheSameTakeRetiresAPendingAnswerWithoutSpendingIt() {
        val view = assertNotNull(owner.replace())
        val menu = assertNotNull(view.longPress(hit.selectedRow))
        selected = search("Green")
        menu.choose(Action.ANSWER)
        assertFalse(question.answered)
        assertEquals(emptyList(), requests)
        assertNull(owner.save(view))
        selected = hit
        assertNull(owner.replace())
    }

    @Test fun rebuiltHistoryWithEqualRowsCannotSaveOrRestoreTheOldHit() {
        val saved = assertNotNull(owner.save(assertNotNull(owner.replace())))
        val view = assertNotNull(owner.replace(saved))
        val menu = assertNotNull(view.longPress(0))
        selected = syntheticSearch()("Amber")
        menu.choose(Action.SAVE)
        assertEquals(emptyList(), requests)
        assertNull(owner.replace(saved.copy()))
        assertNull(owner.replace(saved.copy()))
        assertNull(view.longPress(0))
    }

    @Test fun aWithdrawnOccurrenceCannotBeReopenedEvenIfItsHitIsStillSearchable() {
        var active = "one"
        val screens = SearchPlayback("one", hit, { hit.takeIf { _ -> active == it } }, { question }, requests::add)
        val saved = assertNotNull(screens.save(assertNotNull(screens.replace())))
        active = "two"
        assertNull(screens.replace(saved))
        assertNull(screens.replace())
    }
}
