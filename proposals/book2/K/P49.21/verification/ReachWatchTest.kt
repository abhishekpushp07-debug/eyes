package verification

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.script.cli.WatchDraft
import studio.script.cli.WatchDraft.Event
import studio.sim.route.Arrival
import studio.sim.route.ReachOnSave
import studio.sim.route.RoutePack

class ReachWatchTest {
    @Test fun warnOnlyBelowAnAcceptedRebuild() {
        val watch = WatchDraft({ WatchDraft.Grant(1) })
        val scan = ReachOnSave()
        val events = ArrayDeque(List(3) { listOf(Event.SAVE, Event.QUIET) }.flatten() + Event.CLOSED)
        val output = mutableListOf<String>()
        var attempts = 0
        var seen = 0L
        watch.run(
            await = { events.removeFirst() },
            compileIncrementally = {
                attempts++
                if (attempts == 2) {
                    WatchDraft.Failed(listOf(WatchDraft.Diagnostic("f", 1, 1, "x", "invalid", "fix")))
                } else WatchDraft.Built(mapOf("e" to byteArrayOf(attempts.toByte())), listOf("e"))
            },
            printLine = { line ->
                output += line
                val generation = watch.lastGood
                if (generation != null && generation.number > seen) {
                    seen = generation.number
                    val route = RoutePack<Int, Int, Int>(
                        listOf(generation.pack("e").single().toInt()), emptyList(),
                        start = { Arrival(it, setOf(1)) },
                        moves = { if (it == 3) listOf(2) else emptyList() },
                        advance = { _, move -> Arrival(0, setOf(move)) },
                    )
                    fun step(frame: Arrival<Int>) = ReachOnSave.Step(frame.state, frame.revealed)
                    val report = scan.check(
                        listOf(ReachOnSave.Site(1, 1, "entry"), ReachOnSave.Site(2, 2, "FLAG_B")),
                        route.campaign, route.maxFrames, { step(route.start(it)) }, route.moves,
                        { state, input -> step(route.advance(state, input)) }, { generation === watch.lastGood },
                    )
                    output += checkNotNull(report).warnings
                }
            },
            nanoTime = { 0L },
        )
        assertEquals(5, output.size)
        assertEquals("Rebuilt e in 0 ms", output[0])
        assertTrue(output[1].contains("line 2 unreachable"))
        assertTrue(output[2].startsWith("f:1:1: invalid"))
        assertEquals(output[0], output[3])
        assertTrue(output[4].contains("line 2 newly reachable"))
    }
}
