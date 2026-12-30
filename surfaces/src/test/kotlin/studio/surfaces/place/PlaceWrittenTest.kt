package studio.surfaces.place

import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.words.P68Words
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

    private class Host : SurfaceHost<Target> {
        val chosen = mutableListOf<Int>()

        override fun submit(target: Target) = error("Nobody asks for $target")

        override fun choose(optionIndex: Int) {
            chosen += optionIndex
        }

        override fun dismiss() = error("Nothing is put away")
    }

    /** In the room, with a length in his hand that nobody asks about. */
    private fun inTheRoom(
        questions: Int = 1,
        more: List<OptionDef> = emptyList(),
        host: Host = Host(),
        play: SpokenScreen.(ToolSession) -> Unit,
    ) = ToolSession { measured(it, place, questions = questions, more = more) }.use { phone ->
        val choices = SearchFeedback(phone.session).choices
        val plugin = PlacePlugin(phone.session, sessionCard(phone.session, emptySet(), choices), choices) { media }
        val request = SurfaceRequest("place", checkNotNull(phone.state.interaction))
        spokenScreen({
            InWords {
                CompositionLocalProvider(LocalAnswerMiss provides choices::missed) { plugin.Surface(request, host) }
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

    /** While the story is away nobody can tell whether he has earned them. What he had stays. */
    @Test
    fun theOfferAndTheOpenListStayWhileTheStoryIsAway() =
        inTheRoom { phone ->
            misses(ENOUGH)
            assertTrue(offer in said(), "earned")
            phone.session.intent(Intent.Pause)
            phone.time.advanceUntilIdle()
            assertTrue(offer in said(), "and kept")
            pick(offer)
            assertTrue(back in said() && said().none { " cm, " in it }, "the list lies over the room")
        }

    /** The next question is answered in the same way. The list of the last one would give it away, and it answers nothing. */
    @Test
    fun theOfferGoesWithTheQuestion() =
        inTheRoom(questions = BOTH) { phone ->
            misses(ENOUGH)
            assertTrue(offer in said())
            val length = checkNotNull(Places.answer(place, Places.Ask.TAPE, listOf("hatch-a", "hatch-b")))
            phone.session.intent(Intent.Play(Input.Submit(FIRST, length)))
            phone.time.advanceUntilIdle()
            assertEquals(FIRST.inc(), phone.state.interaction?.index)
            assertTrue(words.text(P68Words.ASK_OVER) in said() && offer !in said())
        }

    /** An answer that nobody can show in the room can only be read, so the writer's list is there from the beginning. */
    @Test
    fun aListThatThePhoneShowsAnywayIsInTheRoomBeforeAnyMiss() {
        val host = Host()
        inTheRoom(more = listOf(OptionDef("Nobody can tell")), host = host) {
            pick(offer)
            pick("Nobody can tell")
            advance(A_MOMENT)
        }
        assertEquals(listOf(THIRD), host.chosen, "its place in the list")
    }

    private companion object {
        const val ENOUGH = 3
        const val FIRST = 0
        const val THIRD = 2
        const val BOTH = 2
        const val A_MOMENT = 1_000L
    }
}
