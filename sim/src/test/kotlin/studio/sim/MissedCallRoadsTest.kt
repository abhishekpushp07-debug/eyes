package studio.sim

import org.junit.Rule
import org.junit.Test
import studio.engine.query.CallLog.Way
import studio.engine.query.callLog
import studio.engine.session.SessionStatus
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.Rng
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Whoever picked up is never told that he missed the call: not by the list of calls, and not by the title of the calls. */
internal class MissedCallRoadsTest {
    @get:Rule
    val title = WrittenTitle()

    private val calls = LocalSimulation.calls
    private val pack = calls.episodes.single()

    /** One road so far, and everybody of whom he has read that he missed a call. */
    private class Read(
        val step: Step,
        before: List<String> = emptyList(),
    ) {
        val lines: List<String> = before + step.emits.mapNotNull(::missed)

        private fun missed(emit: Emit): String? {
            if (emit is Emit.Locked) return emit.text.takeIf { MISSED in it }
            val event = ((emit as? Emit.ItemAdded)?.item as? Item.Pill)?.event
            return event?.takeIf { it.kind == KIND }?.fields?.get("who")
        }
    }

    /** The line about his last call is only for those who did not take it. */
    @Test
    fun onlyWhoeverDidNotPickUpReadsThatHeMissedHim() {
        val told = ends().map { (FlagId("PICKUP") in it.step.world.flags) to it.lines }
        assertTrue(told.size >= ROADS, "${told.size} roads")
        assertEquals(setOf(true to listOf("Tove"), false to listOf("Tove", "Wim")), told.toSet())
    }

    /** Every answer to every question, to the last line of the evening. */
    private fun ends(): List<Read> {
        val ends = mutableListOf<Read>()
        val walked =
            Exhaustive<Read, Input, Any, Stop>(
                hash = { WorldHash.of(it.step.world) to it.lines },
                ending = { if (it.step.world.status == Status.ENDED && ends.add(it)) Stop.ENDED else null },
                moves = { read ->
                    VmMoves.valid(pack, read.step, Rng(SEED), calls.title.manifest.vocab).map { it.input }
                },
                apply = { read, input -> read.next(input) },
            ).explore(Read(Vm.run(pack, World.start(calls.title, pack))), BUDGET)
        assertEquals(setOf(Stop.ENDED), walked.endings.keys)
        assertEquals(ExplorationFailures(NONE, NONE) to false, walked.failures to walked.budgetExceeded)
        return ends
    }

    private fun Read.next(input: Input): Read? = Vm.apply(pack, step.world, input).getOrNull()?.let { Read(it, lines) }

    /** The compiler takes a story that writes no word and no length for whoever picked up. His list does not turn it round. */
    @Test
    fun aCallThatWasPickedUpAndNotWrittenIsNoMissedCall() {
        val data = title.compile(NIGHT, CAST, RINGS)
        for ((option, way) in listOf(Way.Answered, Way.Declined, Way.Missed).withIndex()) {
            StoredPhone(data.title, data.episodes, mapOf(FIRST to Input.Choose(FIRST, option))).use { phone ->
                val frames = phone.play(phone.open()) { it.status == SessionStatus.EPISODE_ENDED }
                val shown = frames.map { frame -> frame.callLog().calls.map { it.way } }
                assertEquals(listOf(emptyList(), listOf(way)), shown.distinct())
            }
        }
    }

    private companion object {
        const val KIND = "call.missed"
        const val MISSED = "Missed voice call"
        const val SEED = 0L
        const val BUDGET = 20_000
        const val ROADS = 32
        const val NONE = 0
        const val FIRST = 0
        const val NIGHT = """
            = EP 1 | Late | 3 Nov 2030 | The phone rings.
            @ Ravi
            21:00 Ravi: Are you awake?
            * 21:01 · Incoming voice call · Ravi
            ? He rings
            - [ok] Yes. => You pick up. {TAKEN}
            - [ok] Not now. => The screen goes dark.
            - [ok] Let it ring. => It rings, and then it does not.
            21:05 Ravi: Good night.
            ! 21:06 · Ravi: Sleep well.
        """
        const val CAST = """
            contacts = [
                { id = 'asha', name = 'Asha', aliases = ['ME'], kind = 'ME' },
                { id = 'ravi', name = 'Ravi' },
            ]
        """
        const val RINGS = """
            [[choice]]
            at = "He rings"
            ring = 4

            [[choice.option]]
            at = "Yes."
            call = "answer"

            [[choice.option]]
            at = "Not now."
            call = "decline"

            [[choice.option]]
            at = "Let it ring."
            call = "ringout"
        """
    }
}
