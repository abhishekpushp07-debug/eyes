package studio.app

import androidx.compose.ui.semantics.SemanticsNode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.CallState
import studio.engine.session.call
import studio.engine.vm.Input
import studio.script.model.Words
import studio.script.model.words.P64Words
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** He goes away in the middle of every call, comes back, and the evening ends as if he had stayed. */
@Suppress("MagicNumber") // Seconds of his time, and counts of steps.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = InterruptionApp::class, qualifiers = "w360dp-h568dp-mdpi")
internal class P64LeaveTest {
    @get:Rule val frames = ActivityFrames()
    private val left = mutableSetOf<String>()

    /** Nothing is answered by it, and a clock goes on where it stood. */
    @Test
    fun thePhoneDiesWhileHeIsAsked() = leaves { asked -> sameClockAfter(asked) { disturb(Disturbance.RECREATE) {} } }

    @Test
    fun anHourInAnotherAppCostsHimNothing() =
        leaves { asked -> sameClockAfter(asked) { disturb(Disturbance.BACKGROUND_HOUR) {} } }

    private fun SlicePlayer.sameClockAfter(
        asked: Input?,
        gone: () -> Unit,
    ) {
        if (asked == null || state.director.deadline == null) return gone()
        settle(TWO_SECONDS)
        val inputs = state.committedInputs
        gone()
        advanceUntil("the clock again") { state.director.deadline != null }
        val clock = checkNotNull(state.director.deadline)
        assertTrue(clock.totalMs - clock.remainingMs in 2_000L..6_000L, "$clock")
        assertEquals(inputs, state.committedInputs)
    }

    @Test
    fun hePutsTheCallDownForTheSettings() =
        leaves {
            back()
            host.openPlayerSettings()
            settle(A_MOMENT)
            assertTrue(host.settingsVisible.value)
            activity.onBackPressedDispatcher.onBackPressed()
            advanceUntil("the phone after the settings") { !host.settingsVisible.value }
        }

    /** Back belongs to the call, whatever is asked on the line, and also on a phone that has just been started. */
    @Test
    fun backOnlyEverMakesTheCallSmall() =
        leaves {
            makesItSmall("before")
            takesItUp()
            disturb(Disturbance.RECREATE) {}
            makesItSmall("after")
        }

    private fun SlicePlayer.makesItSmall(whenPressed: String) {
        back()
        val here = host.state.value is RootState.InTitle && !host.exiting
        assertTrue(here, "Back threw him out of the story $whenPressed, at ${state.call} ${state.interaction?.prompt}")
        assertTrue(chip() != null, "No way back to the call $whenPressed: ${nodes().flatMap { it.labels() }}")
    }

    /** A question on a sheet is answered before anything else, and Back only shakes it. So he cannot leave there. */
    @Test
    fun heGoesToTheLibraryAndComesBack() =
        leaves {
            if (state.director.deadline != null) return@leaves
            val before = session
            var steps = 0
            while (host.state.value is RootState.InTitle) {
                check(steps++ < MOST_BACKS) { "Back does not lead out: ${nodes().flatMap { it.labels() }}" }
                back()
                if (host.exiting) advanceUntil("the library") { host.state.value is RootState.Hub }
            }
            var way = ""
            advanceUntil("the way back in") {
                val doors = nodes().filter { it.action() != null }.flatMap { it.labels() }
                way = doors.firstOrNull { it in WAYS }.orEmpty()
                way.isNotEmpty()
            }
            tap("in", way)
            advanceUntil("the evening again") { host.state.value is RootState.InTitle && host.title.value != null }
            assertTrue(before !== session)
        }

    private fun SlicePlayer.back() {
        activity.onBackPressedDispatcher.onBackPressed()
        settle(A_MOMENT)
    }

    /** Once in every state of a call, once in every kind of question, and with a thing in his hand. */
    private fun leaves(go: SlicePlayer.(Input?) -> Unit) {
        SlicePlayer(frames).use { player ->
            player.settle(1)
            P64Walk(
                player,
                P64Road(P64Road.NEVER, P64Road.LIN, P64Road.PICK_UP),
                inCall = { call -> if (call !is CallState.Ended) leave(call.javaClass.simpleName) { go(null) } },
                beforeAnswer = { input ->
                    val held = nodes().any { node -> node.labels().any { it == word(P64Words.TELL_IT) } }
                    val timed = input is Input.Choose && state.director.deadline != null
                    leave("${input.javaClass.simpleName} $timed $held") { go(input) }
                },
            ).walk()
        }
        assertEquals(EVERYWHERE, left)
    }

    private fun SlicePlayer.leave(
        where: String,
        go: SlicePlayer.() -> Unit,
    ) {
        if (!left.add(where)) return
        go()
        settle(A_MOMENT)
        takesItUp()
    }

    private fun SlicePlayer.takesItUp() {
        press("chip", chip() ?: return)
        settle(A_MOMENT)
    }

    private fun SlicePlayer.chip(): SemanticsNode? {
        val back = word(P64Words.BACK_TO_CALL).substringBefore('{')
        return nodes().firstOrNull { node -> node.action() != null && node.labels().any { it.startsWith(back) } }
    }

    private fun word(key: String) = Words.of("en").text(key)

    private companion object {
        const val A_MOMENT = 40
        const val TWO_SECONDS = 125
        const val MOST_BACKS = 8
        val WAYS = setOf("Play", "Continue")
        val EVERYWHERE =
            setOf(
                "Ringing",
                "Dialing",
                "Connected",
                "Choose false false",
                "Choose true false",
                "Send false false",
                "Present false false",
                "Present false true",
            )
    }
}
