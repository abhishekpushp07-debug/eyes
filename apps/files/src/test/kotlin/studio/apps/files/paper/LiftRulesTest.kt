package studio.apps.files.paper

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.TypedPage
import studio.apps.files.paper.LiftSample.HIDDEN
import studio.apps.files.paper.LiftSample.LIT
import studio.apps.files.paper.LiftSample.NUMBER
import studio.apps.files.paper.LiftSample.layers
import studio.apps.files.paper.LiftSample.relief
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.PackHeader
import studio.script.model.story.PAPERS
import studio.script.model.story.PaperSheet
import studio.script.model.story.PaperTable
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.PhoneImage
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A paper with something in it and one without are the same paper until the light finds it. */
@Suppress("MagicNumber") // One made-up day and two pages.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiftRulesTest {
    private val frames = ViewFrames()
    private val rich = PaperSheet(relief = relief, layers = layers)
    private val papers =
        mapOf(
            "rich" to rich,
            "written" to PaperSheet(relief = relief, layers = layers, words = INK),
            "plain" to PaperSheet(words = INK),
        )
    private val date = StoryDate(YEAR, 1, 1)
    private val pack =
        EpisodePack(
            PackHeader(TitleId("t"), SeasonId("s"), 1, "", date, ""),
            emptyList(),
            emptyList(),
            direction = mapOf(PaperTable.NAME to PAPERS.encode(papers.mapKeys { AssetId(it.key) })),
        )

    private fun file(id: String) =
        FileDef(AssetId(id), FileDetails("box", "Slip", date), FileContent.Image(AssetId(id)), FileVisibility.Always)

    @Test
    fun aPaperToldByTheLightBehindSaysNothingBefore() {
        val told =
            listOf(null, layers).map { inside ->
                val heard = mutableListOf<List<String>>()
                frames.read({ LiftedPaper(PaperInHand("Slip", layers = inside) { Box(it) }) { } }) {
                    heard += spoken()
                    press("Light behind the page")
                    heard += spoken()
                    light(LIT)
                    assertEquals(inside != null, spoken().any { HIDDEN in it }, spoken().toString())
                }
                heard
            }
        assertEquals(told.first(), told.last())
    }

    @Test
    fun everyPictureCanBeLiftedAndNoneLooksRicher() {
        val told =
            listOf("rich", "poor").map { id ->
                val heard = mutableListOf<List<String>>()
                frames.read({ with(pack) { LiftableImage(file(id), AssetRef(id, "image", false), Blank) } }) {
                    heard += spoken()
                    press("Lift")
                    heard += spoken()
                }
                heard
            }
        assertEquals(told.first(), told.last())
    }

    /** Every eye reads them. That the lamp finds more on one of the two is not told with them. */
    @Test
    fun theWordsOfAPictureAreReadOutOnItsPageAndInTheHand() {
        val told =
            listOf("written", "plain").map { id ->
                val said = mutableListOf<List<String>>()
                frames.read({ with(pack) { LiftableImage(file(id), AssetRef(id, "image", false), Blank) } }) {
                    said += heard()
                    press("Lift")
                    said += heard()
                    press("Light behind the page")
                    said += heard()
                }
                for (page in said) assertEquals(1, page.count { it == "Slip. $INK" }, "$page")
                said
            }
        assertEquals(told.first(), told.last())
    }

    @Test
    fun aPictureInTheHandKeepsItsShapeAndWhatIsKnownOfIt() =
        frames.read({
            with(pack) { LiftableImage(file("rich"), AssetRef("rich", "image", false, "2:1"), Blank) }
        }) {
            press("Lift")
            press("Low lamp on the left")
            assertTrue(spoken().any { NUMBER in it }, spoken().toString())
            press("Light behind the page")
            light(LIT)
            assertTrue(spoken().any { HIDDEN in it }, spoken().toString())
            val slip =
                nodes().single { "Slip" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            assertEquals(2f, slip.boundsInRoot.run { width / height }, 0.02f)
        }

    @Test
    fun theReaderIsWhereItWasLeft() =
        reader {
            val top = spoken()
            scroll()
            val left = spoken()
            assertTrue(top != left, "$left")
            press("Lift")
            press("Put down")
            assertEquals(left, spoken())
        }

    /** The hand that goes back means the paper it holds, not the file below. */
    @Test
    fun goingBackPutsThePaperDownAndNothingElse() =
        reader {
            scroll()
            val left = spoken()
            press("Lift")
            assertTrue(spoken().none { "Entry" in it })
            assertTrue(back.onBackPressedDispatcher.hasEnabledCallbacks())
            back.onBackPressedDispatcher.onBackPressed()
            assertEquals(left, spoken())
            assertTrue(!back.onBackPressedDispatcher.hasEnabledCallbacks())
        }

    @Test
    fun whatIsKnownOfAPaperLiesOnItsFirstPage() {
        val page = TypedPage(DocTemplates.resolve("typewriter"), listOf("Entry"))
        val (first, second) = listOf(0, 1).map { pack.inHand(file("rich"), it, page) }
        assertNotNull(first.relief)
        assertNotNull(first.layers)
        assertNull(second.relief)
        assertNull(second.layers)
    }

    private lateinit var back: ComponentActivity

    private fun reader(play: ReaderPlay.() -> Unit) =
        frames.read({
            back = LocalOnBackPressedDispatcherOwner.current as ComponentActivity
            Liftable(
                "pad",
                { PaperInHand("Pad") { Box(it) } },
            ) { lift ->
                Column {
                    LiftWord { lift(0) }
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        repeat(ENTRIES) { BasicText("Entry $it", Modifier.height(ROW.dp)) }
                    }
                }
            }
        }, play)

    private fun ReaderPlay.scroll() {
        val scroll = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
        assertTrue(scroll(0f, SCROLLED))
        // It rolls for a moment before it rests.
        repeat(ROLLS) { spoken() }
    }

    private object Blank : ImageSlot {
        @Composable
        override fun Image(
            asset: PhoneImage,
            sizePx: IntSize,
            modifier: Modifier,
            contentDescription: String?,
        ) = Box(modifier.semantics { contentDescription?.let { this.contentDescription = it } })

        override fun prefetch(
            asset: AssetRef,
            sizePx: IntSize,
        ) = Unit
    }

    private companion object {
        const val INK = "Paid at the gate for two bags"
        const val YEAR = 2030
        const val ENTRIES = 60
        const val ROW = 40
        const val SCROLLED = 900f
        const val ROLLS = 20
    }
}
