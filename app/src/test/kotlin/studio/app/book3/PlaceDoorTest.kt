package studio.app.book3

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentDialog
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.children
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.app.PlaybackTools
import studio.app.ProofLinks
import studio.apps.chat.proof.LocalPinDoor
import studio.apps.evidence.detail.LocalPinPage
import studio.apps.evidence.picker.ProofPin
import studio.engine.place.Places
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.surfaces.search.SearchFeedback
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.MessageLinks
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceDoorTest {
    private val frames = ViewFrames()

    /** The page of one pin as the evidence app leaves room for it, while the story plays. */
    private fun pinPage(
        pin: String,
        check: (ComposeView, VirtualDirector<TitleSession, SessionState>) -> Unit,
    ) = playing("p68") { at, time ->
        frames.mount { view ->
            view.setContent { StudioTheme { P68Wiring.Around(at) { LocalPinPage.current(PinId(pin)) } } }
            frames.advance(A_MOMENT)
            check(view, time)
        }
    }

    @Test
    fun theRoomStandsOnThePageOfItsPinAsSoonAsItIsHeld() =
        pinPage("P05") { view, time ->
            assertEquals(emptyList(), view.words())
            time.untilARoomIsHeld()
            frames.advance(A_MOMENT)
            assertEquals(listOf("The store room"), view.words())
            val touch = view.nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick) }
            assertEquals(true, touch.action?.invoke())
            frames.advance(A_MOMENT)
            val page = assertNotNull(ShadowDialog.getLatestDialog()?.takeIf { it.isShowing })
            val words = assertNotNull(page.window).decorView.words()
            for (word in listOf("The store room", "A", "D")) assertContains(words, word)
        }

    @Test
    fun anotherPinHasNoDoor() =
        pinPage("P06") { view, time ->
            time.untilARoomIsHeld()
            frames.advance(A_MOMENT)
            assertEquals(emptyList(), view.words())
        }

    private var kept by mutableStateOf(SaveableStateRegistry(null) { true })

    private var stands by mutableStateOf(true)

    /** The page goes and is built again at the same place out of what it has saved. Under another key it would find nothing. */
    private fun turnThePhone() {
        val saved = kept.performSave()
        stands = false
        frames.advance(A_MOMENT)
        kept = SaveableStateRegistry(saved) { true }
        stands = true
    }

    private val cards =
        mapOf(
            "P05" to "The store room",
            "P06" to "The book",
        ).mapValues { (pin, title) -> ProofPin(pin, title, "Rae") }

    /** The card of one pin as the chat draws it, and what it asks the phone to show. */
    private fun pinCard(
        pin: String,
        check: (ComposeView, VirtualDirector<TitleSession, SessionState>, List<SurfaceRequest>) -> Unit,
    ) = playing("p68") { at, time ->
        val shown = mutableListOf<SurfaceRequest>()
        kept = SaveableStateRegistry(null) { true }
        frames.mount { view ->
            view.setContent {
                if (stands) {
                    CompositionLocalProvider(LocalSaveableStateRegistry provides kept) {
                        StudioTheme {
                            P68Wiring.Around(
                                at,
                            ) { LocalPinDoor.current.Around(PinId(pin), shown::add) { cards.getValue(pin).Row() } }
                        }
                    }
                }
            }
            time.untilARoomIsHeld()
            frames.advance(A_MOMENT)
            check(view, time, shown)
        }
    }

    private fun View.touch(): Boolean? =
        nodes().firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }?.invoke()

    private fun visiting(): Boolean {
        frames.advance(A_MOMENT)
        return ShadowDialog.getLatestDialog()?.isShowing == true
    }

    @Test
    fun theCardInTheChatLeadsToItsQuestionAndElseIntoTheRoom() =
        pinCard("P05") { view, time, shown ->
            assertTrue(time.asks())
            assertEquals(true, view.touch())
            assertEquals(listOf("place"), shown.map { it.kind })
            assertFalse(visiting(), "only on the page of the question his hand counts")
            time.touchTheSquare()
            assertFalse(time.asks())
            frames.advance(A_MOMENT)
            assertEquals(true, view.touch())
            assertTrue(visiting())
            repeat(A_MINUTE) { if (!time.asks()) time.advance(A_SECOND) }
            assertTrue(time.asks())
            assertFalse(visiting(), "the question brings the same room")
            assertEquals(ONCE, shown.size)
        }

    @Test
    fun aTurnedPhoneKeepsTheRoomOpenAndBackLeavesItUntilHeComesAgain() =
        pinCard("P05") { view, time, _ ->
            time.touchTheSquare()
            frames.advance(A_MOMENT)
            view.touch()
            assertTrue(visiting())
            turnThePhone()
            assertTrue(visiting())
            assertIs<ComponentDialog>(ShadowDialog.getLatestDialog()).onBackPressedDispatcher.onBackPressed()
            assertFalse(visiting())
            turnThePhone()
            assertFalse(visiting())
            view.touch()
            assertTrue(visiting())
        }

    @Test
    fun whenTheEpisodeBeginsAgainTheRoomClosesAndDoesNotOpenByItself() =
        pinCard("P05") { view, time, _ ->
            time.touchTheSquare()
            frames.advance(A_MOMENT)
            view.touch()
            assertTrue(visiting())
            time.director.intent(Intent.View(ViewState(route = "title")))
            time.director.intent(Intent.RestartEpisode)
            time.advance(A_MOMENT)
            assertEquals(emptyList(), Places.held(time.director.state.value))
            assertFalse(visiting(), "nobody holds this room")
            time.untilARoomIsHeld()
            assertFalse(visiting())
        }

    /** To a screen reader the real card is a stop of its own. Beside it the door would be a button without a name. */
    @Test
    fun theCardIsOneButtonThatSaysItsNameAndWhatATouchDoes() =
        pinCard("P05") { view, _, _ ->
            val door = view.nodes().single { SemanticsActions.OnClick in it.config }.config
            assertEquals(listOf("The store room"), door.getOrNull(SemanticsProperties.ContentDescription))
            assertEquals("Open", door.getOrNull(SemanticsActions.OnClick)?.label)
            assertEquals(listOf("The store room"), view.words())
        }

    @Test
    fun theCardOfAnotherPinStaysAPicture() =
        pinCard("P06") { view, _, _ ->
            assertEquals(listOf("The book"), view.words())
            assertNull(view.touch())
        }

    private fun VirtualDirector<TitleSession, SessionState>.touchTheSquare() {
        val state = director.state.value
        val question = assertNotNull(state.interaction)
        val square = assertNotNull(Places.answer(room(), Places.Ask.TOUCH, listOf("square")))
        assertTrue(director.submitAnswer(state, Input.Submit(question.index, square)) {})
        advance(A_MOMENT)
    }

    private fun VirtualDirector<TitleSession, SessionState>.room() = Places.held(director.state.value).single()

    private fun VirtualDirector<TitleSession, SessionState>.asks() =
        Places.question(director.state.value, room()) != null

    @Test
    fun onlyATitleWithARoomGetsTheTool() {
        for ((title, tools) in mapOf("p68" to listOf("place"), "mini" to emptyList())) {
            playing(title) { at, _ -> assertEquals(tools, P68Wiring.tools(at).map { it.kind }, title) }
        }
    }

    private fun VirtualDirector<TitleSession, SessionState>.untilARoomIsHeld() {
        repeat(A_MINUTE) {
            val state = director.state.value
            if (Places.held(state).isNotEmpty()) return
            state.director.notices
                .firstOrNull()
                ?.let { director.intent(Intent.Unlock(it)) }
            advance(A_SECOND)
        }
        error("Nobody was given a room")
    }

    private fun playing(
        folder: String,
        play: (PlayingTitle, VirtualDirector<TitleSession, SessionState>) -> Unit,
    ) {
        val id = TitleId(folder)
        val files = Fixtures.repoRoot().resolve("build/titles/$folder").toFile()
        val title = assertNotNull(PackReader.readTitle(files.resolve("title.pack").readBytes(), id).getOrNull())
        val expected = PackExpectation(id, SeasonId("s1"), FIRST, title.cast)
        val pack = assertNotNull(PackReader.read(files.resolve("s1/e01.pack").readBytes(), expected).getOrNull())
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val owner = time.director
            val background = assertNotNull(time.scope.coroutineContext[ContinuationInterceptor])
            val tools = PlaybackTools(MessageLinks(), background, SearchFeedback(owner))
            play(PlayingTitle(title, pack, owner, tools, ProofLinks(owner, tools.links::openEvidence)), time)
        }
    }

    private fun View.words(): List<String> =
        nodes().flatMap { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text }
        }

    /** Whatever is composed in this window, a dialog's own window too. */
    private fun View.nodes(): List<SemanticsNode> =
        when (this) {
            is RootForTest -> semanticsOwner.rootSemanticsNode.whole()
            is ViewGroup -> children.flatMap { it.nodes() }.toList()
            else -> emptyList()
        }

    private fun SemanticsNode.whole(): List<SemanticsNode> = listOf(this) + children.flatMap { it.whole() }

    private companion object {
        const val FIRST = 1
        const val ONCE = 1
        const val A_MOMENT = 400L
        const val A_SECOND = 1_000L
        const val A_MINUTE = 60
    }
}
