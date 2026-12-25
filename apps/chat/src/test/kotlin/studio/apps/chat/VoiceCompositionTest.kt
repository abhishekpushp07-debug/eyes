package studio.apps.chat

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.COUNTDOWN_LABELS
import studio.apps.chat.media.MediaTokens
import studio.apps.chat.media.VoiceControls
import studio.apps.chat.media.VoiceLabels
import studio.apps.chat.media.VoiceNote
import studio.apps.chat.media.VoicePlayhead
import studio.apps.chat.media.VoiceRate
import studio.apps.chat.media.voiceBubbleView
import studio.ui.kit.text.TextCache
import studio.ui.kit.text.rememberTextCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Simulated player timeline and frame count.
class VoiceCompositionTest {
    @Test
    fun adjacentFramesShareTheMeasuredCountdownLabel() {
        var position = 0L
        val head = VoicePlayhead(60_000L, { position }) { position = it }
        lateinit var cache: TextCache
        lateinit var labels: VoiceLabels
        withConversation(content = {
            cache = rememberTextCache(COUNTDOWN_LABELS)
            labels = VoiceLabels(cache, MediaTokens.detail, head)
        }) {
            val misses = cache.misses
            val hits = cache.hits
            val first = labels.remaining(head.position)
            repeat(60) {
                position = it * 16L
                assertSame(first, labels.remaining(head.position))
            }
            assertEquals(hits, cache.hits)
            assertEquals(misses, cache.misses)
            position = 1_000L
            val next = labels.remaining(head.position)
            assertEquals("0:59", next.layoutInput.text.text)
            assertEquals(1, cache.misses - misses)
            assertTrue(head.seek(0f, 1f))
            assertSame(first, labels.remaining(head.position))
            assertEquals(1, cache.hits - hits)
        }
    }

    @Test
    fun aFingerMovesTheWaveOfANoteThatStandsStill() {
        var position = 0L
        val head = VoicePlayhead(4_000L, { position }) { position = it }
        val note = VoiceNote(playing = false, playable = true, VoiceRate.NORMAL, List(40) { 1f })
        withConversation(content = { voiceBubbleView(note, head, VoiceControls({}, {})) {} }) { view ->
            val wave = view.chatNodes().single { it.chatLabel() == "Seek" }.boundsInRoot
            view.captureChat().recycle()
            val glass = shadowOf(view.getChildAt(0))
            val finger = TimelineFinger(view, wave.center)
            glass.clearWasInvalidated()
            finger.lift()
            assertTrue(position in 1L until 4_000L)
            assertTrue(glass.wasInvalidated(), "The new place is not drawn")
        }
    }

    @Test
    fun longestScriptDurationHasOneLineAndSeeksToBothEnds() {
        var position = 0L
        val head = VoicePlayhead(Int.MAX_VALUE * 1_000L, { position }) { position = it }
        lateinit var labels: VoiceLabels
        withConversation(content = {
            labels = VoiceLabels(rememberTextCache(COUNTDOWN_LABELS), MediaTokens.detail, head)
        }) {
            val full = labels.remaining(head.position)
            assertEquals("35791394:07", full.layoutInput.text.text)
            assertEquals(1, full.lineCount)
            assertTrue(full.size.width <= labels.size.width)
            assertTrue(head.seek(1f, 1f))
            val end = labels.remaining(head.position)
            assertEquals("0:00", end.layoutInput.text.text)
            assertTrue(head.seek(0f, 1f))
            assertSame(full, labels.remaining(head.position))
        }
    }

    @Test
    fun sixtyFramesSampleThePositionAndDoNotRecomposeTheBubbleContent() {
        var position = 0L
        var reads = 0
        var compositions = 0
        val note = VoiceNote(true, true, VoiceRate.NORMAL, List(40) { 0.8f })
        val head =
            VoicePlayhead(60_000L, {
                reads++
                position
            }) { position = it }
        withConversation(content = {
            voiceBubbleView(note, head, VoiceControls({}, {})) { SideEffect { compositions++ } }
        }) { view ->
            val initial = compositions
            val before = reads
            repeat(60) {
                position = it * 1000L
                view.settleChat(1)
                view.captureChat().recycle()
            }
            assertTrue(reads - before >= 60)
            assertEquals(initial, compositions)
            val seek = view.mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetProgress)?.action }
            assertTrue(seek(0.4f))
            assertEquals(24_000L, position)
            assertTrue("Pause" in view.mediaLabels())
        }
    }
}
