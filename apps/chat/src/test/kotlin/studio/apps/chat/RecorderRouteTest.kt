package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RecorderRouteTest {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val root = "build/titles/$id"
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
    private val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e02.pack")).getOrNull())
    private val app = title.manifest.apps.single { it.kind == "recorder" }
    private val thread = title.cast.threads.single { it.host == app.id }
    private val context = OpContext.InThread(thread.id)
    private val plugin = ChatPlugins.recorder(title)

    private fun playing(): MediaSession =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    @Test
    fun waitingNoticeLeadsTheRecorderListAndItsReplyAdvancesEpisodeTwo() {
        playing().use { time ->
            time.reachRecorder()
            val session = time.director
            val tools = ChatTools(proof = ProofShotPicker(pack, session.selectors))
            val graph = InstalledChat(session, title, pack, tools = tools)
            val current = mutableStateOf(AppRoute(app.id))
            val nav =
                object : PhoneNavigator<AppRoute, SurfaceRequest> by graph {
                    override fun push(route: AppRoute) {
                        current.value = route
                    }
                }
            SessionPhoneHost(session, title, nav, graph.services) {}.use { host ->
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(current.value, host) }
                }) { view ->
                    time.advanceUntilIdle()
                    view.layoutChat()
                    assertTrue(app.label in view.chatTexts())
                    val row = view.visibleLabels().single { it.startsWith(thread.title + ",") }
                    SemanticDriver(view).tap(row)
                    assertTrue(current.value == AppRoute(app.id, thread.id))
                    time.play(Intent.Focus(context))
                    view.layoutChat()
                    SemanticDriver(view).tap(host.lex.text(LexKeys.LIVE_SEND))
                    time.advanceUntilIdle()
                    view.layoutChat()
                    time.answer(view)
                }
            }
            graph.host.close()
        }
    }

    private fun MediaSession.reachRecorder() {
        play(Intent.SetPace(Pace.INSTANT))
        var accepted = NONE
        repeat(MAX_STEPS) {
            val state = director.state.value
            val screen = state.director
            if (screen.mode == DirectorMode.WAITING_FOCUS) {
                val notice = screen.notices.last()
                if (notice.context == context) {
                    assertEquals(PRIOR_INPUTS, accepted)
                    assertEquals(ONE_WAITING, plugin.badge(state))
                    return
                }
                play(if (screen.locked) Intent.Unlock(notice) else Intent.Focus(notice.context))
            } else {
                val choice = state.interaction
                val next = if (choice == null) Input.Send else Input.Choose(choice.index, right(choice.index))
                play(Intent.Play(next))
                accepted++
            }
        }
        error("Recorder notice did not arrive")
    }

    private fun MediaSession.answer(view: ComposeView) {
        val state = director.state.value
        val prompt = checkNotNull(state.interaction)
        assertTrue(prompt.context == context && prompt.present == Presentation.REPLY)
        val label = prompt.options.single { it.index == right(prompt.index) }.label
        SemanticDriver(view).tap(label)
        advanceUntilIdle()
        assertNull(
            director.state.value.lastRejection
                ?.code,
        )
        val after = director.state.value
        assertTrue(after.view.revealed > state.view.revealed)
        val next = checkNotNull(after.interaction)
        assertTrue(next.context == context && next.index != prompt.index)
    }

    private fun right(index: Int): Int =
        pack.interactions[index]
            .options
            .indexOfFirst { it.result == ChoiceResult.RIGHT }
            .also { check(it >= NONE) }

    private fun MediaSession.play(intent: Intent) {
        director.intent(intent)
        advanceUntilIdle()
        assertNull(
            director.state.value.lastRejection
                ?.code,
        )
    }

    private companion object {
        const val NONE = 0
        const val ONE_WAITING = 1
        const val PRIOR_INPUTS = 4
        const val MAX_STEPS = 40
    }
}
