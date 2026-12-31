package studio.surfaces.compare

import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.argumentView
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.surfaces.ArgumentSample
import studio.surfaces.PaperFixture
import studio.surfaces.SpokenScreen
import studio.surfaces.SpokenTarget
import studio.surfaces.ToolSession
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.comparisonFixture
import studio.surfaces.label
import studio.surfaces.paper.PaperDoor
import studio.surfaces.paper.PaperHand
import studio.surfaces.paper.changes
import studio.surfaces.search.SearchFeedback
import studio.surfaces.spokenScreen
import studio.ui.phone.plugin.PaperSource
import studio.ui.phone.plugin.SurfaceRequest

/** Two pictures or two pages on the table of the app: what lies where, what is told, and what is still there after Back. */
@Suppress("MagicNumber") // Ways of a finger in pixels, and a small picture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CompareTableTest {
    private val door = PaperDoor()
    private val words = Lexicons.defaults
    private lateinit var view: View
    private lateinit var phone: ToolSession

    /** The first place that can be meant in the picture that is asked about. */
    private lateinit var place: Place

    /** The words under the pictures name the earlier one first. It is the one on the left of the edge, and it shows alone at the far end. */
    @Test
    fun theEarlierPictureLiesOnTheLeftOfTheEdge() =
        pictures {
            val edge = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetProgress)?.action }
            assertTrue(red() in 0.4f..0.6f)
            check(edge(1f))
            assertTrue("${red()}", red() > 0.98f)
            check(edge(0f))
            assertTrue("${red()}", red() < 0.02f)
        }

    /** Nothing was found where he pointed. Whoever does not see the line has to be told, or his yes was lost for him. */
    @Test
    fun aMissIsToldWithoutBeingAskedFor() =
        pictures {
            custom(words.text(LexKeys.COMPARE_ELSEWHERE))
            pick(words.text(LexKeys.DECISION_CONFIRM))
            val told = nodes().filter { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }.map { it.label }
            assertEquals(listOf(MISS), told)
        }

    /** He brought a corner closer, went to the talk and came back. */
    @Test
    fun whatWasBroughtCloserIsStillCloseAfterBack() =
        pictures {
            val whole = drawn()
            PaperHand(view).run {
                down(listOf(Offset(150f, 150f), Offset(200f, 150f)))
                move(listOf(Offset(60f, 150f), Offset(290f, 150f)))
                up()
            }
            advance(LONG)
            val close = drawn()
            assertTrue("Two fingers do nothing", whole.changes(close).size > 1_000)
            door.close()
            nodes()
            door.open = true
            advance(LONG)
            assertEquals(0, close.changes(drawn()).size)
        }

    /** His finger is on the word, and in that moment the question is over. What he says belongs to no other one. */
    @Test
    fun aYesThatComesTooLateIsSaidToNobody() {
        val host = SpokenTarget()
        pictures(host) {
            custom(place.label)
            val yes = nodes().single { it.label == words.text(LexKeys.DECISION_CONFIRM) }
            answeredElsewhere()
            yes.activate()
            assertEquals(emptyList<Target>(), host.sent)
        }
    }

    /** The tool needs a moment to close, and by then the story asks nothing. Until it is gone the same table is there, and no card. */
    @Test
    fun theTableStandsUntilItIsPutAway() =
        pictures(SpokenTarget()) {
            custom(place.label)
            val table = nodes().map { it.label }
            answeredElsewhere()
            advance(LONG)
            assertEquals(table, nodes().map { it.label })
        }

    private fun answeredElsewhere() =
        phone.play(
            Input.Submit(
                phone.index,
                phone.choice.options
                    .first()
                    .targets
                    .single(),
            ),
        )

    @Test
    fun aChosenPageIsStillChosenAfterBack() =
        PaperFixture(filled = false).use { papers ->
            val host = SpokenTarget()
            spokenScreen({ door.Room { papers.Tool(host, papers.render) } }) {
                pick(words.text(LexKeys.COMPARE_CHOOSE))
                pick(ArgumentSample.SERVICE)
                val before = nodes().map { it.label }
                door.close()
                assertTrue(nodes().none { it.label.isNotEmpty() })
                door.open = true
                advance(LONG)
                assertEquals(before, nodes().map { it.label })
                pick(words.text(LexKeys.DECISION_CONFIRM))
                assertEquals(listOf<Target>(Target.File(AssetId("log"))), host.sent)
            }
        }

    /** The page he holds cannot be drawn here. The card takes the question over, and the table is not blank. */
    @Test
    fun withoutThePageInHisHandTheCardAsks() =
        PaperFixture(filled = false).use { papers ->
            val card = SpokenTarget()
            val failure = runCatching { spokenScreen({ papers.Tool(card) { _, _ -> null } }) { nodes() } }
            assertEquals("Unexpected fallback", failure.exceptionOrNull()?.message)
        }

    @Composable
    private fun PaperFixture.Tool(
        host: SpokenTarget,
        papers: PaperSource,
    ) {
        val plugin = remember(this) { ComparePlugin(owner, host, SearchFeedback(owner).choices, papers) { null } }
        val prompt = remember(this) { checkNotNull(owner.state.value.interaction) }
        plugin.Surface(remember(this) { SurfaceRequest(plugin.kind, prompt) }, host)
    }

    /** The earlier picture is red, the later one blue. */
    private fun pictures(
        host: SpokenTarget = SpokenTarget(),
        game: SpokenScreen.() -> Unit,
    ) = ToolSession({ comparisonFixture(it, MISS) }).use { phone ->
        this.phone = phone
        val prompt = checkNotNull(phone.state.interaction)
        val asked = checkNotNull(phone.state.argumentView(prompt))
        val earlier = asked.fields.label("earlier")
        place = checkNotNull(asked.images[asked.fields.label("tapOn")]).places().first()
        val plugin =
            ComparePlugin(phone.session, Card) { name ->
                remember(name) { picture(if (name == earlier) Color.RED else Color.BLUE).asImageBitmap() }
            }
        spokenScreen({
            view = LocalView.current
            door.Room { plugin.Surface(remember { SurfaceRequest(plugin.kind, prompt) }, host) }
        }, game)
    }

    /** One colour with a darker field, so that a page that has moved looks otherwise. */
    private fun picture(color: Int): Bitmap =
        Bitmap.createBitmap(240, 180, Bitmap.Config.ARGB_8888).apply {
            eraseColor(color)
            for (y in 60 until 120) {
                for (x in 80 until 160) {
                    setPixel(
                        x,
                        y,
                        Color.rgb(Color.red(color), 1, Color.blue(color)),
                    )
                }
            }
        }

    /** How much of the two pictures is the red one. */
    private fun SpokenScreen.red(): Float {
        val seen = drawn()
        val all = (0 until seen.height step 3).flatMap { y -> (0 until seen.width step 3).map { seen.getPixel(it, y) } }
        val red = all.count { Color.red(it) > 250 && Color.green(it) < 5 && Color.blue(it) < 5 }
        val blue = all.count { Color.blue(it) > 250 && Color.green(it) < 5 && Color.red(it) < 5 }
        return red.toFloat() / (red + blue)
    }

    private companion object {
        const val MISS = "Look at the other parts of the image."
        const val LONG = 600L
    }
}
