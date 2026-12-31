package studio.apps.photos

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.photos.SparePhone.Companion.alts
import studio.engine.phone.Phones
import studio.engine.phone.examination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Whoever is taken away from the gallery finds it as it lay: after the settings, after an ended app, with another phone in his hand. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Clock steps and dots are written where they are read.
internal class PhotosAgainTest {
    private val evening = SparePhone()

    /** The settings, the library and Android take the whole app away. Only names are written down. */
    @Test
    fun `an app that was taken away opens where he stood`() =
        evening.play { hand ->
            hand.press(ALBUMS)
            hand.press(YARDS)
            hand.press("A shed")
            hand.wait(1_000)
            ends()
            assertEquals("A shed", hand.open, "${hand.said}")
            hand.back()
            hand.wait(1_000)
            ends()
            assertEquals(listOf("A yard", "A shed"), hand.said.filter { it in alts.values }, "In the album")
            hand.back()
            ends()
            assertEquals(1, hand.buttons(YARDS).size, "Before the list: ${hand.said}")
            hand.press("Recently deleted")
            ends()
            assertTrue("Nothing here" in hand.said, "In the bin: ${hand.said}")
        }

    @Test
    fun `an app that was taken away shows the frame of a burst that he had chosen`() =
        evening.play { hand ->
            hand.press("A bed, 2 photos in one go")
            hand.press("Photo 2 of 2")
            assertEquals("The same bed", hand.open)
            ends()
            assertEquals("The same bed", hand.open, "${hand.said}")
        }

    /** A look into the settings to make the letters larger throws him to the top of two hundred pictures. */
    @Test
    fun `an app that was taken away shows the row he looked at`() =
        evening.play { hand ->
            hand.pull(1_500f)
            val left = hand.tiles
            ends()
            assertEquals(left, hand.tiles)
        }

    /** The desk took the phone while a picture lay open on it. The second time nothing opens before he touches it. */
    @Test
    fun `on the second visit no picture lies open and no minute is gone`() =
        evening.play { hand ->
            hand.press("A gate")
            theDeskTakesIt()
            with(evening) { takesItUp() }
            assertEquals(
                1,
                session.state.value.interaction
                    ?.index,
                "The phone lies in his hand again",
            )
            val left = session.examination(session.state.value, evening.title)?.left
            assertEquals(5, left, "He has touched nothing: ${hand.said}")
        }

    /** What is written down on one phone is for that phone. */
    @Test
    fun `his own phone does not open where the other one stood`() =
        evening.play { hand ->
            hand.press(ALBUMS)
            hand.press(YARDS)
            theDeskTakesIt()
            assertEquals(SparePhone.own, Phones.inHand(session.state.value)?.phone)
            assertTrue("No photos yet" in hand.said, "${hand.said}")
            assertEquals(emptyList(), hand.buttons("Back"))
        }

    private companion object {
        const val ALBUMS = "Albums"
        const val YARDS = "Yards, 2 photos"
    }
}
