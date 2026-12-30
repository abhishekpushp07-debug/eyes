package studio.app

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
        println("clock $clock")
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

    @Test
    fun heGoesToTheLibraryAndComesBack() =
        leaves {
            val before = session
            var steps = 0
            while (host.state.value is RootState.InTitle) {
                check(steps++ < MOST_BACKS) { "Back does not lead out: ${nodes().flatMap { it.labels() }}" }
                println("back $steps from ${state.call} ${host.exiting} ${nodes().flatMap { it.labels() }}")
                back()
                if (host.exiting) advanceUntil("the library") { host.state.value is RootState.Hub }
            }
            println("library after $steps times back")
            var way = ""
            advanceUntil("the way back in") {
                val doors = nodes().filter { it.action() != null }.flatMap { it.labels() }
                way = doors.firstOrNull { it in WAYS }.orEmpty()
                way.isNotEmpty()
            }
            println("in by $way")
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
        println("left $left")
        assertEquals(EVERYWHERE, left)
    }

    private fun SlicePlayer.leave(
        where: String,
        go: SlicePlayer.() -> Unit,
    ) {
        if (!left.add(where)) return
        println("goes at $where: ${state.call} ${state.director.deadline}")
        go()
        settle(A_MOMENT)
        nodes().filter { it.action() != null }.flatMap { it.labels() }.let { println("comes back to $it") }
        val chip = word(P64Words.BACK_TO_CALL).substringBefore('{')
        nodes().firstOrNull { node -> node.action() != null && node.labels().any { it.startsWith(chip) } }?.let {
            press("chip", it)
            settle(A_MOMENT)
        }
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
