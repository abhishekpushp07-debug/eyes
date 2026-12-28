package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.LocalCanQuote
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.timeline.EarlierAccess
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.timeline.LocalPhotoRoute
import studio.apps.chat.timeline.QuoteGestures
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.ui.phone.plugin.EvidenceAnchors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Visible heights in a synthetic mdpi message.
internal class PictureQuoteTest {
    private val thread = ThreadId("test")
    private val access = EarlierAccess(thread, EvidenceAnchors()) { true }
    private val hits = mutableListOf<String>()
    private val gestures = QuoteGestures({}, { hits += "reply" }) { false }
    private val more = PressBounds(mutableStateOf(null))
    private val actions = PhotoActions({ hits += "open" }, { hits += "hold" }, description = "Photo")
    private var body by mutableStateOf(Body.Media("photo"))
    private var mounted by mutableStateOf(false)
    private var visibleHeightPx by mutableIntStateOf(22)

    @Test
    fun quoteGesturesRouteOnlyMountedSinglePictures() {
        val assets = listOf(AssetId("a"), AssetId("b"))
        withConversation(content = { show() }) { view ->
            assertTrue(access.photos.options(thread).isEmpty())
            assertTrue(view.mediaNodes(true).any { SemanticsActions.CustomActions in it.config })
            mounted = true
            for (kind in listOf("photo", "scan", "screenshot")) {
                body = Body.Media(kind)
                view.checkCut()
                for (album in listOf(Body.Media(kind, count = 2), Body.Media(kind, assets = assets))) {
                    body = album
                    view.settleChat()
                    assertTrue(access.photos.options(thread).isEmpty())
                }
            }
            assertEquals(List(3) { listOf("reply", "open", "hold") }.flatten(), hits)
        }
    }

    private fun ComposeView.checkCut() {
        settleChat()
        checkDirect(false)
        val cut = access.photos.options(thread).single()
        assertTrue(cut.reply() && cut.open() && cut.select())
        visibleHeightPx = 48
        settleChat()
        assertTrue(access.photos.options(thread).isEmpty())
        assertTrue(!cut.reply() && !cut.open() && !cut.select())
        checkDirect(true)
        visibleHeightPx = 22
    }

    private fun ComposeView.checkDirect(expected: Boolean) {
        val nodes = mediaNodes(true)
        assertEquals(expected, nodes.any { SemanticsActions.CustomActions in it.config })
        assertEquals(expected, nodes.any { SemanticsActions.OnClick in it.config })
        assertEquals(expected, nodes.any { SemanticsActions.OnLongClick in it.config })
    }

    @Composable
    private fun show() {
        CompositionLocalProvider(
            LocalEarlierAccess provides access,
            LocalCanQuote provides { true },
        ) {
            Box(Modifier.fillMaxSize().clipToBounds()) {
                Box(access.photos.more(Modifier.offset(x = 280.dp).size(48.dp), more))
                withMessageActions({ true }) {
                    Box(Modifier.offset { IntOffset(0, visibleHeightPx - 53) }.messageBounds()) {
                        gestures.bubble(Item.Bubble(7, null, ContactId("sender"), body), false) {
                            val single = body.count <= 1 && body.assets.size <= 1
                            assertEquals(single, LocalPhotoRoute.current != null)
                            if (mounted && single) {
                                photoBubbleView(PhotoBubble("12.30", false), DpSize(240.dp, 53.dp), actions) {
                                    Box(Modifier.fillMaxSize())
                                }
                            } else {
                                Box(Modifier.size(53.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
