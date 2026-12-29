package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import studio.kernel.AssetId
import studio.media.FakeLineClips
import studio.media.audio.SpokenLinePlayer
import studio.media.call.VoiceOwner
import studio.media.call.VoicePath
import studio.script.model.ir.SpokenMarks
import studio.ui.phone.speech.PoliteReader
import studio.ui.phone.speech.SpeechEvent
import studio.ui.phone.speech.SpokenA11y.Line
import studio.ui.phone.speech.SpokenA11yHost
import studio.ui.phone.speech.SpokenOutput
import studio.ui.phone.speech.voiceFor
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

    private fun surface(occurrence: Long, grant: VoiceOwner) = SpokenOutput(
        show = {},
        readPolitely = reader::read,
        speak = player.voiceFor(occurrence, marks, 1, grant, EmptyCoroutineContext),
    )

    private val host = SpokenA11yHost(true, true, surface(1, owner))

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
