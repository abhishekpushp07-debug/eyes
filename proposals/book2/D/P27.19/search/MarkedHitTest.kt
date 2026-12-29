package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingView
import studio.apps.recorder.play.RecordingView.Action
import studio.apps.recorder.play.RecordingView.Request
import studio.apps.recorder.play.searchResult
import studio.engine.markedHistory
import studio.engine.markedHit

class MarkedHitTest {
    private val history = markedHistory()
    private val hit = history("Amber")
    private var selected = hit
    private val audio = RecordingPlayback.Selection().apply { focus(true) }
    private val question = RecordingView.Question("q")
    private var currentQuestion: RecordingView.Question? = question
    private var duringQuestion: () -> Unit = {}
    private val sent = mutableListOf<Request>()
    private val screens = assertNotNull(audio.searchResult("take", hit, { id -> selected.takeIf { id == "take" } }, {
        duringQuestion()
        currentQuestion
    }, sent::add))
    private val track = screens.track
    private var now = 10L

    private class Clip : RecordingPlayback.VoiceClip {
        override var positionMs = 0L
        var fail = false
        var audible = false
        var releases = 0
        var confirm = true
        override fun seek(toMs: Long) {
            check(!fail)
            positionMs = toMs
        }
        override fun play(fromMs: Long, untilMs: Long) {
            check(fromMs == positionMs && untilMs == 8000L && releases == 0)
            audible = true
        }
        override fun pause() { audible = false }
        override fun fadeOut(durationMs: Long) = error("finished")
        override fun confirmSilence() = confirm && !audible
        override fun release() {
            check(!audible)
            releases++
        }
    }

    @Test fun failedSearchSeekClosesThePlayingClipAndDiscardsItsPendingMenu() {
        val clip = Clip()
        val first = assertNotNull(screens.replace(audio.select(track, clip)))
        val stale = assertNotNull(first.longPress(0))
        first.scrubber.play()
        clip.fail = true
        assertFailsWith<IllegalStateException> { first.tap(hit.selectedRow) }
        assertTrue(first.scrubber.isClosed)
        assertFalse(clip.audible)
        stale.choose(Action.ANSWER)
        assertTrue(sent.isEmpty())
        assertNull(screens.save(first))
        audio.withdraw()
        assertEquals(1, clip.releases)
        val next = assertNotNull(screens.replace(audio.select(track, Clip())))
        assertEquals(0L, next.scrubber.positionMs)
        assertNull(next.selected)
        screens.withdraw()
        audio.withdraw()
    }

    @Test fun oneCursorCarriesTheExactHitThroughMuteAndBackToVoice() {
        val clip = Clip()
        val first = assertNotNull(screens.replace(audio.select(track, clip)))
        first.tap(hit.selectedRow)
        assertEquals(5000L, clip.positionMs)
        assertNull(first.longPress(1))
        val stale = assertNotNull(first.longPress(hit.selectedRow))
        val saved = assertNotNull(screens.save(first))
        audio.withdraw()
        assertEquals(1, clip.releases)
        val muted = assertNotNull(screens.replaceMuted(saved) { now })
        assertEquals("no audio kept", muted.audioNote)
        assertEquals("selected", muted.selected?.target?.messageId)
        assertEquals(muted.selected, muted.highlighted)
        assertFalse(muted.scrubber.playing)
        stale.choose(Action.ANSWER)
        assertTrue(sent.isEmpty())
        assertNotNull(muted.longPress(hit.selectedRow)).choose(Action.ANSWER)
        assertEquals<Request>(Request.Answer("q", RecordingView.MessageTarget(hit.thread, "selected")), sent.single())
        muted.scrubber.play()
        now += 200
        val recent = assertNotNull(screens.save(muted))
        assertNull(recent.selected)
        assertEquals(5200L, recent.positionMs)
        assertNull(screens.replaceMuted(saved) { now })
        val next = Clip()
        val grant = audio.select(track, next)
        assertNull(screens.replaceMuted(recent) { now })
        assertNull(screens.replace(grant, saved))
        val restored = assertNotNull(screens.replace(grant, recent))
        assertFalse(restored.scrubber.playing)
        assertEquals(5200L, next.positionMs)
        assertEquals("selected", restored.highlighted?.target?.messageId)
        assertNull(restored.selected)
        assertEquals(listOf(Action.SAVE), assertNotNull(restored.longPress(hit.selectedRow)).actions)
        restored.scrubber.play()
        assertTrue(next.audible)
        screens.withdraw()
        audio.withdraw()
        assertEquals(1, next.releases)
    }

    @Test fun mutedFallbackCannotBypassAnUnconfirmedStop() {
        val clip = Clip().apply { confirm = false }
        val first = assertNotNull(screens.replace(audio.select(track, clip)))
        first.scrubber.play()
        assertFailsWith<IllegalStateException> { screens.save(first) }
        audio.withdraw()
        assertNull(screens.replaceMuted { now })
        assertEquals(0, clip.releases)
    }

    @Test fun plainFinishedTakeStillAcceptsATrailingSubmitAction() {
        val owner = audio.Finished("plain", track, { question }) { sent += it }
        val view = assertNotNull(owner.replaceMuted { now })
        assertNotNull(view.longPress(hit.selectedRow)).choose(Action.SAVE)
        assertEquals<Request>(Request.Save(RecordingView.MessageTarget(hit.thread, "selected")), sent.single())
        owner.withdraw()
    }

    @Test fun initialLookupRequiresTheExactHistoryBeforeAndAfterReadingTheQuestion() {
        selected = history("Green")
        assertNull(audio.searchResult("old", hit, { selected }, { error("stale lookup") }, sent::add))
        selected = hit
        assertNull(audio.searchResult("switch", hit, { selected }, {
            selected = markedHit()
            question
        }, sent::add))
        assertFalse(question.answered)
        assertTrue(sent.isEmpty())
    }

    @Test fun rebuildingAnEqualHistoryDuringAnswerLookupRetiresVoiceBeforeClaim() {
        val clip = Clip()
        val first = assertNotNull(screens.replace(audio.select(track, clip)))
        assertEquals(listOf(200L, 5000L, 7000L), first.scrubber.ticksMs)
        first.tap(hit.selectedRow)
        val copy = assertNotNull(screens.save(first))
        val playing = Clip()
        val view = assertNotNull(screens.replace(audio.select(track, playing), copy))
        view.scrubber.play()
        val menu = assertNotNull(view.longPress(hit.selectedRow))
        duringQuestion = { selected = markedHit() }
        menu.choose(Action.ANSWER)
        assertFalse(question.answered)
        assertTrue(sent.isEmpty())
        assertTrue(view.scrubber.isClosed)
        assertFalse(playing.audible)
        audio.withdraw()
        assertEquals(1, playing.releases)
        selected = hit
        repeat(2) { assertNull(screens.replaceMuted(copy.copy()) { now }) }
    }

    @Test fun sameIdReplacementDetachesOnlyTheAnswerAndNeedsAFreshOpening() {
        val clip = Clip()
        val view = assertNotNull(screens.replace(audio.select(track, clip)))
        view.tap(hit.selectedRow)
        view.scrubber.play()
        val pending = assertNotNull(view.longPress(hit.selectedRow))
        assertTrue(Action.ANSWER in pending.actions)
        val replacement = RecordingView.Question(question.id)
        duringQuestion = { currentQuestion = replacement }
        pending.choose(Action.ANSWER)
        assertFalse(question.answered)
        assertFalse(replacement.answered)
        assertTrue(sent.isEmpty())
        assertTrue(clip.audible)
        val saved = assertNotNull(screens.save(view))
        audio.withdraw()
        assertEquals(1, clip.releases)
        duringQuestion = {}
        currentQuestion = question
        val restored = assertNotNull(screens.replaceMuted(saved.copy()) { now })
        val evidence = assertNotNull(restored.longPress(hit.selectedRow))
        assertEquals(listOf(Action.SAVE), evidence.actions)
        evidence.choose(Action.SAVE)
        val target = RecordingView.MessageTarget(hit.thread, "selected")
        assertEquals<Request>(Request.Save(target), sent.single())
        screens.withdraw()

        currentQuestion = replacement
        val retry = assertNotNull(audio.searchResult("retry", hit, { selected }, { currentQuestion }, sent::add))
        val fresh = assertNotNull(retry.replaceMuted { now })
        pending.choose(Action.ANSWER)
        assertNotNull(fresh.longPress(hit.selectedRow)).choose(Action.ANSWER)
        assertEquals(listOf<Request>(Request.Save(target), Request.Answer("q", target)), sent)
        assertTrue(replacement.answered)
        assertFalse(question.answered)
        retry.withdraw()
    }

    @Test fun closingTheQuestionPreventsItsReturnOnEitherSavedCopy() {
        val view = assertNotNull(screens.replaceMuted { now })
        view.tap(hit.selectedRow)
        val saved = assertNotNull(screens.save(view))
        currentQuestion = null
        val first = assertNotNull(screens.replaceMuted(saved.copy()) { now })
        assertEquals(listOf(Action.SAVE), assertNotNull(first.longPress(hit.selectedRow)).actions)
        currentQuestion = question
        val second = assertNotNull(screens.replaceMuted(saved.copy()) { now })
        val menu = assertNotNull(second.longPress(hit.selectedRow))
        assertEquals(listOf(Action.SAVE), menu.actions)
        menu.choose(Action.ANSWER)
        assertFalse(question.answered)
        assertTrue(sent.isEmpty())
        screens.withdraw()
    }

    @Test fun lostReplyCannotReplayTheClaimThroughAVoiceOrSilentCopy() {
        val owner = assertNotNull(audio.searchResult("answer", hit, { selected }, { question }) { request ->
            assertTrue(question.answered)
            sent += request
            error("reply lost")
        })
        val view = assertNotNull(owner.replaceMuted { now })
        view.tap(hit.selectedRow)
        val old = assertNotNull(view.longPress(0))
        val saved = assertNotNull(owner.save(view))
        val clip = Clip()
        val playing = assertNotNull(owner.replace(audio.select(owner.track, clip), saved))
        playing.scrubber.play()
        val pending = assertNotNull(playing.longPress(hit.selectedRow))
        val failure = assertFailsWith<IllegalStateException> { pending.choose(Action.ANSWER) }
        assertEquals("reply lost", failure.message)
        assertTrue(question.answered)
        pending.choose(Action.ANSWER)
        old.choose(Action.ANSWER)
        val next = Clip()
        val voiced = assertNotNull(owner.replace(audio.select(owner.track, next), saved.copy()))
        assertFalse(clip.audible)
        assertEquals(1, clip.releases)
        assertFalse(voiced.scrubber.playing)
        assertEquals(5000L, next.positionMs)
        assertEquals(listOf(Action.SAVE), assertNotNull(voiced.longPress(0)).actions)
        audio.withdraw()
        assertEquals(1, next.releases)
        val silent = assertNotNull(owner.replaceMuted(saved.copy()) { now })
        val target = RecordingView.MessageTarget(hit.thread, "selected")
        assertEquals(target, silent.selected?.target)
        val menu = assertNotNull(silent.longPress(hit.selectedRow))
        assertEquals(listOf(Action.SAVE), menu.actions)
        menu.choose(Action.ANSWER)
        assertEquals<Request>(Request.Answer("q", target), sent.single())
        owner.withdraw()
    }

    @Test fun tiedSilentHitAnswersTheExactRowAndRejectsARetargetDuringLookup() {
        val tied = markedHistory(silent = true)
        val amber = tied("Amber")
        selected = amber
        val owner = assertNotNull(audio.searchResult("silent", amber, { selected }, {
            duringQuestion()
            question
        }, sent::add))
        val unused = Clip()
        assertNull(owner.replace(audio.select(owner.track, unused)))
        audio.withdraw()
        assertEquals(1, unused.releases)
        val view = assertNotNull(owner.replaceMuted { now })
        view.tap(amber.selectedRow)
        val copy = assertNotNull(owner.save(view))
        val restored = assertNotNull(owner.replaceMuted(copy) { now })
        assertFalse(restored.scrubber.hasSound)
        assertNull(restored.longPress(1))
        assertEquals("selected", restored.selected?.target?.messageId)
        assertEquals("last", restored.highlighted?.target?.messageId)
        val menu = assertNotNull(restored.longPress(amber.selectedRow))
        duringQuestion = { selected = tied("Green") }
        menu.choose(Action.ANSWER)
        assertTrue(restored.scrubber.isClosed)
        assertFalse(question.answered)
        assertTrue(sent.isEmpty())
        selected = amber
        val retry = assertNotNull(audio.searchResult("retry", amber, { tied("Amber") }, { question }, sent::add))
        val fresh = assertNotNull(retry.replaceMuted { now })
        fresh.tap(amber.selectedRow)
        assertNotNull(fresh.longPress(amber.selectedRow)).choose(Action.ANSWER)
        assertEquals<Request>(Request.Answer("q", RecordingView.MessageTarget(amber.thread, "selected")), sent.single())
        retry.withdraw()
    }

    @Test fun changingOnlyTheTargetInvalidatesAPendingEvidenceSave() {
        val view = assertNotNull(screens.replaceMuted { now })
        val menu = assertNotNull(view.longPress(hit.selectedRow))
        selected = history("Green")
        menu.choose(Action.SAVE)
        assertTrue(view.scrubber.isClosed)
        assertTrue(sent.isEmpty())
    }

    @Test fun changedSelectionDuringRestoreSeekCannotPublishOrReuseTheClip() {
        val clip = Clip()
        val handle = object : RecordingPlayback.VoiceClip by clip {
            override fun seek(toMs: Long) {
                clip.seek(toMs)
                selected = history("Green")
            }
        }
        val grant = audio.select(track, handle)
        assertNull(screens.replace(grant))
        assertNull(screens.replace(grant))
        audio.withdraw()
        assertEquals(1, clip.releases)
    }
}
