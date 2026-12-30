package studio.surfaces.place

import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What stands under the picture while he is asked: what he would give, and a button that waits until there is something. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceBarTest {
    private val place = StoreRoomPlace.named
    private val confirm = Words.of("en").text(LexKeys.DECISION_CONFIRM)
    private val away = "Stop measuring"

    private fun asked(
        ask: Ask,
        play: SpokenScreen.() -> Unit,
    ): List<Target> {
        val open = OpenPlace(place, ask, PlaceSession(place).open(PlaceMeans(model = false, rounds = false)))
        val given = mutableListOf<Target>()
        val deeds = PlaceDeeds({ null }, "Where?") { given += it }
        spokenScreen({ InWords { PlaceSheet(open, PlaceMedia(null) { null }, deeds) } }, play)
        return given
    }

    private fun SpokenScreen.reads(text: String): Boolean = nodes().any { it.label == text }

    private fun SpokenScreen.waits(): Boolean =
        SemanticsProperties.Disabled in nodes().single { it.label == confirm }.config

    private fun name(id: String): String =
        place.things.spots
            .find { it.id == id }
            ?.label ?: place.things.tape
            .first { it.id == id }
            .label

    @Test
    fun whoIsAskedWhereItWasReadsWhereHeStands() {
        val (first, second) = place.stands
        val given =
            asked(Ask.STAND) {
                assertTrue(waits() && reads("Choose where to stand"))
                pick("A")
                assertTrue(reads(first.label) && !waits(), "the stand he is on already costs one touch")
                pick("B")
                assertTrue(reads(second.label) && !reads(first.label))
                pick(confirm)
                pick("Plan")
                assertFalse(reads(second.label), "over the plan he stands nowhere")
                assertTrue(reads("Choose where to stand"))
                assertTrue(waits())
            }
        assertEquals(listOf(Places.answer(place, Ask.STAND, listOf(second.id))), given)
    }

    @Test
    fun theLengthHeHasReadStaysInTheLineUntilTheNextOneIsThere() {
        fun SpokenScreen.line() = nodes().single { "second corner" in it.label }.label
        asked(Ask.TAPE) {
            pick("Plan")
            listOf("crate-a", "crate-b").forEach { custom(name(it)) }
            val read = line()
            custom(name("square-a"))
            assertEquals("From ${name("square-a")} to where?\n$read", line())
            assertTrue(waits() && reads("Keep"))
            custom(name("square-b"))
            assertFalse(read in line())
        }
    }

    @Test
    fun aKeptLengthThatStillLiesInHisHandStandsOnceAndThePictureStays() {
        fun SpokenScreen.lengths() = nodes().map { it.label }.filter { " cm, " in it }

        fun SpokenScreen.room() = nodes().last { it.description == place.label && !it.clickable }.boundsInRoot
        asked(Ask.TAPE) {
            pick("Plan")
            listOf("crate-a", "crate-b").forEach { custom(name(it)) }
            val before = room()
            val read = lengths().single()
            pick("Keep")
            assertEquals(listOf(read), lengths())
            assertEquals(before, room())
            custom(name("square-a"))
            assertEquals(listOf("From ${name("square-a")} to where?\n$read"), lengths(), "one end is no second length")
            custom(name("square-b"))
            assertTrue(read in lengths() && lengths() != listOf(read), "now they are two")
            listOf("crate-b", "crate-a").forEach { custom(name(it)) }
            pick("Remove")
            assertTrue(reads("Keep"), "it is only in his hand again")
            assertEquals("100 cm, ${name("crate-b")} to ${name("crate-a")}", lengths().single())
        }
    }

    @Test
    fun whatIsTakenOffSaysNothingAboutTheLengthBefore() {
        asked(Ask.TAPE) {
            pick("Plan")
            listOf("crate-a", "crate-b").forEach { custom(name(it)) }
            pick("Keep")
            listOf("square-a", "square-b").forEach { custom(name(it)) }
            pick("Lay it here")
            assertTrue(nodes().any { "The old one is 100 cm" in it.label })
            custom(name("crate-a"))
            pick("Take it off")
            assertTrue(nodes().any { "From ${name("crate-a")} to where?" in it.label && name("square-b") in it.label })
            assertFalse(nodes().any { "The old one" in it.label }, "nothing is laid there any more")
        }
    }

    @Test
    fun theButtonWaitsUntilThereIsSomethingToGive() {
        val start = "Touch it in the picture"
        asked(Ask.TOUCH) {
            assertTrue(waits() && reads(start))
            pick("Plan")
            custom(name("crate"))
            assertFalse(waits() || reads(start))
        }
        asked(Ask.TAPE) {
            pick("Plan")
            custom(name("crate-a"))
            assertTrue(waits(), "one end is no length")
            custom(name("crate-b"))
            assertFalse(waits())
        }
    }

    @Test
    fun whoIsAskedForALengthKeepsTheTape() {
        asked(Ask.TAPE) { assertFalse(reads(away)) }
        asked(Ask.TOUCH) {
            pick("Measure")
            assertTrue(reads(away))
        }
    }
}
