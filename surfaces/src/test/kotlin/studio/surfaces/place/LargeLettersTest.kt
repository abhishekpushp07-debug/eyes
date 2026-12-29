package studio.surfaces.place

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.Slip
import studio.engine.place.evidence
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The smallest phone with the letters at one and a half. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LargeLettersTest {
    private val place = StoreRoomPlace.named
    private val phone = ShotConfig.PhoneSmall
    private val confirm = Words.of("en").text(LexKeys.DECISION_CONFIRM)
    private val words = "Nailed shut. The nails are new, and the lid has never been lifted since."

    private fun page(
        ask: Ask,
        touched: List<String>,
        play: SpokenScreen.(OpenPlace) -> Unit,
    ) {
        val open = OpenPlace(place, ask, PlaceSession(place).open(PlaceMeans(model = false, rounds = false)))
        touched.forEach { open.touch(listOf(it)) }
        val deeds = PlaceDeeds({ id -> Slip(null, words).takeIf { id == "crate" } }, "Where did it stand?") {}
        spokenScreen({
            val pixels = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(pixels, ShotConfig.ACCESSIBLE_FONT)) {
                Box(Modifier.wrapContentSize(Alignment.TopStart).size(phone.widthDp.dp, phone.heightDp.dp)) {
                    InWords { PlaceSheet(open, PlaceMedia(null) { null }, deeds) }
                }
            }
        }) { play(open) }
    }

    private fun SpokenScreen.node(said: String): SemanticsNode = nodes().single { said in it.label }

    /** Nothing that scrolls or stands around it cuts a line of it. */
    private fun assertWhole(node: SemanticsNode) =
        assertEquals(node.size.height.toFloat(), node.boundsInRoot.height, "'${node.label}' is cut")

    /** Whoever listens is not told what lies wholly under something that can be pressed. */
    @Test
    fun noRowOfTheListLiesUnderTheSlipAndTheChosenOneIsInSight() =
        page(Ask.TOUCH, listOf("c")) { open ->
            pick("List")
            pick(nodes().single { it.label.endsWith("Crate") }.label)
            assertTrue(open.reads)
            val slip = node("Nailed").boundsInRoot
            val rows = nodes().filter { node -> place.things.spots.any { node.label.endsWith(", ${it.label}") } }
            assertEquals(place.told(open.state, Words.of("en")).size, rows.size)
            for (row in rows) assertTrue(row.boundsInRoot.bottom <= slip.top, "'${row.label}' lies under the slip")
            assertWhole(rows.single { it.label.endsWith("Crate") })
        }

    @Test
    fun aSlipOfTwoSentencesStandsThereWhole() = page(Ask.TOUCH, listOf("crate")) { assertWhole(node("Nailed")) }

    @Test
    fun aKeptLengthIsReadWholeAndItsButtonsStandUnderItOrBesideIt() =
        page(Ask.TAPE, listOf("d", "hatch-b", "hatch-c")) { open ->
            val first = checkNotNull(Places.evidence(place, "crate-a", "crate-b"))
            val second = checkNotNull(Places.evidence(place, "square-b", "square-c"))
            open.shelf = TapeShelf().keep(first).carry(first)
            val row = node("100 cm, Crate, first corner to Crate, second corner")
            val deed = node("Take it off")
            listOf(row, deed, node("The old one is 100 cm"), node(confirm)).forEach(::assertWhole)
            val under = deed.boundsInRoot.top >= row.boundsInRoot.bottom
            assertTrue(under || deed.boundsInRoot.left >= row.boundsInRoot.right, "$deed lies on $row")
            open.shelf = open.shelf.keep(second)
            assertWhole(node("100 cm, Crate"))
            assertWhole(node(confirm))
        }
}
