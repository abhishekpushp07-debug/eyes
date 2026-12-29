package studio.surfaces.place

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.PlaceEntry
import studio.script.model.story.PlaceTable
import studio.surfaces.StoreRoomPlace
import studio.surfaces.ToolSession
import studio.ui.phone.plugin.SurfaceHost
import kotlin.test.assertEquals
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The only question of the sample.
internal class PlaceAnswerTest {
    private val place = StoreRoomPlace.place
    private val key = PinId("P05")

    private fun length(
        first: String,
        second: String,
    ): Target = checkNotNull(Places.answer(place, Ask.TAPE, listOf(first, second)))

    /** Which length counts? The hatch, and the crate is wrong. */
    private fun question(source: EpisodePack): EpisodePack {
        val options =
            listOf(
                OptionDef("The hatch", targets = listOf(length("hatch-a", "hatch-b"))),
                OptionDef("The crate", result = ChoiceResult.WRONG, targets = listOf(length("crate-a", "crate-b"))),
            )
        val asked = InteractionDef(Presentation.TOOL, "place", Resolution.RETRY, "How wide?", null, options)
        val ops = listOf(Op.Grant(key), Op.Ask(0), Op.Lock("End", true))
        val pack = EpisodePack(source.header, ops, listOf(asked), pins = listOf(PinDef(key, "P05", "A key")))
        val table = PlaceTable.TABLE.run { mapOf(name to encode(PlaceTable(listOf(PlaceEntry(key, place))))) }
        return pack.withTables(emptyMap(), table)
    }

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
    fun aLengthThatWasGivenBeforeGetsTheLineForAMiss() {
        ToolSession(::question).use { phone ->
            val said = mutableListOf<SessionState>()
            val host = Taker(phone)

            fun give(
                first: String,
                second: String,
            ): Pair<Int, Int> {
                PlaceDelivery(phone.session, phone.state, host, said::add).submit(length(first, second))
                phone.time.advanceUntilIdle()
                return host.taken to said.size
            }
            assertEquals(1 to 0, give("crate-a", "crate-b"), "the story itself answers a wrong length")
            assertEquals(1 to 1, give("crate-b", "crate-a"), "the same from the other end")
            assertSame(phone.state, said.last(), "the line is only shown for the state that stands")
            assertEquals(1 to 2, give("crate-a", "crate-b"), "and once more")
            assertEquals(1 to 3, give("window-a", "window-b"), "nobody asks about the window")
            assertEquals(2 to 3, give("hatch-a", "hatch-b"))
        }
    }

    @Test
    fun anOldFrameDeliversNothing() {
        ToolSession(::question).use { phone ->
            val host = Taker(phone)
            val old = phone.state
            PlaceDelivery(phone.session, old, host) {}.submit(length("crate-a", "crate-b"))
            phone.time.advanceUntilIdle()
            PlaceDelivery(phone.session, old, host) { error("It is not on the screen any more") }
                .submit(length("hatch-a", "hatch-b"))
            assertEquals(1, host.taken)
        }
    }
}
