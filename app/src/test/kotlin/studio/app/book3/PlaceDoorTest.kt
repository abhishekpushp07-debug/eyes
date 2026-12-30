package studio.app.book3

import android.view.View
import androidx.activity.ComponentDialog
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.apps.chat.proof.LocalPinDoor
import studio.apps.evidence.detail.LocalPinPage
import studio.apps.evidence.picker.ProofPin
import studio.engine.place.Places
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.scene.PlaceRef
import studio.script.model.story.PlaceEntry
import studio.script.model.story.PlaceTable
import studio.script.model.story.placeEntries
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.testkit.ViewFrames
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
        change: (EpisodePack) -> EpisodePack = { it },
        check: (ComposeView, DoorTime) -> Unit,
    ) = playing("p68", change) { at, time ->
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

    /** The same episode with a room behind the pin of the book as well. */
    private fun withACellar(pack: EpisodePack): EpisodePack {
        val room = pack.placeEntries().values.single()
        val cellar = with(room.place) { PlaceRef(AssetId("cellar"), "The cellar", floors, stands, things) }
        val table = PlaceTable(listOf(room, PlaceEntry(PinId("P06"), cellar)))
        return pack.withTables(pack.tables, mapOf(PlaceTable.TABLE.run { name to encode(table) }))
    }

    @Test
    fun ofTwoRoomsEachPinOpensItsOwn() {
        for ((pin, name) in mapOf("P05" to "The store room", "P06" to "The cellar")) {
            pinPage(pin, ::withACellar) { view, time ->
                time.untilARoomIsHeld()
                time.touchTheSquare()
                time.untilItAsks()
                time.give(Places.Ask.STAND, "c")
                time.untilARoomIsHeld(rooms = 2)
                frames.advance(A_MOMENT)
                assertEquals(listOf(name), view.words())
            }
        }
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
        change: (EpisodePack) -> EpisodePack = { it },
        check: (ComposeView, DoorTime, List<SurfaceRequest>) -> Unit,
    ) = playing("p68", change) { at, time ->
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
            time.untilItAsks()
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
            time.untilARoomIsHeld(A_BLINK)
            assertFalse(time.asks(), "a question would have closed it as well")
            assertFalse(visiting())
        }

    /** The first question of the title, asked about a film. */
    private fun aboutAFilm(pack: EpisodePack): EpisodePack {
        val film = InteractionDef(Presentation.TOOL, "film", Resolution.RETRY, "When?", null, listOf(OptionDef("Then")))
        return with(pack) {
            val questions = listOf(film) + interactions.drop(ONCE)
            EpisodePack(header, ops, questions, pages, pins, places, assets, direction, infoPages, tables)
        }
    }

    @Test
    fun whoIsAskedAboutSomethingElseStillComesIntoTheRoom() =
        pinCard("P05", ::aboutAFilm) { view, time, shown ->
            assertEquals(
                "film",
                time.director.state.value.interaction
                    ?.tool,
            )
            assertEquals(true, view.touch())
            assertTrue(visiting())
            assertEquals(emptyList(), shown)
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

    @Test
    fun onlyATitleWithARoomGetsTheTool() {
        for ((title, tools) in mapOf("p68" to listOf("place"), "mini" to emptyList())) {
            playing(title) { at, _ -> assertEquals(tools, P68Wiring.tools(at).map { it.kind }, title) }
        }
    }

    private companion object {
        const val ONCE = 1

        /** Shorter than from the pin to its question. */
        const val A_BLINK = 100L
    }
}
