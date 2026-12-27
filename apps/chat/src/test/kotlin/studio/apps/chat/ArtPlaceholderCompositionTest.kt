package studio.apps.chat

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.ArtPlaceholder
import studio.apps.chat.media.LocalPhotoViewer
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBounds
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.artPlaceholderView
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.media.photoViewer
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtPlaceholderCompositionTest {
    private val card = ArtPlaceholder("sample", WIDTH, HEIGHT, "Sender", "12.30")

    @Test
    fun aReleaseBuildNeverRequestsDebugText() {
        withDebug(false) {
            withConversation(content = {
                artPlaceholderView(card, true) { error("release requested development text") }
            }) { view ->
                assertTrue("PLACEHOLDER" in view.mediaLabels())
            }
        }
    }

    @Test
    fun developmentTextAffectsPixelsButNoAccessibleNode() {
        withDebug(true) {
            var reads = NONE
            withConversation(content = {
                artPlaceholderView(card, true) {
                    reads++
                    MARKER
                }
            }) { view ->
                view.captureChat()
                assertTrue(reads > NONE)
                for (merged in listOf(false, true)) {
                    assertFalse(view.mediaNodes(merged).any { it.config.toString().contains(MARKER) })
                }
                assertEquals("Sender · 12.30", view.mediaLabels().single { "Sender" in it })
            }
        }
    }

    @Test
    fun constrainedThumbnailKeepsTheSpokenBylineAndOpensAtItsOriginalSize() {
        withDebug(true) {
            for (height in listOf(LANDSCAPE, WIDE)) {
                val image = card.copy(sender = "Marina Campbell", widthPx = THUMBNAIL, heightPx = height)
                val area = ChatViewport(THUMBNAIL, height, DOUBLE_TYPE)
                val opened = mutableListOf<PhotoBounds>()
                withConversation(area, {
                    StudioTheme {
                        val size = DpSize(THUMBNAIL.dp, height.dp)
                        photoBubbleView(PhotoBubble(image.time, false), size, PhotoActions(opened::add, {})) {
                            artPlaceholderView(image, true, Modifier.fillMaxSize()) { MARKER }
                        }
                    }
                }) { view ->
                    val spoken = "${image.sender} · ${image.time}"
                    assertTrue(spoken in view.mediaLabels(merged = true))
                    val byline = view.textNode(spoken)
                    val layouts = mutableListOf<TextLayoutResult>()
                    assertTrue(byline.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
                    val line = layouts.single()
                    assertFalse(line.hasVisualOverflow)
                    assertFalse(line.isLineEllipsized(NONE))
                    val visible = line.layoutInput.text.text
                    assertTrue(visible.startsWith("Mar"))
                    assertEquals(line.size.height.toFloat(), byline.boundsInRoot.height)
                    val stamp = view.textNode(image.time)
                    assertTrue(byline.boundsInRoot.bottom <= stamp.boundsInRoot.top)
                    TimelineFinger(view, byline.boundsInRoot.center).lift()
                    assertEquals(THUMBNAIL.toFloat(), opened.single().width)
                    assertEquals(height.toFloat(), opened.single().height)
                }
            }
        }
    }

    @Test
    fun aShallowPhotoHasRoomForItsSenderAndTimestampWithOrWithoutABrief() {
        val image = card.copy(sender = "Marina Campbell", widthPx = SIXTEEN, heightPx = NINE)
        val spoken = "${image.sender} · ${image.time}"
        val brief = mutableStateOf<String?>(MARKER)
        val area = ChatViewport(NARROW, SHALLOW, DOUBLE_TYPE)
        val opened = mutableListOf<PhotoBounds>()
        withDebug(true) {
            withConversation(area, {
                StudioTheme {
                    val size = DpSize(NARROW.dp, SHALLOW.dp)
                    photoBubbleView(PhotoBubble(image.time, false), size, PhotoActions(opened::add, {})) {
                        artPlaceholderView(image, true, Modifier.fillMaxSize()) { brief.value }
                    }
                }
            }) { view ->
                for (note in listOf(MARKER, null)) {
                    brief.value = note
                    view.layoutChat()
                    val labels = view.mediaLabels(merged = true)
                    assertTrue(spoken in labels && "PHOTO" in labels && MARKER !in labels)
                    val stamp = view.textNode(image.time).boundsInRoot
                    val sender = view.textNode(spoken).boundsInRoot
                    val badge = view.textNode("PLACEHOLDER").boundsInRoot
                    assertFalse(sender.overlaps(stamp))
                    assertFalse(badge.overlaps(sender) || badge.overlaps(stamp))
                    val before = opened.size
                    TimelineFinger(view, sender.center).lift()
                    assertEquals(before + ONE, opened.size)
                    assertEquals(NARROW.toFloat(), opened.last().width)
                    assertEquals(SHALLOW.toFloat(), opened.last().height)
                }
            }
        }
    }

    private fun ComposeView.textNode(value: String) =
        mediaNodes().single { node ->
            val labels = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
            labels.any { it.text == value }
        }

    @Test
    fun aWideThumbnailShowsTheWholeFirstLineOfItsNote() {
        withDebug(true) {
            val full = noteInkHeight(CARD_HEIGHT)
            assertTrue(full > NONE)
            assertEquals(full, noteInkHeight(WIDE_HEIGHT))
        }
    }

    private fun noteInkHeight(height: Int): Int {
        val image = card.copy(widthPx = CARD_WIDTH, heightPx = height)
        val note = mutableStateOf("MgMg")
        var rows = NONE
        withConversation(ChatViewport(CARD_WIDTH, height), {
            StudioTheme {
                val size = DpSize(CARD_WIDTH.dp, height.dp)
                photoBubbleView(PhotoBubble(image.time, false), size, PhotoActions({}, {})) {
                    artPlaceholderView(image, true, Modifier.fillMaxSize()) { note.value }
                }
            }
        }) { view ->
            val labels = view.mediaLabels()
            val first = view.captureChat()
            note.value = "QyQy"
            view.settleChat()
            val second = view.captureChat()
            assertEquals(labels, view.mediaLabels())
            assertTrue(first.timestampBand().sameAs(second.timestampBand()))
            rows =
                (NONE until height).count { y ->
                    (NONE until CARD_WIDTH).any { x -> first.getPixel(x, y) != second.getPixel(x, y) }
                }
        }
        return rows
    }

    @Test
    fun longDescriptionsDoNotPaintOverTheTimestamp() {
        withDebug(true) {
            val sample = mutableStateOf("A".repeat(LONG_TEXT))
            val viewport = ChatViewport(CARD_WIDTH, CARD_HEIGHT)
            withConversation(viewport, content = {
                artPlaceholderView(card, true) { sample.value }
            }) { view ->
                val first = view.captureChat()
                sample.value = "Z".repeat(LONG_TEXT)
                view.settleChat()
                val second = view.captureChat()
                assertFalse(first.sameAs(second))
                assertTrue(first.timestampBand().sameAs(second.timestampBand()))
            }
        }
    }

    private fun Bitmap.timestampBand() = Bitmap.createBitmap(this, NONE, height - STAMP, width, STAMP)

    /** A thumbnail can abbreviate its note. Opening the photo must expose even its final character. */
    @Test
    fun everyOpeningPhotoShowsItsDescriptionThroughTheLastCharacter() {
        withDebug(true) {
            val title = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
            val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$title/s1/e01.pack")).getOrNull())
            val images = pack.header.assetRefs.filter { it.placeholder && it.kind == "image" }
            assertTrue(images.isNotEmpty())
            val tail = mutableStateOf("")
            val viewport = ChatViewport(SCREEN_WIDTH, SCREEN_HEIGHT, LARGE_TYPE)
            val zoom = ZoomState(IntSize(CARD_WIDTH, CARD_HEIGHT), IntSize(viewport.width, viewport.height))
            val details = ViewerDetails(card.sender, card.time, "Details")
            withConversation(viewport, content = {
                StudioTheme(reduceMotion = true) {
                    photoViewer(zoom, details, ViewerActions({}, {})) {
                        CompositionLocalProvider(LocalPhotoViewer provides true) {
                            artPlaceholderView(card, true, Modifier.fillMaxSize()) { tail.value }
                        }
                    }
                }
            }) { view ->
                for ((index, image) in images.withIndex()) {
                    val note = checkNotNull(image.brief).trimEnd()
                    check(note.isNotEmpty())
                    // Only the last glyph differs. Never put the note itself in a test report.
                    tail.value = note.dropLast(ONE) + "A"
                    val first = view.lastLine()
                    tail.value = note.dropLast(ONE) + "Z"
                    assertFalse(first.sameAs(view.lastLine()), "Hidden end of image description $index")
                }
            }
        }
    }

    private fun ComposeView.lastLine(): Bitmap {
        layoutChat()
        val area = chatNodes().single { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }
        val range = area.config[SemanticsProperties.VerticalScrollAxisRange]
        if (range.value() < range.maxValue()) {
            val scroll = checkNotNull(area.config[SemanticsActions.ScrollBy].action)
            assertTrue(scroll(NONE.toFloat(), range.maxValue()))
            settleChat(SCROLL_FRAMES)
            layoutChat()
        }
        assertEquals(range.maxValue(), range.value())
        assertFalse(area.boundsInRoot.isEmpty, "Empty note: ${area.size} at ${area.positionInRoot} in ${width}x$height")
        return captureChat()
    }

    private fun withDebug(
        enabled: Boolean,
        check: () -> Unit,
    ) {
        val info = RuntimeEnvironment.getApplication().applicationInfo
        val saved = info.flags
        val mask = ApplicationInfo.FLAG_DEBUGGABLE
        try {
            info.flags = if (enabled) saved or mask else saved and mask.inv()
            check()
        } finally {
            info.flags = saved
        }
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val SCROLL_FRAMES = 60
        const val SCREEN_WIDTH = 360
        const val SCREEN_HEIGHT = 640
        const val LARGE_TYPE = 1.3f
        const val NARROW = 192
        const val SHALLOW = 96
        const val SIXTEEN = 16
        const val NINE = 9
        const val THUMBNAIL = 256
        const val LANDSCAPE = 192
        const val WIDE = 128
        const val DOUBLE_TYPE = 2f
        const val CARD_WIDTH = 240
        const val CARD_HEIGHT = 180
        const val WIDE_HEIGHT = 120
        const val LONG_TEXT = 300
        const val STAMP = 30
        const val WIDTH = 4
        const val HEIGHT = 3
        const val MARKER = "Development rendering marker"
    }
}
