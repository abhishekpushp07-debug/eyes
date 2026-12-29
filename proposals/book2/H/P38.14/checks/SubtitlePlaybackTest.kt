package studio.ui.phone

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.media.FakeLineClips
import studio.media.audio.SpokenLinePlayer
import studio.media.audio.SpokenResult
import studio.media.call.VoiceOwner
import studio.media.call.VoicePath
import studio.script.model.ir.SpokenMarks
import studio.ui.phone.speech.CaptionLayout
import studio.ui.phone.speech.SpeakingState
import studio.ui.phone.speech.SubtitleLines

class SubtitlePlaybackTest {
    @Test fun revealTracksOnlyThisPlaybackAndReturnsFromOriginalWithoutReopening() {
        val clips = FakeLineClips()
        val path = VoicePath()
        val player = SpokenLinePlayer(clips, path)
        val marks = SpokenMarks(AssetId("take"), listOf(10, 350, 750), "right")
        val spoken = SpeakingState(ContactId("test"), "a", false, 1) { error("wrong clock") }
        val tables = SubtitleLines(mapOf(marks.asset to "en")) { _, _ -> "aa bb cc dd" }
        var result: SpokenResult? = null
        val owner = VoiceOwner(VoiceOwner.Kind.NOTE)
        val play = suspend { player.speak(marks, 1, owner) }
        play.startCoroutine(Continuation(EmptyCoroutineContext) { result = it.getOrThrow() })
        val line = checkNotNull(tables.bind(marks, 1, checkNotNull(clips.durationMs), spoken, "key", "fr") {
            if (result == null) player.fraction else null
        })
        val layout = CaptionLayout(emptyList(), line.caption, { "test" }, "label")
        assertEquals(350L, clips.positionMs)
        assertEquals(750, clips.endMs)
        assertEquals(0, layout.drawLast(false) { _, _, _ -> })
        clips.positionMs = 450
        assertEquals(2, layout.drawLast(false) { _, _, _ -> })
        assertEquals("a", line.display(true).text)
        clips.positionMs = 551
        assertSame(line.caption, line.display(false))
        assertEquals(8, layout.drawLast(false) { _, _, _ -> })
        assertEquals(1, clips.plays)
        player.cut()
        clips.drain(false)
        assertEquals(SpokenResult.Cut, result)
        assertEquals(11, layout.drawLast(false) { _, _, _ -> })
    }
}
