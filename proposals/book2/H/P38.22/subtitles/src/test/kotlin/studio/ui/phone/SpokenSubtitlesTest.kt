package studio.ui.phone

import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.media.FakeLineClips
import studio.media.audio.SpokenLinePlayer
import studio.media.call.CallAudio
import studio.media.call.CallOccurrence
import studio.media.call.VoiceOwner
import studio.media.call.VoicePath
import studio.script.model.ir.SpokenMarks
import studio.ui.phone.speech.CaptionLayout
import studio.ui.phone.speech.PoliteReader
import studio.ui.phone.speech.SpeakingState
import studio.ui.phone.speech.SpeechEvent
import studio.ui.phone.speech.SpokenA11yHost
import studio.ui.phone.speech.SpokenSubtitles
import studio.ui.phone.speech.SubtitleLines

class SpokenSubtitlesTest {
    private val clips = FakeLineClips()
    private val path = VoicePath()
    private val owner = VoiceOwner(VoiceOwner.Kind.CALL)
    private val starts = mutableListOf(0, 400, 800)
    private val marks = SpokenMarks(AssetId("sample"), starts, "right")
    private val host = SpokenA11yHost(true, true) { error("unexpected default output") }
    private val reads = mutableListOf<String>()
    private val sounds = mutableListOf<String>()
    private val captions = mutableListOf<SubtitleLines.Line>()
    private val texts = mutableMapOf("0" to "aa bb", "1" to "cc dd")
    private lateinit var event: (SpeechEvent) -> Unit
    private fun newSurface(ui: CoroutineContext) = SpokenSubtitles(
        host, SpokenLinePlayer(clips, path),
        SubtitleLines(mapOf(marks.asset to "en")) { lang, key -> if (lang == "fr") texts[key] else null },
        ui,
        PoliteReader(post = { token, emit ->
            reads.add(token.text)
            event = emit
            true
        }, cancel = { error("unexpected cancel") }),
        sounds::add, captions::add,
    )

    private val surface = newSurface(EmptyCoroutineContext)
    private var profileMs = 400L
    private var elapsed = 123L

    private fun present(
        id: Long,
        index: Int,
        descriptions: List<String> = emptyList(),
        grant: VoiceOwner = owner,
        target: SpokenSubtitles = surface,
        callListening: (() -> Boolean)? = null,
    ) = target.present(
        id, marks, index, 1000, grant, SpeakingState(ContactId("test"), "src $index", false, profileMs) { elapsed },
        index.toString(), "fr", "A • ", descriptions, callListening,
    )

    @Test fun originalIsVisualOnlyAndMuteReadsTheTranslationOnceAfterSilence() {
        repeat(2) { assertTrue(present(1, 0)) }
        val line = captions.single()
        clips.positionMs = 100
        assertEquals(100L, line.caption.elapsedMs())
        assertEquals("src 0", line.display(true).text)
        assertEquals("aa bb", line.display(false).text)
        assertEquals(1, clips.plays)
        assertTrue(reads.isEmpty())
        repeat(2) { host.output(true, false) }
        assertEquals(30, clips.cutMs)
        assertTrue(reads.isEmpty())
        clips.drain(false)
        assertEquals(400L, line.caption.elapsedMs())
        present(1, 0)
        assertEquals(listOf("A • aa bb"), reads)
    }

    @Test fun reattachingBeforeEitherStartRunsKeepsTheSilentClockAcrossRenewedCallFocus() {
        val ui = SpokenSurfaceTest.Ui()
        val queued = newSurface(ui)
        val audio = CallAudio(path) {}
        val call = CallOccurrence(false)
        check(audio.select(call))
        fun focus() = checkNotNull(audio.listen(call, null, "line"))
        val old = focus()
        val grant = checkNotNull(path.current.value)
        val checks = mutableListOf<Long>()
        profileMs = 800
        elapsed = 200
        assertTrue(present(1, 0, grant = grant, target = queued) {
            checks.add(captions.single().caption.elapsedMs())
            audio.holdsVoice(call, grant) && audio.listening(call, old)
        })
        val first = captions.single()
        assertEquals(100L, first.caption.elapsedMs())
        host.setAttached(1, false)
        check(audio.pause(call, old))
        val fresh = focus()
        assertSame(grant, path.current.value)
        host.setAttached(1, true)
        assertEquals(2, ui.pending)
        elapsed = 300
        ui.runNext()
        assertTrue(checks.isEmpty())
        assertTrue(reads.isEmpty())
        assertEquals(150L, first.caption.elapsedMs())
        elapsed = 400
        ui.drain()
        assertEquals(listOf(200L), checks)
        assertEquals(200L, first.caption.elapsedMs())
        assertEquals(0, clips.opens)
        assertEquals(0, clips.plays)
        assertEquals(0, clips.cuts)
        assertSame(first, captions.single())
        assertEquals(listOf("A • aa bb"), reads)
        event(SpeechEvent.FINISHED)
        event(SpeechEvent.DRAINED)
        elapsed = 600
        assertEquals(300L, first.caption.elapsedMs())
        assertTrue(present(2, 1, grant = grant, target = queued) { audio.listening(call, fresh) })
        ui.drain()
        assertEquals(400L, first.caption.elapsedMs())
        assertEquals(1, clips.plays)
        clips.positionMs = 550
        assertEquals(150L, captions.last().caption.elapsedMs())
        clips.drain(true)
        ui.drain()
        assertEquals(listOf("A • aa bb"), reads)
        assertSame(grant, path.current.value)
        check(audio.end(call))
    }

    @Test fun replacementInsideTheMutedProfileReadRetiresOnlyTheOldClock() {
        host.output(readerOn = true, soundOn = false)
        var samples = 0
        val spoken = SpeakingState(ContactId("test"), "src 0", false, 800) {
            samples++
            host.output(readerOn = true, soundOn = true)
            assertTrue(present(2, 1))
            clips.positionMs = 550
            clips.onPosition = { fail("Retired caption sampled the replacement") }
            200L
        }
        assertTrue(surface.present(1, marks, 0, 1000, owner, spoken, "0", "fr"))
        val first = captions.single().caption
        assertEquals(listOf("aa bb"), reads)
        event(SpeechEvent.FINISHED)
        event(SpeechEvent.DRAINED)
        assertEquals(400L, first.elapsedMs())
        host.skip(1)
        assertEquals(400L, first.elapsedMs())
        assertEquals(1, samples)
        clips.onPosition = {}
        assertEquals(150L, captions.last().caption.elapsedMs())
        assertEquals(1, clips.plays)
        assertEquals(0, clips.cuts)
        clips.drain(true)
        assertEquals(listOf("aa bb"), reads)
    }

    @Test fun playbackStartingInsideTheProfileReadUsesTheCurrentClipPosition() {
        val ui = SpokenSurfaceTest.Ui()
        val queued = newSurface(ui)
        var samples = 0
        val spoken = SpeakingState(ContactId("test"), "src 0", false, 800) {
            samples++
            ui.drain()
            clips.positionMs = 175
            200L
        }
        assertTrue(queued.present(1, marks, 0, 1000, owner, spoken, "0", "fr"))
        val caption = captions.single().caption
        assertEquals(0, clips.opens)
        assertEquals(175L, caption.elapsedMs())
        clips.positionMs = 250
        assertEquals(250L, caption.elapsedMs())
        assertEquals(1, samples)
        assertEquals(1, clips.plays)
        clips.drain(true)
        ui.drain()
        assertEquals(400L, caption.elapsedMs())
        assertTrue(reads.isEmpty())
    }

    @Test fun skipInsideTheProfileReadWithdrawsTheQueuedStartAndCompletesTheCaption() {
        val ui = SpokenSurfaceTest.Ui()
        val queued = newSurface(ui)
        var samples = 0
        val spoken = SpeakingState(ContactId("test"), "src 0", false, Long.MAX_VALUE) {
            samples++
            host.skip(1)
            Long.MAX_VALUE / 2
        }
        assertTrue(queued.present(1, marks, 0, 1000, owner, spoken, "0", "fr"))
        val caption = captions.single().caption
        assertEquals(400L, caption.elapsedMs())
        ui.drain()
        assertEquals(400L, caption.elapsedMs())
        assertEquals(1, samples)
        assertEquals(0, clips.opens)
        assertTrue(reads.isEmpty())
    }

    @Test fun muteDuringPositionReadCannotLendTheRenewedCallClockToTheRetiredCaption() {
        val audio = CallAudio(path) {}
        val call = CallOccurrence(false)
        check(audio.select(call))
        fun focus() = checkNotNull(audio.listen(call, null, "line"))
        val old = focus()
        val grant = checkNotNull(path.current.value)
        assertTrue(present(1, 0, grant = grant) { audio.listening(call, old) })
        val first = captions.single().caption
        val confirm = checkNotNull(clips.listener)
        clips.loseCutReply = true
        clips.onCut = { clips.drain(false) }
        clips.onPosition = {
            clips.onPosition = {}
            host.output(readerOn = true, soundOn = false)
            host.reconcile()
            assertTrue(reads.isEmpty())
            assertEquals(1, clips.cuts)
            assertEquals(30, clips.cutMs)
            confirm(false)
            assertEquals(listOf("A • aa bb"), reads)
            event(SpeechEvent.FINISHED)
            event(SpeechEvent.DRAINED)
            check(audio.pause(call, old))
            val fresh = focus()
            assertSame(grant, path.current.value)
            host.output(readerOn = true, soundOn = true)
            assertTrue(present(2, 1, grant = grant) { audio.listening(call, fresh) })
            clips.positionMs = 550
            assertEquals(150L, captions.last().caption.elapsedMs())
        }
        assertEquals(400L, first.elapsedMs())
        confirm(false)
        host.skip(1)
        clips.onPosition = { fail("Retired caption sampled the new line") }
        assertEquals(400L, first.elapsedMs())
        clips.onPosition = {}
        assertEquals(150L, captions.last().caption.elapsedMs())
        assertEquals(1, clips.opens)
        assertEquals(2, clips.plays)
        assertEquals(1, clips.cuts)
        clips.drain(true)
        assertEquals(listOf("A • aa bb"), reads)
        assertSame(grant, path.current.value)
        check(audio.end(call))
    }

    @Test fun losingCallFocusWhileOpeningReadsTheTranslationOnceAtTheSilentProfilePace() {
        val audio = CallAudio(path) {}
        val call = CallOccurrence(false)
        check(audio.select(call))
        val listener = checkNotNull(audio.listen(call, null, "line"))
        val grant = checkNotNull(path.current.value)
        clips.onOpen = {
            assertEquals(123L, captions.single().caption.elapsedMs())
            check(audio.pause(call, listener))
        }
        repeat(2) {
            assertTrue(present(1, 0, grant = grant) {
                audio.holdsVoice(call, grant) && audio.listening(call, listener)
            })
        }
        assertEquals(1, clips.opens)
        assertEquals(0, clips.plays)
        assertEquals(0, clips.cuts)
        assertEquals(listOf("A • aa bb"), reads)
        assertEquals(123L, captions.single().caption.elapsedMs())
        assertSame(grant, path.current.value)
        event(SpeechEvent.FINISHED)
        event(SpeechEvent.DRAINED)
        check(audio.end(call))
    }

    @Test fun mutedDescriptionDrainsBeforeTheTranslatedCaption() {
        host.output(true, false)
        repeat(2) { present(1, 0, listOf("[tone]")) }
        event(SpeechEvent.FINISHED)
        assertEquals(listOf("[tone]"), sounds)
        assertEquals(sounds, reads)
        assertTrue(captions.isEmpty())
        event(SpeechEvent.DRAINED)
        assertEquals(listOf("[tone]", "A • aa bb"), reads)
        assertEquals(123L, captions.single().caption.elapsedMs())
        assertEquals(0, clips.opens)
    }

    @Test fun skipDuringMuteDropsTheFallbackAndCannotReadOrRestartTheSkippedLine() {
        present(1, 0)
        host.output(true, false)
        host.skip(1)
        present(1, 0)
        present(2, 1)
        assertTrue(reads.isEmpty())
        clips.drain(false)
        host.skip(1)
        assertEquals(listOf("A • cc dd"), reads)
        assertEquals(1, clips.plays)
        assertEquals(1, clips.cuts)
    }

    @Test fun replacementUsesItsOwnTextAndSpanEvenOnTheSameCallGrant() {
        check(path.acquire(owner))
        present(1, 0)
        val old = captions.single()
        val late = checkNotNull(clips.listener)
        present(2, 1)
        texts.clear()
        starts.clear()
        assertEquals(1, captions.size)
        assertEquals(1, clips.plays)
        clips.drain(false)
        late(false)
        host.skip(1)
        assertEquals(2, clips.plays)
        assertEquals(400L, clips.positionMs)
        assertEquals(800, clips.endMs)
        assertEquals(400L, old.caption.elapsedMs())
        val current = captions.last()
        assertEquals("cc dd", current.caption.text)
        assertEquals(0L, current.caption.elapsedMs())
        clips.positionMs = 550
        assertEquals(150L, current.caption.elapsedMs())
        assertEquals(400L, old.caption.elapsedMs())
        clips.drain(true)
        assertTrue(reads.isEmpty())
        assertSame(owner, path.current.value)
    }

    @Test fun missingTranslationPreservesTheSourceAndInvalidSpanCannotStartAudio() {
        texts.clear()
        host.output(true, false)
        assertTrue(present(1, 0))
        assertFalse(captions.single().hasOriginal)
        assertEquals(123L, captions.single().caption.elapsedMs())
        event(SpeechEvent.FINISHED)
        event(SpeechEvent.DRAINED)
        host.output(true, true)
        assertFalse(present(2, 3))
        assertEquals(listOf("A • src 0", "A • src 3"), reads)
        assertEquals(0, clips.opens)
    }

    @Test fun mutedTranslationUsesProfilePaceAndOriginalDoesNotRestartTheReveal() {
        host.output(readerOn = true, soundOn = false)
        profileMs = 800
        elapsed = 0
        present(1, 0)
        val line = captions.single()
        val layout = CaptionLayout(emptyList(), line.caption, { "A" }, "label")
        assertEquals(0, layout.drawLast(false) { _, _, _ -> })
        elapsed = 400
        assertEquals("src 0", line.display(true).text)
        assertEquals(2, layout.drawLast(false) { _, _, _ -> })
        assertEquals(5, layout.drawLast(true) { _, _, _ -> })
        elapsed = 600
        repeat(2) { present(1, 0) }
        assertEquals(300L, line.display(false).elapsedMs())
        elapsed = Long.MAX_VALUE
        assertEquals(400L, line.caption.elapsedMs())
        assertEquals(listOf("A • aa bb"), reads)
        assertEquals(1, captions.size)
        assertEquals(0, clips.opens)
    }

    @Test fun refusedVoiceUsesProfileEvenWithoutAReaderAndRetiresOnReplacement() {
        host.output(readerOn = false, soundOn = true)
        val other = VoiceOwner(VoiceOwner.Kind.NOTE)
        check(path.acquire(other))
        profileMs = 800
        elapsed = 200
        present(1, 0)
        val old = captions.single()
        assertEquals(100L, old.caption.elapsedMs())
        assertSame(other, path.current.value)
        assertEquals(0, clips.opens)
        path.release(other)
        present(2, 1)
        clips.positionMs = 650
        assertEquals(250L, captions.last().caption.elapsedMs())
        assertEquals(400L, old.caption.elapsedMs())
        assertTrue(reads.isEmpty())
        clips.drain(true)
        assertEquals(400L, captions.last().caption.elapsedMs())
    }

    @Test fun rejectedClipReadsOnceAndSkipRetiresItsSilentClock() {
        clips.reject = true
        profileMs = 1600
        elapsed = 800
        present(1, 0)
        assertEquals(200L, captions.single().caption.elapsedMs())
        assertEquals(listOf("A • aa bb"), reads)
        event(SpeechEvent.FINISHED)
        event(SpeechEvent.DRAINED)
        host.skip(1)
        present(1, 0)
        assertEquals(400L, captions.single().caption.elapsedMs())
        assertEquals(1, clips.opens)
        assertEquals(0, clips.plays)
        assertEquals(1, reads.size)
    }

    @Test fun mutedStaticCaptionIsCompleteAtZeroElapsedTime() {
        host.output(readerOn = true, soundOn = false)
        profileMs = 0
        elapsed = 0
        present(1, 0)
        val layout = CaptionLayout(emptyList(), captions.single().caption, { "A" }, "label")
        assertEquals(5, layout.drawLast(false) { _, _, _ -> })
        assertEquals(listOf("A • aa bb"), reads)
        assertEquals(0, clips.opens)
    }

    @Test fun longProfileKeepsItsFractionBeyondTheMediaDurationRange() {
        host.output(readerOn = false, soundOn = false)
        profileMs = Long.MAX_VALUE
        elapsed = Long.MAX_VALUE / 2
        present(1, 0)
        val caption = captions.single().caption
        assertEquals(200L, caption.elapsedMs())
        elapsed = Long.MAX_VALUE
        assertEquals(400L, caption.elapsedMs())
        assertEquals(0, clips.opens)
    }

    @Test fun mutedTranslationKeepsItsFinalSpaceUntilTheLongProfileEnds() {
        host.output(readerOn = true, soundOn = false)
        profileMs = Long.MAX_VALUE
        texts["0"] = "aa bb "
        elapsed = profileMs - 1
        assertTrue(present(1, 0))
        val caption = captions.single().caption
        val layout = CaptionLayout(emptyList(), caption, { "A" }, "label")
        assertEquals(399L, caption.elapsedMs())
        assertEquals(5, layout.drawLast(false) { _, _, _ -> })
        elapsed = profileMs
        assertEquals(400L, caption.elapsedMs())
        assertEquals(6, layout.drawLast(false) { _, _, _ -> })
        assertEquals(listOf("A • aa bb "), reads)
        assertEquals(0, clips.opens)
    }

    @Test fun longProfileRoundsAtTheHalfMillisecondAndClampsNegativeElapsedTime() {
        host.output(readerOn = false, soundOn = false)
        profileMs = Long.MAX_VALUE - Long.MAX_VALUE % 800
        assertTrue(present(1, 0))
        val caption = captions.single().caption
        elapsed = Long.MIN_VALUE
        assertEquals(0L, caption.elapsedMs())
        elapsed = profileMs / 800 - 1
        assertEquals(0L, caption.elapsedMs())
        elapsed++
        assertEquals(1L, caption.elapsedMs())
        elapsed = Long.MAX_VALUE
        assertEquals(400L, caption.elapsedMs())
    }

    @Test fun refusedVoiceKeepsExactMillisecondsAcrossALargeMatchingSpan() {
        clips.reject = true
        clips.durationMs = Int.MAX_VALUE
        profileMs = Int.MAX_VALUE.toLong()
        elapsed = profileMs - 1
        val spoken = SpeakingState(ContactId("test"), "src", false, profileMs) { elapsed }
        val take = marks.copy(startsMs = listOf(0))
        assertTrue(surface.present(1, take, 0, Int.MAX_VALUE, owner, spoken, "0", "fr"))
        val caption = captions.single().caption
        assertEquals(elapsed, caption.elapsedMs())
        elapsed = profileMs
        assertEquals(profileMs, caption.elapsedMs())
        assertEquals(listOf("aa bb"), reads)
        assertEquals(0, clips.plays)
    }
}
