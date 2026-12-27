package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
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
    @Test
    fun cachedPhotoCannotReviveItsReplyOpenOrHold() =
        checkPlacement { label, source ->
            val strip = source.boundsInRoot()
            val photo = mediaNodes(merged = true).filter { it.boundsInRoot == strip }
            val parent = photo.single { SemanticsActions.CustomActions in it.config }.id
            val child = photo.single { SemanticsActions.OnLongClick in it.config }.id
            val neighbor = messageNode("Note 16")
            val reply = neighbor.config[SemanticsActions.CustomActions].single().action

            fun actions(placed: Boolean): List<() -> Boolean> {
                val rows = mediaNodes(merged = true)

                fun node(id: Int): SemanticsNode = rows.single { it.id == id }
                val row = node(parent)
                val image = node(child)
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
            scroll(-44f)
            val cached = actions(false)
            assertTrue((saved + cached).map { it() }.none { it })
            scroll(44f)
            val (quote, open, hold) = actions(true)
            assertEquals(strip, source.boundsInRoot())
            val results = (saved + cached).map { it() }
            settleChat()
            assertNoQuote()
            assertFalse(Lexicons.defaults.text(LexKeys.LIVE_MENU_INFO) in mediaLabels())
            assertTrue(popupNodes(this).isEmpty())
            assertTrue(results.none { it }, "Saved and cached actions returned $results")
            pressCorner(label, source)
            val close = Lexicons.defaults.text(LexKeys.LIVE_QUOTE_DISMISS)
            for (respond in listOf(reply, quote)) {
                assertTrue(respond())
                settleChat()
                assertTrue(close in visibleLabels())
                SemanticDriver(this).tap(close)
                assertNoQuote()
            }
            assertTrue(open())
            assertTrue(hold())
            settleChat()
            assertTrue(Lexicons.defaults.text(LexKeys.LIVE_MENU_INFO) in mediaLabels())
            assertTrue(popupNodes(this).isNotEmpty())
        }

    @Test
    fun swipeCannotFinishOnTheNextPlacementOfThePhoto() =
        checkPlacement { _, source ->
            val strip = source.boundsInRoot()
            val photo =
                mediaNodes(
                    true,
                ).single { it.boundsInRoot == strip && SemanticsActions.OnLongClick in it.config }
            val start = strip.center
            val end = start + Offset(72f, 0f)

            fun swipe(interrupt: () -> Unit) {
                val down = SystemClock.uptimeMillis()
                touch(down, MotionEvent.ACTION_DOWN, start)
                settleChat(1)
                touch(down, MotionEvent.ACTION_MOVE, end)
                settleChat(1)
                assertEquals(strip.translate(72f, 0f), source.boundsInRoot())
                interrupt()
                touch(down, MotionEvent.ACTION_UP, end)
                settleChat(12)
            }

            swipe {
                scroll(-44f)
                assertFalse(mediaNodes(true).single { it.id == photo.id }.layoutInfo.isPlaced)
                scroll(44f)
                assertTrue(mediaNodes(true).single { it.id == photo.id }.layoutInfo.isPlaced)
            }
            assertNoQuote()
            assertEquals(strip, source.boundsInRoot())
            swipe {}
            assertTrue(Lexicons.defaults.text(LexKeys.LIVE_QUOTE_DISMISS) in visibleLabels())
        }

    @Test
    fun holdCannotFinishOnTheNextPlacementOfThePhoto() =
        checkPlacement { _, source ->
            val strip = source.boundsInRoot()
            val photo =
                mediaNodes(true).single { it.boundsInRoot == strip && SemanticsActions.OnLongClick in it.config }
            val menu = Lexicons.defaults.text(LexKeys.LIVE_MENU_INFO)
            val start = SystemClock.uptimeMillis()
            val held = TimelineFinger(this, strip.center)
            scroll(-44f, 7)
            assertFalse(mediaNodes(true).single { it.id == photo.id }.layoutInfo.isPlaced)
            scroll(44f, 7)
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

            val fresh = TimelineFinger(this, strip.center)
            settleChat(36)
            fresh.lift()
            settleChat()
            assertTrue(menu in mediaLabels())
        }

    private fun ComposeView.scroll(
        delta: Float,
        frames: Int = 40,
    ) {
        assertTrue(checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)(0f, delta))
        settleChat(frames)
    }
}
