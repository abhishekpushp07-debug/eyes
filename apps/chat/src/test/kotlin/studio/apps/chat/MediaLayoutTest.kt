package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.DocCard
import studio.apps.chat.media.ForwardCard
import studio.apps.chat.media.GridItem
import studio.apps.chat.media.GridKind
import studio.apps.chat.media.LocationCard
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.MediaTab
import studio.apps.chat.media.MediaTokens
import studio.apps.chat.media.Transcript
import studio.apps.chat.media.albumGrid
import studio.apps.chat.media.docCardView
import studio.apps.chat.media.forwardCardView
import studio.apps.chat.media.locationCardView
import studio.apps.chat.media.mediaGridView
import studio.apps.chat.media.mediaText
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.transcriptView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Viewport sizes and item counts are the layout matrix.
class MediaLayoutTest {
    @Test
    fun projectedTabsContainSevenImagesTwoFilesAndNoUnrevealedItem() {
        val items =
            (1L..10L).map { seq ->
                val kind = if (seq <= 7L) GridKind.PHOTO else GridKind.DOCUMENT
                GridItem(gridKey("A", seq.toInt()), "asset-$seq", kind, "Item $seq")
            }
        val grid = MediaGrid("A", items.asSequence()) { it.seq < 10 }
        val tab = mutableStateOf(MediaTab.IMAGES)
        withConversation(content = {
            mediaGridView(grid, {}, tab.value) { Box(Modifier.fillMaxWidth()) }
        }) { view ->
            assertEquals(7, view.mediaLabels().count { it.startsWith("Item") })
            tab.value = MediaTab.DOCUMENTS
            view.layoutChat()
            assertEquals(listOf("Item 9", "Item 8"), view.mediaLabels().filter { it.startsWith("Item") })
            tab.value = MediaTab.VOICE
            view.layoutChat()
            assertTrue("No media" in view.mediaLabels())
        }
    }

    @Test
    fun phoneSmallRetainsBadgeAndTranscriptAtLargeFontScale() {
        withConversation(ChatViewport(360, 640, 1.3f), content = {
            Column {
                albumGrid(6, {}) { mediaText("Page $it") }
                transcriptView(Transcript("“One\nTwo\nThree”"), true)
            }
        }) { view ->
            val labels = view.mediaLabels()
            assertTrue("+2" in labels)
            assertTrue("One\nTwo\nThree" in labels)
            assertFalse("Page 5" in labels)
        }
    }

    @Test
    fun cardStackUsesTheSameTextInBothPalettes() {
        val dark = mutableStateOf(false)
        withConversation(ChatViewport(412, 915), content = {
            mediaTheme(if (dark.value) MediaTokens.dark else MediaTokens.light) {
                Column {
                    forwardCardView(ForwardCard.Items(listOf("First", "Second")), false, { error("preview") }, {})
                    docCardView(DocCard("notes.txt", 1, "Text", "One\nTwo\nThree"))
                    val tile = LocationCard.tile("Station", null)
                    locationCardView("Station", tile) { error("unexpected image") }
                    Box(Modifier.fillMaxWidth().height(80.dp)) { transcriptView(Transcript(null), false) }
                }
            }
        }) { view ->
            val labels = view.mediaLabels()
            assertTrue(
                labels.containsAll(listOf("First", "Second", "notes.txt", "One\nTwo", "Station", "No transcript")),
            )
            dark.value = true
            view.layoutChat()
            assertEquals(labels, view.mediaLabels())
        }
    }
}
