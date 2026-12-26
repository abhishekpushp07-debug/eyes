package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.shell.ShadePull
import studio.ui.phone.shell.rememberPageAccess
import studio.ui.phone.shell.rememberShadePull
import studio.ui.phone.shell.shadeLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ShadeCoverageTest {
    private val page = mutableIntStateOf(FIRST_PAGE)
    private lateinit var pull: ShadePull
    private var access: (() -> Boolean)? = null

    @Test
    fun standalonePagesKeepAccessAcrossRecomposition() {
        withShell({
            val allowed = rememberPageAccess()
            val number = page.intValue
            SideEffect { access = allowed }
            BasicText("Page $number")
        }) { view ->
            val first = checkNotNull(access)
            page.intValue++
            view.settleShell()
            assertTrue("Page 2" in view.shellText())
            assertSame(first, access)
            assertTrue(first())
        }
    }

    @Test
    fun aRoundTripBetweenFramesStillRequiresANewAction() {
        mounted { view ->
            val first = checkNotNull(access)
            pull.dismiss()
            view.settleShell()
            assertSame(first, access)
            val retained = view.pageAction()
            assertTrue(view.openAction()())
            pull.dismiss()
            assertFalse(retained())
            view.assertOnlyFreshActionAdvances(retained)
        }
    }

    @Test
    fun openingRetiresThePageActionEvenAfterDismissal() {
        mounted { view ->
            val retained = view.pageAction()
            val open = view.openAction()
            assertTrue(open())
            assertFalse(retained())
            assertFalse(open())

            view.settleShell(SETTLE_FRAMES)
            assertTrue(pull.ready)
            assertTrue("Panel" in view.shellText())
            assertNull(access)
            assertFalse(retained())

            pull.dismiss()
            view.settleShell()
            assertTrue(pull.shown && !pull.ready)
            assertNull(access)
            assertFalse(retained())
            view.assertOnlyFreshActionAdvances(retained)
        }
    }

    @Test
    fun aShortDragRetiresThePageActionEvenAfterSnapBack() {
        mounted { view ->
            val retained = view.pageAction()
            val start = view.handle().boundsInRoot.center
            val down = SystemClock.uptimeMillis()

            fun send(
                action: Int,
                y: Float,
                elapsed: Long,
            ) {
                val event = MotionEvent.obtain(down, down + elapsed, action, start.x, y, NO_META)
                try {
                    view.dispatchTouchEvent(event)
                } finally {
                    event.recycle()
                }
            }
            send(MotionEvent.ACTION_DOWN, start.y, START_MS)
            view.settleShell()
            send(MotionEvent.ACTION_MOVE, start.y + SHORT_DRAG_PX, DRAG_MS)
            assertTrue(pull.shown && !pull.ready)
            assertFalse(retained())
            view.settleShell()
            assertNull(access)
            send(MotionEvent.ACTION_UP, start.y + SHORT_DRAG_PX, RELEASE_MS)
            view.assertOnlyFreshActionAdvances(retained)
        }
    }

    private fun mounted(check: (ComposeView) -> Unit) {
        withShell({
            pull = rememberShadePull { MotionTokens.returning() }
            shadeLayer(pull, {
                val allowed = rememberPageAccess()
                SideEffect { access = allowed }
                val advance =
                    Modifier.semantics {
                        onClick {
                            if (allowed?.invoke() != true) return@onClick false
                            page.intValue++
                            true
                        }
                    }
                Column {
                    BasicText("Status", pull.handle)
                    BasicText("Page ${page.intValue}", advance)
                }
            }) { BasicText("Panel") }
        }, check)
    }

    private fun ComposeView.handle() = shellNodes().single { SemanticsActions.CustomActions in it.config }

    private fun ComposeView.openAction() =
        handle().config[SemanticsActions.CustomActions].single { it.label == "Notifications" }.action

    private fun ComposeView.pageAction(): () -> Boolean {
        assertTrue(checkNotNull(access)())
        val node = shellNodes().single { SemanticsActions.OnClick in it.config }
        return checkNotNull(node.config[SemanticsActions.OnClick].action)
    }

    private fun ComposeView.assertOnlyFreshActionAdvances(retained: () -> Boolean) {
        settleShell(SETTLE_FRAMES)
        assertFalse(pull.shown)
        assertFalse(retained())
        assertEquals(FIRST_PAGE, page.intValue)
        assertTrue(pageAction()())
        settleShell()
        assertTrue("Page 2" in shellText())
    }

    private companion object {
        const val FIRST_PAGE = 1
        const val SETTLE_FRAMES = 50
        const val SHORT_DRAG_PX = 160f
        const val START_MS = 0L
        const val DRAG_MS = 300L
        const val RELEASE_MS = 450L
        const val NO_META = 0
    }
}
