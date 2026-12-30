package studio.surfaces.place

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.surfaces.StoreRoomPlace
import studio.surfaces.ToolSession
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.shell.Submission
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The only question of the sample.
internal class PlaceAnswerTest {
    private val place = StoreRoomPlace.place

    private fun length(
        first: String,
        second: String,
    ): Target = checkNotNull(Places.answer(place, Ask.TAPE, listOf(first, second)))

    /** A phone that takes what it is given, as the real one does with the sheet of a question. */
    private class Taker(
        private val phone: ToolSession,
    ) : SurfaceHost<Target> {
        var taken = 0

        override fun submit(target: Target) {
            taken++
            phone.session.playMounted(phone.state, Input.Submit(0, target), {}) { error("It was refused in silence") }
        }

        override fun choose(optionIndex: Int) = error("Nothing is chosen from a list")

        override fun dismiss() = error("Nothing is put away")
    }

    @Test
    fun aLengthThatWasGivenBeforeIsNoLengthThatNobodyAsksAbout() {
        ToolSession({ measured(it, place) }).use { phone ->
            val said = mutableListOf<SessionState>()
            val again = mutableListOf<SessionState>()
            val host = Taker(phone)

            fun give(
                first: String,
                second: String,
            ): Triple<Int, Int, Int> {
                PlaceDelivery(phone.session, now, host, said::add, again::add).submit(length(first, second))
                phone.time.advanceUntilIdle()
                return Triple(host.taken, again.size, said.size)
            }
            assertEquals(Triple(1, 0, 0), give("crate-a", "crate-b"), "the story itself answers a wrong length")
            assertEquals(Triple(1, 1, 0), give("crate-b", "crate-a"), "the same from the other end")
            assertSame(phone.state, again.last(), "the line is only shown for the state that stands")
            assertEquals(Triple(1, 2, 0), give("crate-a", "crate-b"), "and once more")
            assertEquals(Triple(1, 2, 1), give("window-a", "window-b"), "nobody asks about the window")
            assertEquals(Triple(2, 2, 1), give("hatch-a", "hatch-b"))
        }
    }

    /** Decision 124: before, a new picture of the story made the yes in his hand worth nothing, and nobody told him. */
    @Test
    fun whatWasMadeForTheQuestionDeliversAsLongAsItIsAsked() {
        ToolSession({ measured(it, place) }).use { phone ->
            val host = Taker(phone)
            val made = PlaceDelivery(phone.session, now, host) { error("Both are answers of the story") }
            made.submit(length("crate-a", "crate-b"))
            phone.time.advanceUntilIdle()
            made.submit(length("hatch-a", "hatch-b"))
            assertEquals(2, host.taken)
        }
    }

    @Test
    fun withoutAQuestionNothingIsDelivered() {
        ToolSession({ measured(it, place) }).use { phone ->
            val host = Taker(phone)
            PlaceDelivery(phone.session, null, host) { error("Nothing was asked") }.submit(length("hatch-a", "hatch-b"))
            assertEquals(0, host.taken)
        }
    }

    private companion object {
        /** The story waits, and the only question is asked. */
        val now: Submission = { answer -> assertNull(answer(0), "the host has it already") }
    }
}
