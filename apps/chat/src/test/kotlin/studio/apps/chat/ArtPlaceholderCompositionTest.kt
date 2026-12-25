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
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.ArtPlaceholder
import studio.apps.chat.media.LocalPhotoViewer
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.artPlaceholderView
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
        try {
            info.flags =
                if (enabled) {
                    saved or ApplicationInfo.FLAG_DEBUGGABLE
                } else {
                    saved and
                        ApplicationInfo.FLAG_DEBUGGABLE.inv()
                }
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
        const val CARD_WIDTH = 240
        const val CARD_HEIGHT = 180
        const val LONG_TEXT = 300
        const val STAMP = 30
        const val WIDTH = 4
        const val HEIGHT = 3
        const val MARKER = "Development rendering marker"
    }
}
