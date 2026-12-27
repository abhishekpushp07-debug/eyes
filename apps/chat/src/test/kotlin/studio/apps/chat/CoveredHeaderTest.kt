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
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.LocalPhoneFrame
import studio.ui.phone.shell.PhoneFrameTag
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.script.model.ir.Target as ActionTarget

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class CoveredHeaderTest {
    private enum class Target { HEADING, BACK }

    private enum class Press { COVERED, RETURNED, FRESH }

    private val fixture = MediaSessionFixture()
    private val app =
        fixture.cast.threads
            .single()
            .host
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

    @Test
    fun retainedListActionsRefuseWhileCovered() = checkList(covered = true)

    @Test
    fun retainedListActionsRefuseOnFirstUseAfterReturn() = checkList(covered = false)

    @Test
    fun aQueuedThreadActionCannotNavigateBehindTheShade() = threadAction(Press.COVERED)

    @Test
    fun aQueuedThreadActionStillOpensTheUncoveredChat() = threadAction(Press.FRESH)

    @Test
    fun dismissingTheShadeBeforeCompletionCannotReviveAQueuedOpen() = threadAction(Press.RETURNED)

    private fun threadActionPack(): EpisodePack {
        val option = OptionDef("Open", targets = listOf(ActionTarget.Thread(fixture.thread)))
        val action = InteractionDef(Presentation.ACTION, null, Resolution.COMMIT, "Open", null, listOf(option))
        val source = fixture.pictureAction("wide")
        val ops =
            source.ops.take(4) + Op.Enter(OpContext.InApp(app)) + Op.Ask(0) +
                Op.Enter(fixture.context) + source.ops.drop(5)
        return EpisodePack(source.header, ops, listOf(action)).withAssets(false, source.header.assetRefs).withHashes()
    }

    private fun threadAction(press: Press) {
        val pack = threadActionPack()
        fixture.playing(pack).use { time ->
            val session = time.director
            session.intent(Intent.View(ViewState(route = "app/${app.value}")))
            fixture.unlock(time)
            time.mount(pack) { view ->
                view.advanceAction(time)
                val before = session.state.value
                assertEquals(ActionTarget.Thread(fixture.thread), assertNotNull(before.interaction).actTargets.single())
                view.tapRow()
                if (press != Press.FRESH) {
                    view.openShade()
                    assertEquals(PhoneFrameTag.Surface.SHADE, frame?.surface)
                    if (press == Press.RETURNED) view.dismissShade()
                }
                time.advance(0)
                view.advanceAction(time)
                val after = session.state.value
                assertNull(after.interaction)
                assertEquals(if (press == Press.FRESH) fixture.thread else null, after.viewState.openThread)
                if (press != Press.FRESH) {
                    if (press == Press.COVERED) {
                        assertEquals(PhoneFrameTag.Surface.SHADE, frame?.surface)
                        view.dismissShade()
                    }
                    assertEquals(PhoneFrameTag.Screen.CHAT_LIST, frame?.screen)
                    view.tapRow()
                    view.settleChat(36)
                    time.advance(0)
                    assertEquals(fixture.thread, session.state.value.viewState.openThread)
                    assertNull(session.state.value.lastRejection)
                }
                time.advanceUntilIdle()
                val ready = session.state.value.director.ready
                assertEquals("Continue", ready?.text)
            }
        }
    }

    private fun ComposeView.advanceAction(time: MediaSession) {
        settleChat(36)
        time.advance(0)
        settleChat(36)
    }

    private fun ComposeView.tapRow() {
        val row = listRows().single()
        assertTrue(assertNotNull(row.config[SemanticsActions.OnClick].action)())
    }

    private fun checkList(covered: Boolean) {
        fixture.playing().use { time ->
            val session = time.director
            val route = "app/${app.value}"
            session.intent(Intent.View(ViewState(route = route)))
            fixture.unlock(time)
            val list = page.copy(screen = PhoneFrameTag.Screen.CHAT_LIST)
            time.mount { view ->
                view.settleChat(36)
                assertEquals(list, frame)
                val before = session.state.value
                val row = view.listRows().single()
                val tap = assertNotNull(row.config[SemanticsActions.OnClick].action)
                val hold = assertNotNull(row.config[SemanticsActions.OnLongClick].action)
                view.openShade()
                assertEquals(list.copy(surface = PhoneFrameTag.Surface.SHADE), frame)
                if (!covered) view.dismissShade()
                val opened = tap()
                val menu = hold()
                view.settleChat(36)
                if (covered) view.dismissShade()
                time.advanceUntilIdle()
                val after = session.state.value
                assertEquals(list, frame)
                assertEquals(before.viewState, after.viewState)
                assertEquals(before.readThrough, after.readThrough)
                assertEquals(before.committedInputs, after.committedInputs)
                assertEquals(false to false, opened to menu)
                val current = view.listRows().single()
                assertTrue(assertNotNull(current.config[SemanticsActions.OnClick].action)())
                view.settleChat(36)
                time.advanceUntilIdle()
                assertEquals(page, frame)
                assertEquals(fixture.thread, session.state.value.viewState.openThread)
            }
        }
    }

    private fun ComposeView.openShade() {
        val open =
            chatNodes().firstNotNullOf { node ->
                node.config.getOrNull(SemanticsActions.CustomActions)?.find { it.label == "Notifications" }
            }
        assertTrue(open.action())
        settleChat(36)
    }

    private fun ComposeView.dismissShade() {
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        settleChat(36)
    }

    private fun exercise(
        target: Target,
        press: Press,
    ) {
        fixture.playing().use { time ->
            val session = time.director
            val route = "app/${app.value}"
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

    private fun MediaSession.mount(
        episode: EpisodePack = fixture.pack,
        inspect: (ComposeView) -> Unit,
    ) {
        val demo = fixture.title
        val graph = InstalledChat(director, demo, episode)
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
        openShade()
        assertEquals(shade, frame)
        if (press != Press.COVERED) {
            dismissShade()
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
