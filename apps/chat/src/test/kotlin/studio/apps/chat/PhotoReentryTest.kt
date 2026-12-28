package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PhotoReentryTest : EdgePlacementFixture() {
    private fun ComposeView.openMore() {
        val more = chatNodes().single { it.chatLabel() == Lexicons.defaults.text(LexKeys.CHAT_MORE) }
        TimelineFinger(this, more.boundsInRoot.center).lift()
        layoutChat()
    }

    private fun SemanticsNode.texts() = config.getOrNull(SemanticsProperties.Text).orEmpty()

    @Test
    fun oppositeTextCutsKeepTheirOwnRepliesAlongsideThePhoto() {
        val separator = Lexicons.defaults.text(LexKeys.MEDIA_SEPARATOR)
        val owners = listOf("Note 27", "Note 28")
        val labels = listOf(photoMenuLabels.first(), photoMenuLabels.last())
        val expected = owners.flatMap { owner -> labels.map { it + separator + owner } }
        for (owner in owners) {
            checkPlacement { _, _ ->
                openMore()
                val photo = menuActions().also { assertEquals(3, it.size) }
                val actions =
                    popupNodes(this).mapNotNull { node ->
                        val title = node.texts().singleOrNull()?.text
                        if (title !in expected) return@mapNotNull null
                        title to checkNotNull(node.config[SemanticsActions.OnClick].action)
                    }
                assertEquals(expected, actions.map { it.first })
                val reply = actions.single { it.first == labels.first() + separator + owner }.second
                assertTrue(reply())
                assertTrue(actions.none { it.second() } && photo.none { it() })
                settleChat()
                assertTrue(Lexicons.defaults.text(LexKeys.LIVE_QUOTE_DISMISS) in visibleLabels())
                val previews = chatNodes().flatMap { it.texts() }
                assertEquals(listOf(owner), previews.map { it.text }.filter { it in owners })
            }
        }
    }

    @Test
    fun cachedPhotoCannotReviveItsReplyOpenOrHold() {
        checkPlacement { label, source ->
            val strip = source.boundsInRoot()
            val image = picture(strip)
            val neighbor = messageNode("Note 16")
            val reply = neighbor.config[SemanticsActions.CustomActions].single().action
            openMore()
            val saved = menuActions().also { assertEquals(3, it.size) }
            scroll(-44f)
            val hidden = mediaNodes(true).single { it.id == image.id }
            assertFalse(hidden.layoutInfo.isPlaced)
            assertTrue(mediaNodes(true).single { it.id == neighbor.id }.layoutInfo.isPlaced)
            assertTrue(menuActions().isEmpty())
            val cached = hidden.photoActions()
            assertTrue((saved + cached).map { it() }.none { it })

            scroll(44f)
            assertEquals(strip, source.boundsInRoot())
            assertEquals(image.id, picture(strip).id)
            assertTrue(picture(strip).photoActions().isEmpty())
            val fresh = menuActions().also { assertEquals(3, it.size) }
            rejectStale(saved + cached)

            fun direct() = messageNode("Note 16").config[SemanticsActions.CustomActions].single().action
            assertTrue(reply === direct())
            assertTrue(fresh.first()())
            settleChat()
            // The quote strip takes 60 px. Only 47 px of the neighbour's expanded target remain.
            val cut = messageNode("Note 16")
            assertEquals(4f, cut.boundsInRoot.top - timelineNode().boundsInRoot.top)
            assertTrue(SemanticsActions.CustomActions !in cut.config)
            assertFalse(reply())
            dismissQuote()
            assertTrue(fresh.map { it() }.none { it })
            pressCorner(label, source)
            val full = picture(source.boundsInRoot())
            assertEquals(image.id, full.id)
            assertFalse(reply())
            verifyFresh(direct(), full.photoActions())
        }
        checkPlacement(48f) { label, source -> checkDirect(label, source) }
    }

    private fun ComposeView.checkDirect(
        label: String,
        source: LayoutCoordinates,
    ) {
        val strip = source.boundsInRoot()
        val photo = picture(strip)
        val parent = photo.ancestors().single { SemanticsActions.CustomActions in it.config }.id
        val neighbor = messageNode("Note 16")
        val reply = neighbor.config[SemanticsActions.CustomActions].single().action

        fun actions(placed: Boolean): List<() -> Boolean> {
            val rows = mediaNodes(true)

            fun node(id: Int): SemanticsNode = rows.single { it.id == id }
            val row = node(parent)
            val image = node(photo.id)
            assertEquals(placed, row.layoutInfo.isPlaced)
            assertEquals(placed, image.layoutInfo.isPlaced)
            assertTrue(node(neighbor.id).layoutInfo.isPlaced)
            return listOf(
                row.config[SemanticsActions.CustomActions].single().action,
                checkNotNull(image.config[SemanticsActions.OnClick].action),
                checkNotNull(image.config[SemanticsActions.OnLongClick].action),
            )
        }

        val saved = actions(true)
        scroll(-70f)
        val cached = actions(false)
        assertTrue((saved + cached).map { it() }.none { it })
        scroll(70f)
        val current = actions(true)
        assertEquals(strip, source.boundsInRoot())
        rejectStale(saved + cached)
        assertTrue(popupNodes(this).isEmpty())
        pressCorner(label, source)
        verifyFresh(reply, current)
    }

    private fun ComposeView.rejectStale(stale: List<() -> Boolean>) {
        val results = stale.map { it() }
        settleChat()
        assertNoQuote()
        assertFalse(Lexicons.defaults.text(LexKeys.LIVE_MENU_INFO) in mediaLabels())
        assertTrue(results.none { it }, "Saved and cached actions returned $results")
    }

    private fun ComposeView.dismissQuote() {
        settleChat()
        val close = Lexicons.defaults.text(LexKeys.LIVE_QUOTE_DISMISS)
        assertTrue(close in visibleLabels())
        SemanticDriver(this).tap(close)
        assertNoQuote()
    }

    private fun ComposeView.verifyFresh(
        neighbor: () -> Boolean,
        current: List<() -> Boolean>,
    ) {
        assertEquals(3, current.size)
        val (quote, open, hold) = current
        for (respond in listOf(neighbor, quote)) {
            assertTrue(respond())
            dismissQuote()
        }
        assertTrue(open())
        assertTrue(hold())
        settleChat()
        assertTrue(Lexicons.defaults.text(LexKeys.LIVE_MENU_INFO) in mediaLabels())
        assertTrue(popupNodes(this).isNotEmpty())
    }

    private fun ComposeView.menuActions(): List<() -> Boolean> {
        val nodes = popupNodes(this)
        return photoMenuLabels.mapNotNull { label ->
            val matches = nodes.filter { it.texts().firstOrNull()?.text == label }
            if (matches.isEmpty()) return@mapNotNull null
            checkNotNull(matches.single().config[SemanticsActions.OnClick].action)
        }
    }

    private fun ComposeView.picture(strip: Rect): SemanticsNode =
        mediaNodes(true).single {
            it.layoutInfo.isPlaced && it.boundsInRoot == strip && it.config.isMergingSemanticsOfDescendants &&
                SemanticsProperties.Text in it.config
        }

    private fun SemanticsNode.ancestors() =
        generateSequence(parent) { it.parent }.takeWhile { it.positionInRoot == positionInRoot }

    private fun SemanticsNode.photoActions(): List<() -> Boolean> {
        val reply = Lexicons.defaults.text(LexKeys.LIVE_REPLY_ACTION)
        val actions = ancestors().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        return buildList {
            for (action in actions) if (action.label == reply) add(action.action)
            config.getOrNull(SemanticsActions.OnClick)?.action?.let(::add)
            config.getOrNull(SemanticsActions.OnLongClick)?.action?.let(::add)
        }
    }

    private fun checkSizes(inspect: ComposeView.(String, LayoutCoordinates) -> Unit) {
        for (height in listOf(22f, 48f)) checkPlacement(height, inspect = inspect)
    }

    @Test
    fun swipeCannotFinishOnTheNextPlacementOfThePhoto() =
        checkSizes { label, source ->
            val strip = source.boundsInRoot()
            val photo = picture(strip)
            val distance = strip.height + 22f
            val start = strip.center
            val end = start + Offset(72f, 0f)

            fun swipe(interrupt: () -> Unit) {
                val before = source.boundsInRoot()
                val down = SystemClock.uptimeMillis()
                touch(down, MotionEvent.ACTION_DOWN, start)
                settleChat(1)
                touch(down, MotionEvent.ACTION_MOVE, end)
                settleChat(1)
                assertEquals(before.translate(72f, 0f), source.boundsInRoot())
                interrupt()
                touch(down, MotionEvent.ACTION_UP, end)
                settleChat(12)
            }

            swipe {
                scroll(-distance)
                assertFalse(mediaNodes(true).single { it.id == photo.id }.layoutInfo.isPlaced)
                scroll(distance)
                assertTrue(mediaNodes(true).single { it.id == photo.id }.layoutInfo.isPlaced)
            }
            assertNoQuote()
            assertEquals(strip, source.boundsInRoot())
            swipe {}
            if (strip.height < 48f) {
                assertNoQuote()
                pressCorner(label, source)
                swipe {}
            }
            assertTrue(Lexicons.defaults.text(LexKeys.LIVE_QUOTE_DISMISS) in visibleLabels())
        }

    @Test
    fun holdCannotFinishOnTheNextPlacementOfThePhoto() =
        checkSizes { label, source ->
            val strip = source.boundsInRoot()
            val photo = picture(strip)
            val distance = strip.height + 22f
            val menu = Lexicons.defaults.text(LexKeys.LIVE_MENU_INFO)
            val start = SystemClock.uptimeMillis()
            val held = TimelineFinger(this, strip.center)
            scroll(-distance, 7)
            assertFalse(mediaNodes(true).single { it.id == photo.id }.layoutInfo.isPlaced)
            scroll(distance, 7)
            assertFalse(menu in mediaLabels())
            assertTrue(mediaNodes(true).single { it.id == photo.id }.layoutInfo.isPlaced)
            assertTrue(SystemClock.uptimeMillis() - start < ViewConfiguration.getLongPressTimeout())
            settleChat(22)
            held.lift()
            settleChat()
            assertFalse(menu in mediaLabels())
            assertTrue(popupNodes(this).isEmpty())
            assertNoQuote()
            assertTrue(strip.center in source.boundsInRoot())

            if (strip.height < 48f) {
                hold(strip.center)
                assertFalse(menu in mediaLabels())
                assertTrue(popupNodes(this).isEmpty())
                pressCorner(label, source)
            }
            hold(source.boundsInRoot().center)
            assertTrue(menu in mediaLabels())
        }

    private fun ComposeView.hold(at: Offset) {
        val fresh = TimelineFinger(this, at)
        settleChat(36)
        fresh.lift()
        settleChat()
    }

    private fun ComposeView.scroll(
        delta: Float,
        frames: Int = 40,
    ) {
        assertTrue(checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)(0f, delta))
        settleChat(frames)
    }
}
