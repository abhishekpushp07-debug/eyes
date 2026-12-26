package studio.ui.phone.lock

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticeProgram
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.settleShell
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shellNodes
import studio.ui.phone.shellText
import studio.ui.phone.withShell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Fixed font scale, frame budget and pointer coordinates on the mdpi test phone.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class LockHeadingScaleTest {
    @Test
    fun clockAndDateFitWithLabelledUnlockAndSwipe() = checkOpening("08:58")

    @Test
    fun untimedDateAndUnlockButtonFitWithoutAClock() = checkOpening(null)

    private fun checkOpening(clock: String?) {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(2f)
            val day = NoticeProgram(emptyList(), follow = true).episode.header.date
            val opening = clock?.let { StoryInstant(day, checkNotNull(StoryClock.parse(it).getOrNull())) }
            val ops = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("First"), opening))
            val program = NoticeProgram(ops, follow = true, opening = opening)
            mount(program, clock, swipe = false)
            mount(program, clock, swipe = true)
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    private fun mount(
        program: NoticeProgram,
        clock: String?,
        swipe: Boolean,
    ) {
        program.session().use { time ->
            time.advance(0L)
            val session = time.director
            val plugins = Plugins(emptyList(), listOf(Card))
            val phone = PhoneInstallation(session, program.title, plugins, time.clock) { Services }
            withShell({
                StudioTheme(program.title.manifest.phone) { StoryPhone(phone, { null }, {}, {}) }
            }) { view ->
                view.settleShell(50)
                assertEquals(2f, view.resources.configuration.fontScale)
                assertTrue(session.state.value.director.locked)
                val heading = clock ?: "Unlock"
                val date =
                    program.episode.header.date
                        .format()
                assertEquals(listOf(heading, date), view.shellText())
                val text = view.shellNodes(unmerged = true)
                text.single { it.shows(heading) }.checkLayout()
                text.single { it.shows(date) }.checkLayout()
                val targets = view.shellNodes()
                val target = targets.single { it.shows(heading) }
                val bounds = target.touchBoundsInRoot
                assertTrue(bounds.width >= 48f && bounds.height >= 48f, "Unlock target: ${bounds.size}")
                val click = target.config[SemanticsActions.OnClick]
                if (clock != null) assertEquals("Unlock", click.label)
                if (swipe) view.swipeUp() else assertTrue(click.action?.invoke() == true)
                time.advance(0L)
                assertFalse(session.state.value.director.locked)
            }
        }
    }

    private fun SemanticsNode.shows(value: String) =
        config.getOrNull(SemanticsProperties.Text)?.any { it.text == value } == true

    private fun SemanticsNode.checkLayout() {
        assertFalse(boundsInRoot.isEmpty)
        val results = mutableListOf<TextLayoutResult>()
        assertTrue(config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) == true)
        val layout = results.single()
        assertFalse(layout.didOverflowHeight, "Heading height overflow at ${layout.size}")
        for (line in 0 until layout.lineCount) {
            assertFalse(layout.isLineEllipsized(line))
            val ink = layout.getLineRight(line) - layout.getLineLeft(line)
            assertTrue(ink <= layout.size.width + 1f, "Line width $ink exceeds ${layout.size.width} px")
        }
    }

    private fun ComposeView.swipeUp() {
        val down = SystemClock.uptimeMillis()
        val actions = listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)
        for ((index, action) in actions.withIndex()) {
            val event = MotionEvent.obtain(down, down + index * 16L, action, 206f, 460f - index * 64f, 0)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }
}
