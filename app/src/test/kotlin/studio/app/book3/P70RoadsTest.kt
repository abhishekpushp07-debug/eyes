@file:Suppress("MagicNumber") // The largest letters and how high a finger needs a row to be.

package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.InterruptionApp
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.action
import studio.app.disturb
import studio.app.labels
import studio.app.tapAt
import studio.engine.session.PackSource
import studio.engine.sitting.SittingReader
import studio.kernel.TitleId
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The practice hearing on a phone that is taken away from him in the middle of a question. */
internal class HearingAway : InterruptionApp() {
    override fun source(): PackSource = TestPacks(listOf(TitleId("p70")))
}

/** The smallest phone, the largest letters, and every road on which the phone takes the room off the screen (decision 143). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = HearingAway::class, qualifiers = "w360dp-h568dp-mdpi")
internal class P70RoadsTest {
    @get:Rule val frames = ActivityFrames()

    /** Back, the settings, the library, a turned phone, an hour, an app that was ended: the room stands, and the word that goes on is there. */
    @Test
    fun whereverHeHasBeenHeCanGoOn() =
        largest {
            until(QUESTION)
            goesOn("before he goes anywhere")
            for ((road, go) in roads) {
                go(this)
                back(road)
                goesOn(road)
            }
            activity.tapAt(goesOn("at the end").boundsInWindow.center, "say nothing") { settle(1) }
            advanceUntil("it goes on") { state.interaction?.prompt != QUESTION }
        }

    /** A phone that lies on its side has the least height of all. */
    @Test
    fun heCanGoOnWhileThePhoneLiesOnItsSide() =
        largest {
            until(QUESTION)
            disturb(Disturbance.ROTATE) {
                back("turned")
                goesOn("turned")
            }
        }

    /** He has laid his paper down and is away before the room has answered. When he is back it has been heard. */
    @Test
    fun aPaperLaidDownBeforeHeWasCalledAwayIsHeard() =
        largest {
            until(QUESTION)
            pressOn("Counter receipt")
            pressOn("Lay it down")
            disturb(Disturbance.BACKGROUND_HOUR) {}
            advanceUntil("the room answers") { SittingReader(session).view(state)?.exhibits?.isNotEmpty() == true }
            assertEquals("R-1", assertNotNull(SittingReader(session).view(state)).exhibits.first().mark)
        }

    private fun SlicePlayer.pressOn(words: String) {
        press(words, nodes().last { node -> node.labels().any { words in it } && node.action() != null })
        settle(FEW)
    }

    private fun SlicePlayer.back(road: String) {
        rest()
        repeat(MANY) {
            if (QUESTION in seen()) return
            settle(FEW)
        }
        error("$road: he is not asked again: ${seen()}")
    }

    /** The last answer is pulled up and has room for a finger. A reader hears it, and his papers are under his thumb. */
    private fun SlicePlayer.goesOn(road: String): SemanticsNode {
        val page =
            nodes()
                .filter { SemanticsProperties.VerticalScrollAxisRange in it.config }
                .maxBy { it.boundsInWindow.bottom }
        assertEquals(true, page.config[SemanticsActions.ScrollBy].action?.invoke(0f, 5_000f), road)
        settle(STILL)
        photo("road-${road.filter(Char::isLetter)}")
        val last = nodes().single { "Say nothing" in it.labels() && it.action() != null }
        assertTrue(last.boundsInWindow.height >= 48f, "$road: ${last.boundsInWindow}")
        assertTrue(TABLE in seen() && "Counter receipt" in seen(), "$road: ${seen()}")
        val heard = root.readAloud()
        for (words in listOf("Say nothing", TABLE, "Counter receipt")) {
            assertTrue(heard.any { words in it }, "$road: nobody reads '$words' aloud: $heard")
        }
        return last
    }

    private fun largest(walk: SlicePlayer.() -> Unit) {
        val before = RuntimeEnvironment.getFontScale()
        RuntimeEnvironment.setFontScale(2f)
        try {
            inTheHearing(frames, walk)
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    private companion object {
        const val QUESTION = "What do you ask her?"
        const val FEW = 5
        const val MANY = 40
        val roads =
            toolRoads +
                mapOf<String, (SlicePlayer) -> Unit>(
                    "The library" to {
                        it.leave()
                        it.openParcel("The Last Word")
                    },
                )
    }
}
