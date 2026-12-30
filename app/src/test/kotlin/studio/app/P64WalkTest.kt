package studio.app

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.director.TimePolicy
import studio.engine.session.CallState
import studio.engine.session.call
import kotlin.test.assertEquals

/** Ten evenings of the small title on the real phone. Each ends in the world that the engine alone has on that road. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = InterruptionApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class P64WalkTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun byHand() = walk(P64Road(P64Road.NEVER, P64Road.LIN, P64Road.PICK_UP), finger = true)

    @Test
    fun byHandOnTheOtherRoad() = walk(P64Road(P64Road.LATE, P64Road.PLEASE, P64Road.NOT_NOW), finger = true)

    @Test
    fun byNamesAlone() = walk(P64Road(P64Road.LATE, P64Road.LIN, P64Road.PICK_UP, wrongFirst = true))

    @Test
    fun byNamesAloneWithAMessageInsteadOfAnAnswer() =
        walk(P64Road(P64Road.NEVER, P64Road.PLEASE, P64Road.I_HAVE_IT, wrongFirst = true))

    @Test
    fun aRingThatRunsOutByItself() = walk(P64Road(P64Road.NEVER, P64Road.LIN, P64Road.LET_IT_RING))

    @Test
    fun withTimeThatWaitsHeLetsItPass() =
        walk(P64Road(P64Road.NEVER, P64Road.LIN, P64Road.LET_IT_RING), TimePolicy.Untimed)

    @Test
    fun withTimeThatWaitsHeSaysWhenSheGoesOn() =
        walk(P64Road(P64Road.LATE, P64Road.PLEASE, P64Road.PICK_UP), TimePolicy.Untimed)

    @Test
    fun withLargeWords() {
        val before = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(LARGE)
            walk(P64Road(P64Road.NEVER, P64Road.PLEASE, P64Road.PICK_UP), finger = true)
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    @Test
    fun openedAgainInTheMiddleOfEveryCall() {
        val reopened = mutableListOf<Class<*>>()
        walk(P64Road(P64Road.NEVER, P64Road.LIN, P64Road.PICK_UP)) { call ->
            if (call is CallState.Ended) return@walk
            reopened += call.javaClass
            // Before the first word it rings again: nobody has heard that he picked up.
            val spoken = call !is CallState.Connected || call.elapsedMs > NOTHING
            disturb(Disturbance.RECREATE) { if (spoken) assertEquals(call.javaClass, state.call.javaClass) }
        }
        val states = listOf(CallState.Ringing::class, CallState.Dialing::class, CallState.Connected::class)
        assertEquals(states.map { it.java }.toSet<Class<*>>(), reopened.toSet())
    }

    @Test
    fun putAwayForAnHourInEveryCall() =
        walk(P64Road(P64Road.LATE, P64Road.PLEASE, P64Road.LET_IT_RING, wrongFirst = true)) { call ->
            if (call !is CallState.Ended) disturb(Disturbance.BACKGROUND_HOUR) {}
        }

    private fun walk(
        road: P64Road,
        policy: TimePolicy = TimePolicy.Standard,
        finger: Boolean = false,
        inCall: SlicePlayer.(CallState) -> Unit = {},
    ) = SlicePlayer(frames, finger = finger).use { P64Walk(it, road, policy, inCall).walk() }

    private companion object {
        const val LARGE = 1.5f
        const val NOTHING = 0L
    }
}
