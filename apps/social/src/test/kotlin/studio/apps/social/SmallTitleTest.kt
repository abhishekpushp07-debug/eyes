package studio.apps.social

import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import java.time.Duration
import kotlin.concurrent.thread
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The small title of Phase 63 as the compiler makes it, in the mounted app: what a player meets on its first evening. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class SmallTitleTest {
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$PACKS/title.pack")).getOrNull())
    private val evening = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$PACKS/s1/e01.pack")).getOrNull())
    private val board = AppId("board")
    private var overtaken by mutableStateOf(false)
    private val seen = mutableListOf<DirectorMode>()

    private fun opened(check: RunningPhone.() -> Unit) {
        val time =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, evening, clock, dispatcher = dispatcher, episodes = ::episode)
                },
                { it.state },
            )
        time.use {
            it.director.intent(Intent.SetPace(Pace.FAST))
            it.director.intent(Intent.Unlock())
            it.advanceUntilIdle()
            val host = SessionPhoneHost(it.director, title, Nowhere, Unit) {}
            val app = socialApp(title, it.director)
            onScreen({
                StudioTheme {
                    Overtaken(it)
                    app.Screen(AppRoute(board), host)
                }
            }) {
                RunningPhone(it, this) { _, _ -> error("No link leads here") }.check()
            }
        }
    }

    /** Another thread is faster than the page: the story stops while the page is drawn, and goes on before anybody hears of it. */
    @Composable
    private fun Overtaken(time: VirtualDirector<TitleSession, SessionState>) {
        if (!overtaken) return
        time.doesBehindThePage(Intent.Pause)
        SideEffect { time.doesBehindThePage(Intent.Resume) }
    }

    private fun VirtualDirector<TitleSession, SessionState>.doesBehindThePage(intent: Intent) {
        thread {
            director.intent(intent)
            advance(NOW)
        }.join()
        seen += director.state.value.director.mode
    }

    private fun episode(number: Int): EpisodePack? = evening.takeIf { number == it.header.episode }

    @Test
    fun theFeedTellsWhatBecameOfEveryComment() =
        opened {
            turnTo(OpContext.InApp(board))
            assertTrue(sees("Pinboard") && sees("Shop is shut. The keys are on the hook."), "${screen.said()}")
            touch("Shop is shut")
            assertTrue(sees("The brass hook?"), "He changed what he asked: ${screen.said()}")
            assertFalse(sees("She never locks the yard."), "Pia took hers down")
        }

    /** Who keeps nothing has what she wrote, for the story gave it to him. The table of Rasmus takes it. */
    @Test
    fun hisQuestionIsAnsweredWithWhatStoodInTheFeed() =
        opened {
            turnTo(OpContext.InApp(board))
            screen.press("Post")
            settle()
            turnTo(OpContext.InThread(ThreadId("tove")))
            assertEquals("FIND · Which post told the street where the keys hang?", frame.interaction?.prompt)
            turnTo(OpContext.InApp(board))
            touch("Shop is shut")
            handIn(USE)
            turnTo(OpContext.InThread(ThreadId("tove")))
            assertEquals("FIND · Which comment asked?", frame.interaction?.prompt)
            turnTo(OpContext.InApp(board))
            touch("The brass hook?")
            handIn(USE, last = true)
            for (chat in listOf("tove", "rasmus")) turnTo(OpContext.InThread(ThreadId(chat)))
            val asked = checkNotNull(frame.interaction) { "${frame.view.revealed}" }
            assertEquals("Show him what she wrote.", asked.prompt)
            time.director.intent(Intent.Play(Input.Present(asked.index, PinId("P05"))))
            settle()
            assertNull(frame.lastRejection)
            val said = frame.view.items(OpContext.InThread(ThreadId("rasmus"))).filterIsInstance<Item.Bubble>()
            assertTrue(said.any { it.body == Body.Text("On the hook. They are not there.") }, "${said.map { it.body }}")
        }

    @Test
    fun aPageThatIsAMomentBehindTheStoryStillTakesHisAnswer() =
        opened {
            turnTo(OpContext.InApp(board))
            screen.press("Post")
            settle()
            turnTo(OpContext.InThread(ThreadId("tove")))
            turnTo(OpContext.InApp(board))
            touch("Shop is shut")
            assertTrue(sees(USE))
            turnTo(null)
            time.director.intent(Intent.Focus(OpContext.InApp(board)))
            time.advanceUntilIdle()
            overtaken = true
            settle()
            assertEquals(listOf(DirectorMode.PAUSED, DirectorMode.IDLE), seen)
            assertTrue(sees(USE), "The question is open and nothing on the page takes his answer: ${screen.said()}")
        }

    /** The phone asks once more whether he means it, and does not take a double tap for a yes. */
    private fun RunningPhone.handIn(
        word: String,
        last: Boolean = false,
    ) {
        val places = screen.nodes().filter { word in it.said() }
        val place = if (last) places.last() else places.single()
        assertTrue(checkNotNull(place.config.getOrNull(SemanticsActions.OnClick)?.action)())
        settle()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(TAPS))
        settle()
        touch("Confirm")
        settle()
        assertNull(frame.lastRejection)
    }

    private companion object {
        const val USE = "Use as answer"
        const val TAPS = 1_000L
        const val NOW = 0L
        const val PACKS = "build/titles/p63"
    }
}
