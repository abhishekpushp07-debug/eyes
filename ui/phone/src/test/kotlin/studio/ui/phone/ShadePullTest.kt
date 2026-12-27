package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.ui.kit.LocalOpenSettings
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.ShadePull
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.rememberShadePull
import studio.ui.phone.shell.shadeLayer
import studio.ui.phone.shell.shadePanel
import studio.ui.phone.shell.statusBar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Pixel gestures at mdpi. The first movement includes the platform touch slop.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ShadePullTest {
    private val time = mutableStateOf(StoryInstant(365L))
    private val profile = StatusProfile("", 75, time.value)
    private val rows = mutableStateOf(listOf(listOf(3L, 1L), listOf(2L)))
    private lateinit var pull: ShadePull
    private var start = 0L
    private val opened = mutableListOf<Long>()
    private val settings = mutableStateOf<(() -> Unit)?>(null)

    private fun mounted(test: (ComposeView) -> Unit) = mountedActivity { _, view -> test(view) }

    private fun mountedActivity(test: (ActivityController<ComponentActivity>, ComposeView) -> Unit) {
        withShellActivity({
            pull = rememberShadePull { MotionTokens.returning() }
            shadeLayer(pull, {
                Column {
                    statusBar(time, profile, TextStyle.Default, pull.handle) {}
                    BasicText("Page", Modifier.clickable { error("Covered page received a tap") })
                }
            }) { fraction ->
                val content = ShadeContent("Today", "Empty", rows.value, Color.White, TextStyle.Default)
                CompositionLocalProvider(LocalOpenSettings provides settings.value) {
                    shadePanel({ content }, fraction, { it }, { opened.add(it) }) { BasicText("Notice $it") }
                }
            }
        }, check = test)
    }

    @Test
    fun partialPullFollowsTheFingerAndOnlySettledGroupsAreAnnounced() {
        mounted { view ->
            view.send(MotionEvent.ACTION_DOWN, 8f)
            view.send(MotionEvent.ACTION_MOVE, 458f)
            assertTrue(pull.fraction in 0.45f..0.5f)
            assertFalse("Today" in view.shellText())
            view.send(MotionEvent.ACTION_MOVE, 608f)
            assertTrue(pull.fraction in 0.62f..0.66f)
            view.send(MotionEvent.ACTION_UP, 608f)
            view.settleShell(50)
            assertTrue(pull.ready)
            assertEquals(
                listOf("Notice 3", "Notice 1", "Notice 2"),
                view.shellText().filter { it.startsWith("Notice") },
            )
            rows.value = emptyList()
            view.settleShell()
            assertTrue("Empty" in view.shellText())
            (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            view.settleShell(50)
            assertFalse(pull.shown)
            assertEquals(0f, pull.fraction)
        }
    }

    @Test
    fun cancellationAndShortPullReturnToRest() {
        mounted { view ->
            for ((action, y) in listOf(MotionEvent.ACTION_CANCEL to 740f, MotionEvent.ACTION_UP to 190f)) {
                view.send(MotionEvent.ACTION_DOWN, 8f)
                view.send(MotionEvent.ACTION_MOVE, y, atMs = 300)
                assertTrue(pull.shown)
                view.send(action, y, atMs = 450)
                view.settleShell(50)
                assertEquals(0f, pull.fraction)
                assertFalse(pull.shown)
                assertFalse("Today" in view.shellText())
            }
        }
    }

    @Test
    fun quarterPullOpensAndSwipeOrFreeSpaceCloses() {
        mounted { view ->
            view.send(MotionEvent.ACTION_DOWN, 8f)
            view.send(MotionEvent.ACTION_MOVE, 270f, atMs = 300)
            view.send(MotionEvent.ACTION_UP, 270f, atMs = 450)
            view.settleShell(50)
            assertTrue(pull.ready)
            view.send(MotionEvent.ACTION_DOWN, 740f)
            view.send(MotionEvent.ACTION_MOVE, 450f, atMs = 300)
            view.send(MotionEvent.ACTION_UP, 450f, atMs = 450)
            view.settleShell(50)
            assertFalse(pull.shown)

            val actions = view.shellNodes().single { it.config.contains(SemanticsActions.CustomActions) }
            val notifications = actions.config[SemanticsActions.CustomActions].single { it.label == "Notifications" }
            assertTrue(notifications.action())
            view.settleShell(50)
            assertTrue(pull.ready)
            view.send(MotionEvent.ACTION_DOWN, 500f)
            view.send(MotionEvent.ACTION_UP, 500f)
            view.settleShell(50)
            assertFalse(pull.shown)
            assertTrue(opened.isEmpty())
        }
    }

    @Test
    fun fastFlickCanOpenWithoutReachingAQuarter() {
        mounted { view ->
            view.send(MotionEvent.ACTION_DOWN, 8f)
            view.send(MotionEvent.ACTION_MOVE, 58f, atMs = 16)
            view.send(MotionEvent.ACTION_MOVE, 118f, atMs = 32)
            view.send(MotionEvent.ACTION_MOVE, 178f, atMs = 48)
            assertTrue(pull.fraction < 0.25f)
            view.send(MotionEvent.ACTION_UP, 190f, atMs = 52)
            view.settleShell(50)
            assertTrue(pull.ready)
        }
    }

    @Test
    fun coveredPageAndRetiredNoticeCannotBeActivated() {
        mounted { view ->
            assertTrue("Page" in view.shellText())
            view.send(MotionEvent.ACTION_DOWN, 8f)
            view.send(MotionEvent.ACTION_MOVE, 670f)
            assertFalse("Page" in view.shellText())
            view.send(MotionEvent.ACTION_UP, 670f)
            view.settleShell(50)
            assertFalse("Page" in view.shellText())
            val taps = view.shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }
            assertEquals(3, taps.size)
            assertTrue(taps.first()())
            assertFalse(taps.last()())
            view.settleShell(50)
            assertFalse(taps.first()())
            assertEquals(listOf(3L), opened)
            assertTrue("Page" in view.shellText())
        }
    }

    @Test
    fun settingsNeedALiveOwnerAndDismissAnEmptyShadeOnce() {
        rows.value = emptyList()
        var launches = 0
        mountedActivity { activity, view ->
            view.send(MotionEvent.ACTION_DOWN, 8f)
            view.send(MotionEvent.ACTION_MOVE, 670f)
            view.send(MotionEvent.ACTION_UP, 670f)
            view.settleShell(50)
            assertTrue("Empty" in view.shellText())
            assertTrue(view.shellNodes().none { it.noticeDescription() == "Settings" })
            settings.value = { error("Retired settings action") }
            view.settleShell()
            val retired = view.settingsTap()
            settings.value = null
            view.settleShell()
            assertFalse(retired())
            settings.value = {
                assertFalse(pull.ready)
                launches++
            }
            view.settleShell()
            assertFalse(retired())
            view.checkSettingsAcrossResume(activity)
            assertEquals(0, launches)
            val tap = view.settingsTap()
            assertTrue(tap())
            assertFalse(tap())
            view.settleShell(50)
            assertFalse(pull.shown)
            assertFalse(tap())
            assertEquals(1, launches)
            assertTrue(opened.isEmpty())
        }
    }

    private fun ComposeView.checkSettingsAcrossResume(activity: ActivityController<ComponentActivity>) {
        val held = settingsTap()
        activity.pause()
        assertFalse(held())
        activity.resume()
        assertFalse(held())
        assertTrue(pull.ready)
        settleShell()
        assertFalse(held())
        assertTrue(pull.ready)
    }

    private fun ComposeView.settingsTap(): () -> Boolean {
        val node = shellNodes().single { it.noticeDescription() == "Settings" }
        assertEquals(Role.Button, node.config[SemanticsProperties.Role])
        assertTrue(node.boundsInRoot.width >= 48f && node.boundsInRoot.height >= 48f)
        return checkNotNull(node.config[SemanticsActions.OnClick].action)
    }

    private fun ComposeView.send(
        action: Int,
        y: Float,
        atMs: Long? = null,
    ) {
        if (action == MotionEvent.ACTION_DOWN) start = SystemClock.uptimeMillis()
        val timestamp = if (atMs == null) SystemClock.uptimeMillis() else start + atMs
        val event = MotionEvent.obtain(start, timestamp, action, width / 2f, y, 0)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        settleShell()
    }
}
