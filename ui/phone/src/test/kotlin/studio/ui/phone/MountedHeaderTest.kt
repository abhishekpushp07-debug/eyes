package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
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
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shell.reportPhoneHeader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class MountedHeaderTest {
    @Test
    fun incomingBannerClearsLargeTypeHeaderAndBackStillReachesInbox() {
        val original = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(LARGE)
            openConversation()
        } finally {
            RuntimeEnvironment.setFontScale(original)
        }
    }

    private fun openConversation() {
        val first = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Opened")))
        val program = NoticeProgram(first + listOf(Op.Enter(group), Op.Say(sender, Body.Text("Waiting"))), true)
        program.session().use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val notice =
                owner.state.value.director.notices
                    .single()
            owner.intent(Intent.View(ViewState(route = "app/${app.value}", openThread = chat.id)))
            owner.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            assertEquals(
                group,
                owner.state.value.director.notices
                    .single()
                    .context,
            )
            val plugins = Plugins(listOf(Reader), listOf(Fallback))
            val installed = PhoneInstallation(owner, program.title, plugins, time.clock) { Services }
            withShell({ StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) } }) { view ->
                view.settleShell(SETTLE)
                assertEquals(LARGE, view.resources.configuration.fontScale)
                assertEquals(chat.id, owner.state.value.viewState.openThread)
                view.tapBackBesideBanner()
                time.advance(NOW)
                view.settleShell()
                assertTrue("Inbox" in view.shellText())
                assertNull(owner.state.value.viewState.openThread)
            }
        }
    }

    private fun ComposeView.tapBackBesideBanner() {
        val nodes = shellNodes()

        fun bounds(text: String) =
            nodes
                .single {
                    it.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text == text
                }.boundsInRoot
        val back = bounds("Back")
        val heading = bounds(HEADING)
        val body = bounds("Opened")
        val arrival =
            nodes.single {
                it.config.contains(SemanticsProperties.LiveRegion) &&
                    it.noticeDescription()?.contains("Waiting") == true
            }
        val banner = arrival.boundsInRoot
        assertTrue(!banner.isEmpty && arrival.computeEffectiveAlpha() > TRANSPARENT)
        assertTrue(!back.isEmpty && !heading.isEmpty && !body.isEmpty)
        assertTrue(banner.top >= maxOf(back.bottom, heading.bottom))
        assertTrue(banner.bottom <= body.top)
        tap(back.center)
    }

    private fun ComposeView.tap(point: Offset) {
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, point.x, point.y, NO_META)
            try {
                assertTrue(dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
            settleShell()
        }
    }

    private object Reader : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState): Int = state.director.notices.size

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            val thread = route.thread
            if (thread == null) {
                BasicText("Inbox")
                return
            }
            val row =
                host.session
                    .currentConversation(thread)
                    .timeline.items
                    .single() as Item.Bubble
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth().reportPhoneHeader()) {
                    BasicText("Back", Modifier.clickable(onClick = host.nav::back).padding(INSET.dp))
                    BasicText(HEADING)
                }
                BasicText((row.body as Body.Text).text)
            }
        }
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private object Fallback : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private companion object {
        const val HEADING = "Jo\nOnline"
        const val LARGE = 1.3f
        const val SETTLE = 32
        const val INSET = 16
        const val NOW = 0L
        const val TRANSPARENT = 0f
        const val NO_META = 0
    }
}
