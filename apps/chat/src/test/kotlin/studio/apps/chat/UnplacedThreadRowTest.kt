package studio.apps.chat

import android.view.View.MeasureSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.offset
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.SessionListStyle
import studio.apps.chat.list.sessionThreadList
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.testkit.VirtualDirector
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private const val WIDTH = 412
private const val HEIGHT = 805
private const val SCALE = 2f
private const val START = 0
private const val INSET = 164
private const val RESIZE = 1
private const val OFFSET = 97
private const val EDGE = 3f

// Reported semantics height includes space above the viewport. It is not a usable 48 dp target.
private const val TOUCH = 27f
private const val NEIGHBOURS = 7

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class UnplacedThreadRowTest {
    private val fixture = MediaSessionFixture()
    private val scroll = LazyListState(START, OFFSET)
    private val style = SessionListStyle(sampleStyle(), Color.Blue, ListMotion(MotionTokens.Reduced, Color.White))
    private val placed = mutableStateOf(true)
    private val routes = Routes()
    private val menu = mutableListOf<ThreadId>()

    @Test
    fun unplacingTheListRetiresBothActionsEvenWhenItsVisibleKeyDoesNotChange() {
        val first = fixture.cast.threads.single()
        val threads =
            List(NEIGHBOURS) {
                ThreadDef(ThreadId("row-$it"), "Row $it", ThreadKind.CHAT, "Row $it", first.host, first.members, true)
            } + first
        val title = fixture.title.copy(cast = Cast(fixture.cast.contacts, threads))
        val chat = ChatPlugin.fromManifest(first.host, ChatKind.CHAT, threads)
        val playing: MediaSession =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, fixture.pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        playing.use { time ->
            fixture.unlock(time)
            SessionPhoneHost(time.director, title, routes, Unit) {}.use { host ->
                withConversation(ChatViewport(WIDTH, HEIGHT, SCALE), content = {
                    Layout(
                        content = {
                            Box(Modifier.fillMaxSize()) { chat.sessionThreadList(host, scroll, style, menu::add) }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) { children, constraints ->
                        val child = children.single().measure(constraints.offset(vertical = -INSET))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            if (placed.value) child.place(START, INSET)
                        }
                    }
                }) { view -> view.checkPlacement() }
            }
        }
    }

    private fun ComposeView.checkPlacement() {
        val id = listRows().first().id

        val original = actions(id)
        dispatch(original, true)
        placed.value = false
        layoutChat()
        val hidden = actions(id)
        dispatch(original, false)
        dispatch(hidden, false)
        placed.value = true
        layoutChat()
        val restored = actions(id)
        dispatch(original, false)
        dispatch(hidden, false)
        dispatch(restored, true)

        // Two layouts can retire and replace the row before the next composition.
        place(false, HEIGHT - RESIZE)
        val pending = actions(id)
        place(true, HEIGHT)
        dispatch(restored, false)
        dispatch(pending, false)
        settleChat()
        dispatch(actions(id), true)
    }

    private fun ComposeView.place(
        visible: Boolean,
        height: Int,
    ) {
        placed.value = visible
        requestLayout()
        measure(
            MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        layout(START, START, WIDTH, height)
    }

    private fun ComposeView.actions(id: Int) =
        chatNodes().single { it.id == id }.let { row ->
            assertEquals(
                fixture.thread.value,
                scroll.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
            assertEquals(OFFSET, scroll.firstVisibleItemScrollOffset)
            assertEquals(placed.value, row.layoutInfo.isPlaced)
            if (placed.value) {
                assertEquals(INSET.toFloat(), row.boundsInRoot.top)
                assertEquals(EDGE, row.boundsInRoot.height)
                assertEquals(TOUCH, row.touchBoundsInRoot.height)
            }
            assertNotNull(row.config[SemanticsActions.OnClick].action) to
                assertNotNull(row.config[SemanticsActions.OnLongClick].action)
        }

    private fun dispatch(
        actions: Pair<() -> Boolean, () -> Boolean>,
        expected: Boolean,
    ) {
        assertEquals(expected to expected, actions.first() to actions.second())
        assertEquals(if (expected) listOf<ChatRoute>(ChatRoute.Thread(fixture.thread)) else emptyList(), routes.pushed)
        assertEquals(if (expected) listOf(fixture.thread) else emptyList(), menu)
        routes.pushed.clear()
        menu.clear()
    }

    private class Routes : PhoneNavigator<ChatRoute, String> {
        val pushed = mutableListOf<ChatRoute>()

        override fun push(route: ChatRoute) {
            pushed.add(route)
        }

        override fun open(
            app: AppId,
            route: ChatRoute,
        ) = error("Unexpected app switch")

        override fun home() = error("Unexpected home")

        override fun back() = error("Unexpected back")

        override fun showSurface(request: String) = error("Unexpected surface")
    }
}
