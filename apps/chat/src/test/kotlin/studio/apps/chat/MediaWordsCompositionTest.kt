package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ArtPlaceholder
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.artPlaceholderView
import studio.apps.chat.media.mediaGridView
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.photoDescription
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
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
}
