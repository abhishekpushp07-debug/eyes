package studio.apps.files.doc

import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.paper.Liftable
import studio.apps.files.paper.PaperInHand
import studio.apps.files.paper.ReaderPlay
import studio.apps.files.paper.SheetFace
import studio.apps.files.paper.read
import studio.kernel.AssetId
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiftFromReaderTest {
    private val pages = List(PAGES) { TypedPage(DocTemplates.resolve("typewriter"), listOf("Entry $it")) }

    @Test
    fun everyPageCanBeLiftedAndTheReaderComesBackWhereItWas() {
        val file = AssetId("pad")
        val last = pages.lastIndex
        ViewFrames().read({
            Liftable(file.value, { page -> PaperInHand("Pad") { pages[page].SheetFace(null, it) } }) { lift ->
                documentScreen(
                    file,
                    pages.toPersistentList(),
                    DocumentActions(null, lift = lift),
                    DocumentLocation(PAGES, "Entry"),
                )
            }
        }) {
            val place = lines()
            assertTrue("Entry $last" in place, place.toString())
            val feet = spoken().count { it.endsWith("/ $PAGES") }
            assertTrue(feet > NONE, spoken().toString())
            assertEquals(feet, spoken().count { it == "Lift" }, "One word at the foot of every page")
            press("Lift")
            assertTrue(spoken().any { "Entry $last" in it }, "The page in the hand is the one that was lifted")
            press("Put down")
            assertEquals(place, lines())
        }
    }

    private fun ReaderPlay.lines(): List<String> = nodes().mapNotNull { it.config.getOrNull(DocumentLineText) }

    private companion object {
        const val NONE = 0
        const val PAGES = 4
    }
}
