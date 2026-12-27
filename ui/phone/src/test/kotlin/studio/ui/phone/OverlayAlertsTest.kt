package studio.ui.phone

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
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
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class OverlayAlertsTest {
    @Test
    fun aPluginMenuRetiresTheBurstAndStatusActions() {
        val batch = Op.Sys(SysEvent("banners", mapOf("list" to "\"$NOTICE\"")))
        val script = listOf(Op.Enter(chat), batch, Op.Enter(group), Op.Say(sender, Body.Text("Later")))
        val program = NoticeProgram(script, follow = true)
        withAlerts(program) { view, time ->
            time.advance(program.title.manifest.pacing.bubbleGapMs)
            view.settleShell(SETTLE)
            val burst = view.burst()
            val status = view.status()
            view.tapShell(OPEN)
            view.settleShell(SETTLE)
            assertTrue(MENU in view.shellText())
            assertFalse(NOTICE in view.shellText())
            assertEquals(false to false, burst() to status(), "Covered burst and status actions")
            val dismiss = view.shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.Dismiss)?.action }
            assertTrue(dismiss.single().invoke())
            view.settleShell(SETTLE)
            assertFalse(MENU in view.shellText())
            assertEquals(false to false, burst() to status(), "Retained burst and status actions")
            assertTrue(view.burst().invoke())
            time.advance(NOW)
            view.settleShell(SETTLE)
            assertEquals(listOf(FIRST), time.director.state.value.viewState.player.dismissedNotices)
            assertTrue(view.status().invoke())
            view.settleShell(SETTLE)
            assertFalse(OPEN in view.shellText())
        }
    }

    @Test
    fun theMenuRemovesTheSeparateVirtualBannerRoot() {
        enableBannerScreenReader()
        val script =
            listOf(
                Op.Enter(chat),
                Op.Say(sender, Body.Text("First")),
                Op.Enter(group),
                Op.Say(sender, Body.Text("Later")),
            )
        val program = NoticeProgram(script, follow = true)
        withAlerts(program) { view, time ->
            val deadline = time.nowMs + MAX_ARRIVAL
            while (view.bannerHost() == null && time.nowMs < deadline) {
                time.advance(TICK)
                view.settleShell()
            }
            val host = assertNotNull(view.bannerHost())
            val card = host.getChildAt(FIRST_CHILD) as ComposeView
            val target = card.shellNodes().single { it.noticeDescription()?.contains("Later") == true }
            val provider = assertNotNull(card.getChildAt(FIRST_CHILD).accessibilityNodeProvider)
            assertTrue(provider.performAction(target.id, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null))
            view.tapShell(OPEN)
            view.settleShell(SETTLE)
            assertTrue(MENU in view.shellText())
            assertNull(view.bannerHost())
            assertFalse(host.isAttachedToWindow)
            assertFalse(provider.performAction(target.id, AccessibilityNodeInfo.ACTION_CLICK, null))
            assertFalse(provider.performAction(target.id, AccessibilityNodeInfo.ACTION_DISMISS, null))
            assertEquals(chat, time.director.state.value.director.focus)
        }
    }

    private fun withAlerts(
        program: NoticeProgram,
        check: (ComposeView, VirtualDirector<TitleSession, SessionState>) -> Unit,
    ) {
        program.session().use { time ->
            val owner = time.director
            owner.intent(Intent.View(ViewState(route = "app/${app.value}", openThread = chat.id)))
            owner.intent(Intent.Unlock())
            owner.intent(Intent.Focus(chat))
            time.advance(NOW)
            val plugins = Plugins(listOf(Inbox), listOf(Card))
            val phone = PhoneInstallation(owner, program.title, plugins, time.clock) { Services }
            withShell({
                StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) }
            }) { view ->
                check(view, time)
            }
        }
    }

    private fun ComposeView.burst(): () -> Boolean {
        val row =
            shellNodes().single { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == NOTICE } == true
            }
        return checkNotNull(row.config[SemanticsActions.OnClick].action)
    }

    private fun ComposeView.status() =
        shellNodes()
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .single { it.label == "Notifications" }
            .action

    private object Inbox : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState) = 0

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            var open by remember { mutableStateOf(false) }
            val menu = if (open) BottomSheet("Menu") { BasicText(MENU) } else null
            PhoneOverlayHost(menu, { open = false }) {
                BasicText(OPEN, Modifier.clickable { open = true })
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

    private companion object {
        const val OPEN = "Open menu"
        const val MENU = "Message details"
        const val NOTICE = "Desk: Notice"
        const val FIRST = 1
        const val FIRST_CHILD = 0
        const val TICK = 100L
        const val MAX_ARRIVAL = 10_000L
        const val NOW = 0L
        const val SETTLE = 32
    }
}
