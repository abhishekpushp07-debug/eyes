package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import studio.kernel.AssetId
import studio.media.FakeLineClips
import studio.media.audio.SpokenLinePlayer
import studio.media.call.CallAudio
import studio.media.call.CallOccurrence
import studio.media.call.VoiceOwner
import studio.media.call.VoicePath
import studio.script.model.ir.SpokenMarks
import studio.ui.phone.speech.PoliteReader
import studio.ui.phone.speech.SpeechEvent
import studio.ui.phone.speech.SpokenA11y.Line
import studio.ui.phone.speech.SpokenA11yHost
import studio.ui.phone.speech.SpokenOutput
import studio.ui.phone.speech.voiceFor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

class SpokenLineOutputTest {
    private val clips = FakeLineClips()
    private val path = VoicePath()
    private val player = SpokenLinePlayer(clips, path)
    private val starts = mutableListOf(0, 400, 800)
    private val marks = SpokenMarks(AssetId("sample"), starts)
    private val first = Line(1, "A", voiced = true)
    private val owner = VoiceOwner(VoiceOwner.Kind.RECORDING)
    private val spoken = mutableListOf<String>()
    private lateinit var readerEvent: (SpeechEvent) -> Unit
    private val reader = PoliteReader(
        post = { request, receive ->
            spoken.add(request.text)
            readerEvent = receive
            true
        },
        cancel = { error("unexpected reader cancellation") },
    )

    private fun surface(
        occurrence: Long,
        grant: VoiceOwner,
        ui: CoroutineContext = EmptyCoroutineContext,
        callListening: (() -> Boolean)? = null,
    ) = SpokenOutput(
        show = {},
        readPolitely = reader::read,
        speak = player.voiceFor(occurrence, marks, 1, grant, ui, callListening),
    )

    private val host = SpokenA11yHost(true, true, surface(1, owner))

    @Test fun skippedQueuedCallCannotSpeakOrReclaimItsLostGrant() {
        val ui = SpokenSurfaceTest.Ui()
        val audio = CallAudio(path) {}
        val call = CallOccurrence(false)
        check(audio.select(call))
        val listener = checkNotNull(audio.listen(call, null, "line"))
        val grant = checkNotNull(path.current.value)
        var checks = 0
        host.present(first, surface(1, grant, ui) {
            checks++
            audio.listening(call, listener)
        })
        check(audio.end(call))
        host.skip(1)
        repeat(2) { host.reconcile() }
        ui.drain()
        assertEquals(0, checks)
        assertEquals(0, clips.opens)
        assertEquals(0, clips.plays)
        assertEquals(0, clips.cuts)
        assertNull(path.current.value)
        assertEquals(emptyList<String>(), spoken)
    }

    @Test fun replacingAQueuedCallAfterGrantLossLeavesTheNewListenerAlone() {
        val ui = SpokenSurfaceTest.Ui()
        val audio = CallAudio(path) {}
        fun bind(id: Long): SpokenOutput {
            val call = CallOccurrence(false)
            check(audio.select(call))
            val listener = checkNotNull(audio.listen(call, null, "line"))
            val grant = checkNotNull(path.current.value)
            return surface(id, grant, ui) { audio.listening(call, listener) }
        }
        host.present(first, bind(1))
        host.present(Line(2, "B", true), bind(2))
        val grant = checkNotNull(path.current.value)
        host.skip(1)
        host.reconcile()
        assertEquals(0, clips.opens)
        ui.drain()
        assertEquals(1, clips.plays)
        assertEquals(0, clips.cuts)
        clips.drain(true)
        ui.drain()
        assertSame(grant, path.current.value)
        assertEquals(emptyList<String>(), spoken)
        check(audio.select(null))
    }

    @Test fun detachedQueuedStartStaysSilentAfterFailedSampleAndOnlyTheNextOccurrenceRetries() {
        val ui = SpokenSurfaceTest.Ui()
        val audio = CallAudio(path) {}
        val call = CallOccurrence(false)
        check(audio.select(call))
        val listener = checkNotNull(audio.listen(call, null, "line"))
        val grant = checkNotNull(path.current.value)
        fun bound(id: Long) = surface(id, grant, ui) { audio.listening(call, listener) }
        var samples = 0
        val current = SpokenA11yHost(false, true, bound(1), sample = {
            if (++samples == 2) error("volume unavailable")
            SpokenA11yHost.Settings(false, true, true)
        })
        current.present(first)
        current.setAttached(1, false)
        ui.drain()
        assertEquals(0, clips.opens)
        repeat(2) {
            current.setAttached(1, true)
            current.output(readerOn = false, soundOn = true)
            current.setAttached(1, false)
            ui.drain()
        }
        assertEquals(2, samples)
        assertEquals(0, clips.plays)
        current.present(Line(2, "B", true), bound(2))
        ui.drain()
        assertEquals(3, samples)
        assertEquals(1, clips.plays)
        clips.drain(true)
        ui.drain()
        assertSame(grant, path.current.value)
        assertEquals(emptyList<String>(), spoken)
        check(audio.end(call))
    }

    @Test fun descriptionDrainsBeforeTheCapturedSpanAndOnlyTheDescriptionIsRead() {
        val described = first.copy(sounds = listOf("[tone]"))
        repeat(2) { host.present(described) }
        starts.clear()
        readerEvent(SpeechEvent.FINISHED)
        assertEquals(0, clips.plays)
        readerEvent(SpeechEvent.DRAINED)
        assertEquals(400L, clips.positionMs)
        assertSame(owner, path.current.value)
        host.present(described)
        assertNull(clips.cutMs)
        clips.drain(true)
        host.present(described)
        assertNull(path.current.value)
        assertEquals(1, clips.plays)
        assertEquals(listOf("[tone]"), spoken)
    }

    @Test fun renewedCallFocusDuringDescriptionDrainReadsOnceBeforeTheNextLinePlays() {
        val audio = CallAudio(path) {}
        val call = CallOccurrence(true)
        check(audio.select(call))
        val ring = checkNotNull(audio.listenRing(call))
        check(audio.pause(call, ring))
        check(audio.retireRing(call))
        fun focus() = checkNotNull(audio.listenSelected(call, null, "line") { true })
        val old = focus()
        val grant = checkNotNull(path.current.value)
        fun bound(id: Long, listener: CallAudio.Listener) = surface(id, grant) {
            audio.holdsVoice(call, grant) && audio.listening(call, listener)
        }
        host.present(first.copy(sounds = listOf("[tone]")), bound(1, old))
        val sound = readerEvent
        sound(SpeechEvent.FINISHED)
        check(audio.pause(call, old))
        val fresh = focus()
        assertSame(grant, path.current.value)
        assertEquals(listOf("[tone]"), spoken)
        repeat(2) { sound(SpeechEvent.DRAINED) }
        assertEquals(0, clips.opens)
        assertEquals(0, clips.plays)
        assertEquals(listOf("[tone]", "A"), spoken)
        readerEvent(SpeechEvent.DRAINED)
        readerEvent(SpeechEvent.FINISHED)
        host.present(Line(2, "B", voiced = true), bound(2, fresh))
        sound(SpeechEvent.FINISHED)
        assertEquals(1, clips.plays)
        clips.drain(true)
        assertEquals(listOf("[tone]", "A"), spoken)
        check(audio.listening(call, fresh))
        assertSame(grant, path.current.value)
        check(audio.end(call))
    }

    @Test fun recordingOnTheSharedHostDoesNotDependOnCallFocus() {
        var checks = 0
        host.present(first, surface(1, owner) {
            checks++
            false
        })
        assertEquals(0, checks)
        assertEquals(1, clips.plays)
        assertSame(owner, path.current.value)
        clips.drain(true)
        assertNull(path.current.value)
        assertEquals(emptyList<String>(), spoken)
    }

    @Test fun deniedVoiceReadsOnceAndCannotReleaseTheOtherOwner() {
        val other = VoiceOwner(VoiceOwner.Kind.CALL)
        check(path.acquire(other))
        repeat(2) { host.present(first) }
        assertEquals(listOf("A"), spoken)
        assertEquals(0, clips.plays)
        assertSame(other, path.current.value)
    }

    @Test fun muteReadsOnceOnlyAfterThePlayerConfirmsSilence() {
        host.present(first)
        repeat(2) { host.output(readerOn = true, soundOn = false) }
        assertEquals(30, clips.cutMs)
        assertSame(owner, path.current.value)
        assertEquals(emptyList<String>(), spoken)
        clips.drain(false)
        host.present(first)
        assertNull(path.current.value)
        assertEquals(listOf("A"), spoken)
    }

    @Test fun naturalEndDespiteLateMuteStaysSilentAndLeavesTheCallGrantAlone() {
        val call = VoiceOwner(VoiceOwner.Kind.CALL)
        check(path.acquire(call))
        host.present(first, surface(1, call))
        host.output(readerOn = true, soundOn = false)
        assertEquals(30, clips.cutMs)
        clips.drain(true)
        assertSame(call, path.current.value)
        assertEquals(emptyList<String>(), spoken)
    }

    @Test fun failedMuteCanRetryButOnlyThePlayerDrainReleasesTheCaption() {
        host.present(first)
        host.reconcile()
        assertEquals(0, clips.cuts)
        clips.failCut = true
        host.output(readerOn = true, soundOn = false)
        assertEquals(1, clips.cuts)
        assertNull(clips.cutMs)
        clips.failCut = false
        repeat(2) { host.reconcile() }
        assertEquals(2, clips.cuts)
        assertEquals(30, clips.cutMs)
        assertSame(owner, path.current.value)
        assertEquals(emptyList<String>(), spoken)
        clips.drain(false)
        host.reconcile()
        assertNull(path.current.value)
        assertEquals(listOf("A"), spoken)
    }

    @Test fun retryAfterSkipCannotCutTheNextLineOnTheSameCallGrant() {
        val call = VoiceOwner(VoiceOwner.Kind.CALL)
        check(path.acquire(call))
        host.present(first, surface(1, call))
        clips.failCut = true
        host.skip(1)
        host.present(Line(2, "B", voiced = true), surface(2, call))
        clips.failCut = false
        host.reconcile()
        assertEquals(2, clips.cuts)
        assertEquals(1, clips.plays)
        clips.drain(false)
        host.reconcile()
        assertEquals(2, clips.plays)
        assertEquals(2, clips.cuts)
        clips.drain(true)
        assertSame(call, path.current.value)
        assertEquals(emptyList<String>(), spoken)
    }

    @Test fun skipWaitsForTheOldFadeAndCannotInterruptTheNewOwner() {
        host.present(first)
        host.skip(1)
        val next = VoiceOwner(VoiceOwner.Kind.CALL)
        host.present(Line(2, "B", voiced = true), surface(2, next))
        assertEquals(30, clips.cutMs)
        assertEquals(1, clips.plays)
        clips.drain(false)
        assertEquals(2, clips.plays)
        assertSame(next, path.current.value)
        host.skip(1)
        clips.drain(true)
        assertNull(path.current.value)
        assertEquals(emptyList<String>(), spoken)
    }

    @Test fun staleSurfaceCannotPlayTheWrongLine() {
        host.present(Line(2, "B", voiced = true))
        assertEquals(0, clips.plays)
        assertEquals(listOf("B"), spoken)
    }
}
