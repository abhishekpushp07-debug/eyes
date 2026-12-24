package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.GridItem
import studio.apps.chat.media.GridKind
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.mediaGridView
import studio.apps.chat.media.mediaText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class MediaGridCompositionTest {
    @Test
    fun repeatedPhotoPagesKeepSeparateKeysInTheSameMessage() {
        val first = GridItem(gridKey("A", FIRST), "sample", GridKind.PHOTO, "Blue square")
        val second = first.copy(page = FIRST)
        val grid = MediaGrid("A", sequenceOf(first, second)) { true }
        val visits = mutableListOf<GridItem>()
        withConversation(content = {
            mediaGridView(grid, visits::add) { mediaText(it.assetId) }
        }) { view ->
            val tiles =
                view.mediaNodes(merged = true).filter {
                    first.label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
            assertEquals(listOf(first.label, second.label), tiles.map { it.chatLabel() })
            val open =
                checkNotNull(
                    tiles
                        .last()
                        .config
                        .getOrNull(SemanticsActions.OnClick)
                        ?.action,
                )
            assertTrue(open())
            assertEquals(listOf(second), visits)
        }
    }

    @Test
    fun labeledTileOpensOnceAndAnOldActionCannotOpenAfterRewind() {
        val image = GridItem(gridKey("A", FIRST), "sample", GridKind.PHOTO, "Blue square")
        val revealed = mutableStateOf(true)
        val grid = MediaGrid("A", sequenceOf(image)) { revealed.value }
        val visits = mutableListOf<GridItem>()
        withConversation(content = {
            mediaGridView(grid, visits::add) { mediaText("decorative") }
        }) { view ->
            val tile =
                view.mediaNodes(merged = true).single {
                    image.label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
            val open = checkNotNull(tile.config.getOrNull(SemanticsActions.OnClick)?.action)
            assertFalse("decorative" in view.mediaLabels(merged = true))
            assertTrue(open())
            revealed.value = false
            assertFalse(open())
            view.layoutChat()
            assertTrue("No media" in view.mediaLabels())
            assertEquals(listOf(image), visits)
        }
    }

    private companion object {
        const val FIRST = 1
    }
}
