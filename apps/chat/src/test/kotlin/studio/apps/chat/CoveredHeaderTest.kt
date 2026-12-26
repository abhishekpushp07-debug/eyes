// Fixed mdpi phone and frame advances.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.script.model.LexKeys
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.LocalPhoneFrame
import studio.ui.phone.shell.PhoneFrameTag
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class CoveredHeaderTest {
    private enum class Target { HEADING, BACK }

    private enum class Press { COVERED, RETURNED, FRESH }

    private val fixture = MediaSessionFixture()
    private val page = PhoneFrameTag(PhoneFrameTag.Screen.CHAT, null)
    private val shade = page.copy(surface = PhoneFrameTag.Surface.SHADE)
    private var frame: PhoneFrameTag? = null
    private val publish: (PhoneFrameTag?) -> Unit = { frame = it }

    @Test
    fun headingWhileCovered() = exercise(Target.HEADING, Press.COVERED)

    @Test
    fun headingFirstUsedAfterReturn() = exercise(Target.HEADING, Press.RETURNED)

    @Test
    fun freshHeadingOpensInfo() = exercise(Target.HEADING, Press.FRESH)

    @Test
    fun backWhileCovered() = exercise(Target.BACK, Press.COVERED)

    @Test
    fun backFirstUsedAfterReturn() = exercise(Target.BACK, Press.RETURNED)

    @Test
    fun freshBackOpensList() = exercise(Target.BACK, Press.FRESH)

    private fun exercise(
        target: Target,
        press: Press,
    ) {
        fixture.playing().use { time ->
            val session = time.director
            val route = "app/${fixture.cast.threads.single().host.value}"
            session.intent(Intent.View(ViewState(route = route, openThread = fixture.thread)))
            fixture.unlock(time)
            val visit = TimelinePassage(fixture, time, fixture.pack)
            visit.readThrough(visit.items.size)
            val before = session.state.value
            assertEquals(fixture.thread, before.viewState.openThread)
            time.mount { view ->
                val accepted = view.tap(target, press)
                time.advanceUntilIdle()
                val after = session.state.value
                assertEquals(route, after.viewState.route)
                assertEquals(before.playback, after.playback)
                assertEquals(before.committedInputs, after.committedInputs)
                assertEquals(before.readThrough, after.readThrough)
                assertEquals(before.viewState.readThrough, after.viewState.readThrough)
                val list = press == Press.FRESH && target == Target.BACK
                assertEquals(if (list) null else fixture.thread, after.viewState.openThread)
                val expected = if (list) page.copy(screen = PhoneFrameTag.Screen.CHAT_LIST) else page
                assertEquals(if (press == Press.COVERED) shade else expected, frame)
                view.checkInfo(press == Press.FRESH && target == Target.HEADING)
                assertEquals(press == Press.FRESH, accepted)
            }
        }
    }

    private fun MediaSession.mount(inspect: (ComposeView) -> Unit) {
        val demo = fixture.title
        val graph = InstalledChat(director, demo, fixture.pack)
        val plugins = Plugins(ChatPlugins.forTitle(demo), listOf(ExchangeSheet))
        val phone = PhoneInstallation(director, demo, plugins, clock) { graph.services }
        graph.host.use {
            withConversation(ChatViewport(412, 915, 1.3f), {
                StudioTheme(demo.manifest.phone, reduceMotion = true) {
                    CompositionLocalProvider(LocalPhoneFrame provides publish) {
                        StoryPhone(phone, { null }, emit = {}, leave = {})
                    }
                }
            }, inspect)
        }
    }

    private fun ComposeView.tap(
        target: Target,
        press: Press,
    ): Boolean {
        settleChat(36)
        assertEquals(page, frame)
        checkInfo(false)
        val retained = button(target)
        val open =
            chatNodes().firstNotNullOf { node ->
                node.config.getOrNull(SemanticsActions.CustomActions)?.find { it.label == "Notifications" }
            }
        assertTrue(open.action())
        settleChat(36)
        assertEquals(shade, frame)
        if (press != Press.COVERED) {
            (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            settleChat(36)
            assertEquals(page, frame)
        }
        val accepted = if (press == Press.FRESH) button(target)() else retained()
        settleChat(36)
        return accepted
    }

    private fun ComposeView.button(target: Target): () -> Boolean {
        val node =
            chatNodes().single {
                when (target) {
                    Target.HEADING -> SemanticsProperties.Heading in it.config && SemanticsActions.OnClick in it.config
                    Target.BACK -> it.chatLabel() == fixture.words.text(LexKeys.CHAT_BACK)
                }
            }
        return assertNotNull(node.config[SemanticsActions.OnClick].action)
    }

    private fun ComposeView.checkInfo(expected: Boolean) {
        val title = fixture.words.text(LexKeys.CHAT_INFO)
        val panes = mediaNodes().filter { it.config.getOrNull(SemanticsProperties.PaneTitle) == title }
        assertEquals(if (expected) 1 else 0, panes.size)
        if (expected) {
            val pane = panes.single()
            assertTrue(pane.layoutInfo.isPlaced && !pane.boundsInRoot.isEmpty)
            assertNotNull(pane.config[SemanticsActions.Dismiss].action)
        }
    }
}
