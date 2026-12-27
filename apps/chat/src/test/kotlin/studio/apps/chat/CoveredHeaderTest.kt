// Fixed mdpi phone and frame advances.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.compose.runtime.DisposableEffect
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
import studio.ui.phone.shell.PhoneFrameTag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.script.model.ir.Target as ActionTarget

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class CoveredHeaderTest {
    private enum class Target { HEADING, BACK }

    private enum class Press { COVERED, RETURNED, PAUSED, SETTLED, FRESH }

    private val fixture = MediaSessionFixture()
    private val app =
        fixture.cast.threads
            .single()
            .host
    private val page = PhoneFrameTag(PhoneFrameTag.Screen.CHAT, null)
    private val chatList = page.copy(screen = PhoneFrameTag.Screen.CHAT_LIST)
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
    fun retainedListActionsRefuseWhileCovered() = checkList(Press.COVERED)

    @Test
    fun retainedListActionsRefuseOnFirstUseAfterReturn() = checkList(Press.RETURNED)

    @Test
    fun retainedListActionsRefuseOnResumeBeforeNextFrame() = checkList(Press.PAUSED)

    @Test
    fun retainedListActionsRefuseOnFirstUseAfterResumeSettles() = checkList(Press.SETTLED)

    @Test
    fun aQueuedThreadActionCannotNavigateBehindTheShade() = threadAction(Press.COVERED)

    @Test
    fun aQueuedThreadActionStillOpensTheUncoveredChat() = threadAction(Press.FRESH)

    @Test
    fun dismissingTheShadeBeforeCompletionCannotReviveAQueuedOpen() = threadAction(Press.RETURNED)

    @Test
    fun resumingBeforeCompletionCannotReviveAQueuedOpen() = threadAction(Press.PAUSED)

    @Test
    fun retainedSearchRefusesAcrossPause() = checkSearch(Press.PAUSED)

    @Test
    fun retainedSearchRefusesBehindTheShadeAndAfterDismissal() = checkSearch(Press.COVERED)

    private fun checkSearch(press: Press) {
        fixture.playing().use { time ->
            time.director.intent(Intent.View(ViewState(route = "app/${app.value}")))
            fixture.unlock(time)
            var opened = 0
            val tools =
                ChatTools(search = { thread, _ ->
                    assertNull(thread)
                    DisposableEffect(Unit) {
                        opened++
                        onDispose {}
                    }
                })
            time.mountChat(fixture, publish, tools = tools) { view ->
                view.settleChat(36)
                val label = fixture.words.text(LexKeys.CHAT_SEARCH)

                fun search(): () -> Boolean {
                    val node = view.chatNodes().single { it.chatLabel() == label }
                    return assertNotNull(node.config[SemanticsActions.OnClick].action)
                }

                val old = search()
                view.interruptList(press)
                assertFalse(old())
                if (press == Press.COVERED) view.dismissShade()
                view.settleChat(36)
                assertEquals(chatList, frame)
                assertFalse(old())
                view.settleChat(36)
                assertEquals(0, opened)
                assertTrue(search()())
                view.settleChat(36)
                assertEquals(1, opened)
            }
        }
    }

    private fun threadAction(press: Press) {
        val pack = fixture.threadActionPack()
        fixture.playing(pack).use { time ->
            val session = time.director
            session.intent(Intent.View(ViewState(route = "app/${app.value}")))
            fixture.unlock(time)
            time.mountChat(fixture, publish, pack) { view ->
                view.advanceAction(time)
                val before = session.state.value
                assertEquals(ActionTarget.Thread(fixture.thread), assertNotNull(before.interaction).actTargets.single())
                view.tapRow()
                view.interruptList(press)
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

    private fun ComposeView.interruptList(press: Press) {
        when (press) {
            Press.COVERED, Press.RETURNED -> {
                openShade()
                assertEquals(chatList.copy(surface = PhoneFrameTag.Surface.SHADE), frame)
                if (press == Press.RETURNED) dismissShade()
            }

            Press.PAUSED, Press.SETTLED -> {
                pauseAndResumeChat()
                if (press == Press.SETTLED) settleChat(36)
            }

            Press.FRESH -> {
                assertEquals(chatList, frame)
            }
        }
    }

    private fun checkList(press: Press) {
        fixture.playing().use { time ->
            val session = time.director
            val route = "app/${app.value}"
            session.intent(Intent.View(ViewState(route = route)))
            fixture.unlock(time)
            time.mountChat(fixture, publish) { view ->
                view.settleChat(36)
                assertEquals(chatList, frame)
                val before = session.state.value
                val row = view.listRows().single()
                val tap = assertNotNull(row.config[SemanticsActions.OnClick].action)
                val hold = assertNotNull(row.config[SemanticsActions.OnLongClick].action)
                view.interruptList(press)
                val menu = hold()
                val opened = tap()
                view.settleChat(36)
                if (press == Press.COVERED) view.dismissShade()
                time.advanceUntilIdle()
                val after = session.state.value
                assertEquals(chatList, frame)
                assertEquals(before.viewState, after.viewState)
                assertEquals(before.readThrough, after.readThrough)
                assertEquals(before.committedInputs, after.committedInputs)
                assertEquals(false to false, opened to menu)
                val current = view.listRows().single()
                val fresh = assertNotNull(current.config[SemanticsActions.OnClick].action)
                assertTrue(fresh())
                assertFalse(fresh())
                view.settleChat(36)
                time.advanceUntilIdle()
                assertEquals(page, frame)
                assertEquals(fixture.thread, session.state.value.viewState.openThread)
            }
        }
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
            time.mountChat(fixture, publish) { view ->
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
