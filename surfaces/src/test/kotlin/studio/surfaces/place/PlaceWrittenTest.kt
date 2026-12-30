package studio.surfaces.place

import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.ToolSession
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.label
import studio.surfaces.search.SearchFeedback
import studio.surfaces.sessionCard
import studio.surfaces.spokenScreen
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Who has missed often enough finds the written answers in the room itself, with the real counter and the real card. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceWrittenTest {
    private val place = StoreRoomPlace.place
    private val words = Words.of("en")
    private val confirm = words.text(LexKeys.DECISION_CONFIRM)
    private val offer = words.text(LexKeys.DECISION_SHOW_OPTIONS)
    private val back = words.text(LexKeys.CHAT_BACK)
    private val media = PlaceMedia(null) { null }

    private object Host : SurfaceHost<Target> {
        override fun submit(target: Target) = error("Nobody asks for $target")

        override fun choose(optionIndex: Int) = error("The phone has published no list")

        override fun dismiss() = error("Nothing is put away")
    }

    /** In the room, with a length in his hand that nobody asks about. */
    private fun inTheRoom(play: SpokenScreen.(ToolSession) -> Unit) =
        ToolSession { measured(it, place) }.use { phone ->
            val choices = SearchFeedback(phone.session).choices
            val plugin = PlacePlugin(phone.session, sessionCard(phone.session, emptySet(), choices), choices) { media }
            val request = SurfaceRequest("place", checkNotNull(phone.state.interaction))
            spokenScreen({
                InWords {
                    CompositionLocalProvider(LocalAnswerMiss provides choices::missed) { plugin.Surface(request, Host) }
                }
            }) {
                pick("Plan")
                for (end in listOf("square-a", "square-b")) {
                    custom(
                        place.things.tape
                            .first { it.id == end }
                            .label,
                    )
                }
                play(phone)
            }
        }

    private fun SpokenScreen.said(): List<String> = nodes().map { it.label }.filter { it.isNotEmpty() }

    private fun SpokenScreen.misses(times: Int) = repeat(times) { pick(confirm) }

    @Test
    fun theThirdMissBringsTheOfferAndNoneBefore() =
        inTheRoom {
            repeat(ENOUGH) { missed ->
                assertFalse(offer in said(), "after $missed")
                pick(confirm)
            }
            assertTrue(offer in said())
            assertTrue(offer in readAloud())
        }

    @Test
    fun aWrittenAnswerIsTakenInTheRoom() =
        inTheRoom { phone ->
            misses(ENOUGH)
            val before = phone.state.committedInputs
            pick(offer)
            assertTrue(listOf("The hatch", "The crate").all { it in said() })
            val heard = readAloud()
            assertTrue("The hatch" in heard && "Plan" !in heard && confirm !in heard, "$heard")
            pick("The hatch")
            phone.time.advanceUntilIdle()
            assertNull(phone.state.interaction)
            assertEquals(before.inc(), phone.state.committedInputs)
        }

    /** By the button and by the phone's own way back. */
    @Test
    fun backLeadsIntoTheRoomAsHeLeftIt() =
        inTheRoom {
            misses(ENOUGH)
            val room = said()
            assertTrue(room.any { " cm, " in it })
            for (way in listOf({ pick(back) }, { back() })) {
                pick(offer)
                assertFalse(said().any { " cm, " in it })
                way()
                assertEquals(room, said())
                assertTrue(nodes().any { it.clickable && it.label == offer })
            }
        }

    /** Decision 124: also this yes goes when the story waits again. */
    @Test
    fun aWrittenAnswerOutlivesTheNextPictureOfTheStory() =
        inTheRoom { phone ->
            misses(ENOUGH)
            pick(offer)
            val hatch = nodes().single { it.clickable && it.label == "The hatch" }
            phone.session.intent(Intent.Pause)
            phone.time.advanceUntilIdle()
            hatch.activate()
            phone.time.advanceUntilIdle()
            assertNotNull(phone.state.interaction, "it waits")
            phone.session.intent(Intent.Resume)
            phone.time.advanceUntilIdle()
            assertNull(phone.state.interaction)
        }

    private companion object {
        const val ENOUGH = 3
    }
}
