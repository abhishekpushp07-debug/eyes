package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneOverlayHost
import studio.ui.phone.shell.PhonePreparedSheetHost
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PhoneOverlayTest {
    private val inbox = Inbox()
    private val incoming = Op.Say(sender, Body.Text("Incoming"))
    private val script = NoticeProgram(listOf(Op.Enter(chat), incoming, incoming, Op.Ask(FIRST)), true)

    @Test
    fun aRequiredSheetRetiresTheConversationMenuAndIsTheOnlyAction() {
        question(Presentation.CARD)
    }

    @Test
    fun aRequiredSystemDialogRetiresTheConversationMenuAndIsTheOnlyAction() {
        question(Presentation.DIALOG)
    }

    @Test
    fun aPreparedPickerStaysMeasuredButCannotCompeteWithAQuestion() {
        inbox.picking = true
        question(Presentation.DIALOG)
        assertEquals(ONE, inbox.openings)
        assertFalse(inbox.picking)
    }

    @Test
    fun backingOutOfARequiredDialogPulsesOnceAndKeepsItsAction() = pulse(Presentation.DIALOG)

    @Test
    fun backingOutOfARequiredSheetPulsesOnceAndKeepsItsAction() = pulse(Presentation.CARD)

    private fun pulse(presentation: Presentation) {
        mounted(presentation, reduceMotion = false) { view, arrive ->
            arrive()
            val rest = view.answerWidth()
            (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            val widths =
                List(PULSE_FRAMES) {
                    view.settleShell(ONE)
                    view.answerWidth()
                }
            assertTrue(widths.any { it < rest })
            assertEquals(rest, widths.last())
            assertTrue(QUESTION in view.shellText())
            view.tapShell(ANSWER)
        }
    }

    private fun ComposeView.answerWidth(): Float =
        shellNodes()
            .single { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text == ANSWER }
            }.boundsInRoot.width

    private fun question(presentation: Presentation) {
        mounted(presentation) { view, arrive ->
            val first = if (inbox.picking) PICKER else MENU
            assertTrue(first in view.shellText())
            assertFalse(PAGE in view.shellText())
            val stale = view.dismissAction()
            arrive()
            assertEquals(ONE, inbox.closes)
            view.tryCoveredControls()
            assertTrue(QUESTION in view.shellText())
            assertFalse(first in view.shellText())
            assertFalse(PAGE in view.shellText())
            val nodes = view.shellNodes()
            assertEquals(ONE, nodes.count { it.config.contains(SemanticsActions.OnClick) })
            assertFalse(nodes.any { it.config.contains(SemanticsActions.Dismiss) })
            assertTrue(stale())
            view.settleShell()
            assertEquals(ONE, inbox.closes)
            assertEquals(NONE, inbox.touches)
            assertTrue(QUESTION in view.shellText())
            view.tapShell(ANSWER)
        }
    }

    @Test
    fun disposalAndDismissFromTheOldOwnerCannotClearTheReplacement() {
        mounted(Presentation.CARD) { view, _ ->
            assertTrue(MENU in view.shellText())
            assertTrue(inbox.height > NONE)
            assertFalse(PICKER in view.shellText())
            val stale = view.dismissAction()
            inbox.replace = true
            view.settleShell(SETTLE)
            assertTrue(NEXT in view.shellText())
            inbox.keepFirst = false
            view.settleShell()
            assertTrue(stale())
            view.settleShell()
            assertEquals(ONE, inbox.closes)
            assertTrue(NEXT in view.shellText())
            assertTrue(view.dismissAction().invoke())
            view.settleShell(SETTLE)
            assertTrue(PAGE in view.shellText())
            assertFalse(NEXT in view.shellText())
        }
    }

    private fun mounted(
        presentation: Presentation,
        reduceMotion: Boolean = true,
        check: (ComposeView, () -> Unit) -> Unit,
    ) {
        val answer = OptionDef(ANSWER, outcome = listOf(incoming))
        val ask = InteractionDef(presentation, null, Resolution.COMMIT, QUESTION, null, listOf(answer))
        val episode = EpisodePack(script.episode.header, script.episode.ops, listOf(ask))
        script.session(episode).use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val notice =
                owner.state.value.director.notices
                    .single()
            owner.intent(Intent.View(ViewState(route = "app/${app.value}", openThread = chat.id)))
            owner.intent(Intent.Unlock(notice))
            time.advance(NOW)
            assertNull(owner.state.value.interaction)
            val plugins = Plugins(listOf(inbox), listOf(Card))
            val installation = PhoneInstallation(owner, script.title, plugins, time.clock) { Services }
            withShell({
                StudioTheme(reduceMotion = reduceMotion) { StoryPhone(installation, { null }, {}, {}) }
            }) { view ->
                view.settleShell(SETTLE)
                check(view) {
                    time.advanceUntilIdle()
                    view.settleShell(SETTLE)
                }
                repeat(POST_FRAMES) {
                    time.advance(NOW)
                    view.settleShell(SETTLE)
                }
                assertTrue(PAGE in view.shellText())
                assertFalse(MENU in view.shellText())
                assertFalse(PICKER in view.shellText())
            }
        }
    }

    private fun ComposeView.dismissAction(): () -> Boolean =
        shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.Dismiss)?.action }.single()

    private fun ComposeView.tryCoveredControls() {
        val start = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(start, start, action, EDGE, EDGE, NONE)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        settleShell()
    }

    private class Inbox : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"
        var touches = NONE
        var closes = NONE
        var height = NONE
        var openings = NONE
        var picking by mutableStateOf(false)
        var keepFirst by mutableStateOf(true)
        var replace by mutableStateOf(false)
        private val picker =
            BottomSheet("Evidence") {
                BasicText(PICKER, Modifier.onSizeChanged { height = it.height })
            }

        override fun badge(state: SessionState) = NONE

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            BackHandler { touches++ }
            val cancel = {
                picking = false
                keepFirst = false
                closes += ONE
            }
            PhonePreparedSheetHost(picker, picking, cancel, onOpened = { openings++ }) {
                CompositionLocalProvider(LocalLabel provides MENU) {
                    if (keepFirst && !picking) {
                        val start = BottomSheet("Menu") { BasicText(LocalLabel.current) }
                        PhoneOverlayHost(start, { if (replace) closes++ else cancel() }) {}
                    }
                    val next = if (replace) BottomSheet("Menu") { BasicText(NEXT) } else null
                    PhoneOverlayHost(next, { replace = false }) {
                        BasicText(PAGE, Modifier.fillMaxSize().clickable { touches++ })
                    }
                }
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
        ) {
            BasicText(request.interaction.prompt)
            BasicText(ANSWER, Modifier.clickable { host.choose(FIRST) })
        }
    }

    private companion object {
        val LocalLabel = staticCompositionLocalOf { "Missing app context" }
        const val MENU = "Message details"
        const val NEXT = "Replacement"
        const val PICKER = "Choose a saved item"
        const val PAGE = "Conversation"
        const val QUESTION = "Allow access?"
        const val ANSWER = "Allow"
        const val FIRST = 0
        const val NOW = 0L
        const val NONE = 0
        const val ONE = 1
        const val EDGE = 100f
        const val SETTLE = 32
        const val PULSE_FRAMES = 20
        const val POST_FRAMES = 3
    }
}
