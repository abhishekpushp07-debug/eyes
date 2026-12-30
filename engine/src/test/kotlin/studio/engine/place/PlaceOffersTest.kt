package studio.engine.place

import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.query.OptionView
import studio.engine.query.confirmLocalToolOption
import studio.engine.query.localToolOptions
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Who does not find the thing, the stand or the length is offered the written answers, and one of them is taken. */
internal class PlaceOffersTest {
    private val cell = PlaceSample.cell

    private fun spot(name: String) = Target.Hotspot(cell.id, name)

    private fun length(vararg ends: String): Target = SetOf(ends.map(::spot).toSet())

    private val asked =
        listOf(
            listOf(spot("sack"), spot("box")),
            listOf(spot("a"), spot("b")),
            listOf(length("gap-left", "gap-right"), length("box-left", "box-right")),
        )

    private fun play(
        options: List<Target?>,
        check: SessionClock.() -> Unit,
    ) = PlaceSample.episode(PlaceSample.ask(*options.toTypedArray())).sessionClock().use { time ->
        time.perform(Intent.SetPace(Pace.INSTANT))
        time.perform(Intent.Unlock())
        time.check()
    }

    private fun SessionClock.hold() = perform(Intent.Play(Input.Choose(FIRST, FIRST)))

    private fun SessionClock.offers(misses: Int): List<OptionView> =
        director.localToolOptions(director.state.value, misses, NO_TIME)

    @Test
    fun afterThreeMissesEveryWrittenAnswerIsThereAndTheRightOneEndsTheQuestion() {
        for (options in asked) {
            play(options) {
                hold()
                assertEquals(emptyList(), offers(MISSES.dec()), "too early for ${options.first()}")
                val rows = offers(MISSES)
                assertEquals(options.indices.toList(), rows.map { it.index }, "${options.first()}")
                assertNotNull(Places.question(director.state.value, cell))
                var taken = false
                val frame = director.state.value
                assertTrue(director.confirmLocalToolOption(frame, rows.first(), MISSES, NO_TIME) { taken = it })
                perform(Intent.SetPace(Pace.INSTANT))
                assertTrue(taken)
                assertNull(Places.question(director.state.value, cell))
            }
        }
    }

    @Test
    fun whatNoFingerCouldAnswerIsNotOffered() =
        play(listOf(spot("sack"), spot("a"), spot("nobody"), length("gap-left", "gap-right"), null)) {
            assertFalse(Places.takes(director.state.value, spot("sack")), "he does not hold the room yet")
            hold()
            assertEquals(listOf(FIRST), offers(MISSES).map { it.index }, "the question asks for a touch")
        }

    private companion object {
        const val FIRST = 0
        const val MISSES = 3
        const val NO_TIME = 0L
    }
}
