package studio.ui.phone

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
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
import studio.ui.phone.shell.StoryPhone
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StoryPhoneTest {
    private val program = NoticeProgram(listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Incoming"))), true)
    private val released = mutableListOf<Int>()

    private fun simulation(source: NoticeProgram) =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, source.title, source.episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    @Test
    fun sceneNoticeOpensTheRequestedThreadBeforeItsDialog() {
        val source = NoticeProgram(listOf(Op.Narrate(listOf("Later")), Op.Enter(chat), Op.Ask(QUESTION)), true)
        simulation(source).use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val waiting = owner.state.value.director
            assertNotNull(waiting.scene)
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            val plugins = Plugins(listOf(Inbox), listOf(Fallback))
            val installed = PhoneInstallation(owner, source.title, plugins, time.clock) { Handle() }
            withShell({ StoryPhone(installed, { null }, {}, {}) }) { view ->
                view.settleShell(SETTLE)
                assertFalse("Wait" in view.shellText())
                val notice = view.shellNodes().single { it.noticeDescription()?.contains("Jo") == true }
                assertTrue(notice.config[SemanticsActions.OnClick].action?.invoke() == true)
                time.advance(NOW)
                view.settleShell(SETTLE)
                time.advance(NOW)
                view.settleShell()
                val arrived = owner.state.value
                assertNull(arrived.director.scene)
                assertEquals(chat.id, arrived.viewState.openThread)
                assertTrue(arrived.director.notices.isEmpty())
                assertTrue("Wait" in view.shellText())
            }
        }
    }

    @Test
    fun lockHidesRestoredThreadUntilUnlockAndReleasesItsServicesOnce() {
        simulation(program).use { time ->
            val owner = time.director
            owner.intent(Intent.View(ViewState(route = "app/" + app.value, openThread = chat.id)))
            time.advance(program.title.manifest.pacing.bubbleGapMs)
            val plugins = Plugins(listOf(Inbox), listOf(Fallback))
            val installed = PhoneInstallation(owner, program.title, plugins, time.clock) { Handle() }
            withShell({ StoryPhone(installed, { null }, {}, {}) }) { view ->
                assertFalse(THREAD in view.shellText())
                owner.intent(
                    Intent.Unlock(
                        owner.state.value.director.notices
                            .single(),
                    ),
                )
                time.advance(NOW)
                view.settleShell()
                time.advance(NOW)
                view.settleShell()
                assertTrue(THREAD in view.shellText())
                assertTrue(released.isEmpty())
                assertEquals(chat.id, owner.state.value.viewState.openThread)
            }
            assertEquals(listOf(HANDLE), released)
        }
    }

    private inner class Handle : PlaybackServices {
        override fun close() {
            released.add(HANDLE)
        }
    }

    private object Inbox : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState): Int = state.director.notices.size

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            BasicText(if (route.thread == chat.id) THREAD else "Inbox")
        }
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
        const val NOW = 0L
        const val QUESTION = 0
        const val SETTLE = 48
        const val HANDLE = 1
        const val THREAD = "Restored conversation"
    }
}
