package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ArtPlaceholder
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.Transcript
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.VoiceControls
import studio.apps.chat.media.VoiceNote
import studio.apps.chat.media.VoicePlayhead
import studio.apps.chat.media.VoiceRate
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.artPlaceholderView
import studio.apps.chat.media.assetUnavailableView
import studio.apps.chat.media.mediaGridView
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.media.photoDescription
import studio.apps.chat.media.photoViewer
import studio.apps.chat.media.transcriptView
import studio.apps.chat.media.voiceBubbleView
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Synthetic placeholder dimensions.
class MediaWordsCompositionTest {
    @Test
    fun titleOverridesReachPlaceholderViewerAndGridWithoutChangingTheAuthoredArguments() {
        val values =
            mapOf(
                LexKeys.MEDIA_BY_TIME to "{time} • {sender}",
                LexKeys.MEDIA_PHOTO_ALT to "Foto de {sender}, {time}",
                LexKeys.MEDIA_EMPTY to "Sin archivos",
                LexKeys.MEDIA_VOICE_NOTES to "Audios",
            )
        val words = Lexicons.layered(values)
        assertTrue(words.warnings.isEmpty())
        val grid = MediaGrid("A", emptySequence()) { true }
        val card = ArtPlaceholder("sample", 4, 3, "A {time}", "12.30")
        withConversation(content = {
            mediaTheme(words = words.value) {
                Column {
                    artPlaceholderView(card, false, Modifier.width(180.dp))
                    Box(Modifier.photoDescription(null, card.sender, card.time))
                    mediaGridView(grid, {}) { error("empty grid") }
                }
            }
        }) { view ->
            val labels = view.mediaLabels()
            assertTrue("12.30 • A {time}" in labels)
            assertTrue("Foto de A {time}, 12.30" in labels)
            assertTrue("Sin archivos" in labels)
            assertTrue("Audios" in labels)
            assertFalse("No media" in labels)
        }
    }

    @Test
    fun noEnglishWordOfItsOwnStandsBesideATitleInAnotherLanguage() {
        val keys =
            with(LexKeys) {
                listOf(MEDIA_CLOSE, MEDIA_INFO, MEDIA_PLAY, MEDIA_PAUSE, MEDIA_SEEK, MEDIA_TRANSCRIPT) +
                    listOf(MEDIA_UNAVAILABLE, MEDIA_EXPANDED, MEDIA_COLLAPSED, CHAT_FORWARDED)
            }
        val words = Lexicons.layered(keys.associateWith { "palabra $it" })
        val zoom = ZoomState(IntSize(640, 480), IntSize(360, 640))
        val head = VoicePlayhead(4_000L, { 0L }) {}
        val controls = VoiceControls({}, {})
        withConversation(content = {
            mediaTheme(words = words.value) {
                photoViewer(zoom, ViewerDetails("", "", ""), ViewerActions({}, {})) {}
                Column {
                    val bars = List(40) { 1f }
                    voiceBubbleView(VoiceNote(true, true, VoiceRate.NORMAL, bars), head, controls) {}
                    voiceBubbleView(VoiceNote(false, true, VoiceRate.NORMAL, bars), head, controls) {}
                    transcriptView(Transcript("Uno"), initiallyExpanded = true)
                    transcriptView(Transcript("Dos"), initiallyExpanded = false)
                    assetUnavailableView(DpSize(120.dp, 90.dp), "Foto")
                    val bubble = PhotoBubble("12.30", false, forwarded = true)
                    photoBubbleView(bubble, DpSize(120.dp, 90.dp), PhotoActions({}, {})) {}
                }
            }
        }) { view ->
            val states = view.mediaNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.StateDescription) }
            val seen = view.mediaLabels() + states
            assertEquals(emptyList(), keys.filterNot { "palabra $it" in seen })
            assertEquals(emptyList(), keys.map(Lexicons.defaults::text).filter { it in seen })
        }
    }
}
