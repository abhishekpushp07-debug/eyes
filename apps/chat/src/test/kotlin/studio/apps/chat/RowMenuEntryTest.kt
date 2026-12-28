package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.inspector.WindowInspector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.RowMenu
import studio.apps.chat.list.RowPalette
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.SearchEntry
import studio.apps.chat.list.rowMenu
import studio.apps.chat.timeline.EarlierAccess
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.timeline.PhotoRoute
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.EvidenceAnchors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber")
internal class RowMenuEntryTest {
    private val thread = ThreadId("sample")
    private val access = EarlierAccess(thread, EvidenceAnchors()) { true }
    private val more = PressBounds(mutableStateOf(null))
    private val parent = PressBounds(mutableStateOf(null))
    private val child = PressBounds(mutableStateOf(null))
    private val route = PhotoRoute(access.photos, 15) { false }.apply { photoShort = true }
    private val hits = mutableListOf<String>()
    private val menu = RowMenu(thread, SearchEntry(false, null, "Later")) { hits.add("info") }
    private val text = TextStyle.Default
    private val palette = RowPalette(text, text, text, Color.Black, Color.White)
    private val style = RowStyle(palette, {}, "", { _, _ -> "" })
    private var show by mutableStateOf(false)

    @Test
    fun tapOnFrameZeroCannotOpenPhoto() = checkEntry(0, held = false)

    @Test
    fun tapOnFrameOneCannotOpenPhoto() = checkEntry(1, held = false)

    @Test
    fun pressOnFrameZeroCannotSurviveReveal() = checkEntry(0, held = true)

    @Test
    fun pressOnFrameOneCannotSurviveReveal() = checkEntry(1, held = true)

    private fun checkEntry(
        frame: Int,
        held: Boolean,
    ) {
        withConversation(ChatViewport(scale = 1.3f), { screen() }) { view ->
            val label = Lexicons.defaults.text(LexKeys.CHAT_PHOTO)

            fun photo() =
                popupNodes(view).single {
                    it.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.firstOrNull()
                        ?.text == label
                }

            TimelineFinger(view, Offset(24f, 24f)).lift()
            view.settleChat(frame)
            val hidden = photo()
            assertTrue(hidden.layoutInfo.isPlaced)
            assertEquals(0f, hidden.computeEffectiveAlpha())
            val at = hidden.boundsInRoot.center
            val popup = WindowInspector.getGlobalWindowViews().single { it !== view.rootView }
            val down = SystemClock.uptimeMillis()
            popup.touch(down, MotionEvent.ACTION_DOWN, at)
            if (!held) popup.touch(down, MotionEvent.ACTION_UP, at)
            for (index in frame + 1..11) {
                view.settleChat(1)
                assertEquals(index >= 2, photo().computeEffectiveAlpha() > 0f)
            }
            if (held) popup.touch(down, MotionEvent.ACTION_UP, at)
            view.settleChat(12)
            assertEquals(emptyList(), hits)
            assertTrue(show)
            assertEquals(1f, photo().computeEffectiveAlpha())
            assertEquals(at, photo().boundsInRoot.center)
            val fresh = SystemClock.uptimeMillis()
            popup.touch(fresh, MotionEvent.ACTION_DOWN, at)
            popup.touch(fresh, MotionEvent.ACTION_UP, at)
            view.settleChat(12)
            assertEquals(listOf("open"), hits)
            assertTrue(!show)
        }
    }

    @Composable
    private fun screen() {
        StudioTheme(reduceMotion = false) {
            CompositionLocalProvider(LocalEarlierAccess provides access) {
                Box(Modifier.fillMaxSize().clickable { hits.add("behind") }) {
                    route.bindReply(parent) { hits.add("reply") }
                    route.bindPhoto(child, { hits.add("open") }, { hits.add("hold") }, { true }, "Sample")
                    Box(parent.modifier.size(240.dp, 22.dp)) { Box(child.modifier.fillMaxSize()) }
                    Box(access.photos.more(Modifier.size(48.dp), more).clickable { show = true }) {
                        if (show) rowMenu(menu, { it.name }, style) { show = false }
                    }
                }
            }
        }
    }

    private fun View.touch(
        down: Long,
        action: Int,
        at: Offset,
    ) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
        try {
            assertTrue(dispatchTouchEvent(event), "Popup passed through action $action")
        } finally {
            event.recycle()
        }
    }
}
