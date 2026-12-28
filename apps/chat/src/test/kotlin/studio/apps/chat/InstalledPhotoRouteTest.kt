package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.LocalCanQuote
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.SessionPhotos
import studio.apps.chat.timeline.EarlierAccess
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.timeline.LocalPhotoRoute
import studio.apps.chat.timeline.QuoteGestures
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.phone.plugin.EvidenceAnchors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // First revealed operation, page and mdpi clip heights.
internal class InstalledPhotoRouteTest {
    private val fixture = MediaSessionFixture()
    private val thread = fixture.thread
    private val access = EarlierAccess(thread, EvidenceAnchors()) { true }
    private val frame = IntSize(320, 224)
    private var height by mutableIntStateOf(48)
    private var page by mutableIntStateOf(0)
    private val hits = mutableListOf<String>()

    @Test
    fun singlePicturesMoveToMoreAt47AndRestoreFreshActionsAt48() {
        for (kind in listOf("photo", "scan", "screenshot")) {
            hits.clear()
            withPicture(Body.Media(kind), routed = true) { view ->
                val original = view.mediaNodes(true).single { SemanticsActions.OnLongClick in it.config }
                val open = checkNotNull(original.config[SemanticsActions.OnClick].action)
                assertEquals(48f, original.boundsInRoot.height)
                height = 47
                view.settleChat()
                assertFalse(open())
                for (merged in listOf(false, true)) {
                    assertTrue(
                        view.mediaNodes(merged).none {
                            SemanticsActions.OnClick in it.config || SemanticsActions.OnLongClick in it.config ||
                                SemanticsActions.CustomActions in it.config
                        },
                        kind,
                    )
                }
                val menu = access.photos.options(thread).single()
                assertTrue(menu.open() && menu.select() && menu.reply())
                height = 48
                view.settleChat()
                assertTrue(access.photos.options(thread).isEmpty())
                assertFalse(menu.open() || menu.select() || menu.reply() || open())
                val fresh = view.mediaNodes(true).single { SemanticsActions.OnLongClick in it.config }
                assertEquals(48f, fresh.boundsInRoot.height)
                assertTrue(checkNotNull(fresh.config[SemanticsActions.OnClick].action)())
                assertEquals(listOf("open", "select", "reply", "open"), hits, kind)
            }
        }
    }

    @Test
    fun eitherAlbumSignalExcludesTheRoute() {
        val assets = listOf(AssetId("one"), AssetId("two"))
        height = 47
        for (body in listOf(Body.Media("photo", count = 2), Body.Media("photo", assets = assets))) {
            withPicture(body, routed = false) {
                assertTrue(access.photos.rows.isEmpty())
            }
        }
    }

    @Test
    fun missingFirstPageBindingCannotRelocateReply() {
        height = 47
        page = 1
        withPicture(Body.Media("scan"), routed = true) { view ->
            assertTrue(access.photos.options(thread).isEmpty())
            val reply = view.mediaNodes(true).single { SemanticsActions.CustomActions in it.config }
            assertTrue(reply.config[SemanticsActions.CustomActions].single().action())
            page = 0
            view.layoutChat()
            val menu = access.photos.options(thread).single()
            page = 1
            view.layoutChat()
            assertTrue(access.photos.options(thread).isEmpty())
            assertFalse(menu.open() || menu.select() || menu.reply())
            assertEquals(listOf("reply"), hits)
        }
    }

    private fun withPicture(
        body: Body.Media,
        routed: Boolean,
        check: (ComposeView) -> Unit,
    ) {
        val ops = fixture.pack.ops.toMutableList()
        ops[3] = (ops[3] as Op.Say).copy(body = body)
        val pack = EpisodePack(fixture.pack.header, ops).withHashes()
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.open()
            chat.reveal(1)
            val item = chat.items.filterIsInstance<Item.Bubble>().first()
            val photos = SessionPhotos(time.director, pack, fixture.cast, SessionPhotosTest.RecordingImages())
            val actions = PhotoActions({ hits += "open" }, { hits += "select" }, description = body.kind)
            val gestures = QuoteGestures({}, { hits += if (it === item) "reply" else "wrong item" }) { false }
            val more = PressBounds(mutableStateOf(null))
            withConversation(content = {
                Box(Modifier.fillMaxSize().clipToBounds()) {
                    Box(access.photos.more(Modifier.offset(y = 100.dp).size(48.dp), more))
                    CompositionLocalProvider(LocalEarlierAccess provides access, LocalCanQuote provides { true }) {
                        withMessageActions({ true }) {
                            Box(Modifier.offset { IntOffset(0, height - frame.height) }.messageBounds()) {
                                gestures.bubble(item, false) {
                                    assertEquals(routed, LocalPhotoRoute.current != null, body.toString())
                                    Box(Modifier.size(frame.width.dp, frame.height.dp)) {
                                        photos.bubble(PhotoPage(thread, item, page), frame, actions)
                                    }
                                }
                            }
                        }
                    }
                }
            }, check = check)
        }
    }
}
