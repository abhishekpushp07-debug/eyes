package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.disturb
import studio.app.swipeAway
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ways beside the straight one, through the real screens. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = WalkApp::class,
    shadows = [DrawnModel::class],
    qualifiers = "w360dp-h640dp-mdpi",
)
internal class PlaceRoadsTest {
    @get:Rule
    val frames = ActivityFrames()

    private fun walk(play: PlaceWalker.() -> Unit) =
        SlicePlayer(frames).use { phone ->
            val walker = PlaceWalker(phone, WalkTier.ROUND)
            walker.start()
            walker.play()
        }

    private fun PlaceWalker.upToTheLength() {
        enter()
        go("A")
        finger(Spot.SQUARE)
        confirm()
        nextQuestion()
        enter()
        go("C")
        confirm()
        nextQuestion()
    }

    /** Three lengths that nobody asks about. */
    private fun PlaceWalker.missesThreeTimes() {
        upToTheLength()
        enter()
        go("A")
        for (corner in listOf(Spot.SQUARE_LEFT, Spot.SQUARE_FRONT, Spot.SQUARE_RIGHT)) {
            assertFalse(offered(), "too early")
            finger(corner)
            finger(Spot.WINDOW)
            confirm()
            rest()
        }
        assertTrue(offered(), "three lengths and he is still alone")
    }

    private fun PlaceWalker.takesTheWrittenAnswer() {
        phone.tap("offer", OFFER)
        rest()
        phone.tap("written answer", WRITTEN)
        nextQuestion()
        assertTrue(phone.reads("And the crate is bigger than that"))
    }

    @Test
    fun whoNeverFindsTheLengthTakesAWrittenAnswer() =
        walk {
            missesThreeTimes()
            phone.tap("out", "Back")
            rest()
            assertTrue(offered(), "outside it lies open too")
            takesTheWrittenAnswer()
        }

    /** He looks at the written answers, goes back to his tape, and takes one after all. He never leaves the room for it. */
    @Test
    fun theRoomItselfHasTheWrittenAnswer() =
        walk {
            missesThreeTimes()
            assertTrue(phone.reads(MEASURED))
            phone.tap("offer", OFFER)
            rest()
            assertTrue(phone.reads(WRITTEN) && !phone.reads(MEASURED))
            phone.tap("way back", "Back")
            rest()
            assertTrue(phone.reads(MEASURED) && !phone.reads(WRITTEN), "the room is as he left it")
            takesTheWrittenAnswer()
        }

    /** The crate is measured on the first evening. On every road he finds its length again, and the hatch is too small for it. */
    @Test
    fun aLengthThatHeKeptWaitsOnEveryRoadUntilHeLetsItGo() =
        walk {
            enter()
            phone.tap("tape", "Measure")
            go("B")
            finger(Spot.CRATE_A)
            finger(Spot.CRATE_B)
            phone.tap("shelf", "Keep")
            for ((road, away) in roads) {
                away()
                backToTheTape()
                assertTrue(phone.reads(CRATE), road)
            }
            go("D")
            finger(Spot.HATCH_C)
            finger(Spot.HATCH_B)
            phone.tap("row", "Lay it here")
            assertTrue(phone.reads("70 cm, ") && phone.reads(TOO_LONG))
            phone.tap("drawing", "Plan")
            assertTrue(phone.reads(TOO_LONG))
            phone.tap("row", "Remove")
            out()
            phone.swipeAway()
            backToTheTape()
            assertFalse(phone.reads(CRATE), "he has let it go")
        }

    private fun PlaceWalker.backToTheTape() {
        rest()
        if (phone.reads(TAPING)) return
        phone.host.forceTier(WalkTier.ROUND.phone)
        if (phone.host.state.value !is RootState.InTitle) phone.openParcel("The Crate")
        phone.openTable("Plan")
        if (!phone.reads(TAPING)) phone.tap("tape", "Measure")
        rest()
    }

    private fun PlaceWalker.offered(): Boolean = phone.reads(OFFER)

    private companion object {
        const val OFFER = "Show options"
        const val WRITTEN = "The hatch, side to side"

        /** What the tape says, whatever it reads. */
        const val MEASURED = " cm, "
        const val TAPING = "Stop measuring"
        const val CRATE = "100 cm, Crate"
        const val TOO_LONG = "The old one is 100 cm, 30 cm too long"

        fun PlaceWalker.out() {
            phone.tap("way back", "Back")
            rest()
        }

        /** Whoever has left the room leaves no page behind that could remember anything for him. */
        val roads: Map<String, PlaceWalker.() -> Unit> =
            mapOf(
                "Back" to { out() },
                "The settings" to {
                    out()
                    phone.host.openPlayerSettings()
                    rest()
                    phone.host.settingsVisible.value = false
                },
                "The library" to {
                    out()
                    phone.leave()
                },
                "The phone is turned" to { phone.disturb(Disturbance.ROTATE) {} },
                "The app is ended in the room" to { phone.disturb(Disturbance.RECREATE) {} },
                "The app is swiped away" to {
                    out()
                    phone.swipeAway()
                },
            )
    }
}
