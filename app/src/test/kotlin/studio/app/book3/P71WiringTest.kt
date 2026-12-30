package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.InterruptionApp
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.action
import studio.app.disturb
import studio.app.labels
import studio.engine.session.PackSource
import studio.kernel.TitleId
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class DeskApp : InterruptionApp() {
    override fun source(): PackSource = TestPacks(listOf(TitleId("p71")))
}

/** The page as a player meets it: from the shelf to the front desk, through the real phone, by touch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = DeskApp::class, qualifiers = "w360dp-h568dp-xhdpi")
internal class P71WiringTest {
    @get:Rule val frames = ActivityFrames()

    private fun atTheDesk(walk: SlicePlayer.() -> Unit) =
        fromTheShelf(frames, TITLE) {
            until(ASKED)
            photo("asked", PHASE)
            backAtTheDesk()
            walk()
        }

    @Test
    fun heWritesHisPageSignsItAndIsHeard() =
        atTheDesk {
            photo("page-empty", PHASE)
            write(MONDAY, COAT, SHELF)
            photo("page-written", PHASE)
            sign()
            photo("page-signed", PHASE)
            advanceUntil("Harl has read it") { seen().any { TAKEN in it } }
            photo("page-taken", PHASE)
        }

    /** What he has written is ink (decision 133): it stands there again on every road the phone has. */
    @Test
    fun whereverHeGoesHisLinesStandThere() =
        atTheDesk {
            write(MONDAY, COAT, SHELF)
            val lines = lines()
            assertTrue(lines.any { MONDAY in it } && lines.any { SHELF in it }, "$lines")
            for ((road, go) in roads) {
                go(this)
                backAtTheDesk()
                assertEquals(lines, lines(), road)
            }
            sign()
            advanceUntil("Harl has read it") { seen().any { TAKEN in it } }
        }

    /** He signs, puts the phone away, and Android ends the app. Tomorrow it is signed: nobody asks him again. */
    @Test
    fun whoSignsAndIsEndedByAndroidHasSigned() =
        atTheDesk {
            write(MONDAY, COAT, SHELF)
            sign()
            assertEquals(ASKED, state.interaction?.prompt, "His name lies there still, and nobody has spoken")
            disturb(Disturbance.RECREATE) {}
            advanceUntil("he sees that it was taken") {
                assertTrue(state.interaction?.prompt != ASKED, "He is asked to sign again")
                seen().any { TAKEN in it }
            }
        }

    @Test
    fun whoOnlyReachedForThePenHasSignedNothing() =
        atTheDesk {
            write(MONDAY)
            press("the pen", assertNotNull(offers(SIGN)))
            settle(STILL)
            press("once", assertNotNull(offers(SIGN)))
            disturb(Disturbance.RECREATE) {}
            rest()
            assertEquals(ASKED, state.interaction?.prompt)
            backAtTheDesk()
            assertNull(nodes().firstOrNull { node -> node.labels().any { it.startsWith("Signed") } })
            assertNotNull(offers(SIGN), "${seen()}")
        }

    private fun SlicePlayer.write(vararg sentences: String) {
        for (words in sentences) {
            advanceUntil(words) { offers(words) != null }
            press(words, assertNotNull(offers(words)))
            settle(STILL)
        }
    }

    /** With touches alone: the first brings the pen, the second asks, the third is his yes. */
    private fun SlicePlayer.sign() {
        for (step in listOf(SIGN, SIGN, SURE)) {
            press(
                step,
                assertNotNull(nodes().lastOrNull { step in it.labels() && it.action() != null }, "$step: ${seen()}"),
            )
            settle(FEW_FRAMES)
        }
        assertTrue(seen().any { it.startsWith("Signed: Wren") }, "${seen()}")
    }

    private fun SlicePlayer.lines() = nodes().flatMap { it.labels() }.filter { it.startsWith("Line ") }

    private fun SlicePlayer.backAtTheDesk() {
        advanceUntil("the page or its bar") { lines().isNotEmpty() || offers(ASKED) != null }
        if (lines().isEmpty()) press("back to the page", assertNotNull(offers(ASKED)))
        advanceUntil("the page") { lines().isNotEmpty() }
        settle(STILL)
    }

    private val roads =
        toolRoads +
            mapOf(
                "The library" to {
                    it.leave()
                    it.openParcel(TITLE)
                },
            )

    private companion object {
        const val TITLE = "The Tidy Page"
        const val PHASE = "statement"
        const val ASKED = "What do you write?"
        const val MONDAY = "On Monday I borrowed the key to the boathouse."
        const val COAT = "I had left my coat there."
        const val SHELF = "The tin stood on its shelf."
        const val SIGN = "Sign"
        const val SURE = "Yes, sign"
        const val TAKEN = "A key and a day"
    }
}
