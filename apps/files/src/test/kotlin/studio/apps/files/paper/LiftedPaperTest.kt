package studio.apps.files.paper

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiftedPaperTest {
    private val frames = ViewFrames()

    @Test
    fun noPaperTellsBeforeTheLampIsLow() {
        val told =
            listOf(null, pressed).map { relief ->
                val heard = mutableListOf<String>()
                reader(relief) {
                    heard += spoken()
                    press("Lift")
                    heard += spoken()
                    press("Light behind the page")
                    heard += spoken()
                    press("Lamp")
                    press("Low lamp on the left")
                    assertEquals(relief != null, spoken().any { NUMBER in it }, spoken().toString())
                }
                heard
            }
        assertEquals(told.first(), told.last())
    }

    @Test
    fun aPaperIsPutDownWhereItWasTaken() =
        reader(pressed) {
            val before = spoken()
            press("Lift")
            assertTrue(
                spoken().none { "Entry" in it && "again" in it },
                "The file below is not read out under the sheet",
            )
            press("Put down")
            assertEquals(before, spoken())
            press("Lift")
            assertTrue(spoken().none { NUMBER in it }, "A lamp of an earlier look is not left low")
        }

    private fun reader(
        relief: PaperRelief?,
        play: ReaderPlay.() -> Unit,
    ) = frames.read({
        Liftable("pad", { PaperInHand("Pad", relief = relief) { BasicText("Entry", it) } }) { lift ->
            Column {
                BasicText("Entry again")
                LiftWord { lift(FIRST) }
            }
        }
    }, play)

    private companion object {
        const val FIRST = 0
        const val NUMBER = "No 3864"
        const val LEFT = 0.2
        const val WIDE = 0.4
        val pressed =
            PaperRelief(
                AssetId("pad-map"),
                PaperLight.entries.associateWith { AssetId("pad-${it.name.lowercase()}") },
                listOf(PaperDent("number", NUMBER, PaperBox(LEFT, LEFT, WIDE, WIDE))),
            )
    }
}
