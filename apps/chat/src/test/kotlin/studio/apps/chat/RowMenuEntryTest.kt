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
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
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
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalArgumentLinks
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

    @Test
    fun hiddenPressCannotAttachAfterReveal() = checkAttachment(0, reduced = false)

    @Test
    fun hiddenPressCannotAttachOnSecondFrame() = checkAttachment(1, reduced = false)

    @Test
    fun reducedMotionCannotAttachBeforePlacement() = checkAttachment(0, reduced = true)

    private var request by mutableStateOf(1)
    private val links =
        object : ArgumentOffers {
            override fun offer(target: Target): (() -> Boolean)? {
                if (target != Target.Thread(thread)) return null
                val issued = request
                return { issued == request && hits.add("attach-$issued") }
            }
        }

    private fun ComposeView.option(label: String) =
        popupNodes(this).single {
            it.config
                .getOrNull(SemanticsProperties.Text)
                ?.firstOrNull()
                ?.text == label
        }

    private fun checkAttachment(
        frame: Int,
        reduced: Boolean,
    ) {
        val label = Lexicons.defaults.text(LexKeys.ARGUMENT_USE)
        withConversation(ChatViewport(scale = 1.3f), { screen(links, reduced) }) { view ->
            TimelineFinger(view, Offset(24f, 24f)).lift()
            view.settleChat(frame)
            // The hidden attachment clears its label and is the first disabled option.
            val hidden =
                popupNodes(view)
                    .filter { SemanticsProperties.Disabled in it.config }
                    .minBy { it.boundsInRoot.top }
            assertTrue(hidden.layoutInfo.isPlaced)
            assertEquals(0f, hidden.computeEffectiveAlpha())
            assertTrue(SemanticsActions.OnClick !in hidden.config)
            val at = hidden.boundsInRoot.center
            val popup = WindowInspector.getGlobalWindowViews().single { it !== view.rootView }
            val down = SystemClock.uptimeMillis()
            popup.touch(down, MotionEvent.ACTION_DOWN, at)
            view.settleChat(12)
            val visible = view.option(label)
            assertEquals(1f, visible.computeEffectiveAlpha())
            assertEquals(at, visible.boundsInRoot.center)
            assertTrue(visible.boundsInWindow.width >= 48 && visible.boundsInWindow.height >= 48)
            popup.touch(down, MotionEvent.ACTION_UP, at)
            view.settleChat(12)
            assertTrue(show)
            assertEquals(emptyList(), hits)

            val first = checkNotNull(visible.config[SemanticsActions.OnClick].action)
            replaceWhileHeld(view, popup, at, first)
        }
    }

    private fun replaceWhileHeld(
        view: ComposeView,
        popup: View,
        at: Offset,
        first: () -> Boolean,
    ) {
        val held = SystemClock.uptimeMillis()
        popup.touch(held, MotionEvent.ACTION_DOWN, at)
        request++
        view.settleChat(4)
        assertTrue(!first())
        popup.touch(held, MotionEvent.ACTION_UP, at)
        view.settleChat(12)
        assertEquals(emptyList(), hits)
        assertTrue(show)
        val fresh = SystemClock.uptimeMillis()
        popup.touch(fresh, MotionEvent.ACTION_DOWN, at)
        popup.touch(fresh, MotionEvent.ACTION_UP, at)
        view.settleChat(12)
        assertEquals(listOf("attach-2"), hits)
        assertTrue(!show)
    }

    @Test
    fun returningInfoRequiresAFreshTap() = checkReturningOption("INFO")

    @Test
    fun returningSearchRequiresAFreshTap() = checkReturningOption("SEARCH")

    private fun checkReturningOption(label: String) {
        var offered by mutableStateOf(false)
        val offers =
            object : ArgumentOffers {
                override fun offer(target: Target): (() -> Boolean)? = if (offered) links.offer(target) else null
            }
        val search = SearchEntry(true, { hits.add("SEARCH") }, "Later")
        val options = RowMenu(thread, search) { hits.add("INFO") }
        withConversation(ChatViewport(scale = 1.3f), { screen(offers, options = options) }) { view ->
            TimelineFinger(view, Offset(24f, 24f)).lift()
            view.settleChat(12)
            val original = view.option(label).boundsInRoot
            val at = original.center
            val popup = WindowInspector.getGlobalWindowViews().single { it !== view.rootView }
            val down = SystemClock.uptimeMillis()
            popup.touch(down, MotionEvent.ACTION_DOWN, at)
            offered = true
            view.settleChat()
            assertTrue(at !in view.option(label).boundsInRoot)
            offered = false
            view.settleChat()
            assertEquals(original, view.option(label).boundsInRoot)
            popup.touch(down, MotionEvent.ACTION_UP, at)
            view.settleChat()
            assertEquals(emptyList(), hits)
            assertTrue(show)

            val fresh = SystemClock.uptimeMillis()
            popup.touch(fresh, MotionEvent.ACTION_DOWN, at)
            popup.touch(fresh, MotionEvent.ACTION_UP, at)
            view.settleChat()
            assertEquals(listOf(label), hits)
            assertTrue(!show)
        }
    }

    private fun checkEntry(
        frame: Int,
        held: Boolean,
    ) {
        withConversation(ChatViewport(scale = 1.3f), { screen() }) { view ->
            val label = Lexicons.defaults.text(LexKeys.CHAT_PHOTO)

            TimelineFinger(view, Offset(24f, 24f)).lift()
            view.settleChat(frame)
            val hidden = view.option(label)
            assertTrue(hidden.layoutInfo.isPlaced)
            assertEquals(0f, hidden.computeEffectiveAlpha())
            val at = hidden.boundsInRoot.center
            val popup = WindowInspector.getGlobalWindowViews().single { it !== view.rootView }
            val down = SystemClock.uptimeMillis()
            popup.touch(down, MotionEvent.ACTION_DOWN, at)
            if (!held) popup.touch(down, MotionEvent.ACTION_UP, at)
            for (index in frame + 1..11) {
                view.settleChat(1)
                assertEquals(index >= 2, view.option(label).computeEffectiveAlpha() > 0f)
            }
            if (held) popup.touch(down, MotionEvent.ACTION_UP, at)
            view.settleChat(12)
            assertEquals(emptyList(), hits)
            assertTrue(show)
            assertEquals(1f, view.option(label).computeEffectiveAlpha())
            assertEquals(at, view.option(label).boundsInRoot.center)
            val fresh = SystemClock.uptimeMillis()
            popup.touch(fresh, MotionEvent.ACTION_DOWN, at)
            popup.touch(fresh, MotionEvent.ACTION_UP, at)
            view.settleChat(12)
            assertEquals(listOf("open"), hits)
            assertTrue(!show)
        }
    }

    @Composable
    private fun screen(
        links: ArgumentOffers? = null,
        reduced: Boolean = false,
        options: RowMenu = menu,
    ) {
        StudioTheme(reduceMotion = reduced) {
            CompositionLocalProvider(LocalEarlierAccess provides access, LocalArgumentLinks provides links) {
                Box(Modifier.fillMaxSize().clickable { hits.add("behind") }) {
                    route.bindReply(parent) { hits.add("reply") }
                    route.bindPhoto(child, { hits.add("open") }, { hits.add("hold") }, { true }, "Sample")
                    Box(parent.modifier.size(240.dp, 22.dp)) { Box(child.modifier.fillMaxSize()) }
                    Box(access.photos.more(Modifier.size(48.dp), more).clickable { show = true }) {
                        if (show) rowMenu(options, { it.name }, style) { show = false }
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
