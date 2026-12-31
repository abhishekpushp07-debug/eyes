package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.app.RootState
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.engine.session.SessionStatus
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** "The Grey Parcel" on the phone that a player holds: library, notices, all six papers, the card he won, the end. Nothing here knows an option. */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = FrameApp::class,
    qualifiers = "w360dp-h740dp-mdpi",
)
internal class GreyParcelTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun everyPaperIsAnsweredOnThePhoneAndTheParcelGetsItsSignature() =
        SlicePlayer(frames).use { player ->
            player.openParcel()
            for ((form, thing, road) in roads) {
                player.reachDecision()
                if (form == "bars") player.putDownTheWholePage()
                val question = assertNotNull(player.state.interaction, form).index
                player.openTable(thing)
                road(player)
                player.advanceUntil("$form is taken") { player.state.interaction?.index != question }
            }
            player.goOn("the end") { player.state.status == SessionStatus.EPISODE_ENDED }
            player.playsItAgain()
        }

    private companion object {
        const val BRIGHT = 100f
        const val BOTH = 2
        const val NEW = 0

        /** The end is not a dead end: behind it he can have the whole evening once more. */
        fun SlicePlayer.playsItAgain() {
            say("Continue")
            say("Play again")
            advanceUntil("the first evening") { host.state.value is RootState.InTitle && host.title.value != null }
            reachDecision()
            assertEquals(NEW, state.committedInputs)
            assertEquals(NEW, state.interaction?.index)
        }

        /** She asks for a page, so the chat says at once how he puts one down. The way over his cards stays too. */
        fun SlicePlayer.putDownTheWholePage() {
            settle(FEW_FRAMES)
            val heard = root.readAloud()
            assertTrue(heard.any { "Show something you have" in it }, "$heard")
            say("Show something you have")
            settle(FEW_FRAMES)
            val held = root.readAloud()
            for (page in listOf("The shelf slip", "The whole night page")) {
                assertTrue(held.any { page in it }, "$page: $held")
            }
            back()
            say("Evidence items")
            // Only the right half of the torn page has put this card there.
            say("The whole night page")
            say("Show to Wren")
            reachDecision()
        }

        fun SlicePlayer.slide(
            words: String,
            to: Float,
        ) {
            advanceUntil(words) { nodes().any { node -> node.labels().any { words in it } } }
            val rail = nodes().single { SemanticsActions.SetProgress in it.config }
            check(rail.config[SemanticsActions.SetProgress].action?.invoke(to) == true)
            settle()
        }

        /**
         * The form, what lies on its table, and the way to the right end. Of the two hands he lays down what speaks against him
         * too, and of the two machines only what a machine does.
         */
        val roads: List<Triple<String, String, SlicePlayer.() -> Unit>> =
            listOf(
                Triple("hand", "Note without a name") {
                    for (trait in listOf(
                        "Tail of the g",
                        "Cross-stroke",
                        "Dot of the i",
                        "Lean of the tall letters",
                    )) {
                        repeat(BOTH) { liftOut(trait) }
                    }
                    say("One hand")
                },
                Triple("machine", "Keep: Left margin") {
                    for (habit in listOf("A low letter", "A pale letter")) say("Keep: $habit")
                    say("Two machines")
                },
                Triple("light", "Low lamp on the left") {
                    say("Low lamp on the left")
                    say("Pressed into the paper: No 3864")
                    say("Use this mark")
                },
                Triple("layers", "Light behind the page") {
                    slide("Light behind the page", BRIGHT)
                    say("and one more by night")
                    say("Use this mark")
                },
                Triple("fit", "Loose piece") {
                    val ink = ink("Night page, upper part")
                    assertTrue(ink > WRITTEN, "The torn page is blank: $ink")
                    say("Loose piece")
                    say("Lay it against the tear")
                    say("Use this piece")
                },
                Triple("bars", "Covered, letters: 4") {
                    say("Covered, letters: 4")
                    say("Wren")
                    say("Use this bar")
                },
            )
    }
}
