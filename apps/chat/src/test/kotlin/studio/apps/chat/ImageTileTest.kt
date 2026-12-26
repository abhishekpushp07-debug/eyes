package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ArtPlaceholder
import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.GridItem
import studio.apps.chat.media.GridKind
import studio.apps.chat.media.MediaA11y
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.MediaReservation
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.SessionPhotos
import studio.apps.chat.media.album
import studio.apps.chat.media.albumEntries
import studio.apps.chat.media.artPlaceholderView
import studio.apps.chat.media.mediaGridView
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Narrow phone, conversation insets and album pages.
class ImageTileTest {
    private val phone = ChatViewport(320, 640, 2f)
    private val card = ArtPlaceholder("sample", 4, 3, "Artist", "12:30")
    private val byline = "Artist · 12:30"

    @Test
    fun theAlbumCountLeavesTheSenderAndStatusClearOnTheLastVisiblePage() {
        for (failed in listOf(false, true)) checkAlbum(failed)
    }

    private fun MediaSessionFixture.albumPack(
        body: Body.Media,
        pages: List<AssetRef>,
    ): EpisodePack {
        val actor =
            cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val player =
            cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val clock = StoryInstant(pack.header.date, StoryClock(750))
        val ops =
            listOf(
                Op.Enter(context),
                Op.Say(actor, body, clock),
                Op.Say(player, Body.Text("Next")),
                Op.Lock("Done", true),
            )
        return EpisodePack(pack.header, ops).withAssets(false, pages).withHashes()
    }

    private fun checkAlbum(failed: Boolean) {
        val fixture = MediaSessionFixture()
        val body = Body.Media("photo", count = 5)
        val pages =
            List(body.count) { AssetRef("sample$it", "image", !(failed && it == 3), "4:3", "Private cue", op = 1) }
        val album = pages.albumEntries()
        val pack = fixture.albumPack(body, pages)
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.session.intent(Intent.SetPace(Pace.INSTANT))
            chat.open()
            chat.until { it.director.ready?.text == "Next" }
            chat.readThrough(1)
            val slot = SessionImages(SessionPhotosTest.RecordingImages(), AssetFailures { _, _ -> }) { true }
            val photos = SessionPhotos(chat.session, pack, fixture.cast, slot)
            val target = PhotoPage(fixture.thread, chat.items.single(), 0)
            val size = MediaReservation(body, 320 - 24, 1f).measure()
            val opened = mutableListOf<Int>()
            withConversation(phone, {
                StudioTheme {
                    Box(Modifier.width(size.width.dp)) {
                        photos.album(target, album, IntSize(size.width, size.height), opened::add)
                    }
                }
            }) { view ->
                if (failed) slot.failed(pages[3])
                view.layoutChat()
                view.checkTiles(failed)
                assertEquals(listOf(0, 1, 2, 3), opened)
            }
        }
    }

    private fun ComposeView.checkTiles(failed: Boolean) {
        val status = if (failed) "Unavailable" else "PLACEHOLDER"
        val label = if (failed) MediaA11y.photo(null, card.sender, card.time) else byline
        val tiles = mediaNodes(merged = true).filter { SemanticsActions.OnClick in it.config }
        assertEquals(4, tiles.size)
        val last = tiles.single { "+1" in it.labels }
        assertTrue(status in last.labels && label in last.labels)
        assertFalse(mediaNodes().any { "Private cue" in it.config.toString() })
        val counter = mediaNodes().single { "+1" in it.labels }
        val count = counter.boundsInRoot
        assertTrue(counter.layoutInfo.isPlaced && counter.computeEffectiveAlpha() > 0f)
        assertEquals(last.boundsInRoot.center, count.center)
        val text = counter.singleLine()
        assertEquals("+1", text.layoutInput.text.text)
        assertEquals(2, text.getLineEnd(0, visibleEnd = true))
        for (tile in tiles) {
            val caption = caption(tile, if (tile == last) label else byline)
            if (tile == last) {
                assertTrue(caption.boundsInRoot.top >= count.bottom)
                val badge = mediaNodes().single { status in it.labels && it.inside(tile) }
                assertTrue(badge.boundsInRoot.bottom <= count.top)
            }
            TimelineFinger(this, caption.boundsInRoot.center).lift()
        }
    }

    @Test
    fun galleryShowsTheSenderButKeepsOnlyItsOwnLabelOnTheTapTarget() {
        val page = GridItem(gridKey("A", 1), "sample", GridKind.PHOTO, "Blue square")
        val grid = MediaGrid("A", sequenceOf(page)) { true }
        val visits = mutableListOf<GridItem>()
        withConversation(phone, {
            StudioTheme {
                mediaGridView(grid, visits::add) { artPlaceholderView(card, true) }
            }
        }) { view ->
            val tile = view.mediaNodes(merged = true).single { it.chatLabel() == page.label }
            assertTrue(tile.labels.isEmpty())
            val caption = view.caption(tile)
            TimelineFinger(view, caption.boundsInRoot.center).lift()
            assertEquals(listOf(page), visits)
        }
    }

    private val SemanticsNode.labels: List<String>
        get() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun SemanticsNode.inside(tile: SemanticsNode) = tile.boundsInRoot.contains(boundsInRoot.center)

    private fun ComposeView.caption(
        tile: SemanticsNode,
        label: String = byline,
    ): SemanticsNode {
        val node = mediaNodes().single { label in it.labels && it.inside(tile) }
        val visible =
            node
                .singleLine()
                .layoutInput.text.text
        assertTrue(visible.startsWith(if (label == byline) card.sender else "Photo"))
        return node
    }

    private fun SemanticsNode.singleLine(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        assertTrue(config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        val line = layouts.single()
        assertFalse(line.isLineEllipsized(0) || line.hasVisualOverflow)
        assertEquals(1, line.lineCount)
        assertEquals(line.size.height.toFloat(), boundsInRoot.height)
        return line
    }
}
