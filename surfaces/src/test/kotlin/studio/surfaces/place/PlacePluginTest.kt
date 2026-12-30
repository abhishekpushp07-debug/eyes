package studio.surfaces.place

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.Places.Slip
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.ToolSession
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val LIST = AssetId("list")
private const val CARD = "The card"
private const val LONG = 40

/** The whole page on a phone that can read no picture and has no model: the drawing and its buttons are enough. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlacePluginTest {
    private val place = StoreRoomPlace.place
    private val words = Words.of("en")
    private val confirm = words.text(LexKeys.DECISION_CONFIRM)
    private val bare = PlaceMedia(null) { null }

    private class Host : SurfaceHost<Target> {
        val given = mutableListOf<Target>()

        override fun submit(target: Target) {
            given += target
        }

        override fun choose(optionIndex: Int) = error("Nothing is chosen from a list")

        var left = false

        override fun dismiss() {
            left = true
        }
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Text(CARD)
    }

    private fun ToolSession.ask(
        host: Host,
        missed: () -> Unit = {},
        request: SurfaceRequest = SurfaceRequest("place", checkNotNull(state.interaction)),
        play: SpokenScreen.() -> Unit,
    ) {
        val plugin = PlacePlugin(session, Card) { bare }
        spokenScreen({
            CompositionLocalProvider(LocalStudioLexicon provides words, LocalAnswerMiss provides { missed() }) {
                plugin.Surface(request, host)
            }
        }, play)
    }

    private fun name(id: String): String =
        place.floors
            .find { it.id == id }
            ?.areas
            ?.single()
            ?.label
            ?: place.things.spots
                .find { it.id == id }
                ?.label
            ?: place.things.tape
                .first { it.id == id }
                .label

    private fun SpokenScreen.measure(vararg names: String) {
        pick("Plan")
        names.forEach { custom(name(it)) }
    }

    @Test
    fun aLengthIsMeasuredOnThePlanAndGiven() {
        ToolSession { measured(it, place) }.use { phone ->
            val host = Host()
            phone.ask(host) {
                assertTrue(nodes().any { it.label == "How wide?" })
                pick(name("loft"))
                measure("hatch-a", "hatch-b")
                pick(confirm)
            }
            assertEquals(listOf(Places.answer(place, Ask.TAPE, listOf("hatch-a", "hatch-b"))), host.given)
        }
    }

    @Test
    fun aLengthNobodyAsksAboutIsAMissAndThePageStays() {
        ToolSession { measured(it, place) }.use { phone ->
            val host = Host()
            val misses = mutableListOf<Unit>()
            phone.ask(host, { misses += Unit }) {
                measure("square-a", "square-b")
                pick(confirm)
                pick("Keep")
            }
            misses.single()
            assertTrue(host.given.isEmpty())
        }
    }

    @Test
    fun heGoesOutByAButtonAndGivesNothing() {
        ToolSession { measured(it, place) }.use { phone ->
            val host = Host()
            phone.ask(host) { pick(words.text(LexKeys.CHAT_BACK)) }
            assertTrue(host.left && host.given.isEmpty())
        }
    }

    @Test
    fun withoutThePlaceTheCardAsks() {
        ToolSession { measured(it, place, holds = false) }.use { phone ->
            phone.ask(Host()) { assertTrue(nodes().any { it.label == CARD }) }
        }
    }

    @Test
    fun whatIsNotAskedInThePlaceTheCardAsks() {
        ToolSession { measured(it, place) }.use { phone ->
            val asked = checkNotNull(phone.state.interaction)
            val other = SurfaceRequest("place", asked.copy(index = asked.index.inc()))
            phone.ask(Host(), request = other) { assertTrue(nodes().any { it.label == CARD }) }
        }
    }

    @Test
    fun onThePageOfItsPinHeReadsWhatAThingHidesAndStaysInTheRoom() {
        ToolSession { measured(it, place) }.use { phone ->
            spokenScreen({
                CompositionLocalProvider(LocalStudioLexicon provides words) { PlaceVisit(phone.session, place, bare) }
            }) {
                fun reads(text: String) = nodes().any { text in it.label }
                assertFalse(reads(confirm))
                measure("crate")
                assertTrue(reads("Nailed shut"))
                custom(name("ledger"))
                assertTrue(reads("A key") && reads("It opens the store room"))
                custom(name("lamp"))
                assertTrue(reads(name("lamp")))
                assertFalse(reads("A letter"), "he does not hold that pin")
                pick("Measure")
                custom(name("crate-a"))
                assertTrue(reads("From ${name("crate-a")} to where?"))
                pick("Stop measuring")
                assertFalse(reads("From ${name("crate-a")} to where?"))
            }
        }
    }

    private fun looked(vararg names: String) =
        OpenPlace(place, null, PlaceSession(place).open(PlaceMeans(model = false, rounds = false)))
            .apply { names.forEach { touch(listOf(it)) } }

    private fun OpenPlace.page(
        slip: Slip,
        onFile: ((AssetId) -> Unit)? = null,
        play: SpokenScreen.() -> Unit,
    ) {
        val deeds = PlaceDeeds({ id -> slip.takeIf { id == "crate" } }, onFile = onFile)
        spokenScreen({
            CompositionLocalProvider(LocalStudioLexicon provides words) { PlaceSheet(this, bare, deeds) }
        }, play)
    }

    @Test
    fun aFileHasItsNameAndAButtonOnlyWhereItCanBeOpened() {
        val opened = mutableListOf<AssetId>()
        for (onFile in listOf(null, { id: AssetId -> opened.add(id).let {} })) {
            looked("crate").page(Slip("The list", null, LIST), onFile) {
                assertTrue(nodes().any { "The list" in it.label })
                assertEquals(onFile != null, nodes().any { it.label == "Open" })
                if (onFile != null) pick("Open")
            }
        }
        assertEquals(listOf(LIST), opened)
    }

    @Test
    fun thePictureNeverMovesUnderHisFinger() {
        val open = looked()
        open.page(Slip(null, "Nailed shut. ".repeat(LONG))) {
            pick("Plan")

            fun picture() = nodes().last { it.description == place.label && !it.clickable }.boundsInRoot
            val quiet = picture()
            custom(name("crate"))
            assertEquals(quiet, picture(), "a thing with a slip")
            val slip = nodes().single { "Nailed" in it.label }.boundsInRoot
            assertTrue(slip.top >= quiet.center.y, "$slip covers more than half of $quiet")
            custom(name("lamp"))
            assertEquals(quiet, picture(), "a thing without one")
            open.touch(emptyList())
            assertEquals(quiet, picture(), "nothing")
            assertTrue(nodes().any { it.label == "Nothing" })
            custom(name("lamp"))
            assertFalse(nodes().any { it.label == "Nothing" }, "it does not lie on what he found")
            pick("Measure")
            val measuring = picture()
            custom(name("crate-a"))
            assertEquals(measuring, picture(), "the first cross")
            custom(name("crate-b"))
            assertEquals(measuring, picture(), "the second cross")
        }
    }

    @Test
    fun aTapOnTheSlipPutsItAwayAndTouchesNothingUnderIt() {
        val open = looked("crate")
        open.page(Slip(null, "Nailed shut")) {
            pick("Plan")
            assertFalse(open.reads, "it does not follow him to the plan")
            custom(name("crate"))
            val before = open.state
            touch(nodes().single { it.label == "Nailed shut" }.boundsInRoot.center)
            assertFalse(nodes().any { it.label == "Nailed shut" })
            assertEquals(before, open.state)
            assertEquals(looked("crate").misses, open.misses)
            custom(name("crate"))
            pick("Close")
            assertFalse(open.reads)
        }
    }
}
