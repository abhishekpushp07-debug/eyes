package studio.surfaces.grounds

import android.graphics.Color
import android.graphics.Insets
import android.view.View
import android.view.WindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.kernel.ContactId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.surfaces.activate
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.kit.layout.toEdges
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NightPluginTest {
    @Test
    fun theQuestionIsHeardFirstAndOneTouchIsTheWholeAnswer() {
        val said = mutableListOf<Int>()
        val host = Chooses(said::add)
        val plugin = NightPlugin(CaseSample.pictures)
        val labels = listOf("Olm", "Tarn", NOBODY)
        spokenScreen({ plugin.Surface(SurfaceRequest(plugin.kind, question(labels)), host) }) {
            val order = nodes().sortedBy { it.config.getOrNull(SemanticsProperties.TraversalIndex) ?: LATER }
            assertEquals(listOf(ASK) + labels, order.map { it.label + it.description }.filter(String::isNotEmpty))
            assertEquals(labels.toSet() + ASK, readAloud().toSet())
            advance(DUSK)
            nodes().first { it.description == NOBODY }.activate()
            assertEquals(listOf(LAST), said)
        }
    }

    @Test
    fun everybodyHasAFaceAndTheLastWayOutHasNone() {
        val asked = question(listOf("Olm", "Tarn", "Somebody else", NOBODY)).options
        val faces = CaseSample.pictures.suspects(asked).map { it.face?.name }
        assertEquals(listOf("Olm", "Tarn", "Somebody else", null), faces)
    }

    @Test
    fun theNightFallsAndTheFacesStandInIt() {
        val plugin = NightPlugin(CaseSample.pictures)
        val asked = SurfaceRequest(plugin.kind, question(listOf("Olm", NOBODY)))
        spokenScreen({ plugin.Surface(asked, Chooses { error("Nobody touched it") }) }) {
            advance(DUSK)
            val face = nodes().first { it.description == "Olm" }.boundsInRoot
            val seen = drawn()
            assertEquals(Color.BLACK, seen.getPixel(FIRST, FIRST))
            assertNotEquals(Color.BLACK, seen.getPixel(face.center.x.toInt(), face.top.toInt() + INSIDE))
        }
    }

    /** The night comes by itself, so his finger may still be on its way to the conversation. */
    @Test
    fun noTouchNamesAnybodyBeforeHeSeesTheFaces() {
        val plugin = NightPlugin(CaseSample.pictures)
        val asked = SurfaceRequest(plugin.kind, question(listOf("Olm", NOBODY)))
        for (still in listOf(true, false)) {
            val said = mutableListOf<Int>()
            spokenScreen({ StudioTheme(reduceMotion = still) { plugin.Surface(asked, Chooses(said::add)) } }) {
                assertEquals(false, nodes().first { it.description == "Olm" }.answers(), "reduced: $still")
                advance(HALF_SEEN)
                assertEquals(false, nodes().first { it.description == "Olm" }.answers(), "reduced: $still")
                assertEquals(emptyList(), said, "reduced: $still")
                // Nobody waits for the last of the dusk either: once he can tell the faces apart, one tap counts.
                advance(HALF_SEEN)
                nodes().first { it.description == "Olm" }.activate()
                assertEquals(listOf(FIRST), said, "reduced: $still")
            }
        }
    }

    /** A cheap phone takes its time over the first picture, and until then he still touches the conversation. */
    @Test
    fun theTimeCountsFromTheFirstPictureThatHeSees() {
        val plugin = NightPlugin(CaseSample.pictures)
        val asked = SurfaceRequest(plugin.kind, question(listOf("Olm", NOBODY)))
        val said = mutableListOf<Int>()
        spokenScreen({ plugin.Surface(asked, Chooses(said::add)) }) {
            stall(DUSK)
            assertEquals(false, initialNodes().first { it.description == "Olm" }.answers())
            assertEquals(emptyList(), said)
            advance(DUSK)
            nodes().first { it.description == "Olm" }.activate()
            assertEquals(listOf(FIRST), said)
        }
    }

    /** His finger comes down on the conversation and is lifted when the faces stand under it. */
    @Test
    fun aFingerThatCameDownInTheDarkNamesNobody() {
        val plugin = NightPlugin(CaseSample.pictures)
        val asked = SurfaceRequest(plugin.kind, question(listOf("Olm", NOBODY)))
        val said = mutableListOf<Int>()
        spokenScreen({ plugin.Surface(asked, Chooses(said::add)) }) {
            val face = nodes().first { it.description == "Olm" }.boundsInRoot.center
            touch(listOf(face, face), DUSK)
            assertEquals(emptyList(), said)
            touch(listOf(face, face))
            assertEquals(listOf(FIRST), said)
        }
    }

    /** The phone lays its own ground under every tool, and by day a strip of it would stand behind the bars. */
    @Test
    fun theNightReachesTheEdgesOfTheGlass() {
        val plugin = NightPlugin(CaseSample.pictures)
        val asked = SurfaceRequest(plugin.kind, question(listOf("Olm", NOBODY)))
        spokenScreen({
            BarsOfThePhone()
            Box(Modifier.fillMaxSize().safeTop().safeBottom()) {
                Box(Modifier.toEdges().fillMaxSize().background(Studio.colors.surface0))
                plugin.Surface(asked, Chooses { error("Nobody touched it") })
            }
        }) {
            advance(DUSK)
            val seen = drawn()
            val edges = listOf(FIRST, BAR.dec(), BAR, seen.height - BAR, seen.height - BAR.dec(), seen.height.dec())
            assertEquals(List(edges.size) { Color.BLACK }, edges.map { seen.getPixel(FIRST, it) })
            val ask = nodes().first { it.label == ASK }.boundsInRoot
            assertTrue(ask.bottom <= seen.height - BAR, "$ask stays above the bar")
        }
    }

    @Composable
    private fun BarsOfThePhone() {
        val glass = LocalView.current.parent as View
        DisposableEffect(glass) {
            val bars =
                WindowInsets
                    .Builder()
                    .setInsets(WindowInsets.Type.statusBars(), Insets.of(FIRST, BAR, FIRST, FIRST))
                    .setInsets(WindowInsets.Type.navigationBars(), Insets.of(FIRST, FIRST, FIRST, BAR))
                    .build()
            glass.setOnApplyWindowInsetsListener { _, _ -> bars }
            glass.dispatchApplyWindowInsets(bars)
            onDispose { glass.setOnApplyWindowInsetsListener(null) }
        }
    }

    /** The smallest phone with the largest letters: nine people and nobody, and the question is before his eyes. */
    @Test
    fun onASmallGlassWithLargeLettersEachOfThemCanBeTouched() {
        val names = List(NINE) { "Number $it" } + NOBODY
        val plugin = NightPlugin(CaseSample.pictures)
        val said = mutableListOf<Int>()
        val asked = SurfaceRequest(plugin.kind, question(names))
        spokenScreen(device = SMALL, content = { Large { plugin.Surface(asked, Chooses(said::add)) } }) {
            advance(DUSK)
            val whole = { node: SemanticsNode -> node.boundsInRoot.height >= node.size.height }
            assertTrue(nodes().any { it.label == ASK && whole(it) }, "the question")
            for ((index, name) in names.withIndex().reversed()) {
                val who = { nodes().first { it.description == name } }
                val list = nodes().first { SemanticsActions.ScrollBy in it.config }
                val above = who().positionInRoot.y
                if (above <
                    FIRST
                ) {
                    assertEquals(true, list.config[SemanticsActions.ScrollBy].action?.invoke(LATER, above))
                }
                advance(DUSK)
                assertTrue(whole(who()) && who().boundsInRoot.width >= FINGER, "$name ${who().boundsInRoot}")
                touch(listOf(who().boundsInRoot.center))
                assertEquals(index, said.lastOrNull(), name)
            }
        }
    }

    @Composable
    private fun Large(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, TWICE), content = content)

    /** By day it was the one bright spot in the dark, as if the screen pointed at him. */
    @Test
    fun whoHasNoNameIsAsDarkAsTheNight() {
        val stranger = Contact(ContactId("s"), "••••", kind = ContactKind.UNKNOWN_NUMBER)
        val choices = persistentListOf(NightChoice(FIRST, stranger.name, stranger), NightChoice(LAST, NOBODY, null))
        spokenScreen({ Nightly(ASK, choices, CaseSample.pictures) }) {
            val face = nodes().first { it.description == stranger.name }.boundsInRoot
            val seen = drawn().getPixel(face.center.x.toInt(), face.top.toInt() + INSIDE)
            assertEquals(ColorTokens.Dark.surface3.toArgb(), seen)
        }
    }

    /** A masked number and a long name need more room than a face, and take it from nobody. */
    @Test
    fun everyFaceIsWholeAndHasItsPlaceHoweverLongTheNamesAre() {
        val long = listOf("+44 7700 ••• 072", "Grandmother upstairs", "The porter of Friday")
        val names = long + listOf("Olm", "Tarn", "Wick", "Ash")
        val choices = names.mapIndexed { index, name -> NightChoice(index, name, Contact(ContactId("c$index"), name)) }
        val shown = (choices + NightChoice(names.size, NOBODY, null)).toPersistentList()
        spokenScreen({ Nightly(ASK, shown, CaseSample.pictures) }) {
            val places = shown.map { who -> nodes().first { it.description == who.label }.boundsInRoot }
            assertTrue(places.all { it.width >= WHOLE }, "$places")
            assertEquals(ROW, places.map { it.center.x }.distinct().size, "each stands under another: $places")
        }
    }

    /** What the screen reader hears back from its tap: whether anything happened. */
    private fun SemanticsNode.answers() = config.getOrNull(SemanticsActions.OnClick)?.action?.invoke()

    private class Chooses(
        private val say: (Int) -> Unit,
    ) : SurfaceHost<Target> {
        override fun submit(target: Target) = error("No paper is asked for")

        override fun choose(optionIndex: Int) = say(optionIndex)

        override fun dismiss() = error("Unexpected dismissal")
    }

    private fun question(labels: List<String>) =
        InteractionView(
            index = FIRST,
            present = Presentation.TOOL,
            tool = "night",
            prompt = ASK,
            options = labels.mapIndexed { index, label -> OptionView(index, label, false) }.toPersistentList(),
            anchor = null,
            patienceLeft = null,
            dismissible = false,
            hints = FIRST,
            actTargets = persistentSetOf(),
        )

    private companion object {
        const val ASK = "Who was it?"
        const val NOBODY = "Nobody yet"
        const val FIRST = 0
        const val LATER = 0f
        const val LAST = 2
        const val DUSK = 1_000L
        const val HALF_SEEN = 160L
        const val BAR = 48
        const val NINE = 9
        const val FINGER = 48f
        const val TWICE = 2f
        const val NARROW = 360
        const val SHORT = 568
        val SMALL = ShotConfig(NARROW, SHORT)
        const val INSIDE = 12
        const val WHOLE = 72f
        const val ROW = 4
    }
}
