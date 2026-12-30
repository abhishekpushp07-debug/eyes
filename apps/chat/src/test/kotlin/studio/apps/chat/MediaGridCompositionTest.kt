package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.GridItem
import studio.apps.chat.media.GridKind
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.MediaTab
import studio.apps.chat.media.mediaGridView
import studio.apps.chat.media.mediaText
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.PhoneImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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

    @Test
    fun failedImageAnnouncesItsStateWithoutReplacingTheAltOrExposingTheThumbnail() {
        val images = SessionPhotosTest.RecordingImages(speakLabel = true)
        val slot = SessionImages(images, AssetFailures { _, _ -> }) { true }
        val asset = AssetRef("sample", "image", false, "4:3", op = FIRST)
        val image = GridItem(gridKey("A", FIRST), asset.id, GridKind.PHOTO, "Blue square")
        val other = image.copy(assetId = "other", label = "Red square", page = FIRST)
        val grid = MediaGrid("A", sequenceOf(image, other), unavailable = slot::unavailable) { true }
        val visits = mutableListOf<GridItem>()
        withConversation(content = {
            mediaGridView(grid, visits::add) { item ->
                val page = if (item == image) asset else asset.copy(id = item.assetId)
                slot.Image(PhoneImage(page), IntSize(SIDE, SIDE), Modifier, "Decorative thumbnail")
            }
        }) { view ->
            fun tile(item: GridItem) = view.mediaNodes(true).single { it.chatLabel() == item.label }
            val initial = tile(image)
            val hit = initial.touchBoundsInRoot
            assertNull(initial.config.getOrNull(SemanticsProperties.StateDescription))
            slot.failed(asset)
            view.settleChat()
            val failed = tile(image)
            assertTrue(failed.layoutInfo.isPlaced && failed.computeEffectiveAlpha() > TRANSPARENT)
            assertEquals(initial.id, failed.id)
            assertEquals(hit, failed.touchBoundsInRoot)
            assertEquals("Unavailable", failed.config.getOrNull(SemanticsProperties.StateDescription))
            assertNull(tile(other).config.getOrNull(SemanticsProperties.StateDescription))
            assertFalse("Decorative thumbnail" in view.mediaLabels(merged = true))
            assertTrue(checkNotNull(failed.config[SemanticsActions.OnClick].action)())
            assertEquals(listOf(image), visits)
        }
    }

    @Test
    fun theDocumentsBeginAtTheTopAfterALongLookThroughTheVoiceNotes() {
        val voices = (FIRST..MANY).map { GridItem(gridKey("A", it), "v$it", GridKind.VOICE, "Voice $it") }
        val papers =
            voices.map {
                it.copy(assetId = "d${it.sequence}", kind = GridKind.DOCUMENT, label = "Paper ${it.sequence}")
            }
        val grid = MediaGrid("A", (voices + papers).asSequence()) { true }
        withConversation(content = {
            mediaGridView(grid, {}, MediaTab.VOICE) {}
        }) { view ->
            assertTrue("Voice $MANY" in view.mediaLabels())
            val list = view.mediaNodes().single { SemanticsActions.ScrollToIndex in it.config }
            assertTrue(checkNotNull(list.config[SemanticsActions.ScrollToIndex].action)(MANY - FIRST))
            view.layoutChat()
            assertFalse("Voice $MANY" in view.mediaLabels(), "control: he is far down")
            val tab = view.mediaNodes(merged = true).single { node -> node.says("Documents") }
            assertTrue(checkNotNull(tab.config[SemanticsActions.OnClick].action)())
            view.layoutChat()
            assertTrue("Paper $MANY" in view.mediaLabels(), "${view.mediaLabels()}")
        }
    }

    private fun SemanticsNode.says(label: String) =
        config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true

    private companion object {
        const val TRANSPARENT = 0f
        const val SIDE = 96
        const val FIRST = 1
        const val MANY = 60
    }
}
